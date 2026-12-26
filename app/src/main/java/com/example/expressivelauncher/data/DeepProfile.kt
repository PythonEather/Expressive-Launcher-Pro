package com.example.expressivelauncher.data

import android.os.Looper
import android.os.SystemClock
import android.system.Os
import android.system.OsConstants
import java.io.File

/**
 * 30 seconds of looking at the main thread every 10 ms, plus the processor time of every thread of the app.
 * The clock starts when the Diagnostics page is left.
 */
object DeepProfile {
    private const val PACKAGE = "com.example.expressivelauncher"
    private const val SECONDS = 30

    @Volatile var running = false
        private set
    @Volatile private var result = "not run yet"

    fun start() {
        if (running || SwipeTest.running) return
        running = true
        result = "running: leave this page and use the launcher for $SECONDS s"
        Thread({
            result = runCatching { profile() }.getOrElse { "failed: ${it.javaClass.simpleName}" }
            running = false
        }, "deep-profile").start()
    }

    fun report(): String = "DEEP PROFILE: $result"

    private class Cpu(val name: String, val ticks: Long)

    private fun threads(): Map<String, Cpu> {
        val map = HashMap<String, Cpu>()
        File("/proc/self/task").listFiles()?.forEach { dir ->
            runCatching {
                val line = File(dir, "stat").readText()
                val name = line.substring(line.indexOf('(') + 1, line.lastIndexOf(')'))
                val rest = line.substring(line.lastIndexOf(')') + 2).split(' ')
                map[dir.name] = Cpu(name, rest[11].toLong() + rest[12].toLong())
            }
        }
        return map
    }

    private fun HashMap<String, Int>.add(key: String) {
        this[key] = (this[key] ?: 0) + 1
    }

    private fun short(f: StackTraceElement) = f.className.removePrefix("$PACKAGE.").substringAfter("androidx.compose.") + "." + f.methodName

    private fun profile(): String {
        var waited = 0
        while (Diagnostics.reading) {
            if (waited >= 60_000) return "not run: the Diagnostics page stayed open"
            Thread.sleep(200)
            waited += 200
        }
        val main = Looper.getMainLooper().thread
        val kinds = HashMap<String, Int>()
        val own = HashMap<String, Int>()
        val inside = HashMap<String, Int>()
        val leaves = HashMap<String, Int>()
        var looks = 0
        var idle = 0
        val before = threads()
        val start = SystemClock.uptimeMillis()
        while (SystemClock.uptimeMillis() - start < SECONDS * 1000L) {
            val stack = main.stackTrace
            val top = stack.firstOrNull()
            if (top != null) {
                looks++
                if (top.methodName == "nativePollOnce") {
                    idle++
                } else {
                    kinds.add(Diagnostics.kindOf(stack))
                    leaves.add(short(top))
                    val mine = stack.filter { it.className.startsWith(PACKAGE) }
                    mine.firstOrNull()?.let { own.add("${short(it)}:${it.lineNumber}") }
                    mine.map { short(it) }.distinct().forEach { inside.add(it) }
                }
            }
            Thread.sleep(10)
        }
        val wall = SystemClock.uptimeMillis() - start
        val after = threads()
        val hz = Os.sysconf(OsConstants._SC_CLK_TCK).coerceAtLeast(1)
        val busy = (looks - idle).coerceAtLeast(0)
        return buildString {
            appendLine("${wall / 1000} s, $looks looks, main thread busy in ${if (looks == 0) 0 else busy * 100 / looks}%")
            fun table(title: String, map: HashMap<String, Int>, n: Int) {
                if (map.isEmpty()) return
                appendLine(title)
                map.entries.sortedByDescending { it.value }.take(n).forEach {
                    appendLine("  ${it.value * 100 / busy.coerceAtLeast(1)}% ${it.key}")
                }
            }
            table("Kind of work (share of busy looks):", kinds, 8)
            table("Our function nearest the top:", own, 8)
            table("Our functions including what they call:", inside, 10)
            table("Exact function running:", leaves, 10)
            appendLine("Processor time by thread:")
            after.entries.map { (id, c) -> c.name to (c.ticks - (before[id]?.ticks ?: 0L)) * 1000 / hz }
                .sortedByDescending { it.second }.take(8).forEach { appendLine("  ${it.first}: ${it.second} ms") }
        }.trimEnd()
    }
}
