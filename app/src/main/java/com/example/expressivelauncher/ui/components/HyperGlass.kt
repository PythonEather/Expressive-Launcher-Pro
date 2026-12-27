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
import kotlin.math.roundToInt
import kotlin.math.ceil
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.delay
import androidx.compose.runtime.snapshotFlow

/** Frosted glass finish: the cached blurred wallpaper with a bent, lit edge and a fine grain (Android 13+). */
private const val HYPER_AGSL = """
uniform shader image;
uniform float2 size;
uniform float radius;
uniform float tint;
uniform float dp;
uniform float soft;

float sdBox(float2 p, float2 h, float r) {
    float2 q = abs(p) - h + r;
    return length(max(q, 0.0)) + min(max(q.x, q.y), 0.0) - r;
}

float grain(float2 p) {
    return fract(sin(dot(p, float2(12.9898, 78.233))) * 43758.5453);
}

float3 tap(float2 p) { return float3(image.eval(p).rgb); }

half4 main(float2 local) {
    float2 h = size * 0.5;
    float2 p = local - h;
    float r = min(radius, min(h.x, h.y));
    float d = sdBox(p, h, r);
    float2 e = float2(1.0, 0.0);
    float2 n = float2(sdBox(p + e.xy, h, r) - sdBox(p - e.xy, h, r), sdBox(p + e.yx, h, r) - sdBox(p - e.yx, h, r));
    n = n / max(length(n), 0.0001);
    float edge = clamp(1.0 + d / ((16.0 + 8.0 * soft) * dp), 0.0, 1.0);
    float2 q = local - n * edge * edge * (14.0 + 10.0 * soft) * dp;
    float s = 4.0 * dp;
    float3 c = tap(q) * 0.28 + (tap(q + float2(s, 0.0)) + tap(q - float2(s, 0.0)) + tap(q + float2(0.0, s)) + tap(q - float2(0.0, s))) * 0.18;
    c = mix(float3(dot(c, float3(0.2126, 0.7152, 0.0722))), c, 1.35);
    c = mix(c, float3(1.0), tint);
    float facing = dot(n, float2(-0.55, -0.835));
    float top = pow(clamp(facing, 0.0, 1.0), 2.0);
    float back = pow(clamp(-facing, 0.0, 1.0), 2.0);
    float rim = 1.0 - smoothstep(0.0, 1.8 * dp, -d);
    float glow = edge * edge * edge;
    c *= 1.0 - 0.14 * edge * edge * (1.0 - top) * (1.0 - rim);
    c += float3(rim * (0.18 + 0.75 * top + 0.5 * back) + glow * (0.22 * top + 0.12 * back));
    float fall = 1.0 - clamp(local.y / size.y, 0.0, 1.0);
    c += float3(soft * 0.10 * fall * fall);
    float bright = smoothstep(0.62, 0.95, dot(c, float3(0.2126, 0.7152, 0.0722)));
    c *= 1.0 - 0.16 * soft * bright * (1.0 - rim);
    c += float3((grain(local) - 0.5) * 0.028);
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
    val soft = if (softGlassOn()) LocalSettings.current.hyperSoftLightStrength else 0f
    LaunchedEffect(screen, strength, WallpaperGlass.key) { WallpaperBlur.ensure(context, screen, strength) }
    var at by remember { mutableStateOf(Offset.Zero) }
    // Below Android 13 the full glass is made once the element has stopped moving
    var rest by remember { mutableStateOf<Offset?>(null) }
    val screenWidth = screen.width.toFloat()
    fun place(): Offset {
        val wall = WallpaperBlur.frame?.wallWidth ?: screenWidth
        val x = at.x + WallpaperBlur.parallax * (wall - screenWidth).coerceAtLeast(0f)
        return Offset(x.roundToInt().toFloat(), at.y.roundToInt().toFloat())
    }
    if (Build.VERSION.SDK_INT < 33) LaunchedEffect(screenWidth) {
        snapshotFlow { place() }.collectLatest {
            delay(120)
            rest = it
        }
    }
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
                    setFloatUniform("soft", soft)
                }
            }.getOrNull() else null
            val main = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply { shader = lens ?: picture }
            val veil = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.argb((tint * 255).toInt(), 255, 255, 255) }
            val rim = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                style = Paint.Style.STROKE
                strokeWidth = 1.5.dp.toPx()
                shader = LinearGradient(
                    0f, 0f, size.width * 0.35f, size.height,
                    intArrayOf(0xE6FFFFFF.toInt(), 0x1FFFFFFF, 0x1FFFFFFF, 0x99FFFFFF.toInt()),
                    floatArrayOf(0f, 0.35f, 0.65f, 1f), Shader.TileMode.CLAMP,
                )
            }
            val matrix = Matrix()
            val width = ceil(size.width).toInt()
            val height = ceil(size.height).toInt()
            val dp = 1.dp.toPx()
            onDrawBehind {
                drawIntoCanvas { canvas ->
                    val c = canvas.nativeCanvas
                    val here = place()
                    if (frame != null && picture != null) {
                        matrix.setScale(1f / frame.scale, 1f / frame.scale)
                        matrix.postTranslate(-here.x, -here.y)
                        picture.setLocalMatrix(matrix)
                        if (Build.VERSION.SDK_INT >= 33) lens?.setInputShader("image", picture)
                    }
                    if (lens != null) {
                        c.drawPath(path, main)
                        return@drawIntoCanvas
                    }
                    var baked: android.graphics.Bitmap? = null
                    if (Build.VERSION.SDK_INT < 33 && frame != null) {
                        HyperGlassGl.observe()
                        if (rest == here) baked = HyperGlassGl.picture(
                            HyperGlassGl.Key(frame.image, frame.scale, width, height, here.x, here.y, radius, tint, dp, soft),
                        )
                    }
                    if (baked != null) {
                        c.drawBitmap(baked, 0f, 0f, null)
                    } else {
                        if (picture != null) c.drawPath(path, main)
                        c.drawPath(path, veil)
                        c.drawPath(path, rim)
                    }
                }
            }
        }
}
