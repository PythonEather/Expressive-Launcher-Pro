package com.example.expressivelauncher.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.draw.dropShadow
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onPlaced
import kotlinx.coroutines.launch

/** Клик с пружинящим «вдавливанием» и координатами элемента (для анимации запуска и привязки меню). */
@OptIn(ExperimentalFoundationApi::class, ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun Modifier.bouncyClickable(
    onClick: (Rect) -> Unit,
    onLongClick: ((Rect) -> Unit)? = null,
): Modifier {
    val source = remember { MutableInteractionSource() }
    // One coroutine per tile, and a press never recomposes it: the scale is only read by the layer.
    val scale = remember { Animatable(1f) }
    val spec = rememberUpdatedState(MaterialTheme.motionScheme.fastSpatialSpec<Float>())
    LaunchedEffect(source) {
        var down = 0
        source.interactions.collect { interaction ->
            when (interaction) {
                is PressInteraction.Press -> down++
                is PressInteraction.Release, is PressInteraction.Cancel -> down--
                else -> return@collect
            }
            val target = if (down > 0) 0.9f else 1f
            launch { scale.animateTo(target, spec.value) }
        }
    }
    // Keep the coordinates only: working out the bounds on every scroll frame, for every tile, was wasted work.
    val place = remember { arrayOf<androidx.compose.ui.layout.LayoutCoordinates?>(null) }
    fun bounds(): Rect = place[0]?.takeIf { it.isAttached }?.boundsInRoot() ?: Rect.Zero
    val haptics = com.example.expressivelauncher.ui.LocalHaptics.current
    return this
        .onPlaced { place[0] = it }
        .graphicsLayer { scaleX = scale.value; scaleY = scale.value }
        .combinedClickable(
            interactionSource = source,
            indication = null,
            // Вибрацией управляют настройки лаунчера, встроенная сработала бы и при выключенной
            hapticFeedbackEnabled = false,
            onClick = { onClick(bounds()) },
            onLongClick = onLongClick?.let { l -> { haptics.play(HapticKind.HEAVY, HapticGroup.TOUCH); l(bounds()) } },
        )
}

/**
 * Мягкое цветное свечение вокруг панели (тема Expressive, настройка «Свечение»). Цвет — тёмный тон акцента,
 * поэтому на светлых обоях это цветная тень, на тёмных — ореол. 0 — без свечения.
 */
@Composable
fun Modifier.accentGlow(shape: androidx.compose.ui.graphics.Shape, scale: Float = 1f): Modifier {
    val strength = com.example.expressivelauncher.ui.LocalSettings.current.glowStrength * scale
    if (!com.example.expressivelauncher.ui.theme.LocalThemeSpec.current.accentChrome || strength <= 0.01f) return this
    val color = MaterialTheme.colorScheme.primary
    return this.dropShadow(
        shape,
        androidx.compose.ui.graphics.shadow.Shadow(
            radius = androidx.compose.ui.unit.Dp(22f * strength + 6f),
            spread = androidx.compose.ui.unit.Dp(2f * strength),
            color = color.copy(alpha = (0.6f * strength).coerceIn(0f, 0.6f)),
        ),
    )
}
