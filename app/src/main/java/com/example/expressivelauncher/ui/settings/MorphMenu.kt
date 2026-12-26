package com.example.expressivelauncher.ui.settings

import com.example.expressivelauncher.ui.components.stillBlur
import com.example.expressivelauncher.ui.LocalSettings
import com.example.expressivelauncher.ui.LocalFx
import android.os.Build
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlurEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import kotlinx.coroutines.launch

/**
 * A menu that changes shape from a small pill at the row's corner into the full panel.
 * The numbers follow the glass popup of miuix, an open-source copy of HyperOS motion.
 */
@Composable
internal fun MorphMenu(expanded: Boolean, onDismiss: () -> Unit, color: Color, content: @Composable ColumnScope.() -> Unit) {
    val progress = remember { Animatable(0f) }
    val fade = remember { Animatable(0f) }
    LaunchedEffect(expanded) {
        val to = if (expanded) 1f else 0f
        launch { progress.animateTo(to, spring(0.82f, 362.5f, 0.001f)) }
        fade.animateTo(to, tween(if (expanded) 200 else 150, easing = LinearEasing))
    }
    val active by remember(expanded) { derivedStateOf { expanded || fade.value > 0.001f } }
    if (!active) return

    var upward by remember { mutableStateOf(false) }
    val position = remember {
        object : PopupPositionProvider {
            override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
                upward = anchorBounds.top + popupContentSize.height > windowSize.height
                val x = (anchorBounds.right - popupContentSize.width).coerceAtLeast(0)
                val y = if (upward) anchorBounds.bottom - popupContentSize.height else anchorBounds.top
                return IntOffset(x, y.coerceAtLeast(0))
            }
        }
    }
    val stillMorph = Build.VERSION.SDK_INT < 31 && LocalSettings.current.blurBackground && LocalFx.current.blur
    Popup(popupPositionProvider = position, onDismissRequest = onDismiss, properties = PopupProperties(focusable = true)) {
        // Room for the shadow
        Box(Modifier.padding(12.dp)) {
            Column(
                Modifier
                    .graphicsLayer {
                        val t = progress.value.coerceAtLeast(0f)
                        val up = upward
                        alpha = fade.value
                        clip = true
                        shadowElevation = 6.dp.toPx()
                        shape = object : Shape {
                            override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
                                val w = (size.width * (0.15f + 0.85f * t)).coerceAtMost(size.width)
                                val ratio = 0.2f + (size.height / size.width - 0.2f) * t
                                val h = (w * ratio).coerceIn(0f, size.height)
                                val top = if (up) size.height - h else 0f
                                val r = with(density) { (4.dp + 16.dp * t.coerceAtMost(1f)).toPx() }
                                return Outline.Rounded(RoundRect(size.width - w, top, size.width, top + h, CornerRadius(r, r)))
                            }
                        }
                        if (Build.VERSION.SDK_INT >= 31) {
                            val blur = (1f - fade.value) * 40f
                            renderEffect = if (blur > 0.5f) BlurEffect(blur, blur, TileMode.Decal) else null
                        }
                    }
                    .then(if (stillMorph) Modifier.stillBlur { 1f - fade.value } else Modifier)
                    .background(color)
                    .width(IntrinsicSize.Max)
                    .widthIn(min = 180.dp, max = 300.dp)
                    .heightIn(max = 420.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 8.dp),
                content = content,
            )
        }
    }
}
