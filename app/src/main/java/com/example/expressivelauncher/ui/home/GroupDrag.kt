package com.example.expressivelauncher.ui.home

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import kotlin.math.sqrt

/**
 * A dragged group of icons: the first one follows the finger, each next one follows the one in front of it.
 * Plain springs stepped once a frame, so a big group costs no coroutine per icon and no recomposition.
 */
class GroupTrail {
    private class Node(var x: Float, var y: Float) {
        var vx = 0f
        var vy = 0f
    }

    private val nodes = HashMap<String, Node>()

    /** Grows every step: placement reads it to pick up the new positions. */
    var frame by mutableLongStateOf(0L)
        private set

    /** 0 when the drag starts, 1 once the icons have come together. */
    var gathered by mutableFloatStateOf(0f)
        private set

    fun add(id: String, start: () -> Offset) {
        if (id !in nodes) start().let { nodes[id] = Node(it.x, it.y) }
    }

    fun position(id: String): Offset? = nodes[id]?.let { Offset(it.x, it.y) }

    fun reset() {
        nodes.clear()
        gathered = 0f
    }

    fun step(ids: List<String>, finger: Offset, gap: Float, seconds: Float) {
        val h = seconds / 4f
        repeat(4) {
            var tx = finger.x
            var ty = finger.y
            ids.forEachIndexed { i, id ->
                val n = nodes[id] ?: return@forEachIndexed
                if (i == 0 && gathered >= 1f) {
                    n.x = tx
                    n.y = ty
                } else {
                    val k = if (i == 0) 2600f else 1500f
                    val c = 2f * sqrt(k)
                    n.vx += (k * (tx - n.x) - c * n.vx) * h
                    n.vy += (k * (ty - n.y) - c * n.vy) * h
                    n.x += n.vx * h
                    n.y += n.vy * h
                }
                tx = n.x
                ty = n.y + if (i < 3) gap else 0f
            }
        }
        gathered = (gathered + seconds / 0.25f).coerceAtMost(1f)
        frame++
    }

    companion object {
        /** Icons drawn in the trail; the badge still counts all of them. */
        const val SHOWN = 14

        fun depthAlpha(depth: Int): Float = when {
            depth <= 3 -> 1f
            depth == 4 -> 0.8f
            depth == 5 -> 0.55f
            depth == 6 -> 0.3f
            depth == 7 -> 0.14f
            else -> 0f
        }
    }
}
