package com.example.expressivelauncher.ui.home

import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.os.SystemClock
import androidx.compose.animation.core.Animatable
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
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
import kotlin.math.sqrt

/** A widget, or the top of a widget stack with its page dots. */
@Composable
internal fun WidgetStackBox(item: HomeItem, content: @Composable () -> Unit) {
    val slide = remember { Animatable(1f) }
    var seen by remember { mutableStateOf(item.stackPos) }
    LaunchedEffect(item.stackPos) {
        if (item.stackPos != seen) {
            seen = item.stackPos
            slide.snapTo(0f)
            slide.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = 380f))
        }
    }
    Box(Modifier.fillMaxSize()) {
        Box(
            Modifier.fillMaxSize().graphicsLayer {
                translationY = (1f - slide.value) * size.height * 0.25f
                alpha = slide.value.coerceIn(0f, 1f)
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
internal fun HyperSearchPill(geometry: HomeGeometry, onClick: () -> Unit) {
    val s = LocalSettings.current
    DisposableEffect(Unit) { onDispose { geometry.controls.remove("hyperSearch") } }
    val glass = if (s.hyperGlassPanels) Modifier.hyperGlass(CircleShape, s.hyperGlassTint)
    else Modifier.background(Color.Black.copy(alpha = 0.28f))
    Row(
        Modifier.padding(bottom = 6.dp)
            .onGloballyPositioned { geometry.controls["hyperSearch"] = it.boundsInRoot() }
            .clip(CircleShape)
            .then(glass)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp),
    ) {
        Icon(Icons.Rounded.Search, null, Modifier.size(15.dp), tint = Color.White)
        Text("Search", color = Color.White, fontSize = 12.sp)
    }
}
