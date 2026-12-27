package com.example.expressivelauncher.ui.home

import androidx.compose.material3.AlertDialogDefaults
import com.example.expressivelauncher.ui.components.softColor
import com.example.expressivelauncher.ui.components.softGlass
import com.example.expressivelauncher.ui.components.hyperSoftLight
import com.example.expressivelauncher.ui.components.softGlassOn
import android.Manifest
import android.app.DatePickerDialog
import android.content.ComponentName
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.media.MediaMetadata
import android.media.session.MediaController
import android.media.session.MediaSessionManager
import android.media.session.PlaybackState
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.AlarmClock
import android.provider.CalendarContract
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.core.content.ContextCompat
import com.example.expressivelauncher.data.BadgeListenerService
import com.example.expressivelauncher.ui.LocalSettings
import com.example.expressivelauncher.ui.components.hyperGlass
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.ChronoUnit
import java.util.Date
import java.util.Locale
import java.util.TimeZone
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

/** The solid face of every widget in Hyper. */
internal val HyperWidgetBlack = Color(0xFF111113)

@Composable
private fun solid() = LocalSettings.current.style == com.example.expressivelauncher.data.LauncherStyle.HYPER

// White on the black Hyper cards, dark on the frosted cards of the other themes
private val Ink: Color @Composable get() = if (solid()) Color.White else Color(0xFF17181C)
private val Faint: Color @Composable get() = if (solid()) Color(0x99FFFFFF) else Color(0x9917181C)
private val Blue = Color(0xFF2F7BFF)
private val Sky = listOf(Color(0xFF3566C8), Color(0xFF8FB8F2))
private val Violet = listOf(Color(0xFF6258E8), Color(0xFFA9A0F5))
private val Dusk = listOf(Color(0xFF39437E), Color(0xFFD99B8B))
private val Lemon = listOf(Color(0xFFFFEF8A), Color(0xFFF5DA5C))

internal fun isBuiltinWidget(provider: String) = provider.startsWith("pixel:") || provider.startsWith("hyper:")

@Composable
internal fun BuiltinWidget(provider: String, refreshKey: Int, visible: State<Boolean>?, modifier: Modifier) {
    if (provider.startsWith("hyper:")) HyperWidget(provider, refreshKey, visible?.value == true, modifier)
    else PixelWidget(provider, refreshKey, modifier)
}

internal data class Kind(val id: String, val label: String, val w: Int, val h: Int)

internal val KINDS = listOf(
    Kind("weather", "Weather", 2, 2), Kind("forecast", "Forecast", 4, 2), Kind("cities", "Two cities", 4, 1),
    Kind("sun", "Sunrise", 2, 2), Kind("clock", "Clock", 2, 2), Kind("clockgreen", "Green clock", 2, 2),
    Kind("world", "World clock", 4, 2), Kind("date", "Date", 2, 2), Kind("datedot", "Date dot", 2, 2),
    Kind("month", "Calendar", 4, 2), Kind("events", "Events", 4, 2), Kind("countdown", "Countdown", 2, 2),
    Kind("note", "Note", 2, 1), Kind("todo", "To-do", 2, 2), Kind("steps", "Steps", 2, 2),
    Kind("photo", "Photo", 2, 2), Kind("music", "Music", 4, 2),
)

