package com.example.expressivelauncher.ui.components

import android.annotation.SuppressLint
import android.graphics.BitmapShader
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RuntimeShader
import android.graphics.Shader
import android.os.Build
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.dp
import com.example.expressivelauncher.ui.LocalSettings

/** Frosted glass finish: the cached blurred wallpaper with a bent, lit edge and a fine grain (Android 13+). */
private const val HYPER_AGSL = """
uniform shader image;
uniform float2 size;
uniform float radius;
uniform float tint;
uniform float dp;

float sdBox(float2 p, float2 h, float r) {
    float2 q = abs(p) - h + r;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

float grain(float2 p) {
    return fract(sin(dot(p, float2(12.9898, 78.233))) * 43758.5453);
}

half4 main(float2 fc) {
    float2 h = size * 0.5;
    float2 p = fc - h;
    float d = sdBox(p, h, min(radius, min(h.x, h.y)));
    float edge = clamp(1.0 + d / (14.0 * dp), 0.0, 1.0);
    float2 n = normalize(p / max(h, float2(1.0)) + float2(0.0001));
    float3 c = float3(image.eval(fc - n * edge * edge * 10.0 * dp).rgb);
    float luma = dot(c, float3(0.2126, 0.7152, 0.0722));
    c = mix(float3(luma), c, 1.35);
    c = mix(c, float3(1.0), tint);
    float rim = 1.0 - smoothstep(0.0, 1.5 * dp, -d);
    float lit = 0.25 + 0.75 * abs(dot(n, float2(-0.7071, -0.7071)));
    c += float3(rim * lit * 0.45);
    c += float3((grain(fc) - 0.5) * 0.025);
    float a = clamp(0.5 - d, 0.0, 1.0);
    return half4(float4(clamp(c, 0.0, 1.0) * a, a));
}
"""

/**
 * Draws frosted glass behind the content. The blur is made once per wallpaper and strength, so a frame
 * only draws a shifted piece of it.
 */
@SuppressLint("NewApi") // RuntimeShader is only touched on Android 13+
@Composable
fun Modifier.hyperGlass(shape: Shape, tint: Float): Modifier {
    val context = LocalContext.current
    val screen = LocalWindowInfo.current.containerSize
    val strength = LocalSettings.current.blurStrength
    LaunchedEffect(screen, strength, WallpaperGlass.key) { WallpaperBlur.ensure(context, screen, strength) }
    var at by remember { mutableStateOf(Offset.Zero) }
    return this
        .onGloballyPositioned { at = it.positionInWindow() }
        .drawWithCache {
            val frame = WallpaperBlur.frame
            val outline = shape.createOutline(size, layoutDirection, this)
            val path = Path().apply { addOutline(outline) }.asAndroidPath()
            val radius = (outline as? androidx.compose.ui.graphics.Outline.Rounded)?.roundRect?.topLeftCornerRadius?.x ?: 0f
            val picture = frame?.let { BitmapShader(it.image.asAndroidBitmap(), Shader.TileMode.CLAMP, Shader.TileMode.CLAMP) }
            val lens = if (Build.VERSION.SDK_INT >= 33 && picture != null) runCatching {
                RuntimeShader(HYPER_AGSL).apply {
                    setFloatUniform("size", size.width, size.height)
                    setFloatUniform("radius", radius)
                    setFloatUniform("tint", tint)
                    setFloatUniform("dp", 1.dp.toPx())
                }
            }.getOrNull() else null
            val main = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { shader = lens ?: picture }
            val veil = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.argb((tint * 255).toInt(), 255, 255, 255) }
            val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1.dp.toPx()
                shader = LinearGradient(0f, 0f, size.width, size.height, intArrayOf(0x99FFFFFF.toInt(), 0x1AFFFFFF, 0x55FFFFFF), null, Shader.TileMode.CLAMP)
            }
            val matrix = Matrix()
            val screenWidth = screen.width.toFloat()
            onDrawBehind {
                drawIntoCanvas { canvas ->
                    val c = canvas.nativeCanvas
                    if (frame != null && picture != null) {
                        val shift = WallpaperBlur.parallax * (frame.wallWidth - screenWidth).coerceAtLeast(0f)
                        matrix.setScale(1f / frame.scale, 1f / frame.scale)
                        matrix.postTranslate(-(at.x + shift), -at.y)
                        picture.setLocalMatrix(matrix)
                        if (Build.VERSION.SDK_INT >= 33) lens?.setInputShader("image", picture)
                        c.drawPath(path, main)
                    }
                    if (lens == null) {
                        c.drawPath(path, veil)
                        c.drawPath(path, rim)
                    }
                }
            }
        }
}
