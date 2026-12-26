package com.example.expressivelauncher.ui.home

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.SystemClock
import android.provider.Settings
import android.util.Log
import android.view.GestureDetector
import android.view.MotionEvent
import android.view.View
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.expressivelauncher.data.DesktopPlugins
import com.example.expressivelauncher.data.PluginJs
import com.example.expressivelauncher.data.desktopPlugins
import org.json.JSONArray
import org.json.JSONObject

@Composable
internal fun DesktopPluginView(visible: Boolean, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val store = remember(context) { DesktopPlugins(context) }
    val plugins by desktopPlugins(store)
    Column(modifier) {
        for (plugin in plugins) if (plugin.enabled) key(plugin.id) {
            var failed by remember { mutableStateOf(false) }
            var mounted by remember { mutableStateOf(false) }
            LaunchedEffect(visible) { if (visible) mounted = true }
            if (!failed && mounted) {
                AndroidView(
                    modifier = Modifier.size(116.dp),
                    factory = { PluginCanvasView(it, plugin.script) { failed = true } },
                    update = {
                        it.interactive = plugin.interactive
                        it.visibility = if (visible) View.VISIBLE else View.INVISIBLE
                    },
                    onRelease = { it.close() },
                )
            }
        }
    }
}

/** Plugin scripts run off the UI thread. */
private val scripts: Handler by lazy { Handler(HandlerThread("plugin-js").apply { start() }.looper) }

private data class Pen(
    var fill: Int = android.graphics.Color.BLACK,
    var stroke: Int = android.graphics.Color.BLACK,
    var width: Float = 1f,
    var cap: Paint.Cap = Paint.Cap.BUTT,
    var alpha: Float = 1f,
    var size: Float = 10f,
    var weight: Int = 400,
    var align: Paint.Align = Paint.Align.LEFT,
)

private class PluginCanvasView(context: Context, script: String, private val onFailed: () -> Unit) : View(context) {
    var interactive = false
    private val main = Handler(Looper.getMainLooper())
    @Volatile private var closed = false
    private var engine: PluginJs? = null
    private var handle = 0L
    private var shown = false
    private var commands = JSONArray()
    private val tick = Runnable { send("") }
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val path = Path()
    private val box = RectF()

    private val detector = GestureDetector(context, object : GestureDetector.SimpleOnGestureListener() {
        override fun onDown(event: MotionEvent) = true

        override fun onSingleTapUp(event: MotionEvent): Boolean {
            if (width == 0 || height == 0) return false
            val x = (event.x * 240f / width).coerceIn(0f, 240f)
            val y = (event.y * 240f / height).coerceIn(0f, 240f)
            send("__emit(${now()},'launchertap',{x:$x,y:$y});", tap = true)
            performClick()
            return true
        }
    })

    init {
        importantForAccessibility = IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS
        val runtime = context.assets.open("plugin-runtime.js").bufferedReader().use { it.readText() }
        val environment = environment()
        scripts.post {
            if (closed) return@post
            try {
                engine = PluginJs()
                handle = engine!!.nativeCreate()
                check(handle != 0L)
                eval(runtime)
                eval(environment)
                eval("(function (canvas) { 'use strict';\n$script\n})(canvas);")
                main.post { send("") }
            } catch (e: Throwable) {
                Log.w("DesktopPlugin", "Script did not start", e)
                main.post { onFailed() }
            }
        }
    }

    private fun now() = SystemClock.uptimeMillis()

    private fun environment(): String {
        val dark = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        val still = Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f
        val language = JSONObject.quote(resources.configuration.locales[0].toLanguageTag())
        return "__env(${now()},$dark,$still,$language);"
    }

    /** Script thread only. */
    private fun eval(code: String): String {
        val bytes = engine?.nativeEval(handle, code.toByteArray()) ?: error("no result")
        val text = String(bytes, Charsets.UTF_8)
        check(text.startsWith("K")) { text.drop(1) }
        return text.drop(1)
    }

    private fun send(code: String, tap: Boolean = false) {
        main.removeCallbacks(tick)
        scripts.post {
            if (closed || handle == 0L) return@post
            val result = runCatching {
                if (code.isNotEmpty()) eval(code)
                JSONObject(eval("__tick(${now()});"))
            }.onFailure { Log.w("DesktopPlugin", "Script error: ${it.message}") }.getOrNull() ?: return@post
            main.post { apply(result, tap) }
        }
    }

    private fun apply(result: JSONObject, tap: Boolean) {
        if (closed) return
        result.optJSONArray("d")?.let {
            commands = it
            invalidate()
        }
        // Happ is only toggled in answer to a real tap on an interactive plugin.
        if (tap && result.optBoolean("h") && interactive && isShown && hasWindowFocus()) {
            val status = if (toggleHapp()) "sent" else "unavailable"
            send("__emit(${now()},'launcherhappresult',{status:'$status'});")
            return
        }
        val wait = result.optLong("w", -1L)
        main.removeCallbacks(tick)
        if (shown && wait >= 0) main.postDelayed(tick, wait.coerceAtLeast(16L))
    }

    fun close() {
        closed = true
        main.removeCallbacks(tick)
        scripts.post {
            if (handle != 0L) engine?.nativeClose(handle)
            handle = 0L
        }
    }

