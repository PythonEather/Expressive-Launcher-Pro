package com.example.expressivelauncher.data

import android.app.Activity
import android.app.ActivityManager
import android.app.Application
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.Debug
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.view.FrameMetrics
import android.view.Window
import java.io.File
import java.util.Date

/**
 * Crash log, frame timing and lag causes. Nothing leaves the phone.
 *
 * Two recorders, both measurements: the stage of each slow frame that took the time, and the stack of the UI thread
 * caught while it was stuck. The report only says what one of them saw.
 */
object Diagnostics {
    private const val PACKAGE = "com.example.expressivelauncher"
    private const val STUCK_MS = 28L
    private const val LONG_JOB_MS = 50L
    private val HASHES = Regex("\\{[0-9a-f]+\\}|@[0-9a-f]+")

    private val STAGES = intArrayOf(
        FrameMetrics.UNKNOWN_DELAY_DURATION, FrameMetrics.INPUT_HANDLING_DURATION, FrameMetrics.ANIMATION_DURATION,
        FrameMetrics.LAYOUT_MEASURE_DURATION, FrameMetrics.DRAW_DURATION, FrameMetrics.SYNC_DURATION,
        FrameMetrics.COMMAND_ISSUE_DURATION, FrameMetrics.SWAP_BUFFERS_DURATION,
    )
    private val STAGE_NAMES = arrayOf(
        "waiting before the frame could start", "handling touch", "rebuilding UI and animations",
        "measuring and laying out", "recording what to draw", "syncing with the render thread",
        "sending draw commands to the GPU", "swapping buffers",
    )

    private class Screen {
        var frames = 0
        var slow = 0
        var slowNs = 0L
        val stages = LongArray(8)
        /** How many frames took 0, 1, 2 ... ms; the last bucket holds everything longer. */
        val times = IntArray(201)

        fun percentile(p: Int): Int {
            var left = (frames - 1) * p / 100
            for (i in times.indices) {
                left -= times[i]
                if (left < 0) return i
            }
            return times.size - 1
        }
    }

    private class Catch {
        var count = 0
        var longest = 0L
        val screens = HashSet<String>()
    }

    private var frames = 0
    private var slow = 0
    private var frozen = 0
    private var worstMs = 0L
    private val screens = HashMap<String, Screen>()
    private val catches = HashMap<String, Catch>()
    /** UI thread jobs that took [LONG_JOB_MS] or more: name to (count, total ms). Main thread only. */
    private val jobs = HashMap<String, LongArray>()
    private var job: String? = null
    /** How often a part of the UI ran its code again. Main thread only. */
    private val rebuilt = HashMap<String, Int>()
    private var gcCount = 0L
    private var gcMs = 0L

    /** Set by the app drawer while it is open. */
    @Volatile var drawer: String? = null
    /** Settings lives in MainActivity, so it needs its own flag to not be counted as the home screen. */
    @Volatile var settingsOpen = false
    /** True while the report itself is on screen, so it does not measure itself. */
    @Volatile var reading = false
    @Volatile private var themeUntil = 0L
    @Volatile private var activity = "MainActivity"
    @Volatile private var began = 0L
    /** One refresh of the screen: 16.7 ms at 60 Hz. A frame that takes longer counts as slow. */
    @Volatile private var budgetNs = 16_666_667L
    private var resumed = 0
    private var finding = true

    private val watcher by lazy { Handler(HandlerThread("lag-watch").apply { start() }.looper) }

    private val sample = object : Runnable {
        override fun run() {
            val took = SystemClock.uptimeMillis() - began
            record(Looper.getMainLooper().thread.stackTrace, took)
            if (took < 2000) watcher.postDelayed(this, STUCK_MS * 2)
        }
    }

    private fun crashFile(c: Context) = File(c.filesDir, "last_crash.txt")
    private fun prefs(c: Context) = c.getSharedPreferences("diagnostics", Context.MODE_PRIVATE)

    fun isFinding(c: Context) = prefs(c).getBoolean("find", true)

    fun setFinding(c: Context, on: Boolean) {
        prefs(c).edit().putBoolean("find", on).apply()
        finding = on
        watch()
    }

    fun composed(part: String) {
        rebuilt[part] = (rebuilt[part] ?: 0) + 1
    }

    fun themeSwitched() {
        themeUntil = SystemClock.uptimeMillis() + 1500
    }

    private fun screen(): String = when {
        SystemClock.uptimeMillis() < themeUntil -> "Theme switch"
        activity == "LockScreenActivity" -> "Lock screen"
        activity == "MainActivity" && settingsOpen -> "Settings"
        activity == "MainActivity" -> drawer ?: "Home screen"
        else -> activity.removeSuffix("Activity")
    }

