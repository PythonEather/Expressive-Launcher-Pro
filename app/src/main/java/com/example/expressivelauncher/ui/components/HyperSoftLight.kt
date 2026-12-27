package com.example.expressivelauncher.ui.components

import androidx.compose.foundation.background
import androidx.compose.runtime.Composable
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
 * The finish of the glass: soft light falling from the top, a lit edge at the top left and bottom right and a
 * faint inner glow along it. [insetY] is for components whose touch area is taller than what they draw.
 */
@Composable
fun Modifier.hyperSoftLight(shape: Shape, insetY: Dp = 0.dp): Modifier {
    if (!softGlassOn()) return this
    val strength = LocalSettings.current.hyperSoftLightStrength
    return drawWithCache {
        val pad = insetY.toPx().coerceAtMost(size.height / 4f)
        val inner = androidx.compose.ui.geometry.Size(size.width, size.height - pad * 2f)
        val path = Path().apply {
            addOutline(shape.createOutline(inner, layoutDirection, this@drawWithCache))
            translate(Offset(0f, pad))
        }
        fun white(a: Float) = Color.White.copy(alpha = (a * strength).coerceIn(0f, 1f))
        val sheen = Brush.verticalGradient(
            0f to white(0.16f), 0.45f to white(0.03f), 0.75f to Color.Transparent, 1f to white(0.07f),
            startY = pad, endY = size.height - pad,
        )
        val rim = Brush.linearGradient(
            0f to white(0.85f), 0.3f to white(0.12f), 0.7f to white(0.08f), 1f to white(0.55f),
            start = Offset(0f, pad), end = Offset(size.width * 0.6f, size.height - pad),
        )
        val glow = Brush.linearGradient(
            0f to white(0.20f), 0.4f to Color.Transparent, 0.7f to Color.Transparent, 1f to white(0.12f),
            start = Offset(0f, pad), end = Offset(size.width * 0.6f, size.height - pad),
        )
        val thin = Stroke(2.4.dp.toPx())
        val wide = Stroke(9.dp.toPx())
        onDrawWithContent {
            drawContent()
            clipPath(path) {
                drawPath(path, sheen)
                drawPath(path, glow, style = wide)
                drawPath(path, rim, style = thin)
            }
        }
    }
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
