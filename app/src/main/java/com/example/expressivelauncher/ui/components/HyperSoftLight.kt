package com.example.expressivelauncher.ui.components

import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.unit.IntOffset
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
 * The finish of the glass, the same on every soft glass piece: a thin white edge that catches light at the top left and
 * bottom right, a small bloom inside those corners and a faint light from the top. The edge gets brighter over a bright
 * part of the wallpaper. [insetY] is for components whose touch area is taller than what they draw.
 */
@Composable
fun Modifier.hyperSoftLight(shape: Shape, insetY: Dp = 0.dp): Modifier {
    if (!softGlassOn()) return this
    val strength = LocalSettings.current.hyperSoftLightStrength
    val screenWidth = LocalWindowInfo.current.containerSize.width
    // rounded to 32 px, so scrolling rarely changes it
    var spot by remember { mutableStateOf<IntOffset?>(null) }
    val light by remember(screenWidth) { derivedStateOf { wallpaperLight(spot, screenWidth) } }
    return onGloballyPositioned {
        val at = it.positionInWindow()
        spot = IntOffset((at.x + it.size.width / 2f).toInt() / 32 * 32, (at.y + it.size.height / 2f).toInt() / 32 * 32)
    }.drawWithCache {
        val pad = insetY.toPx().coerceAtMost(size.height / 4f)
        val inner = androidx.compose.ui.geometry.Size(size.width, size.height - pad * 2f)
        val path = Path().apply {
            addOutline(shape.createOutline(inner, layoutDirection, this@drawWithCache))
            translate(Offset(0f, pad))
        }
        fun white(a: Float) = Color.White.copy(alpha = (a * strength).coerceIn(0f, 1f))
        val from = Offset(0f, pad)
        val to = Offset(size.width, size.height - pad)
        val sheen = Brush.verticalGradient(
            0f to white(0.08f), 0.4f to Color.Transparent, 1f to Color.Transparent,
            startY = pad, endY = size.height - pad,
        )
        val rim = Brush.linearGradient(
            0f to white(1f), 0.28f to white(0.18f), 0.72f to white(0.14f), 1f to white(0.85f),
            start = from, end = to,
        )
        val bloom = Brush.linearGradient(
            0f to white(0.16f), 0.3f to Color.Transparent, 0.72f to Color.Transparent, 1f to white(0.11f),
            start = from, end = to,
        )
        // half of each stroke is clipped away: the edge is 1.2 dp on screen
        val thin = Stroke(2.4.dp.toPx())
        val wide = Stroke(7.dp.toPx())
        onDrawWithContent {
            drawContent()
            val lit = (0.45f + 0.75f * light).coerceAtMost(1f)
            clipPath(path) {
                drawPath(path, sheen, alpha = lit)
                drawPath(path, bloom, alpha = lit, style = wide)
                drawPath(path, rim, alpha = lit, style = thin)
            }
        }
    }
}

/** How bright the blurred wallpaper is behind a point of the screen, 0..1 in steps of 0.1. */
private fun wallpaperLight(at: IntOffset?, screenWidth: Int): Float {
    val frame = WallpaperBlur.frame
    val map = frame?.light
    if (at == null || frame == null || map == null) return 0.6f
    val x = at.x + WallpaperBlur.parallax * (frame.wallWidth - screenWidth).coerceAtLeast(0f)
    val u = (x / frame.wallWidth).coerceIn(0f, 1f)
    val v = (at.y * frame.scale / frame.image.height).coerceIn(0f, 1f)
    val p = map[(v * (LIGHT_ROWS - 1)).toInt() * LIGHT_COLUMNS + (u * (LIGHT_COLUMNS - 1)).toInt()]
    val lum = (0.2126f * ((p shr 16) and 255) + 0.7152f * ((p shr 8) and 255) + 0.0722f * (p and 255)) / 255f
    return (lum * 10f).toInt() / 10f
}

/** A fill that becomes see-through glass in Hyper. Replaces background() on tiles, chips and cards. */
@Composable
fun Modifier.softFill(color: Color, shape: Shape = RectangleShape): Modifier =
    if (softGlassOn() && color.alpha > 0.01f) background(color.copy(alpha = color.alpha * 0.62f), shape).hyperSoftLight(shape)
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
    val veil = if (color.alpha < 0.05f) 0f else if (frosted) 0.58f else 0.90f
    val base = clip(shape)
    return (if (frosted) base.hyperGlass(shape, s.hyperGlassTint) else base)
        .background(color.copy(alpha = veil), shape)
        .hyperSoftLight(shape)
}
