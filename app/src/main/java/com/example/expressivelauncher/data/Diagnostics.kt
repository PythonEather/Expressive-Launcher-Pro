package com.example.expressivelauncher.data

import android.app.Activity
import android.app.ActivityManager
import android.app.Application
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.os.Debug
import android.os.Handler
import android.os.Looper
import android.view.FrameMetrics
import android.view.Window
import java.io.File
import java.util.Date

/** Crash log, frame timing and a text report. Nothing leaves the phone. */
object Diagnostics {
    private var frames = 0
    private var slow = 0
    private var frozen = 0
    private var worstMs = 0L

    private fun crashFile(c: Context) = File(c.filesDir, "last_crash.txt")

    fun install(app: Application) {
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            runCatching {
                crashFile(app).writeText("${Date()} [${thread.name}]\n${error.stackTraceToString().take(12000)}")
            }
            previous?.uncaughtException(thread, error)
        }
        val listener = Window.OnFrameMetricsAvailableListener { _, m, _ ->
            val ms = m.getMetric(FrameMetrics.TOTAL_DURATION) / 1_000_000
            frames++
            if (ms > 32) slow++
            if (ms > 700) frozen++
            if (ms > worstMs) worstMs = ms
        }
        app.registerActivityLifecycleCallbacks(object : Application.ActivityLifecycleCallbacks {
            override fun onActivityCreated(a: Activity, s: Bundle?) {
                a.window.addOnFrameMetricsAvailableListener(listener, Handler(Looper.getMainLooper()))
            }
            override fun onActivityStarted(a: Activity) {}
            override fun onActivityResumed(a: Activity) {}
            override fun onActivityPaused(a: Activity) {}
            override fun onActivityStopped(a: Activity) {}
            override fun onActivitySaveInstanceState(a: Activity, s: Bundle) {}
            override fun onActivityDestroyed(a: Activity) {}
        })
    }

    fun clear(c: Context) {
        crashFile(c).delete()
        frames = 0; slow = 0; frozen = 0; worstMs = 0L
    }

    fun report(c: Context): String {
        val ram = ActivityManager.MemoryInfo()
        c.getSystemService(ActivityManager::class.java).getMemoryInfo(ram)
        val heap = Runtime.getRuntime()
        val version = c.packageManager.getPackageInfo(c.packageName, 0).versionName
        val crash = crashFile(c).takeIf { it.exists() }?.readText() ?: "none recorded"
        val percent = if (frames == 0) 0 else slow * 100 / frames
        return """
            |App: $version
            |Phone: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})
            |RAM free: ${ram.availMem shr 20} of ${ram.totalMem shr 20} MB, low: ${ram.lowMemory}
            |App memory (PSS): ${Debug.getPss() / 1024} MB
            |Java heap: ${(heap.totalMemory() - heap.freeMemory()) shr 20} of ${heap.maxMemory() shr 20} MB
            |Frames: $frames, slow (>32 ms): $slow ($percent%), frozen (>700 ms): $frozen, worst: $worstMs ms
            |
            |Last crash:
        """.trimMargin() + "\n" + crash
    }
}