@Composable
internal fun HyperWidgetChooser(onPick: (String, Int, Int) -> Unit) {
    Column(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("Hyper widgets", color = Color.Gray)
        KINDS.chunked(3).forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                row.forEach { k ->
                    Column(
                        Modifier.weight(1f).clip(RoundedCornerShape(16.dp)).background(Color.Gray.copy(alpha = 0.22f))
                            .clickable { onPick("hyper:${k.id}", k.w, k.h) }.padding(vertical = 8.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(k.label, maxLines = 1)
                        Text("${k.w}×${k.h}", color = Color.Gray)
                    }
                }
                repeat(3 - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

@Composable
private fun HyperWidget(provider: String, refreshKey: Int, active: Boolean, modifier: Modifier) {
    val (now, is24) = rememberTime(refreshKey)
    when (provider.removePrefix("hyper:").substringBefore('@')) {
        "weather" -> WeatherCard(now, modifier)
        "forecast" -> ForecastCard(now, modifier)
        "cities" -> CitiesCard(now, modifier)
        "sun" -> SunCard(now, modifier)
        "clock" -> ClockDial(false, active, modifier)
        "clockgreen" -> ClockDial(true, active, modifier)
        "world" -> WorldCard(now, is24, modifier)
        "date" -> DateCard(now, is24, modifier)
        "datedot" -> DateDot(now, modifier)
        "month" -> MonthCard(now, modifier)
        "events" -> EventsCard(now, is24, modifier)
        "countdown" -> CountdownCard(provider, now, modifier)
        "note" -> NoteCard(provider, now, modifier)
        "todo" -> TodoCard(provider, modifier)
        "steps" -> StepsCard(active, now, modifier)
        "photo" -> PhotoCard(provider, modifier)
        "music" -> MusicCard(active, refreshKey, now, modifier)
    }
}

// ---------- shared pieces ----------

private class Scale(val unit: Dp, private val density: androidx.compose.ui.unit.Density) {
    fun sp(f: Float) = with(density) { (unit * f).toSp() }
}

/** A card that dips under the finger and springs back. [fill] == null means frosted glass. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HwCard(
    modifier: Modifier,
    fill: List<Color>? = null,
    shape: Shape = RoundedCornerShape(26.dp),
    onClick: () -> Unit = {},
    content: @Composable Scale.() -> Unit,
) {
    val touch = remember { MutableInteractionSource() }
    val pressed by touch.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.93f else 1f, spring(dampingRatio = 0.55f, stiffness = 500f), label = "press")
    val solid = solid()
    val back = if (solid) {
        Modifier.background(HyperWidgetBlack)
    } else if (fill == null) {
        Modifier.hyperGlass(shape, LocalSettings.current.hyperGlassTint).background(Color.White.copy(alpha = 0.55f))
    } else {
        Modifier.background(Brush.verticalGradient(fill))
    }
    val density = LocalDensity.current
    BoxWithConstraints(
        modifier.graphicsLayer { scaleX = scale; scaleY = scale }.clip(shape).then(back)
            .then(
                if (solid) Modifier
                else Modifier.border(1.dp, Brush.linearGradient(listOf(Color.White.copy(0.8f), Color.White.copy(0.08f), Color.White.copy(0.4f))), shape),
            )
            .then(if (solid) Modifier else Modifier.hyperSoftLight(shape))
            .combinedClickable(interactionSource = touch, indication = null, onClick = onClick, onLongClick = {}),
    ) {
        Scale(min(maxWidth, maxHeight), density).content()
    }
}

private fun Context.launch(intent: Intent) {
    runCatching { startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

private fun openClock(c: Context) = c.launch(Intent(AlarmClock.ACTION_SHOW_ALARMS))
private fun openCalendar(c: Context) = c.launch(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_APP_CALENDAR))
private fun store(c: Context) = c.getSharedPreferences("hyper_widgets", Context.MODE_PRIVATE)
private fun today(now: Date): LocalDate = now.toInstant().atZone(ZoneId.systemDefault()).toLocalDate()
private fun LocalDate.weekday() = dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault())
private fun timeText(millis: Long, is24: Boolean): String =
    DateTimeFormatter.ofPattern(if (is24) "HH:mm" else "h:mm a").format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()))

@Composable
private fun TextDialog(title: String, initial: String, singleLine: Boolean, onDismiss: () -> Unit, onDone: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    AlertDialog(
        containerColor = softColor(AlertDialogDefaults.containerColor),
        modifier = Modifier.softGlass(AlertDialogDefaults.shape, AlertDialogDefaults.containerColor, blur = false),
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { OutlinedTextField(text, { text = it }, singleLine = singleLine, modifier = Modifier.fillMaxWidth()) },
        confirmButton = { TextButton(onClick = { onDone(text.trim()) }) { Text("OK") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } },
    )
}

// ---------- weather (Open-Meteo, no key) ----------

private data class Day(val date: String, val code: Int, val hi: Int, val lo: Int, val sunrise: String, val sunset: String)
private data class Report(val city: String, val temp: Int, val code: Int, val offset: Int, val days: List<Day>)

private object HyperWeather {
    val reports = mutableStateMapOf<Int, Report>()

    private fun prefs(c: Context) = c.getSharedPreferences("hyper_weather", Context.MODE_PRIVATE)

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

    private fun parse(city: String, o: JSONObject): Report {
        val cur = o.getJSONObject("current")
        val d = o.getJSONObject("daily")
        val days = (0 until d.getJSONArray("time").length()).map { i ->
            Day(
                d.getJSONArray("time").getString(i), d.getJSONArray("weather_code").getInt(i),
                d.getJSONArray("temperature_2m_max").getDouble(i).roundToInt(),
                d.getJSONArray("temperature_2m_min").getDouble(i).roundToInt(),
                d.getJSONArray("sunrise").getString(i), d.getJSONArray("sunset").getString(i),
            )
        }
        return Report(city, cur.getDouble("temperature_2m").roundToInt(), cur.getInt("weather_code"), o.getInt("utc_offset_seconds"), days)
    }

    suspend fun setCity(c: Context, slot: Int, name: String): Boolean {
        val found = withContext(Dispatchers.IO) {
            runCatching {
                val q = URLEncoder.encode(name, "UTF-8")
                get("https://geocoding-api.open-meteo.com/v1/search?count=1&name=$q&language=${Locale.getDefault().language}")
                    .getJSONArray("results").getJSONObject(0)
            }.getOrNull()
        } ?: return false
        prefs(c).edit()
            .putString("city$slot", found.getString("name"))
            .putString("lat$slot", found.getDouble("latitude").toString())
            .putString("lon$slot", found.getDouble("longitude").toString())
            .remove("json$slot").remove("at$slot").apply()
        reports.remove(slot)
        refresh(c, slot)
        return true
    }

    suspend fun refresh(c: Context, slot: Int) {
        val p = prefs(c)
        // The first city starts as the one the Pixel weather widget already uses
        val old = c.getSharedPreferences("pixel_weather", Context.MODE_PRIVATE)
        if (slot == 0 && !p.contains("city0") && old.contains("city")) {
            p.edit().putString("city0", old.getString("city", "")).putString("lat0", old.getString("lat", "0"))
                .putString("lon0", old.getString("lon", "0")).apply()
        }
        val city = p.getString("city$slot", null) ?: return
        if (reports[slot] == null) p.getString("json$slot", null)?.let { raw ->
            runCatching { reports[slot] = parse(city, JSONObject(raw)) }
        }
        if (reports[slot] != null && System.currentTimeMillis() - p.getLong("at$slot", 0L) < 30 * 60_000L) return
        val unit = if (Locale.getDefault().country == "US") "fahrenheit" else "celsius"
        val raw = withContext(Dispatchers.IO) {
            runCatching {
                get(
                    "https://api.open-meteo.com/v1/forecast?latitude=${p.getString("lat$slot", "0")}&longitude=${p.getString("lon$slot", "0")}" +
                        "&current=temperature_2m,weather_code&daily=weather_code,temperature_2m_max,temperature_2m_min,sunrise,sunset" +
                        "&timezone=auto&forecast_days=6&temperature_unit=$unit",
                )
            }.getOrNull()
        } ?: return
        runCatching {
            reports[slot] = parse(city, raw)
            p.edit().putString("json$slot", raw.toString()).putLong("at$slot", System.currentTimeMillis()).apply()
        }
    }
}

private fun sky(code: Int) = when (code) {
    0, 1 -> "☀️" to "Clear"
    2 -> "⛅" to "Partly cloudy"
    3 -> "☁️" to "Cloudy"
    45, 48 -> "🌫️" to "Fog"
    in 71..77, 85, 86 -> "❄️" to "Snow"
    in 95..99 -> "⛈️" to "Storm"
    else -> "🌧️" to "Rain"
}

@Composable
private fun rememberReport(slot: Int, now: Date): Report? {
    val context = LocalContext.current
    LaunchedEffect(slot, now) { HyperWeather.refresh(context, slot) }
    return HyperWeather.reports[slot]
}

@Composable
private fun CityDialog(slot: Int, onDone: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var title by remember { mutableStateOf("City (data: Open-Meteo.com)") }
    TextDialog(title, "", true, onDone) { name ->
        if (name.isNotEmpty()) scope.launch {
            if (HyperWeather.setCity(context, slot, name)) onDone() else title = "Not found, try again"
        }
    }
}

@Composable
private fun WeatherCard(now: Date, modifier: Modifier) {
    val r = rememberReport(0, now)
    var asking by remember { mutableStateOf(false) }
    HwCard(modifier, Sky, onClick = { asking = true }) {
        Column(Modifier.fillMaxSize().padding(unit * 0.1f)) {
            Row(Modifier.fillMaxWidth()) {
                Text(r?.city ?: "Set city", Modifier.weight(1f), color = Color.White, fontSize = sp(0.1f), maxLines = 1)
                Text(r?.let { sky(it.code).first } ?: "", fontSize = sp(0.11f))
            }
            Text(r?.let { "${it.temp}°" } ?: "--", color = Color.White, fontSize = sp(0.3f), lineHeight = sp(0.34f))
            Spacer(Modifier.weight(1f))
            r?.days?.firstOrNull()?.let {
                Text(sky(r.code).second, color = Color.White, fontSize = sp(0.09f), maxLines = 1)
                Text("${it.hi}° / ${it.lo}°", color = Color.White, fontSize = sp(0.09f))
            }
        }
    }
    if (asking) CityDialog(0) { asking = false }
}

@Composable
private fun ForecastCard(now: Date, modifier: Modifier) {
    val r = rememberReport(0, now)
    var asking by remember { mutableStateOf(false) }
    HwCard(modifier, Sky, onClick = { asking = true }) {
        Column(Modifier.fillMaxSize().padding(unit * 0.1f), verticalArrangement = Arrangement.SpaceBetween) {
            Text(r?.let { "${it.city}  ${it.temp}°  ${sky(it.code).second}" } ?: "Set city", color = Color.White, fontSize = sp(0.13f), maxLines = 1)
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                r?.days?.take(5)?.forEach { d ->
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(runCatching { LocalDate.parse(d.date).weekday() }.getOrDefault(""), color = Color.White, fontSize = sp(0.085f))
                        Text(sky(d.code).first, fontSize = sp(0.13f))
                        Text("${d.hi}°", color = Color.White, fontSize = sp(0.1f))
                        Text("${d.lo}°", color = Color.White.copy(0.65f), fontSize = sp(0.085f))
                    }
                }
            }
        }
    }
    if (asking) CityDialog(0) { asking = false }
}

@Composable
private fun CitiesCard(now: Date, modifier: Modifier) {
    var asking by remember { mutableIntStateOf(-1) }
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(2) { slot ->
            val r = rememberReport(slot, now)
            HwCard(Modifier.weight(1f).fillMaxSize(), onClick = { asking = slot }) {
                Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                    Text(r?.let { "${it.temp}°" } ?: "+", color = Ink, fontSize = sp(0.36f))
                    Spacer(Modifier.width(8.dp))
                    Column(Modifier.weight(1f)) {
                        Text(r?.city ?: "Add city", color = Ink, fontSize = sp(0.17f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                        r?.days?.firstOrNull()?.let { Text("${it.hi}°/${it.lo}°", color = Faint, fontSize = sp(0.15f)) }
                    }
                }
            }
        }
    }
    if (asking >= 0) CityDialog(asking) { asking = -1 }
}

@Composable
private fun SunCard(now: Date, modifier: Modifier) {
    val r = rememberReport(0, now)
    var asking by remember { mutableStateOf(false) }
    val draw = remember { Animatable(0f) }
    val here = r?.let { LocalDateTime.ofInstant(now.toInstant(), ZoneOffset.ofTotalSeconds(it.offset)) }
    val times = r?.days?.flatMap {
        listOf("Sunrise" to LocalDateTime.parse(it.sunrise), "Sunset" to LocalDateTime.parse(it.sunset))
    }.orEmpty()
    val next = here?.let { h -> times.firstOrNull { it.second.isAfter(h) } }
    val day = r?.days?.firstOrNull { it.date == here?.toLocalDate().toString() }
    val part = if (day != null && here != null) {
        val rise = LocalDateTime.parse(day.sunrise)
        val total = ChronoUnit.MINUTES.between(rise, LocalDateTime.parse(day.sunset)).coerceAtLeast(1)
        (ChronoUnit.MINUTES.between(rise, here).toFloat() / total).coerceIn(0f, 1f)
    } else 0f
    LaunchedEffect(part) { draw.animateTo(part, spring(dampingRatio = 0.8f, stiffness = 90f)) }
    HwCard(modifier, Dusk, onClick = { asking = true }) {
        Column(Modifier.fillMaxSize().padding(unit * 0.1f)) {
            Text(next?.first ?: "Set city", color = Color.White, fontSize = sp(0.1f))
            if (next != null && here != null) {
                val minutes = ChronoUnit.MINUTES.between(here, next.second)
                Text(if (minutes < 60) "in $minutes min" else "in ${minutes / 60} h", color = Color.White, fontSize = sp(0.15f), maxLines = 1)
            }
            Canvas(Modifier.fillMaxWidth().weight(1f)) {
                val arc = Path().apply {
                    moveTo(0f, size.height * 0.85f)
                    cubicTo(size.width * 0.25f, -size.height * 0.1f, size.width * 0.75f, -size.height * 0.1f, size.width, size.height * 0.85f)
                }
                drawPath(arc, Color.White.copy(0.75f), style = Stroke(2.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f))))
                val t = draw.value.coerceIn(0f, 1f)
                val u = 1f - t
                val x = 3 * u * u * t * 0.25f + 3 * u * t * t * 0.75f + t * t * t
                val y = u * u * u * 0.85f + 3 * u * u * t * -0.1f + 3 * u * t * t * -0.1f + t * t * t * 0.85f
                drawCircle(Color.White, 5.dp.toPx(), Offset(x * size.width, y * size.height))
            }
            if (day != null) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(day.sunrise.takeLast(5), color = Color.White, fontSize = sp(0.085f))
                Text(day.sunset.takeLast(5), color = Color.White, fontSize = sp(0.085f))
            }
        }
    }
    if (asking) CityDialog(0) { asking = false }
}

// ---------- clocks ----------

@Composable
private fun ClockDial(green: Boolean, active: Boolean, modifier: Modifier) {
    val context = LocalContext.current
    var time by remember { mutableStateOf(LocalTime.now()) }
    LaunchedEffect(active) {
        time = LocalTime.now()
        while (active) {
            delay(1000 - System.currentTimeMillis() % 1000)
            time = LocalTime.now()
        }
    }
    val second = remember { Animatable(time.second * 6f) }
    LaunchedEffect(time) {
        var target = time.second * 6f
        while (target < second.value - 180f) target += 360f
        if (target - second.value > 12f) second.snapTo(target)
        else second.animateTo(target, spring(dampingRatio = 0.45f, stiffness = 500f))
    }
    val ink = if (green) Color.White else Ink
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val side = min(maxWidth, maxHeight)
        HwCard(
            Modifier.size(side), if (green) listOf(Color(0xFF4FA86B), Color(0xFF2C7A4B)) else null,
            CircleShape, { openClock(context) },
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val r = size.minDimension / 2f
                val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                    color = ink.toArgb(); textSize = r * 0.17f; textAlign = Paint.Align.CENTER
                }
                for (n in 1..12) {
                    val a = n * PI / 6
                    drawIntoCanvas {
                        it.nativeCanvas.drawText(
                            "$n", center.x + (r * 0.76f * sin(a)).toFloat(),
                            center.y - (r * 0.76f * cos(a)).toFloat() + paint.textSize * 0.35f, paint,
                        )
                    }
                }
                fun hand(degrees: Float, length: Float, width: Float, color: Color) = rotate(degrees) {
                    drawLine(color, Offset(center.x, center.y + r * 0.08f), Offset(center.x, center.y - r * length), r * width, StrokeCap.Round)
                }
                hand(time.hour % 12 * 30f + time.minute * 0.5f, 0.45f, 0.06f, ink)
                hand(time.minute * 6f + time.second * 0.1f, 0.65f, 0.045f, ink)
                if (active) hand(second.value, 0.82f, 0.018f, if (green) Color(0xFFFFD25A) else Blue)
                drawCircle(ink, r * 0.05f)
            }
        }
    }
}

@Composable
private fun WorldCard(now: Date, is24: Boolean, modifier: Modifier) {
    val context = LocalContext.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        listOf("London" to "Europe/London", "Tokyo" to "Asia/Tokyo", "New York" to "America/New_York").forEach { (name, zone) ->
            val there = now.toInstant().atZone(ZoneId.of(zone))
            val shift = ChronoUnit.DAYS.between(today(now), there.toLocalDate())
            HwCard(Modifier.fillMaxWidth().weight(1f), shape = CircleShape, onClick = { openClock(context) }) {
                Row(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(name, color = Ink, fontSize = sp(0.34f), lineHeight = sp(0.38f))
                        Text(if (shift > 0) "Tomorrow" else if (shift < 0) "Yesterday" else "Today", color = Faint, fontSize = sp(0.24f), lineHeight = sp(0.28f))
                    }
                    Text(DateTimeFormatter.ofPattern(if (is24) "H:mm" else "h:mm").format(there), color = Ink, fontSize = sp(0.55f))
                }
            }
        }
    }
}

// ---------- calendar ----------

private data class Event(val id: Long, val title: String, val begin: Long, val end: Long, val allDay: Boolean)

private fun readEvents(c: Context): List<Event> = runCatching {
    val from = System.currentTimeMillis()
    val uri = CalendarContract.Instances.CONTENT_URI.buildUpon().also {
        ContentUris.appendId(it, from - 86_400_000L)
        ContentUris.appendId(it, from + 60L * 86_400_000L)
    }.build()
    val columns = arrayOf(
        CalendarContract.Instances.EVENT_ID, CalendarContract.Instances.TITLE, CalendarContract.Instances.BEGIN,
        CalendarContract.Instances.END, CalendarContract.Instances.ALL_DAY,
    )
    val out = ArrayList<Event>()
    c.contentResolver.query(uri, columns, null, null, "${CalendarContract.Instances.BEGIN} ASC")?.use {
        while (it.moveToNext() && out.size < 6) {
            val allDay = it.getInt(4) == 1
            var begin = it.getLong(2)
            var end = it.getLong(3)
            // All-day events are stored at UTC midnight
            if (allDay) {
                begin -= TimeZone.getDefault().getOffset(begin)
                end -= TimeZone.getDefault().getOffset(end)
            }
            if (end > from) out += Event(it.getLong(0), it.getString(1) ?: "(no title)", begin, end, allDay)
        }
    }
    out.sortedBy { it.begin }
}.getOrDefault(emptyList())

/** Whether [permission] is granted, and a way to ask for it. A refusal opens the app's settings page. */
@Composable
private fun rememberPermission(permission: String, recheck: Any): Pair<Boolean, () -> Unit> {
    val context = LocalContext.current
    fun has() = ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED
    var granted by remember { mutableStateOf(has()) }
    LaunchedEffect(recheck) { granted = has() }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { ok ->
        granted = ok
        if (!ok) context.launch(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${context.packageName}")))
    }
    return granted to { ask.launch(permission) }
}

@Composable
private fun rememberEvents(granted: Boolean, now: Date): List<Event> {
    val context = LocalContext.current
    val events by produceState(emptyList<Event>(), granted, now) {
        value = if (granted) withContext(Dispatchers.IO) { readEvents(context) } else emptyList()
    }
    return events
}

private fun openEvent(c: Context, id: Long) =
    c.launch(Intent(Intent.ACTION_VIEW, ContentUris.withAppendedId(CalendarContract.Events.CONTENT_URI, id)))

private fun until(e: Event, now: Date, is24: Boolean): String {
    val days = ChronoUnit.DAYS.between(today(now), today(Date(e.begin)))
    val minutes = (e.begin - now.time) / 60_000
    return when {
        days > 0 -> "$days d"
        e.allDay -> "Today"
        minutes <= 0 -> "Now"
        minutes < 60 -> "in $minutes min"
        else -> timeText(e.begin, is24)
    }
}

@Composable
private fun EventsCard(now: Date, is24: Boolean, modifier: Modifier) {
    val context = LocalContext.current
    val (granted, ask) = rememberPermission(Manifest.permission.READ_CALENDAR, now)
    val events = rememberEvents(granted, now)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(3) { i ->
            val e = events.getOrNull(i)
            HwCard(
                Modifier.fillMaxWidth().weight(1f), shape = CircleShape,
                onClick = { if (!granted) ask() else if (e != null) openEvent(context, e.id) else openCalendar(context) },
            ) {
                Row(Modifier.fillMaxSize().padding(horizontal = 18.dp), verticalAlignment = Alignment.CenterVertically) {
                    val title = e?.title ?: if (i > 0) "" else if (!granted) "Tap to allow calendar" else "No upcoming events"
                    Text(title, Modifier.weight(1f), color = Ink, fontSize = sp(0.34f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    if (e != null) Text(until(e, now, is24), color = Faint, fontSize = sp(0.28f))
                }
            }
        }
    }
}

@Composable
private fun DateCard(now: Date, is24: Boolean, modifier: Modifier) {
    val context = LocalContext.current
    val (granted, ask) = rememberPermission(Manifest.permission.READ_CALENDAR, now)
    val next = rememberEvents(granted, now).firstOrNull()
    val d = today(now)
    HwCard(modifier, onClick = { if (granted) openCalendar(context) else ask() }) {
        Column(Modifier.fillMaxSize().padding(unit * 0.1f)) {
            Text("${d.year}/${d.monthValue}  ${d.weekday()}", color = Ink, fontSize = sp(0.09f))
            Text("${d.dayOfMonth}", color = Ink, fontSize = sp(0.34f), lineHeight = sp(0.38f))
            Spacer(Modifier.weight(1f))
            Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(Color.White.copy(if (solid()) 0.12f else 0.7f)).padding(8.dp)) {
                Text(next?.title ?: if (granted) "Free day" else "Allow calendar", color = Ink, fontSize = sp(0.08f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                if (next != null) Text(until(next, now, is24), color = Faint, fontSize = sp(0.07f), maxLines = 1)
            }
        }
    }
}

@Composable
private fun DateDot(now: Date, modifier: Modifier) {
    val context = LocalContext.current
    val d = today(now)
    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        HwCard(Modifier.size(min(maxWidth, maxHeight)), shape = CircleShape, onClick = { openCalendar(context) }) {
            Column(Modifier.fillMaxSize(), Arrangement.Center, Alignment.CenterHorizontally) {
                Text(d.weekday(), color = Faint, fontSize = sp(0.11f))
                Text("${d.dayOfMonth}", color = Ink, fontSize = sp(0.42f), lineHeight = sp(0.46f))
            }
        }
    }
}

@Composable
private fun MonthCard(now: Date, modifier: Modifier) {
    val context = LocalContext.current
    val d = today(now)
    val first = d.withDayOfMonth(1)
    val lead = first.dayOfWeek.value - 1
    val cells = List(lead) { 0 } + (1..d.lengthOfMonth()).toList()
    val weeks = cells.chunked(7)
    HwCard(modifier, onClick = { openCalendar(context) }) {
        Column(Modifier.fillMaxSize().padding(horizontal = 12.dp, vertical = 8.dp)) {
            Text("${d.year}/${d.monthValue}", color = Ink, fontSize = sp(0.085f), fontWeight = FontWeight.SemiBold)
            weeks.forEach { week ->
                Row(Modifier.fillMaxWidth().weight(1f), verticalAlignment = Alignment.CenterVertically) {
                    repeat(7) { i ->
                        val n = week.getOrElse(i) { 0 }
                        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) {
                            if (n == d.dayOfMonth) Box(Modifier.size(unit * 0.12f).clip(CircleShape).background(Blue))
                            if (n > 0) Text("$n", color = if (n == d.dayOfMonth) Color.White else Ink, fontSize = sp(0.072f), lineHeight = sp(0.08f))
                        }
                    }
                }
            }
        }
    }
}

// ---------- countdown, note, to-do ----------

@Composable
private fun CountdownCard(key: String, now: Date, modifier: Modifier) {
    val context = LocalContext.current
    val prefs = remember { store(context) }
    val today = today(now)
    var name by remember(key) { mutableStateOf(prefs.getString("$key.name", "New Year") ?: "New Year") }
    var date by remember(key) {
        mutableStateOf(LocalDate.ofEpochDay(prefs.getLong("$key.date", LocalDate.of(today.year + 1, 1, 1).toEpochDay())))
    }
    var editing by remember { mutableStateOf(false) }
    val days = ChronoUnit.DAYS.between(today, date)
    HwCard(modifier, Violet, onClick = { editing = true }) {
        Column(Modifier.fillMaxSize().padding(unit * 0.1f)) {
            Text(if (days >= 0) "Days until $name" else "Days since $name", color = Color.White, fontSize = sp(0.09f), maxLines = 2)
            Text("${kotlin.math.abs(days)}", color = Color.White, fontSize = sp(0.34f), lineHeight = sp(0.38f))
            Spacer(Modifier.weight(1f))
            Text("${date.year}/${date.monthValue}/${date.dayOfMonth} ${date.weekday()}", color = Color.White.copy(0.8f), fontSize = sp(0.08f), maxLines = 1)
        }
    }
    if (editing) TextDialog("Event name, then pick the date", name, true, { editing = false }) { text ->
        editing = false
        name = text.ifEmpty { name }
        DatePickerDialog(context, { _, y, m, day ->
            date = LocalDate.of(y, m + 1, day)
            prefs.edit().putString("$key.name", name).putLong("$key.date", date.toEpochDay()).apply()
        }, date.year, date.monthValue - 1, date.dayOfMonth).show()
    }
}

@Composable
private fun NoteCard(key: String, now: Date, modifier: Modifier) {
    val context = LocalContext.current
    val prefs = remember { store(context) }
    var note by remember(key) { mutableStateOf(prefs.getString("$key.text", "") ?: "") }
    var editing by remember { mutableStateOf(false) }
    val d = today(now)
    HwCard(modifier, Lemon, onClick = { editing = true }) {
        Row(Modifier.fillMaxSize().padding(horizontal = 14.dp, vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(note.ifEmpty { "Tap to write" }, Modifier.weight(1f), color = Ink, fontSize = sp(0.22f), maxLines = 2, overflow = TextOverflow.Ellipsis)
            Text("${d.weekday()}\n${d.monthValue}/${d.dayOfMonth}", color = Faint, fontSize = sp(0.15f), textAlign = TextAlign.End)
        }
    }
    if (editing) TextDialog("Note", note, false, { editing = false }) {
        note = it
        prefs.edit().putString("$key.text", it).apply()
        editing = false
    }
}

@Composable
private fun TodoCard(key: String, modifier: Modifier) {
    val context = LocalContext.current
    val prefs = remember { store(context) }
    var raw by remember(key) { mutableStateOf(prefs.getString("$key.todo", "") ?: "") }
    var editing by remember { mutableStateOf(false) }
    fun save(text: String) {
        raw = text
        prefs.edit().putString("$key.todo", text).apply()
    }
    val lines = raw.lines().filter { it.isNotBlank() }
    HwCard(modifier, onClick = { editing = true }) {
        Column(Modifier.fillMaxSize().padding(unit * 0.1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text("To-do", color = Color(0xFFE08A00), fontSize = sp(0.1f), fontWeight = FontWeight.SemiBold)
            if (lines.isEmpty()) Text("Tap to add, one per line", color = Faint, fontSize = sp(0.085f))
            // Open items first
            lines.withIndex().sortedBy { it.value.startsWith("✓ ") }.take(5).forEach { (i, line) ->
                val done = line.startsWith("✓ ")
                Text(
                    (if (done) "● " else "○ ") + line.removePrefix("✓ "),
                    Modifier.fillMaxWidth().clickable {
                        save(lines.mapIndexed { j, l -> if (j != i) l else if (done) l.removePrefix("✓ ") else "✓ $l" }.joinToString("\n"))
                    },
                    color = if (done) Faint else Ink, fontSize = sp(0.09f), maxLines = 1, overflow = TextOverflow.Ellipsis,
                    textDecoration = if (done) TextDecoration.LineThrough else null,
                )
            }
        }
    }
    if (editing) TextDialog("To-do list", raw, false, { editing = false }) {
        save(it)
        editing = false
    }
}

// ---------- steps, photo, music ----------

@Composable
private fun StepsCard(active: Boolean, now: Date, modifier: Modifier) {
    val context = LocalContext.current
    val asked = if (Build.VERSION.SDK_INT >= 29) rememberPermission(Manifest.permission.ACTIVITY_RECOGNITION, now) else true to {}
    val (granted, ask) = asked
    val prefs = remember { context.getSharedPreferences("hyper_steps", Context.MODE_PRIVATE) }
    val day = today(now).toString()
    var count by remember { mutableIntStateOf(if (prefs.getString("day", "") == day) prefs.getInt("today", 0) else 0) }
    DisposableEffect(active, granted, day) {
        val manager = context.getSystemService(SensorManager::class.java)
        val sensor = manager?.getDefaultSensor(Sensor.TYPE_STEP_COUNTER)
        val listener = object : SensorEventListener {
            override fun onSensorChanged(event: SensorEvent) {
                val total = event.values[0]
                val same = prefs.getString("day", "") == day
                val last = prefs.getFloat("last", total)
                // The counter restarts at zero after a reboot
                val add = if (!same) 0 else if (total >= last) (total - last).toInt() else total.toInt()
                val edit = prefs.edit()
                if (!same) {
                    val old = prefs.getString("day", null)
                    if (old != null) {
                        val history = prefs.getString("history", "").orEmpty().split(',').filter { it.isNotEmpty() }
                        edit.putString("history", (history + "$old:${prefs.getInt("today", 0)}").takeLast(6).joinToString(","))
                    }
                }
                count = (if (same) prefs.getInt("today", 0) else 0) + add
                edit.putString("day", day).putInt("today", count).putFloat("last", total).apply()
            }
            override fun onAccuracyChanged(sensor: Sensor?, accuracy: Int) = Unit
        }
        if (active && granted && sensor != null) manager?.registerListener(listener, sensor, SensorManager.SENSOR_DELAY_UI)
        onDispose { manager?.unregisterListener(listener) }
    }
    val history = prefs.getString("history", "").orEmpty().split(',').mapNotNull { it.substringAfter(':', "").toIntOrNull() }
    val bars = history + count
    val grow = remember { Animatable(0f) }
    LaunchedEffect(Unit) { grow.animateTo(1f, spring(dampingRatio = 0.65f, stiffness = 120f)) }
    HwCard(modifier, onClick = { if (!granted) ask() }) {
        Column(Modifier.fillMaxSize().padding(unit * 0.1f)) {
            Text("Steps today", color = Faint, fontSize = sp(0.09f))
            Text(if (granted) "$count" else "Tap to allow", color = Ink, fontSize = sp(if (granted) 0.22f else 0.12f), maxLines = 1)
            Canvas(Modifier.fillMaxWidth().weight(1f)) {
                val top = max(bars.maxOrNull() ?: 0, 1).toFloat()
                val w = size.width / 13f
                for (i in 0 until 7) {
                    val v = bars.getOrElse(i - (7 - bars.size)) { 0 }
                    val h = max(w, size.height * v / top * grow.value)
                    drawRoundRect(
                        Color(0xFFF2B705).copy(alpha = if (i == 6) 1f else 0.5f), Offset(i * w * 2, size.height - h), Size(w, h),
                        androidx.compose.ui.geometry.CornerRadius(w / 2),
                    )
                }
            }
        }
    }
}

private val PhotoShape = GenericShape { s, _ ->
    val w = s.width
    val h = s.height
    moveTo(w * 0.5f, 0f)
    cubicTo(w * 0.9f, 0f, w, h * 0.15f, w, h * 0.42f)
    cubicTo(w, h * 0.82f, w * 0.82f, h, w * 0.52f, h)
    cubicTo(w * 0.14f, h, 0f, h * 0.86f, 0f, h * 0.55f)
    cubicTo(0f, h * 0.16f, w * 0.16f, 0f, w * 0.5f, 0f)
    close()
}

@Composable
private fun PhotoCard(key: String, modifier: Modifier) {
    val context = LocalContext.current
    val prefs = remember { store(context) }
    var uri by remember(key) { mutableStateOf(prefs.getString("$key.uri", null)) }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { picked ->
        if (picked != null) {
            runCatching { context.contentResolver.takePersistableUriPermission(picked, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            uri = picked.toString()
            prefs.edit().putString("$key.uri", uri).apply()
        }
    }
    val image by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, uri) {
        val path = uri ?: return@produceState
        value = withContext(Dispatchers.IO) {
            runCatching {
                if (Build.VERSION.SDK_INT >= 28) {
                    ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, Uri.parse(path))) { decoder, info, _ ->
                        decoder.setTargetSampleSize(max(1, max(info.size.width, info.size.height) / 700))
                    }.asImageBitmap()
                } else {
                    context.contentResolver.openInputStream(Uri.parse(path))?.use {
                        BitmapFactory.decodeStream(it, null, BitmapFactory.Options().apply { inSampleSize = 4 })
                    }?.asImageBitmap()
                }
            }.getOrNull()
        }
    }
    HwCard(modifier, shape = PhotoShape, onClick = { pick.launch(arrayOf("image/*")) }) {
        val shown = image
        if (shown != null) Image(shown, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        else Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Text("+ Photo", color = Ink, fontSize = sp(0.12f)) }
    }
}

@Composable
private fun MusicCard(active: Boolean, refreshKey: Int, now: Date, modifier: Modifier) {
    val context = LocalContext.current
    var access by remember { mutableStateOf(true) }
    var controller by remember { mutableStateOf<MediaController?>(null) }
    var changes by remember { mutableIntStateOf(0) }
    DisposableEffect(active, refreshKey, now) {
        val manager = context.getSystemService(MediaSessionManager::class.java)
        val me = ComponentName(context, BadgeListenerService::class.java)
        val callback = object : MediaController.Callback() {
            override fun onMetadataChanged(metadata: MediaMetadata?) { changes++ }
            override fun onPlaybackStateChanged(state: PlaybackState?) { changes++ }
        }
        fun use(list: List<MediaController>?) {
            controller?.unregisterCallback(callback)
            controller = list?.firstOrNull { it.playbackState?.state == PlaybackState.STATE_PLAYING } ?: list?.firstOrNull()
            controller?.registerCallback(callback)
            changes++
        }
        val listener = MediaSessionManager.OnActiveSessionsChangedListener { use(it) }
        access = runCatching {
            use(manager.getActiveSessions(me))
            manager.addOnActiveSessionsChangedListener(listener, me)
        }.isSuccess
        onDispose {
            runCatching { manager.removeOnActiveSessionsChangedListener(listener) }
            controller?.unregisterCallback(callback)
        }
    }
    val info = remember(controller, changes) { controller?.metadata }
    val state = remember(controller, changes) { controller?.playbackState }
    val art = remember(info) {
        (info?.getBitmap(MediaMetadata.METADATA_KEY_ALBUM_ART) ?: info?.getBitmap(MediaMetadata.METADATA_KEY_ART))?.asImageBitmap()
    }
    val playing = state?.state == PlaybackState.STATE_PLAYING
    val length = info?.getLong(MediaMetadata.METADATA_KEY_DURATION) ?: 0L
    var position by remember { mutableStateOf(0f) }
    LaunchedEffect(state, length, active) {
        do {
            val passed = if (playing && state != null) ((SystemClock.elapsedRealtime() - state.lastPositionUpdateTime) * state.playbackSpeed).toLong() else 0L
            position = if (length > 0) (((state?.position ?: 0L) + passed).toFloat() / length).coerceIn(0f, 1f) else 0f
            delay(1000)
        } while (active && playing)
    }
    HwCard(modifier, listOf(Color(0xFF7A3B55), Color(0xFFB96B7A)), onClick = {
        val pkg = controller?.packageName
        if (!access) context.launch(Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS))
        else if (pkg != null) context.packageManager.getLaunchIntentForPackage(pkg)?.let { context.launch(it) }
    }) {
        Column(Modifier.fillMaxSize().padding(unit * 0.1f), verticalArrangement = Arrangement.SpaceBetween) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                val cover = Modifier.size(unit * 0.3f).clip(RoundedCornerShape(10.dp))
                if (art != null) Image(art, null, cover, contentScale = ContentScale.Crop)
                else Box(cover.background(Color.White.copy(0.25f)), contentAlignment = Alignment.Center) { Text("♪", color = Color.White) }
                Spacer(Modifier.width(10.dp))
                Column {
                    val title = info?.getString(MediaMetadata.METADATA_KEY_TITLE) ?: if (access) "Nothing playing" else "Tap to allow notification access"
                    Text(title, color = Color.White, fontSize = sp(0.11f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(info?.getString(MediaMetadata.METADATA_KEY_ARTIST) ?: "", color = Color.White.copy(0.7f), fontSize = sp(0.09f), maxLines = 1)
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                @Composable
                fun control(symbol: String, action: () -> Unit) =
                    Text(symbol, Modifier.clip(CircleShape).clickable(onClick = action).padding(horizontal = 16.dp, vertical = 2.dp), color = Color.White, fontSize = sp(0.17f))
                control("⏮\uFE0E") { controller?.transportControls?.skipToPrevious() }
                control(if (playing) "⏸\uFE0E" else "▶\uFE0E") {
                    controller?.transportControls?.let { if (playing) it.pause() else it.play() }
                }
                control("⏭\uFE0E") { controller?.transportControls?.skipToNext() }
            }
            Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(Color.White.copy(0.25f))) {
                Box(Modifier.fillMaxWidth(position).height(4.dp).background(Color.White))
            }
        }
    }
}
