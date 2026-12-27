@file:OptIn(androidx.compose.material3.ExperimentalMaterial3ExpressiveApi::class, androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.example.expressivelauncher.ui.home

import androidx.compose.material3.AlertDialogDefaults
import com.example.expressivelauncher.ui.components.softColor
import com.example.expressivelauncher.ui.components.softGlass
import com.example.expressivelauncher.ui.components.softFill
import com.example.expressivelauncher.ui.components.hyperSoftLight
import android.content.Context
import android.content.Intent
import android.text.format.DateFormat
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.Cloud
import androidx.compose.material.icons.rounded.Dehaze
import androidx.compose.material.icons.rounded.Thunderstorm
import androidx.compose.material.icons.rounded.WaterDrop
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shadow
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.example.expressivelauncher.R
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

private data class Weather(val city: String, val temp: Int, val code: Int)

/** Weather shared by every widget that shows it, cached between launches. */
private object WeatherStore {
    var now by mutableStateOf<Weather?>(null)
    private fun prefs(c: Context) = c.getSharedPreferences("pixel_weather", Context.MODE_PRIVATE)

    fun load(c: Context) {
        val p = prefs(c)
        val city = p.getString("city", null) ?: return
        if (p.contains("temp")) now = Weather(city, p.getInt("temp", 0), p.getInt("code", 0))
    }

    private fun get(url: String): JSONObject {
        val conn = URL(url).openConnection() as HttpURLConnection
        conn.connectTimeout = 8000
        conn.readTimeout = 8000
        return try {
            JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
        } finally {
            conn.disconnect()
        }
    }

    suspend fun setCity(c: Context, name: String): Boolean {
        val found = withContext(Dispatchers.IO) {
            runCatching {
                val q = URLEncoder.encode(name.trim(), "UTF-8")
                get("https://geocoding-api.open-meteo.com/v1/search?count=1&name=$q&language=${Locale.getDefault().language}")
                    .getJSONArray("results").getJSONObject(0)
            }.getOrNull()
        } ?: return false
        prefs(c).edit().clear()
            .putString("city", found.getString("name"))
            .putString("lat", found.getDouble("latitude").toString())
            .putString("lon", found.getDouble("longitude").toString())
            .apply()
        now = null
        refresh(c)
        return true
    }

    suspend fun refresh(c: Context) {
        val p = prefs(c)
        val city = p.getString("city", null) ?: return
        if (now != null && System.currentTimeMillis() - p.getLong("at", 0L) < 30 * 60_000L) return
        val unit = if (Locale.getDefault().country == "US") "fahrenheit" else "celsius"
        val cur = withContext(Dispatchers.IO) {
            runCatching {
                get(
                    "https://api.open-meteo.com/v1/forecast?latitude=${p.getString("lat", "0")}" +
                        "&longitude=${p.getString("lon", "0")}&current=temperature_2m,weather_code&temperature_unit=$unit",
                ).getJSONObject("current")
            }.getOrNull()
        } ?: return
        val w = Weather(city, cur.getDouble("temperature_2m").roundToInt(), cur.getInt("weather_code"))
        p.edit().putInt("temp", w.temp).putInt("code", w.code).putLong("at", System.currentTimeMillis()).apply()
        now = w
    }
}

private fun weatherIcon(code: Int): ImageVector = when (code) {
    0, 1 -> Icons.Rounded.WbSunny
    2, 3 -> Icons.Rounded.Cloud
    45, 48 -> Icons.Rounded.Dehaze
    in 71..77, 85, 86 -> Icons.Rounded.AcUnit
    in 95..99 -> Icons.Rounded.Thunderstorm
    else -> Icons.Rounded.WaterDrop
}

private fun Context.open(intent: Intent) {
    runCatching { startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

@Composable
internal fun PixelWidget(kind: String, refreshKey: Int, modifier: Modifier) {
    val context = LocalContext.current
    val (now, _) = rememberTime(refreshKey)
    LaunchedEffect(now) {
        if (WeatherStore.now == null) WeatherStore.load(context)
        WeatherStore.refresh(context)
    }
    when (kind) {
        "pixel:clock" -> CookieClock(now, Alignment.CenterHorizontally, modifier)
        "pixel:weather" -> WeatherWidget(modifier)
        "pixel:glance" -> GlanceWidget(now, modifier)
        "pixel:battery" -> BatteryWidget(modifier)
    }
}

@Composable
private fun WeatherWidget(modifier: Modifier) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cs = MaterialTheme.colorScheme
    val weather = WeatherStore.now
    var asking by remember { mutableStateOf(false) }
    var city by remember { mutableStateOf("") }
    var failed by remember { mutableStateOf(false) }
    val shape = MaterialShapes.Sunny.toShape()

    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val side = min(maxWidth, maxHeight)
        Box(
            Modifier.size(side).clip(shape).softFill(cs.secondaryContainer, shape)
                .combinedClickable(onClick = { asking = true }, onLongClick = {}),
            contentAlignment = Alignment.Center,
        ) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(weatherIcon(weather?.code ?: 0), null, Modifier.size(side * 0.22f), tint = cs.primary)
                Text(
                    weather?.let { "${it.temp}°" } ?: stringResource(R.string.pw_set_city),
                    style = if (weather != null) MaterialTheme.typography.headlineLargeEmphasized else MaterialTheme.typography.labelMedium,
                    color = cs.onSecondaryContainer,
                    maxLines = 1,
                )
            }
        }
    }
    if (asking) AlertDialog(
        containerColor = softColor(AlertDialogDefaults.containerColor),
        modifier = Modifier.softGlass(AlertDialogDefaults.shape, AlertDialogDefaults.containerColor, blur = false),
        onDismissRequest = { asking = false },
        title = { Text(weather?.city ?: stringResource(R.string.pw_set_city)) },
        text = {
            Column {
                OutlinedTextField(
                    city, { city = it; failed = false },
                    label = { Text(stringResource(R.string.pw_city)) },
                    singleLine = true,
                    isError = failed,
                    modifier = Modifier.fillMaxWidth(),
                )
                Text("Weather data by Open-Meteo.com", style = MaterialTheme.typography.labelSmall, modifier = Modifier.padding(top = 8.dp))
            }
        },
        confirmButton = {
            TextButton(
                enabled = city.isNotBlank(),
                onClick = {
                    scope.launch {
                        if (WeatherStore.setCity(context, city)) asking = false else failed = true
                    }
                },
            ) { Text(stringResource(android.R.string.ok)) }
        },
        dismissButton = { TextButton(onClick = { asking = false }) { Text(stringResource(android.R.string.cancel)) } },
    )
}

