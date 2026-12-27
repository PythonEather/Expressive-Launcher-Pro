package com.example.expressivelauncher.ui.components

import android.graphics.Bitmap
import android.opengl.EGL14
import android.opengl.EGLConfig
import android.opengl.GLES20
import android.opengl.GLUtils
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.util.LruCache
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import java.nio.ByteBuffer
import java.nio.ByteOrder

/**
 * The Hyper glass for Android 8.1 to 12, where AGSL does not exist: the same picture drawn by OpenGL ES 2.0 on its
 * own thread, once per place and size, then only copied. If anything fails it stays off and the simple frost stays.
 */
internal object HyperGlassGl {
    data class Key(
        val source: ImageBitmap, val scale: Float, val width: Int, val height: Int,
        val x: Float, val y: Float, val radius: Float, val tint: Float, val dp: Float, val soft: Float,
    )

    @Volatile private var failed = false
    private val cache = object : LruCache<Key, Bitmap>(16 * 1024 * 1024) {
        override fun sizeOf(key: Key, value: Bitmap) = value.byteCount
    }
    private val pending = HashSet<Key>()
    private val generation = mutableIntStateOf(0)
    private val main by lazy { Handler(Looper.getMainLooper()) }
    private val worker by lazy { Handler(HandlerThread("hyper-glass").apply { start() }.looper) }

    // GL thread only
    private var program = 0
    private var backdrop = 0
    private var target = 0
    private var frameBuffer = 0
    private var maxSide = 2048
    private var uploaded: ImageBitmap? = null
    private val quad = ByteBuffer.allocateDirect(32).order(ByteOrder.nativeOrder()).asFloatBuffer()
        .apply { put(floatArrayOf(-1f, -1f, 1f, -1f, -1f, 1f, 1f, 1f)); position(0) }

    /** Call while drawing: the draw runs again when a new picture arrives. */
    fun observe() { generation.intValue }

    fun picture(key: Key): Bitmap? {
        if (failed || key.width < 1 || key.height < 1) return null
        cache.get(key)?.let { return it }
        if (pending.add(key)) worker.post { shade(key) }
        return null
    }

    private fun shade(key: Key) {
        if (failed) return
        try {
            if (program == 0) create()
            val result = if (key.width <= maxSide && key.height <= maxSide) render(key) else null
            main.post {
                if (result != null) {
                    cache.put(key, result)
                    pending.remove(key)
                    generation.intValue++
                }
            }
        } catch (error: Throwable) {
            failed = true
            android.util.Log.w("HyperGlass", "OpenGL glass is off: $error")
        }
    }

