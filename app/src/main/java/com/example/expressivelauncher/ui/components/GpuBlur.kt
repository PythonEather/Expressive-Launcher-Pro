package com.example.expressivelauncher.ui.components

import android.graphics.Bitmap
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.EGLContext
import android.opengl.EGLDisplay
import android.opengl.EGLSurface
import android.opengl.GLES20
import android.opengl.GLUtils
import android.os.Handler
import android.os.HandlerThread
import kotlinx.coroutines.suspendCancellableCoroutine
import java.nio.ByteBuffer
import java.nio.ByteOrder
import java.nio.FloatBuffer
import kotlin.coroutines.resume

/**
 * Gaussian blur of a still picture with an OpenGL ES 2.0 shader, so it works before Android 12. It runs on its own thread
 * with its own EGL context and is done once per picture. If it fails once it stays off and the caller blurs on the CPU.
 */
internal object GpuBlur {
    @Volatile private var failure: String? = null
    @Volatile private var count = 0
    @Volatile private var lastMs = 0L
    private val worker by lazy { Handler(HandlerThread("gpu-blur").apply { start() }.looper) }

    // GL thread only
    private var display: EGLDisplay = EGL14.EGL_NO_DISPLAY
    private var context: EGLContext = EGL14.EGL_NO_CONTEXT
    private var surface: EGLSurface = EGL14.EGL_NO_SURFACE
    private var program = 0
    private var step = 0
    private val textures = IntArray(3)
    private val frames = IntArray(2)
    private var width = 0
    private var height = 0
    private val quad: FloatBuffer = ByteBuffer.allocateDirect(32).order(ByteOrder.nativeOrder()).asFloatBuffer()
        .apply { put(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)); position(0) }

    /** One line for the Diagnostics report. */
    fun report(): String {
        val error = failure
        return when {
            error != null -> "GPU blur: failed, the CPU blur is used ($error)"
            count == 0 -> "GPU blur: not used yet"
            else -> "GPU blur: used $count times, last one $lastMs ms off the main thread"
        }
    }

    /** The picture blurred at 1/[shrink] of its size, or null when the GPU path cannot be used. */
    suspend fun blur(source: Bitmap, shrink: Int): Bitmap? {
        if (failure != null) return null
        return suspendCancellableCoroutine { waiting ->
            worker.post {
                val result = try {
                    val start = System.nanoTime()
                    render(source, shrink).also {
                        lastMs = (System.nanoTime() - start) / 1_000_000
                        count++
                    }
                } catch (error: Throwable) {
                    failure = error.toString().take(200)
                    android.util.Log.w("GpuBlur", "GPU blur is off: $error")
                    null
                }
                waiting.resume(result)
            }
        }
    }

    private fun render(source: Bitmap, shrink: Int): Bitmap {
        val soft = if (source.config == Bitmap.Config.ARGB_8888) source
        else source.copy(Bitmap.Config.ARGB_8888, false) ?: error("no memory for the picture")
        val w = (soft.width / shrink).coerceAtLeast(16)
        val h = (soft.height / shrink).coerceAtLeast(16)
        // Two steps down, so thin lines are averaged instead of skipped
        val half = Bitmap.createScaledBitmap(soft, (w * 2).coerceAtMost(soft.width), (h * 2).coerceAtMost(soft.height), true)
        val small = Bitmap.createScaledBitmap(half, w, h, true)

        if (context == EGL14.EGL_NO_CONTEXT) createContext()
        if (program == 0) createProgram()
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures[0])
        GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, small, 0)
        if (w != width || h != height) {
            width = w
            height = h
            for (i in 0 until 2) {
                GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, textures[i + 1])
                GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, w, h, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null)
                GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, frames[i])
                GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, textures[i + 1], 0)
                check(GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER) == GLES20.GL_FRAMEBUFFER_COMPLETE) { "framebuffer" }
            }
        }
        GLES20.glViewport(0, 0, w, h)
        GLES20.glUseProgram(program)
        GLES20.glEnableVertexAttribArray(0)
        GLES20.glVertexAttribPointer(0, 2, GLES20.GL_FLOAT, false, 0, quad)
        // across, down, then both again with a wider step
        pass(textures[0], frames[0], 1f / w, 0f)
        pass(textures[1], frames[1], 0f, 1f / h)
        pass(textures[2], frames[0], 2f / w, 0f)
        pass(textures[1], frames[1], 0f, 2f / h)
        val pixels = ByteBuffer.allocateDirect(w * h * 4).order(ByteOrder.nativeOrder())
        GLES20.glReadPixels(0, 0, w, h, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, pixels)
        check(GLES20.glGetError() == GLES20.GL_NO_ERROR) { "GL error" }
        pixels.position(0)
        // Row 0 of the framebuffer is row 0 of the picture, so nothing is flipped
        return Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888).apply { copyPixelsFromBuffer(pixels) }
    }

    private fun pass(from: Int, to: Int, x: Float, y: Float) {
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, to)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, from)
        GLES20.glUniform2f(step, x, y)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
    }

    private fun createContext() {
        display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        val version = IntArray(2)
        check(EGL14.eglInitialize(display, version, 0, version, 1)) { "eglInitialize" }
        val configs = arrayOfNulls<EGLConfig>(1)
        val found = IntArray(1)
        val wanted = intArrayOf(
            EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT, EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
            EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8, EGL14.EGL_NONE,
        )
        check(EGL14.eglChooseConfig(display, wanted, 0, configs, 0, 1, found, 0) && found[0] > 0) { "no EGL config" }
        context = EGL14.eglCreateContext(
            display, configs[0], EGL14.EGL_NO_CONTEXT, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE), 0,
        )
        check(context != EGL14.EGL_NO_CONTEXT) { "no EGL context" }
        surface = EGL14.eglCreatePbufferSurface(
            display, configs[0], intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE), 0,
        )
        check(surface != EGL14.EGL_NO_SURFACE) { "no EGL surface" }
        check(EGL14.eglMakeCurrent(display, surface, surface, context)) { "eglMakeCurrent" }
    }

    private fun compile(type: Int, source: String): Int {
        val shader = GLES20.glCreateShader(type)
        GLES20.glShaderSource(shader, source)
        GLES20.glCompileShader(shader)
        val ok = IntArray(1)
        GLES20.glGetShaderiv(shader, GLES20.GL_COMPILE_STATUS, ok, 0)
        check(ok[0] != 0) { GLES20.glGetShaderInfoLog(shader) }
        return shader
    }

    private fun createProgram() {
        val made = GLES20.glCreateProgram()
        GLES20.glAttachShader(made, compile(GLES20.GL_VERTEX_SHADER, VERTEX))
        GLES20.glAttachShader(made, compile(GLES20.GL_FRAGMENT_SHADER, FRAGMENT))
        GLES20.glBindAttribLocation(made, 0, "pos")
        GLES20.glLinkProgram(made)
        val ok = IntArray(1)
        GLES20.glGetProgramiv(made, GLES20.GL_LINK_STATUS, ok, 0)
        check(ok[0] != 0) { GLES20.glGetProgramInfoLog(made) }
        program = made
        step = GLES20.glGetUniformLocation(made, "step")
        GLES20.glGenTextures(3, textures, 0)
        for (id in textures) {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        }
        GLES20.glGenFramebuffers(2, frames, 0)
    }

    private const val VERTEX = """
attribute vec2 pos;
varying vec2 uv;
void main() {
    uv = pos * 0.5 + 0.5;
    gl_Position = vec4(pos, 0.0, 1.0);
}
"""

    // 9-tap Gaussian in 5 reads: linear filtering averages two neighbours per read
    private const val FRAGMENT = """
precision mediump float;
uniform sampler2D img;
uniform vec2 step;
varying vec2 uv;
void main() {
    vec4 c = texture2D(img, uv) * 0.2270270270;
    c += texture2D(img, uv + step * 1.3846153846) * 0.3162162162;
    c += texture2D(img, uv - step * 1.3846153846) * 0.3162162162;
    c += texture2D(img, uv + step * 3.2307692308) * 0.0702702703;
    c += texture2D(img, uv - step * 3.2307692308) * 0.0702702703;
    gl_FragColor = c;
}
"""
}