    private fun watch() {
        if (!finding) {
            Looper.getMainLooper().setMessageLogging(null)
            watcher.removeCallbacks(sample)
            return
        }
        Looper.getMainLooper().setMessageLogging { line ->
            watcher.removeCallbacks(sample)
            val now = SystemClock.uptimeMillis()
            if (line.startsWith(">")) {
                job = null
                if (resumed > 0 && !reading) {
                    began = now
                    job = line
                    watcher.postDelayed(sample, STUCK_MS)
                }
            } else {
                job?.let { if (now - began >= LONG_JOB_MS) longJob(it, now - began) }
                job = null
            }
        }
    }

    private fun longJob(line: String, took: Long) {
        val name = line.substringAfter("Dispatching to ").replace(HASHES, "").replace("$PACKAGE.", "").take(220)
        if (jobs.size >= 100 && name !in jobs) return
        jobs.getOrPut(name) { LongArray(2) }.let { it[0]++; it[1] += took }
    }

    private fun record(stack: Array<StackTraceElement>, took: Long) {
        val top = stack.firstOrNull() ?: return
        if (top.methodName == "nativePollOnce") return
        if (stack.any { it.className.startsWith("$PACKAGE.data.Diagnostics") }) return
        val own = stack.firstOrNull { it.className.startsWith(PACKAGE) }
        val kind = kindOf(stack)
        val key = if (own != null) {
            "${own.className.removePrefix("$PACKAGE.")}.${own.methodName} (${own.fileName}:${own.lineNumber}), $kind"
        } else {
            "$kind, in Android or a library: ${top.className.substringAfterLast('.')}.${top.methodName}"
        }
        synchronized(catches) {
            if (catches.size >= 200 && key !in catches) return
            catches.getOrPut(key) { Catch() }.apply {
                count++
                longest = maxOf(longest, took)
                screens.add(screen())
            }
        }
    }

    internal fun kindOf(stack: Array<StackTraceElement>): String {
        fun has(vararg parts: String) = stack.any { frame -> parts.any { it in "${frame.className}.${frame.methodName}" } }
        return when {
            has("BinderProxy.transact") -> "waiting for Android or another app"
            has("BitmapFactory", "ImageDecoder") -> "decoding an image"
            has("FileInputStream", "FileOutputStream", "libcore.io", "SharedPreferencesImpl", "SQLite") -> "reading or writing storage"
            has("Unsafe.park", "Object.wait") -> "waiting for another thread"
            has("android.text.", "androidx.compose.ui.text") -> "laying out text"
            has("androidx.compose.foundation.lazy") -> "building list rows"
            has("Composer", "Recomposer") -> "rebuilding UI"
            else -> "running code"
        }
    }

    private fun gc(name: String) = Debug.getRuntimeStat(name)?.toLongOrNull() ?: 0L