@Composable
private fun GlanceWidget(now: java.util.Date, modifier: Modifier) {
    val context = LocalContext.current
    val locale = LocalConfiguration.current.locales[0]
    val date = remember(now, locale) {
        SimpleDateFormat(DateFormat.getBestDateTimePattern(locale, "EEEEMMMd"), locale).format(now)
    }
    val light = com.example.expressivelauncher.ui.LocalWallpaperLight.current
    val ink = if (light) Color(0xFF1B1B1F) else Color.White
    val shadow = if (light) null else Shadow(Color.Black.copy(alpha = 0.45f), Offset(0f, 2f), 8f)
    val weather = WeatherStore.now
    Column(
        modifier.combinedClickable(
            onClick = { context.open(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR)) },
            onLongClick = {},
        ).padding(horizontal = 8.dp),
        verticalArrangement = Arrangement.Center,
    ) {
        Text(date, style = MaterialTheme.typography.headlineSmall.copy(shadow = shadow), color = ink, maxLines = 1)
        if (weather != null) Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(weatherIcon(weather.code), null, Modifier.size(18.dp), tint = ink)
            Spacer(Modifier.width(6.dp))
            Text("${weather.temp}°  ${weather.city}", style = MaterialTheme.typography.titleMedium.copy(shadow = shadow), color = ink, maxLines = 1)
        }
    }
}

@Composable
private fun BatteryWidget(modifier: Modifier) {
    val context = LocalContext.current
    val cs = MaterialTheme.colorScheme
    val battery by rememberBattery()
    val (percent, charging) = battery
    val shape = MaterialShapes.Cookie9Sided.toShape()
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val side = min(maxWidth, maxHeight)
        Box(
            Modifier.size(side).clip(shape).softFill(cs.tertiaryContainer, shape)
                .combinedClickable(onClick = { context.open(Intent(Intent.ACTION_POWER_USAGE_SUMMARY)) }, onLongClick = {}),
            contentAlignment = Alignment.Center,
        ) {
            CircularWavyProgressIndicator(
                progress = { percent / 100f },
                modifier = Modifier.size(side * 0.74f),
                color = cs.tertiary,
                trackColor = cs.onTertiaryContainer.copy(alpha = 0.15f),
            )
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    if (charging) Icons.Rounded.BatteryChargingFull else Icons.Rounded.BatteryFull,
                    null, Modifier.size(side * 0.16f), tint = cs.onTertiaryContainer,
                )
                Text("$percent%", style = MaterialTheme.typography.titleMediumEmphasized, color = cs.onTertiaryContainer)
            }
        }
    }
}

/** Built-in widgets at the top of the widget list. */
@Composable
internal fun PixelWidgetChooser(onPick: (String, Int, Int) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
        HyperWidgetChooser(onPick)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AssistChip(onClick = { onPick("pixel:clock", 2, 2) }, label = { Text(stringResource(R.string.clock_cookie)) }, modifier = Modifier.hyperSoftLight(androidx.compose.foundation.shape.RoundedCornerShape(8.dp), 8.dp))
            AssistChip(onClick = { onPick("pixel:weather", 2, 2) }, label = { Text(stringResource(R.string.pw_weather)) }, modifier = Modifier.hyperSoftLight(androidx.compose.foundation.shape.RoundedCornerShape(8.dp), 8.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            AssistChip(onClick = { onPick("pixel:glance", 4, 1) }, label = { Text(stringResource(R.string.pw_glance)) }, modifier = Modifier.hyperSoftLight(androidx.compose.foundation.shape.RoundedCornerShape(8.dp), 8.dp))
            AssistChip(onClick = { onPick("pixel:battery", 2, 2) }, label = { Text(stringResource(R.string.pw_battery)) }, modifier = Modifier.hyperSoftLight(androidx.compose.foundation.shape.RoundedCornerShape(8.dp), 8.dp))
        }
    }
}