    private fun create() {
        val display = EGL14.eglGetDisplay(EGL14.EGL_DEFAULT_DISPLAY)
        val version = IntArray(2)
        check(EGL14.eglInitialize(display, version, 0, version, 1))
        val configs = arrayOfNulls<EGLConfig>(1)
        val count = IntArray(1)
        val wanted = intArrayOf(
            EGL14.EGL_RENDERABLE_TYPE, EGL14.EGL_OPENGL_ES2_BIT, EGL14.EGL_SURFACE_TYPE, EGL14.EGL_PBUFFER_BIT,
            EGL14.EGL_RED_SIZE, 8, EGL14.EGL_GREEN_SIZE, 8, EGL14.EGL_BLUE_SIZE, 8, EGL14.EGL_ALPHA_SIZE, 8, EGL14.EGL_NONE,
        )
        check(EGL14.eglChooseConfig(display, wanted, 0, configs, 0, 1, count, 0) && count[0] > 0)
        val context = EGL14.eglCreateContext(
            display, configs[0], EGL14.EGL_NO_CONTEXT, intArrayOf(EGL14.EGL_CONTEXT_CLIENT_VERSION, 2, EGL14.EGL_NONE), 0,
        )
        check(context != EGL14.EGL_NO_CONTEXT)
        val surface = EGL14.eglCreatePbufferSurface(
            display, configs[0], intArrayOf(EGL14.EGL_WIDTH, 1, EGL14.EGL_HEIGHT, 1, EGL14.EGL_NONE), 0,
        )
        check(surface != EGL14.EGL_NO_SURFACE)
        // this thread draws nothing else, so the context stays current
        check(EGL14.eglMakeCurrent(display, surface, surface, context))
        val limit = IntArray(1)
        GLES20.glGetIntegerv(GLES20.GL_MAX_TEXTURE_SIZE, limit, 0)
        maxSide = limit[0]

        val p = GLES20.glCreateProgram()
        GLES20.glAttachShader(p, compile(GLES20.GL_VERTEX_SHADER, VERTEX))
        GLES20.glAttachShader(p, compile(GLES20.GL_FRAGMENT_SHADER, FRAGMENT))
        GLES20.glBindAttribLocation(p, 0, "pos")
        GLES20.glLinkProgram(p)
        val linked = IntArray(1)
        GLES20.glGetProgramiv(p, GLES20.GL_LINK_STATUS, linked, 0)
        check(linked[0] != 0) { GLES20.glGetProgramInfoLog(p) }

        val textures = IntArray(2)
        GLES20.glGenTextures(2, textures, 0)
        backdrop = textures[0]
        target = textures[1]
        for (id in textures) {
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, id)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MIN_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_MAG_FILTER, GLES20.GL_LINEAR)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_S, GLES20.GL_CLAMP_TO_EDGE)
            GLES20.glTexParameteri(GLES20.GL_TEXTURE_2D, GLES20.GL_TEXTURE_WRAP_T, GLES20.GL_CLAMP_TO_EDGE)
        }
        val buffers = IntArray(1)
        GLES20.glGenFramebuffers(1, buffers, 0)
        frameBuffer = buffers[0]
        program = p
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

    private fun render(key: Key): Bitmap {
        if (uploaded !== key.source) {
            var bitmap = key.source.asAndroidBitmap()
            if (bitmap.config != Bitmap.Config.ARGB_8888) bitmap = checkNotNull(bitmap.copy(Bitmap.Config.ARGB_8888, false))
            GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, backdrop)
            GLUtils.texImage2D(GLES20.GL_TEXTURE_2D, 0, bitmap, 0)
            uploaded = key.source
        }
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, target)
        GLES20.glTexImage2D(GLES20.GL_TEXTURE_2D, 0, GLES20.GL_RGBA, key.width, key.height, 0, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, null)
        GLES20.glBindFramebuffer(GLES20.GL_FRAMEBUFFER, frameBuffer)
        GLES20.glFramebufferTexture2D(GLES20.GL_FRAMEBUFFER, GLES20.GL_COLOR_ATTACHMENT0, GLES20.GL_TEXTURE_2D, target, 0)
        check(GLES20.glCheckFramebufferStatus(GLES20.GL_FRAMEBUFFER) == GLES20.GL_FRAMEBUFFER_COMPLETE)
        GLES20.glViewport(0, 0, key.width, key.height)
        GLES20.glUseProgram(program)
        GLES20.glActiveTexture(GLES20.GL_TEXTURE0)
        GLES20.glBindTexture(GLES20.GL_TEXTURE_2D, backdrop)
        fun at(name: String) = GLES20.glGetUniformLocation(program, name)
        GLES20.glUniform1i(at("img"), 0)
        GLES20.glUniform2f(at("size"), key.width.toFloat(), key.height.toFloat())
        GLES20.glUniform2f(at("origin"), key.x, key.y)
        GLES20.glUniform2f(at("toUv"), key.scale / key.source.width, key.scale / key.source.height)
        GLES20.glUniform1f(at("radius"), key.radius)
        GLES20.glUniform1f(at("tint"), key.tint)
        GLES20.glUniform1f(at("dp"), key.dp)
        GLES20.glUniform1f(at("soft"), key.soft)
        GLES20.glEnableVertexAttribArray(0)
        GLES20.glVertexAttribPointer(0, 2, GLES20.GL_FLOAT, false, 0, quad)
        GLES20.glDrawArrays(GLES20.GL_TRIANGLE_STRIP, 0, 4)
        val pixels = ByteBuffer.allocateDirect(key.width * key.height * 4).order(ByteOrder.nativeOrder())
        GLES20.glReadPixels(0, 0, key.width, key.height, GLES20.GL_RGBA, GLES20.GL_UNSIGNED_BYTE, pixels)
        check(GLES20.glGetError() == GLES20.GL_NO_ERROR)
        pixels.position(0)
        // the shader takes gl_FragCoord.y as "down", so the rows already match the bitmap
        return Bitmap.createBitmap(key.width, key.height, Bitmap.Config.ARGB_8888).apply { copyPixelsFromBuffer(pixels) }
    }

    private const val VERTEX = "attribute vec2 pos; void main() { gl_Position = vec4(pos, 0.0, 1.0); }"

    private const val FRAGMENT = """
#ifdef GL_FRAGMENT_PRECISION_HIGH
precision highp float;
#else
precision mediump float;
#endif
uniform sampler2D img;
uniform vec2 size;
uniform vec2 origin;
uniform vec2 toUv;
uniform float radius;
uniform float tint;
uniform float dp;
uniform float soft;

float sdBox(vec2 p, vec2 h, float r) {
    vec2 q = abs(p) - h + r;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

float grain(vec2 p) {
    return fract(sin(dot(p, vec2(12.9898, 78.233))) * 43758.5453);
}

vec3 tap(vec2 p) { return texture2D(img, (p + origin) * toUv).rgb; }

void main() {
    vec2 local = gl_FragCoord.xy;
    vec2 h = size * 0.5;
    vec2 p = local - h;
    float r = min(radius, min(h.x, h.y));
    float d = sdBox(p, h, r);
    vec2 e = vec2(1.0, 0.0);
    vec2 n = vec2(sdBox(p + e.xy, h, r) - sdBox(p - e.xy, h, r), sdBox(p + e.yx, h, r) - sdBox(p - e.yx, h, r));
    n = n / max(length(n), 0.0001);
    float edge = clamp(1.0 + d / ((16.0 + 8.0 * soft) * dp), 0.0, 1.0);
    vec2 q = local - n * edge * edge * (14.0 + 10.0 * soft) * dp;
    float s = 4.0 * dp;
    vec3 c = tap(q) * 0.28 + (tap(q + vec2(s, 0.0)) + tap(q - vec2(s, 0.0)) + tap(q + vec2(0.0, s)) + tap(q - vec2(0.0, s))) * 0.18;
    c = mix(vec3(dot(c, vec3(0.2126, 0.7152, 0.0722))), c, 1.35);
    c = mix(c, vec3(1.0), tint);
    float facing = dot(n, vec2(-0.55, -0.835));
    float top = pow(clamp(facing, 0.0, 1.0), 2.0);
    float back = pow(clamp(-facing, 0.0, 1.0), 2.0);
    float rim = 1.0 - smoothstep(0.0, 1.8 * dp, -d);
    float glow = edge * edge * edge;
    c *= 1.0 - 0.14 * edge * edge * (1.0 - top) * (1.0 - rim);
    c += vec3(rim * (0.18 + 0.75 * top + 0.5 * back) + glow * (0.22 * top + 0.12 * back));
    float fall = 1.0 - clamp(local.y / size.y, 0.0, 1.0);
    c += vec3(soft * 0.10 * fall * fall);
    float bright = smoothstep(0.62, 0.95, dot(c, vec3(0.2126, 0.7152, 0.0722)));
    c *= 1.0 - 0.16 * soft * bright * (1.0 - rim);
    c += vec3((grain(local) - 0.5) * 0.028);
    float a = clamp(0.5 - d, 0.0, 1.0);
    gl_FragColor = vec4(clamp(c, 0.0, 1.0) * a, a);
}
"""
}