    fun install(app: Application) {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                crashFile(app).writeText("${Date()} [${thread.name}]\n${error.stackTraceToString().take(12000)}")
            }
            previous?.uncaughtException(thread, error)
        }
        gcCount = gc("art.gc.blocking-gc-count")
        gcMs = gc("art.gc.blocking-gc-time")
        finding = isFinding(app)
        watch()
        val listener = Window.OnFrameMetricsAvailableListener { _, m, _ ->
            if (reading) return@OnFrameMetricsAvailableListener
            // Test frames are kept apart: they would mix the variants into the normal numbers
            if (SwipeTest.running) {
                SwipeTest.frame(m, STAGES, budgetNs)
                return@OnFrameMetricsAvailableListener
            }
            val ns = m.getMetric(FrameMetrics.TOTAL_DURATION)
            val ms = ns / 1_000_000
            val here = screens.getOrPut(screen()) { Screen() }
            frames++
            here.frames++
            here.times[ms.coerceIn(0L, 200L).toInt()]++
            if (ns > budgetNs) {
                slow++
                here.slow++
                here.slowNs += ns
                for (i in STAGES.indices) here.stages[i] += m.getMetric(STAGES[i])
            }
            if (ms > 700) frozen++
            if (ms > worstMs) worstMs = ms
        }
        app.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityCreated(a: Activity, s: Bundle?) {
                a.window.addOnFrameMetricsAvailableListener(listener, Handler(Looper.getMainLooper()))
            }
            override fun onActivityStarted(a: Activity) {}
            override fun onActivityResumed(a: Activity) {
                resumed++
                activity = a.javaClass.simpleName
                @Suppress("DEPRECATION")
                val hz = a.windowManager.defaultDisplay.refreshRate
                if (hz > 1f) budgetNs = (1_000_000_000L / hz).toLong()
            }
            override fun onActivityPaused(a: Activity) {
                resumed = (resumed - 1).coerceAtLeast(0)
            }
            override fun onActivityStopped(a: Activity) {}
            override fun onActivitySaveInstanceState(a: Activity, s: Bundle) {}
            override fun onActivityDestroyed(a: Activity) {}
        })
    }

    fun clear(c: Context) {
        crashFile(c).delete()
        frames = 0; slow = 0; frozen = 0; worstMs = 0L
        screens.clear()
        synchronized(catches) { catches.clear() }
        jobs.clear()
        rebuilt.clear()
        gcCount = gc("art.gc.blocking-gc-count")
        gcMs = gc("art.gc.blocking-gc-time")
    }

    private fun causes(): String = buildString {
        appendLine("WHERE IT LAGGED (measured)")
        val bad = screens.entries.filter { it.value.slow > 0 }.sortedByDescending { it.value.slow }.take(4)
        if (bad.isEmpty()) appendLine("No slow frames yet. Make it lag, then press Refresh.")
        for ((name, s) in bad) {
            appendLine("- $name: ${s.slow} of ${s.frames} frames slow; median ${s.percentile(50)} ms, 95th ${s.percentile(95)} ms")
            appendLine("  Average slow frame ${s.slowNs / s.slow / 1_000_000} ms, of which:")
            s.stages.indices.sortedByDescending { s.stages[it] }.forEach {
                val tenths = s.stages[it] / s.slow / 100_000
                if (tenths > 0) appendLine("    ${tenths / 10}.${tenths % 10} ms ${STAGE_NAMES[it]}")
            }
        }
        appendLine()
        appendLine("WHAT WAS RUNNING WHEN THE UI STUCK (caught live)")
        val found = synchronized(catches) {
            catches.entries.sortedByDescending { it.value.count }.take(8).map { (key, c) ->
                "- $key\n  caught ${c.count}x, stuck up to at least ${c.longest} ms, on: ${c.screens.joinToString()}"
            }
        }
        when {
            !finding -> appendLine("Off. Turn on \"Find causes\".")
            found.isEmpty() -> appendLine("Nothing: the UI thread was not caught stuck for $STUCK_MS ms or more.")
            else -> found.forEach { appendLine(it) }
        }
        if (jobs.isNotEmpty()) {
            appendLine()
            appendLine("SLOWEST UI THREAD JOBS ($LONG_JOB_MS ms or more)")
            jobs.entries.sortedByDescending { it.value[1] }.take(6).forEach { (name, v) ->
                appendLine("- $name")
                appendLine("  ${v[0]}x, ${v[1]} ms in total")
            }
        }
        appendLine("Note: the app shrinker merges code, so a name can be borrowed. Check it against the release's mapping file.")
        if (rebuilt.isNotEmpty()) {
            appendLine()
            appendLine("HOW OFTEN PARTS WERE REBUILT (since start or Clear)")
            rebuilt.entries.sortedByDescending { it.value }.forEach { appendLine("- ${it.key}: ${it.value}x") }
        }
        val pauses = gc("art.gc.blocking-gc-count") - gcCount
        appendLine()
        append("Memory cleanup that blocked the app: $pauses times, ${gc("art.gc.blocking-gc-time") - gcMs} ms")
    }

    fun report(c: Context): String {
        val ram = ActivityManager.MemoryInfo()
        c.getSystemService(ActivityManager::class.java).getMemoryInfo(ram)
        val power = c.getSystemService(PowerManager::class.java)
        val heat = if (Build.VERSION.SDK_INT >= 29) power.currentThermalStatus.toString() else "not available"
        val heap = Runtime.getRuntime()
        val info = c.packageManager.getPackageInfo(c.packageName, 0)
        val version = info.versionName
        val hours = (System.currentTimeMillis() - info.lastUpdateTime) / 3_600_000
        val crash = crashFile(c).takeIf { it.exists() }?.readText() ?: "none recorded"
        val percent = if (frames == 0) 0 else slow * 100 / frames
        val head = """
            |App: $version, installed or updated $hours h ago
            |Phone: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})
            |RAM free: ${ram.availMem shr 20} of ${ram.totalMem shr 20} MB, low: ${ram.lowMemory}
            |App memory (PSS): ${Debug.getPss() / 1024} MB
            |Java heap: ${(heap.totalMemory() - heap.freeMemory()) shr 20} of ${heap.maxMemory() shr 20} MB
            |Power saver: ${power.isPowerSaveMode}, heat level (0 is normal): $heat
            |Frames: $frames, slow (over ${String.format(java.util.Locale.US, "%.1f", budgetNs / 1e6)} ms): $slow ($percent%), frozen (>700 ms): $frozen, worst: $worstMs ms
        """.trimMargin()
        return head + "\n" + CompileStatus.line + "\n" + com.example.expressivelauncher.ui.components.GpuBlur.report() + "\n" + com.example.expressivelauncher.ui.components.VideoBlurPipe.report() + "\n\n" + SwipeTest.report() + "\n\n" + DeepProfile.report() +
            "\n\n" + causes() + "\n\nLast crash:\n" + crash
    }
}
