package com.example.expressivelauncher.ui.home

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

internal const val EFFECT_SOLID = 0
internal const val EFFECT_BLEND = 1
internal const val EFFECT_GLASS = 2
internal const val EFFECT_OUTLINE = 3
internal const val EFFECT_OVERLAP = 4
internal const val EFFECT_GRADIENT = 5
internal const val EFFECT_NEON = 6

internal val EffectNames = listOf("Solid", "Blend", "Glass", "Outline", "Overlap", "Gradient", "Neon")
internal val AlertNames = listOf("List", "Stack", "Number")
internal val WakeNames = listOf("Rise", "Zoom", "Fade")

internal const val WAKE_RISE = 0
internal const val WAKE_ZOOM = 1
internal const val WAKE_FADE = 2

/** One saved Hyper lock screen. Sizes are fractions of the screen, so previews match the real thing. */
internal data class HyperLockStyle(
    val font: Int = 1,
    /** One of the LAYOUT_ values. */
    val layout: Int = 0,
    val effect: Int = EFFECT_SOLID,
    val alpha: Float = 0.95f,
    val hourColor: Int = -1,
    val minuteColor: Int = -1,
    val width: Float = 0.6f,
    val height: Float = 0.34f,
    val top: Float = 0.15f,
    /** A line under the clock. Magazine layouts use it as their headline. */
    val signature: String = "",
    /** 0 list, 1 stack, 2 number. */
    val alerts: Int = 1,
    /** Empty for the current lock wallpaper, "preset:NAME" or "file:NAME". */
    val wall: String = "",
    val zoom: Float = 1f,
    val panX: Float = 0f,
    val panY: Float = 0f,
    /** Extra boldness of the digits, 0..1. */
    val weight: Float = 0f,
    val dateStyle: Int = 0,
    val wake: Int = WAKE_RISE,
    /** The picture's subject covers the clock. */
    val depth: Boolean = false,
    /** How far the background search spreads for depth, 0..1. */
    val reach: Float = 0.4f,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("f", font).put("l", layout).put("e", effect).put("a", alpha.toDouble())
        .put("hc", hourColor).put("mc", minuteColor)
        .put("w", width.toDouble()).put("h", height.toDouble()).put("t", top.toDouble())
        .put("s", signature).put("n", alerts).put("p", wall)
        .put("z", zoom.toDouble()).put("x", panX.toDouble()).put("y", panY.toDouble())
        .put("b", weight.toDouble()).put("d", dateStyle).put("k", wake)
        .put("q", depth).put("r", reach.toDouble())

    companion object {
        fun from(o: JSONObject) = HyperLockStyle(
            o.optInt("f", 1), o.optInt("l", 0), o.optInt("e", 0), o.optDouble("a", 0.95).toFloat(),
            o.optInt("hc", -1), o.optInt("mc", -1),
            o.optDouble("w", 0.6).toFloat(), o.optDouble("h", 0.34).toFloat(), o.optDouble("t", 0.15).toFloat(),
            o.optString("s", ""), o.optInt("n", 1), o.optString("p", ""),
            o.optDouble("z", 1.0).toFloat(), o.optDouble("x", 0.0).toFloat(), o.optDouble("y", 0.0).toFloat(),
            o.optDouble("b", 0.0).toFloat(), o.optInt("d", 0), o.optInt("k", WAKE_RISE),
            o.optBoolean("q", false), o.optDouble("r", 0.4).toFloat(),
        )
    }
}

internal object HyperLockStore {
    private fun prefs(c: Context) = c.getSharedPreferences("hyper_lock", Context.MODE_PRIVATE)

    fun load(c: Context): Pair<List<HyperLockStyle>, Int> {
        val saved = runCatching {
            val array = JSONArray(prefs(c).getString("sets", "[]"))
            List(array.length()) { HyperLockStyle.from(array.getJSONObject(it)) }
        }.getOrDefault(emptyList())
        val sets = saved.ifEmpty { listOf(HyperLockStyle()) }
        return sets to prefs(c).getInt("active", 0).coerceIn(0, sets.lastIndex)
    }

    fun save(c: Context, sets: List<HyperLockStyle>, active: Int) {
        val array = JSONArray()
        sets.forEach { array.put(it.toJson()) }
        prefs(c).edit().putString("sets", array.toString()).putInt("active", active).apply()
        // Photos that no saved screen uses any more
        val used = sets.map { it.wall.removePrefix("file:") }.toSet()
        c.filesDir.listFiles()?.filter { it.name.startsWith("hyper_lock_") && it.name !in used }?.forEach { it.delete() }
    }
}
