package com.example.expressivelauncher.ui.components

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.layer.drawLayer
import androidx.compose.ui.graphics.rememberGraphicsLayer
import androidx.compose.ui.unit.IntSize
import kotlin.coroutines.cancellation.CancellationException
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/**
 * Blur for Android without a live blur, the way Expressive Keyboard Pro does it: the content is photographed
 * once, blurred on a small copy, and that still picture is faded over it by [amount] (0..1).
 */
fun Modifier.stillBlur(primed: () -> Boolean = { false }, amount: () -> Float): Modifier = composed {
    val latest by rememberUpdatedState(amount)
    val early by rememberUpdatedState(primed)
    val layer = rememberGraphicsLayer()
    var picture by remember { mutableStateOf<ImageBitmap?>(null) }
    var recording by remember { mutableStateOf(false) }
    val wanted by remember { derivedStateOf { early() || latest() > 0.02f } }
    LaunchedEffect(wanted) {
        if (!wanted) {
            recording = false
            // Kept for a moment: the finger lifts just before the animation starts
            delay(800)
            picture = null
            return@LaunchedEffect
        }
        recording = true
        withFrameNanos { }
        withFrameNanos { }
        picture = try {
            softBlur(layer.toImageBitmap())
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (failure: Exception) {
            android.util.Log.w("StillBlur", "capture failed", failure)
            null
        }
        recording = false
    }
    drawWithContent {
        val p = latest().coerceIn(0f, 1f)
        val blurred = picture
        if (recording) {
            layer.record { this@drawWithContent.drawContent() }
            drawLayer(layer)
        } else if (blurred == null || p < 0.99f) {
            drawContent()
        }
        if (blurred != null && p > 0.02f) {
            drawImage(blurred, dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()), alpha = p)
        }
    }
}
