package com.example.expressivelauncher.ui.home

import com.example.expressivelauncher.ui.components.hyperSoftLight
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.draw.drawBehind
import androidx.compose.foundation.layout.height
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.AnimationVector1D
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.expressivelauncher.data.HomeItem
import com.example.expressivelauncher.ui.LocalSettings
import com.example.expressivelauncher.ui.components.hyperGlass
import kotlin.math.PI
import kotlin.math.sin
import kotlin.math.sqrt

/** Which way the last stack swipe went. */
internal object StackMotion {
    var forward = true
}

private class Shown(var pos: Int, var provider: String)

private class Roll(val from: String?, val direction: Float, val progress: Animatable<Float, AnimationVector1D>)

/** A widget, or the top of a widget stack with its page dots. Flipping rolls the cards like a drum. */
@Composable
internal fun WidgetStackBox(item: HomeItem, content: @Composable () -> Unit) {
    val last = remember { Shown(item.stackPos, item.provider) }
    val roll = remember(item.stackPos) {
        val changed = last.pos != item.stackPos
        val from = if (changed) last.provider else null
        last.pos = item.stackPos
        Roll(from, if (StackMotion.forward) 1f else -1f, Animatable(if (changed) 0f else 1f))
    }
    SideEffect { last.provider = item.provider }
    LaunchedEffect(roll) { roll.progress.animateTo(1f, spring(dampingRatio = 0.76f, stiffness = 210f)) }
    val moving by remember(roll) { derivedStateOf { roll.progress.value < 0.995f } }
    Box(Modifier.fillMaxSize()) {
        if (moving && roll.from != null) {
            // Edges of the cards deeper in the stack, seen only while it turns
            listOf(Color(0xFF8E7CF0) to 2, Color(0xFFF2A1B8) to 1).forEach { (color, depth) ->
                Box(
                    Modifier.fillMaxSize().padding(6.dp).graphicsLayer {
                        val t = roll.progress.value.coerceIn(0f, 1f)
                        translationY = depth * 9.dp.toPx() * sin(t * PI.toFloat()) * roll.direction
                        scaleX = 1f - depth * 0.05f
                        alpha = 0.7f * sin(t * PI.toFloat())
                    }.clip(RoundedCornerShape(26.dp)).background(color),
                )
            }
            Box(
                Modifier.fillMaxSize().graphicsLayer {
                    val t = roll.progress.value.coerceIn(0f, 1f)
                    cameraDistance = 14f * density
                    translationY = -t * size.height * 0.62f * roll.direction
                    rotationX = t * 68f * roll.direction
                    scaleX = 1f - 0.16f * t
                    scaleY = scaleX
                    alpha = 1f - t * t
                },
            ) {
                if (isBuiltinWidget(roll.from)) BuiltinWidget(roll.from, 0, null, Modifier.fillMaxSize().padding(4.dp))
                else Box(Modifier.fillMaxSize().padding(4.dp).clip(RoundedCornerShape(26.dp)).background(Color.White.copy(alpha = 0.45f)))
            }
        }
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                val t = roll.progress.value
                val left = 1f - t
                cameraDistance = 14f * density
                translationY = left * size.height * 0.55f * roll.direction
                rotationX = -left * 58f * roll.direction
                scaleX = 1f - 0.14f * left
                scaleY = scaleX
                alpha = (t * 1.6f).coerceIn(0f, 1f)
            },
        ) {
            key(item.widgetId, item.provider) { content() }
        }
        if (item.stack.isNotEmpty()) {
            Column(Modifier.align(Alignment.CenterEnd).padding(end = 7.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                repeat(item.stack.size + 1) { i ->
                    Box(Modifier.size(5.dp).clip(CircleShape).background(Color.White.copy(alpha = if (i == item.stackPos) 1f else 0.4f)))
                }
            }
        }
    }
}

/** Two hard shakes within 600 ms call [onShake]. Listens only while [enabled]. */
@Composable
internal fun ShakeToFill(enabled: Boolean, onShake: () -> Unit) {
    val context = LocalContext.current
    val action by rememberUpdatedState(onShake)
    DisposableEffect(enabled) {
        val manager = context.getSystemService(SensorManager::class.java)
        val sensor = manager?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER)
        val listener = object : SensorEventListener {
            private var first = 0L
            private var hits = 0
            private var fired = 0L
            override fun onSensorChanged(event: SensorEvent) {
                val (x, y, z) = event.values
                if (sqrt(x * x + y * y + z * z) / SensorManager.GRAVITY_EARTH < 2.1f) return
                val now = SystemClock.elapsedRealtime()
                if (now - fired < 1500) return
                if (now - first > 600) { first = now; hits = 0 }
                if (++hits >= 2) { fired = now; hits = 0; action() }
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (enabled && sensor != null) manager?.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { manager?.unregisterListener(listener) }
    }
}

/** The small "Search" capsule above the dock. */
@Composable
internal fun HyperSearchPill(geometry: HomeGeometry, pageCount: Int, currentPage: () -> Int, onClick: () -> Unit) {
    val s = LocalSettings.current
    DisposableEffect(Unit) { onDispose { geometry.controls.remove("hyperSearch") } }
    var at by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
    val screen = androidx.compose.ui.platform.LocalWindowInfo.current.containerSize
    val left = (pageCount + 1) / 2
    Row(
        Modifier.padding(bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (pageCount > 1) HyperDots(0, left, currentPage)
        Row(
            Modifier
                .onGloballyPositioned {
                    at = it.positionInWindow()
                    geometry.controls["hyperSearch"] = it.boundsInRoot()
                }
                .clip(CircleShape)
                // Soft frost with no bright rim, like HyperOS
                .drawBehind {
                    val frame = com.example.expressivelauncher.ui.components.WallpaperBlur.frame
                    if (s.hyperGlassPanels && frame != null) {
                        val shift = com.example.expressivelauncher.ui.components.WallpaperBlur.parallax *
                            (frame.wallWidth - screen.width).coerceAtLeast(0f)
                        translate(-at.x - shift, -at.y) {
                            scale(1f / frame.scale, pivot = androidx.compose.ui.geometry.Offset.Zero) { drawImage(frame.image) }
                        }
                        drawRect(Color.White.copy(alpha = 0.14f))
                    } else {
                        drawRect(Color.White.copy(alpha = 0.2f))
                    }
                }
                .hyperSoftLight(CircleShape)
                .clickable(onClick = onClick)
                .height(30.dp)
                .padding(horizontal = 15.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
        ) {
            Icon(Icons.Rounded.Search, null, Modifier.size(15.dp), tint = Color.White.copy(alpha = 0.9f))
            Text("Search", color = Color.White.copy(alpha = 0.9f), fontSize = 13.sp)
        }
        if (pageCount > 1) HyperDots(left, pageCount, currentPage)
    }
}

/** Page dots [from] until [to]. The page is read while drawing, so swiping does not recompose. */
@Composable
private fun HyperDots(from: Int, to: Int, currentPage: () -> Int) {
    val n = to - from
    androidx.compose.foundation.Canvas(Modifier.size((n * 6 + (n - 1).coerceAtLeast(0) * 8).dp, 6.dp)) {
        val r = 3.dp.toPx()
        repeat(n) { i ->
            drawCircle(
                Color.White.copy(alpha = if (from + i == currentPage()) 0.95f else 0.4f),
                radius = r,
                center = androidx.compose.ui.geometry.Offset(r + i * 14.dp.toPx(), r),
            )
        }
    }
}
