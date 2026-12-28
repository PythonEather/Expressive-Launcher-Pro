package com.example.expressivelauncher.ui.home

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.neverEqualPolicy
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.unit.dp
import com.example.expressivelauncher.ui.LocalSettings

/* Soft Light Glass for the Hyper lock screen. It samples the lock wallpaper, not the home one, and has its own switch. */

private class LockGlassSource(
    val wall: Bitmap?,
    val blurred: Bitmap?,
    val style: HyperLockStyle,
    val on: Boolean,
    val strength: Float,
) {
    /** Where the wallpaper is drawn; glass samples the part of it that lies under itself. */
    var frame by mutableStateOf<LayoutCoordinates?>(null, neverEqualPolicy())
}

private val LocalLockGlass = compositionLocalOf { LockGlassSource(null, null, HyperLockStyle(), false, 1f) }

@Composable
internal fun LockGlassScope(style: HyperLockStyle, fallback: ImageBitmap?, on: Boolean, content: @Composable () -> Unit) {
    val wall = rememberHyperWall(style.wall, fallback)
    val blurred = rememberHyperBlur(wall, on)
    val strength = LocalSettings.current.hyperSoftLightStrength
    val source = remember(wall, blurred, style, on, strength) { LockGlassSource(wall, blurred, style, on, strength) }
    CompositionLocalProvider(LocalLockGlass provides source, content = content)
}

/** Marks the box that draws the wallpaper for the glass inside the current scope. */
@Composable
internal fun Modifier.lockGlassFrame(): Modifier {
    val source = LocalLockGlass.current
    return onGloballyPositioned { source.frame = it }
}

private fun richer(lift: Float): ColorMatrixColorFilter {
    val colors = ColorMatrix().apply { setSaturation(1.3f) }
    val keep = 1f - lift
    val add = 255f * lift
    colors.postConcat(
        ColorMatrix(
            floatArrayOf(
                keep, 0f, 0f, 0f, add,
                0f, keep, 0f, 0f, add,
                0f, 0f, keep, 0f, add,
                0f, 0f, 0f, 1f, 0f,
            ),
        ),
    )
    return ColorMatrixColorFilter(colors)
}

/** Glass with the switch on: blurred wallpaper, [veil], then a light edge. With it off: a plain [plain] fill. */
@Composable
internal fun Modifier.lockGlass(shape: Shape, plain: Color, veil: Color = Color.White.copy(alpha = 0.1f)): Modifier {
    val source = LocalLockGlass.current
    if (!source.on) return clip(shape).background(plain, shape)
    var mine by remember { mutableStateOf<LayoutCoordinates?>(null, neverEqualPolicy()) }
    return onGloballyPositioned { mine = it }.clip(shape).drawWithCache {
        val path = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache)) }
        val outline = path.asAndroidPath()
        val wall = source.wall
        val blurred = source.blurred
        val frame = source.frame?.takeIf { it.isAttached }
        val me = mine?.takeIf { it.isAttached }
        val at = if (frame != null && me != null) frame.localPositionOf(me, Offset.Zero) else null
        fun glass(lift: Float, opacity: Float): Paint? {
            if (frame == null || at == null || wall == null || blurred == null || wall.isRecycled || blurred.isRecycled) return null
            val picture = BitmapShader(blurred, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
            picture.setLocalMatrix(
                wallMatrix(wall, frame.size.width.toFloat(), frame.size.height.toFloat(), source.style).apply {
                    preScale(wall.width.toFloat() / blurred.width, wall.height.toFloat() / blurred.height)
                    postTranslate(-at.x, -at.y)
                },
            )
            return Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                shader = picture
                colorFilter = richer(lift)
                alpha = (255 * opacity.coerceIn(0f, 1f)).toInt()
            }
        }
        val face = glass(0.1f, 1f)
        // half of the stroke is clipped away: the edge is 1.2 dp on screen
        val edge = glass(0.5f, 0.75f * source.strength)?.apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.4.dp.toPx()
        }
        onDrawWithContent {
            if (face != null) drawIntoCanvas { it.nativeCanvas.drawPath(outline, face) }
            // Without a wallpaper behind it, this is an ordinary button
            drawPath(path, if (face != null) veil else plain)
            drawContent()
            if (edge != null) clipPath(path) { drawIntoCanvas { it.nativeCanvas.drawPath(outline, edge) } }
        }
    }
}
