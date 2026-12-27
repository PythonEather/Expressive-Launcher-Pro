package com.example.expressivelauncher.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.dp
import com.example.expressivelauncher.data.LauncherStyle
import com.example.expressivelauncher.ui.LocalSettings
import kotlinx.coroutines.flow.collectLatest

/** Where the finger is and how bright the light is. All of it is read while drawing only. */
private class TouchLight {
    val glow = Animatable(0f)
    var at by mutableStateOf(Offset.Zero)
    var held by mutableStateOf(false)
    var presses by mutableIntStateOf(0)
}

/** Null when the light does not apply: it belongs to the Hyper theme only. */
@Composable
private fun rememberTouchLight(): TouchLight? {
    val settings = LocalSettings.current
    if (settings.style != LauncherStyle.HYPER || !settings.hyperSoftLight) return null
    val light = remember { TouchLight() }
    LaunchedEffect(light) {
        snapshotFlow { light.presses to light.held }.collectLatest { (count, down) ->
            if (count == 0) return@collectLatest
            if (down) {
                light.glow.animateTo(1f, tween(90))
            } else {
                // A very quick tap still has to be seen
                if (light.glow.value < 0.7f) light.glow.animateTo(0.7f, tween(70))
                light.glow.animateTo(0f, tween(480))
            }
        }
    }
    return light
}

/** Follows the first finger. Touches are only watched, never taken. */
private fun Modifier.watchTouch(light: TouchLight): Modifier = pointerInput(light) {
    awaitEachGesture {
        val first = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        light.at = first.position
        light.held = true
        light.presses++
        try {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                val change = event.changes.firstOrNull { it.id == first.id } ?: break
                if (!change.pressed) break
                light.at = change.position
            }
        } finally {
            light.held = false
        }
    }
}

/**
 * HyperOS style soft light for a whole screen or window: everything drawn inside lights up around the
 * finger (icons, text, buttons, glass), and empty space stays dark. [muted] dims it while another
 * light is already on.
 */
@Composable
fun Modifier.hyperTouchLight(muted: () -> Boolean = { false }): Modifier {
    val light = rememberTouchLight() ?: return this
    val strength = LocalSettings.current.hyperSoftLightStrength
    return this
        .watchTouch(light)
        .graphicsLayer {
            // The extra layer exists only while the light is on
            compositingStrategy = if (light.glow.value > 0f) CompositingStrategy.Offscreen else CompositingStrategy.Auto
        }
        .drawWithContent {
            drawContent()
            val glow = light.glow.value
            if (glow > 0f) {
                val power = glow * strength * (if (muted()) 0.3f else 1f)
                // The pool of light spreads a little while it fades
                val radius = 110.dp.toPx() * (1.3f - 0.3f * glow)
                drawCircle(
                    Brush.radialGradient(
                        0f to Color.White.copy(alpha = (0.55f * power).coerceAtMost(1f)),
                        0.45f to Color.White.copy(alpha = (0.24f * power).coerceAtMost(1f)),
                        1f to Color.Transparent,
                        center = light.at,
                        radius = radius,
                    ),
                    radius = radius,
                    center = light.at,
                    blendMode = BlendMode.SrcAtop,
                )
            }
        }
}

/** The edge of a Hyper glass surface catches the light near the finger. */
@Composable
fun Modifier.hyperSoftLight(shape: Shape): Modifier {
    val light = rememberTouchLight() ?: return this
    val strength = LocalSettings.current.hyperSoftLightStrength
    return this
        .watchTouch(light)
        .drawWithCache {
            val path = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache)) }
            val reach = maxOf(96.dp.toPx(), minOf(size.width, size.height) * 1.1f)
            val edge = Stroke(3.dp.toPx())
            onDrawWithContent {
                drawContent()
                val glow = light.glow.value
                if (glow > 0f) {
                    val power = glow * strength
                    clipPath(path) {
                        drawPath(
                            path,
                            Brush.radialGradient(
                                0f to Color.White.copy(alpha = (0.85f * power).coerceAtMost(1f)),
                                1f to Color.Transparent,
                                center = light.at,
                                radius = reach,
                            ),
                            style = edge,
                            blendMode = BlendMode.Plus,
                        )
                    }
                }
            }
        }
}
