package com.example.expressivelauncher.ui.components

import android.os.Build
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.addOutline
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.layer.CompositingStrategy
import androidx.compose.ui.graphics.layer.GraphicsLayer
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.example.expressivelauncher.ui.LocalFx

/** What a floating piece sees behind itself: the content recorded once, then drawn again, blurred, under the piece. */
internal class BehindBlur(val layer: GraphicsLayer) {
    var source: LayoutCoordinates? = null
}

@Composable
internal fun rememberBehindBlur(): BehindBlur {
    val layer = rememberGraphicsLayer()
    return remember(layer) { BehindBlur(layer) }
}

internal fun Modifier.behindBlurSource(blur: BehindBlur): Modifier = this
    .onGloballyPositioned { blur.source = it }
    .drawWithContent {
        blur.layer.record { this@drawWithContent.drawContent() }
        drawLayer(blur.layer)
    }

/**
 * Draws the blurred content behind this piece. [changed] must read whatever moves that content (scroll position),
 * so the copy is taken again. Android 12+ uses the system blur; older versions shrink the picture and average it.
 */
@Composable
internal fun Modifier.blurredBehind(blur: BehindBlur, shape: Shape, changed: () -> Any): Modifier {
    if (LocalFx.current.lite) return this
    val half = rememberGraphicsLayer()
    val quarter = rememberGraphicsLayer()
    val mix = rememberGraphicsLayer()
    var spot by remember { mutableStateOf(Offset.Zero) }
    return onGloballyPositioned { me ->
        blur.source?.takeIf { it.isAttached }?.let { spot = it.localPositionOf(me, Offset.Zero) }
    }.drawWithCache {
        val path = Path().apply { addOutline(shape.createOutline(size, layoutDirection, this@drawWithCache)) }
        // a margin around the piece, so its edges blur with what is just outside
        val margin = 16.dp.toPx()
        val halfSize = IntSize(
            ((size.width + margin * 2) / 2f).toInt().coerceAtLeast(1),
            ((size.height + margin * 2) / 2f).toInt().coerceAtLeast(1),
        )
        val quarterSize = IntSize((halfSize.width / 2).coerceAtLeast(1), (halfSize.height / 2).coerceAtLeast(1))
        val system = Build.VERSION.SDK_INT >= 31
        half.compositingStrategy = CompositingStrategy.Offscreen
        half.renderEffect = if (system) BlurEffect(4.dp.toPx(), 4.dp.toPx(), TileMode.Clamp) else null
        quarter.compositingStrategy = CompositingStrategy.Offscreen
        quarter.alpha = 0.2f
        quarter.blendMode = BlendMode.Plus
        mix.compositingStrategy = CompositingStrategy.Offscreen
        val step = 1.5.dp.toPx()
        val taps = listOf(Offset.Zero, Offset(step, 0f), Offset(-step, 0f), Offset(0f, step), Offset(0f, -step))
        onDrawBehind {
            changed()
            half.record(size = halfSize) {
                scale(0.5f, pivot = Offset.Zero) {
                    translate(margin - spot.x, margin - spot.y) { drawLayer(blur.layer) }
                }
            }
            if (!system) {
                quarter.record(size = quarterSize) { scale(0.5f, pivot = Offset.Zero) { drawLayer(half) } }
                mix.record(size = quarterSize) { for (tap in taps) translate(tap.x, tap.y) { drawLayer(quarter) } }
            }
            clipPath(path) {
                translate(-margin, -margin) {
                    scale(if (system) 2f else 4f, pivot = Offset.Zero) { drawLayer(if (system) half else mix) }
                }
            }
        }
    }
}

/** The HyperOS settings mark: a rounded hexagon nut with a ring in the middle. */
@Composable
internal fun HyperSettingsIcon(modifier: Modifier = Modifier) {
    Canvas(modifier.size(20.dp)) {
        val r = size.minDimension / 2f - 1.dp.toPx()
        val w = r * 0.866f
        val path = Path().apply {
            moveTo(center.x, center.y - r)
            lineTo(center.x + w, center.y - r / 2f)
            lineTo(center.x + w, center.y + r / 2f)
            lineTo(center.x, center.y + r)
            lineTo(center.x - w, center.y + r / 2f)
            lineTo(center.x - w, center.y - r / 2f)
            close()
        }
        val line = 1.8.dp.toPx()
        drawPath(path, Color.White, style = Stroke(line, join = StrokeJoin.Round, pathEffect = PathEffect.cornerPathEffect(3.dp.toPx())))
        drawCircle(Color.White, radius = r * 0.36f, style = Stroke(line))
    }
}