    override fun onDraw(canvas: Canvas) {
        val saved = canvas.save()
        canvas.scale(width / 240f, height / 240f)
        var pen = Pen()
        val pens = ArrayList<Pair<Pen, Int>>()
        path.reset()
        runCatching {
            for (i in 0 until commands.length()) {
                val c = commands.getJSONArray(i)
                fun n(k: Int) = c.optDouble(k, 0.0).toFloat()
                when (c.getString(0)) {
                    "sv" -> pens.add(pen.copy() to canvas.save())
                    "rs" -> pens.removeLastOrNull()?.let { (old, count) -> pen = old; canvas.restoreToCount(count) }
                    "tr" -> canvas.translate(n(1), n(2))
                    "sc" -> canvas.scale(n(1), n(2))
                    "ro" -> canvas.rotate(n(1))
                    "bp" -> path.reset()
                    "cp" -> path.close()
                    "fl" -> canvas.drawPath(path, fillPaint(pen))
                    "st" -> canvas.drawPath(path, strokePaint(pen))
                    "mt" -> path.moveTo(n(1), n(2))
                    "lt" -> if (path.isEmpty) path.moveTo(n(1), n(2)) else path.lineTo(n(1), n(2))
                    "qt" -> path.quadTo(n(1), n(2), n(3), n(4))
                    "bt" -> path.cubicTo(n(1), n(2), n(3), n(4), n(5), n(6))
                    "arc" -> {
                        box.set(n(1) - n(3), n(2) - n(3), n(1) + n(3), n(2) + n(3))
                        if (kotlin.math.abs(n(5)) >= 359.9f) path.addOval(box, Path.Direction.CW)
                        else path.arcTo(box, n(4), n(5), false)
                    }
                    "rc" -> path.addRect(n(1), n(2), n(1) + n(3), n(2) + n(4), Path.Direction.CW)
                    "rr" -> {
                        box.set(n(1), n(2), n(1) + n(3), n(2) + n(4))
                        path.addRoundRect(box, n(5), n(5), Path.Direction.CW)
                    }
                    "fr" -> canvas.drawRect(n(1), n(2), n(1) + n(3), n(2) + n(4), fillPaint(pen))
                    "sr" -> canvas.drawRect(n(1), n(2), n(1) + n(3), n(2) + n(4), strokePaint(pen))
                    "tx" -> {
                        val text = c.getString(1)
                        val p = fillPaint(pen)
                        val wide = p.measureText(text)
                        if (n(4) > 0f && wide > n(4)) p.textScaleX = n(4) / wide
                        canvas.drawText(text, n(2), n(3), p)
                    }
                    "p" -> when (c.getString(1)) {
                        "fillStyle" -> pen.fill = c.getLong(2).toInt()
                        "strokeStyle" -> pen.stroke = c.getLong(2).toInt()
                        "lineWidth" -> pen.width = n(2)
                        "globalAlpha" -> pen.alpha = n(2).coerceIn(0f, 1f)
                        "lineCap" -> pen.cap = when (c.getString(2)) {
                            "round" -> Paint.Cap.ROUND
                            "square" -> Paint.Cap.SQUARE
                            else -> Paint.Cap.BUTT
                        }
                        "font" -> { pen.size = n(2); pen.weight = c.optInt(3, 400) }
                        "textAlign" -> pen.align = when (c.getString(2)) {
                            "center" -> Paint.Align.CENTER
                            "right", "end" -> Paint.Align.RIGHT
                            else -> Paint.Align.LEFT
                        }
                    }
                }
            }
        }.onFailure { Log.w("DesktopPlugin", "Bad drawing command", it) }
        canvas.restoreToCount(saved)
    }

    private fun fillPaint(pen: Pen): Paint = paint.apply {
        style = Paint.Style.FILL
        color = pen.fill
        alpha = (android.graphics.Color.alpha(pen.fill) * pen.alpha).toInt()
        textSize = pen.size
        textScaleX = 1f
        textAlign = pen.align
        typeface = if (Build.VERSION.SDK_INT >= 28) Typeface.create(Typeface.SANS_SERIF, pen.weight.coerceIn(1, 1000), false)
        else Typeface.create(Typeface.SANS_SERIF, if (pen.weight >= 600) Typeface.BOLD else Typeface.NORMAL)
    }

    private fun strokePaint(pen: Pen): Paint = paint.apply {
        style = Paint.Style.STROKE
        color = pen.stroke
        alpha = (android.graphics.Color.alpha(pen.stroke) * pen.alpha).toInt()
        strokeWidth = pen.width
        strokeCap = pen.cap
    }

    override fun dispatchTouchEvent(event: MotionEvent) = interactive && detector.onTouchEvent(event)

    private fun toggleHapp(): Boolean {
        val intent = Intent(Intent.ACTION_VIEW, Uri.parse("happ://toggle_without_ui")).setPackage("com.happproxy")
        return try {
            context.startActivity(intent)
            true
        } catch (_: ActivityNotFoundException) {
            false
        } catch (_: SecurityException) {
            false
        }
    }

    override fun performClick(): Boolean {
        super.performClick()
        return true
    }

    override fun onVisibilityAggregated(isVisible: Boolean) {
        super.onVisibilityAggregated(isVisible)
        shown = isVisible
        val event = "__emit(${now()},'launchervisibilitychange',{visible:$isVisible});"
        send(if (isVisible) environment() + event else event)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        send(environment())
    }
}
