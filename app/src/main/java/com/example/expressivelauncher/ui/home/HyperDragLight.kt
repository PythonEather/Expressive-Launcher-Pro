package com.example.expressivelauncher.ui.home

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer

/** HyperOS drag light: whatever is near the dragged icon lights up. The wallpaper is not in this layer. */
@Composable
internal fun Modifier.hyperDragLight(drag: DragState): Modifier {
    val strength by animateFloatAsState(if (drag.active) 1f else 0f, tween(220), label = "dragLight")
    var last by remember { mutableStateOf(Offset.Zero) }
    return graphicsLayer {
        // The extra layer exists only while the light is on
        compositingStrategy = if (drag.active || strength > 0f) CompositingStrategy.Offscreen else CompositingStrategy.Auto
    }.drawWithContent {
        drawContent()
        if (drag.active) last = drag.pointer
        if (strength > 0f) {
            val r = size.width * 0.42f
            drawCircle(
                Brush.radialGradient(
                    0f to Color.White.copy(alpha = 0.85f * strength),
                    0.45f to Color.White.copy(alpha = 0.45f * strength),
                    1f to Color.Transparent,
                    center = last,
                    radius = r,
                ),
                radius = r,
                center = last,
                blendMode = BlendMode.SrcAtop,
            )
        }
    }
}
