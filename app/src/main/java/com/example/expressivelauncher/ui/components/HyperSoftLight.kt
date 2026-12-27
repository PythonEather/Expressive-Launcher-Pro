package com.example.expressivelauncher.ui.components

import android.graphics.BitmapShader
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Shader
import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asAndroidPath
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.expressivelauncher.data.LauncherStyle
import com.example.expressivelauncher.ui.LocalSettings

/* HyperOS 4 style Soft Light Glass. Hyper theme only; with it off every function here leaves things as they were. */

@Composable
fun softGlassOn(): Boolean {
    val s = LocalSettings.current
    return s.style == LauncherStyle.HYPER && s.hyperSoftLight
}

/** For Material components that paint their own container: clear it so the glass shows. */
@Composable
fun softColor(color: Color): Color = if (softGlassOn()) Color.Transparent else color

/**
 * The finish of the glass, the same on every soft glass piece: the piece takes the colours of the wallpaper right behind
 * it across its whole face, and its edge is a lighter shade of those same colours. The colours follow the piece as it
 * moves. A live wallpaper gives its main colours. [insetY] is for Material controls, whose touch area is taller than
 * what they draw; they paint their own container, so the colour goes over them too.
 */
@Composable
fun Modifier.hyperSoftLight(shape: Shape, insetY: Dp = 0.dp): Modifier {
    if (!softGlassOn()) return this
    val strength = LocalSettings.current.hyperSoftLightStrength
    val blurStrength = LocalSettings.current.blurStrength
    val context = LocalContext.current
    val view = LocalView.current
    val screen = LocalWindowInfo.current.containerSize
    val missing by remember { derivedStateOf { WallpaperBlur.frame == null } }
    LaunchedEffect(missing, WallpaperGlass.key) { if (missing) WallpaperBlur.ensure(context, screen, blurStrength) }
    // where the piece is on the screen, so dialogs and popups line up with the wallpaper too
    var spot by remember { mutableStateOf(Offset.Zero) }
    return onGloballyPositioned {
        val window = IntArray(2)
        view.rootView.getLocationOnScreen(window)
        spot = it.positionInWindow() + Offset(window[0].toFloat(), window[1].toFloat())
    }.drawWithCache {
        val pad = insetY.toPx().coerceAtMost(size.height / 4f)
        val inner = androidx.compose.ui.geometry.Size(size.width, size.height - pad * 2f)
        val path = Path().apply {
            addOutline(shape.createOutline(inner, layoutDirection, this@drawWithCache))
            translate(Offset(0f, pad))
        }
        val outline = path.asAndroidPath()
        val frame = WallpaperBlur.frame
        val picture = frame?.let { BitmapShader(it.image.asAndroidBitmap(), Shader.TileMode.CLAMP, Shader.TileMode.CLAMP) }
        val matrix = Matrix()
        val screenWidth = context.resources.displayMetrics.widthPixels.toFloat()
        fun glass(opacity: Float, lift: Float) = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
            shader = picture
            alpha = ((opacity * strength).coerceIn(0f, 0.9f) * 255f).toInt()
            colorFilter = glassColors(lift)
        }
        val face = glass(0.46f, 0.08f)
        val over = glass(0.22f, 0.12f)
        // half of the stroke is clipped away: the edge is 1.2 dp on screen
        val edge = glass(0.7f, 0.45f).apply {
            style = Paint.Style.STROKE
            strokeWidth = 2.4.dp.toPx()
        }
        val control = insetY > 0.dp
        onDrawWithContent {
            if (frame == null || picture == null) {
                drawContent()
                return@onDrawWithContent
            }
            val shift = WallpaperBlur.parallax * (frame.wallWidth - screenWidth).coerceAtLeast(0f)
            matrix.setScale(1f / frame.scale, 1f / frame.scale)
            matrix.postTranslate(-(spot.x + shift), -spot.y)
            picture.setLocalMatrix(matrix)
            if (!control) drawIntoCanvas { it.nativeCanvas.drawPath(outline, face) }
            drawContent()
            if (control) drawIntoCanvas { it.nativeCanvas.drawPath(outline, over) }
            clipPath(path) { drawIntoCanvas { it.nativeCanvas.drawPath(outline, edge) } }
        }
    }
}

/** Richer colours, moved [lift] of the way to white. */
private fun glassColors(lift: Float): ColorMatrixColorFilter {
    val colors = ColorMatrix().apply { setSaturation(1.9f) }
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

/** A fill that becomes see-through glass in Hyper. Replaces background() on tiles, chips and cards. */
@Composable
fun Modifier.softFill(color: Color, shape: Shape = RectangleShape): Modifier =
    if (softGlassOn() && color.alpha > 0.01f) background(color.copy(alpha = color.alpha * 0.42f), shape).hyperSoftLight(shape)
    else background(color, shape)

/**
 * A whole panel: blurred wallpaper behind, [color] over it so text stays readable, then the finish. Pass
 * blur = false in dialogs, sheets and popups: they are windows of their own and have no wallpaper to line up with.
 */
@Composable
fun Modifier.softGlass(shape: Shape, color: Color, blur: Boolean = true): Modifier {
    if (!softGlassOn()) return this
    val s = LocalSettings.current
    val frosted = blur && s.blurBackground && s.blurStrength > 0f
    val veil = if (color.alpha < 0.05f) 0f else if (frosted) 0.36f else 0.80f
    val base = clip(shape)
    return (if (frosted) base.hyperGlass(shape, s.hyperGlassTint) else base)
        .background(color.copy(alpha = veil), shape)
        .hyperSoftLight(shape)
}
