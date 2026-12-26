package com.example.expressivelauncher.data

import android.view.FrameMetrics
import androidx.compose.animation.core.tween
import androidx.compose.foundation.pager.PagerState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import java.util.Locale

/**
 * A/B test on the phone itself: swipes between two home pages and changes one thing at a time, so a suspect is judged by
 * its numbers. Round 0 is a warm-up and is not recorded; the order of the variants rotates from round to round.
 * The switches only differ from normal while a run is on.
 */
object SwipeTest {
    var pageLayer by mutableStateOf(false)
        private set
    var textShadows by mutableStateOf(true)
        private set
    var dockGlow by mutableStateOf(true)
        private set
    var armed by mutableStateOf(false)
        private set
    @Volatile var running = false
        private set

    private const val ROUNDS = 3
    private const val PAIRS = 3
    private val NAMES = arrayOf("A as it is now", "B page layer back", "C text shadows off", "D dock glow off")
    private val SHORT = arrayOf("wait", "touch", "anim", "layout", "record", "sync", "commands", "swap")

    private class Frame(val round: Int, val total: Long, val stages: LongArray)

    private val data = Array(4) { ArrayList<Frame>() }
    private var variant = -1
    private var round = 0
    private var budget = 16_666_667L
    private var status = "not run yet"

    fun arm() {
        armed = true
        status = "waiting for the home screen"
    }

    /** Called on the main thread for every frame while a run is on. */
    fun frame(m: FrameMetrics, stages: IntArray, budgetNs: Long) {
        val v = variant
        if (v < 0) return
        budget = budgetNs
        data[v].add(Frame(round, m.getMetric(FrameMetrics.TOTAL_DURATION), LongArray(stages.size) { m.getMetric(stages[it]) }))
    }

    private fun apply(v: Int) {
        pageLayer = v == 1
        textShadows = v != 2
        dockGlow = v != 3
    }

    suspend fun run(pager: PagerState, ready: () -> Boolean) {
        armed = false
        var waited = 0
        while (!ready()) {
            if (waited >= 30_000) {
                status = "not run: the home screen was not opened within 30 s"
                return
            }
            delay(300)
            waited += 300
        }
        if (pager.pageCount < 2) {
            status = "not run: it needs at least two home pages"
            return
        }
        data.forEach { it.clear() }
        running = true
        status = "stopped before the end"
        try {
            delay(1500)
            val home = pager.currentPage
            val other = if (home + 1 < pager.pageCount) home + 1 else home - 1
            for (r in 0..ROUNDS) {
                for (i in 0 until 4) {
                    val v = (i + r) % 4
                    apply(v)
                    delay(800)
                    if (!ready()) return
                    round = r
                    variant = if (r == 0) -1 else v
                    repeat(PAIRS) {
                        pager.animateScrollToPage(other, animationSpec = tween(450))
                        delay(120)
                        pager.animateScrollToPage(home, animationSpec = tween(450))
                        delay(120)
                    }
                    delay(300)
                    variant = -1
                }
            }
            status = "finished"
        } catch (e: CancellationException) {
            currentCoroutineContext().ensureActive()
            status = "stopped: the screen was touched during the run"
        } finally {
            variant = -1
            apply(0)
            running = false
        }
    }

    private fun ms(ns: Long) = String.format(Locale.US, "%.1f", ns / 1e6)

    private fun percentile(values: List<Long>, p: Int): Long =
        if (values.isEmpty()) 0L else values.sorted()[(values.size - 1) * p / 100]

    fun report(): String = buildString {
        appendLine("SWIPE TEST: $status")
        if (data[0].isEmpty()) return@buildString
        val perRound = Array(4) { v ->
            (1..ROUNDS).mapNotNull { r ->
                val t = data[v].filter { it.round == r }.map { it.total }
                if (t.isEmpty()) null else percentile(t, 50)
            }
        }
        for (v in 0 until 4) {
            val list = data[v]
            if (list.isEmpty()) continue
            val totals = list.map { it.total }
            val slow = totals.count { it > budget } * 100 / totals.size
            appendLine("${NAMES[v]}: ${list.size} frames, slow $slow%, median ${ms(percentile(totals, 50))} ms, 95th ${ms(percentile(totals, 95))} ms, worst ${ms(totals.maxOrNull() ?: 0L)} ms")
            appendLine("  median of each round: ${perRound[v].joinToString(" / ") { ms(it) }}")
            appendLine("  average ms: " + SHORT.indices.joinToString(", ") { s -> "${SHORT[s]} ${ms(list.sumOf { it.stages[s] } / list.size)}" })
            if (v > 0 && perRound[v].isNotEmpty() && perRound[0].isNotEmpty()) {
                val verdict = when {
                    perRound[v].maxOf { it } < perRound[0].minOf { it } -> "faster than A in every round"
                    perRound[v].minOf { it } > perRound[0].maxOf { it } -> "slower than A in every round"
                    else -> "no clear difference from A"
                }
                appendLine("  $verdict")
            }
        }
        append("Note: C changes nothing on a light wallpaper, and D nothing if the dock has no glow.")
    }
}
