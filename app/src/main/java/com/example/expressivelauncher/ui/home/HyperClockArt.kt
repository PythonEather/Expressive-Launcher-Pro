package com.example.expressivelauncher.ui.home

import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface

/* Every clock variant of the Hyper lock screen, as shapes and labels. Drawing and effects live in HyperLockFace. */

internal const val LAYOUT_STACKED = 0
internal const val LAYOUT_LINE = 1
internal const val LAYOUT_TALL = 2
internal const val LAYOUT_TALL_STACKED = 3
internal const val LAYOUT_SMALL = 4
internal const val LAYOUT_CORNER = 5
internal const val LAYOUT_OUTLINE_DUO = 6
internal const val LAYOUT_OFFSET = 7
internal const val LAYOUT_STAGGER = 8
internal const val LAYOUT_DUET = 9
internal const val LAYOUT_HANZI = 10
internal const val LAYOUT_HEADLINE = 11
internal const val LAYOUT_COVER = 12
internal const val LAYOUT_BLOCK = 13
internal const val LAYOUT_INFO = 14
internal const val LAYOUT_DOODLE = 15

internal val LayoutNames = listOf(
    "Stacked", "One line", "Tall", "Tall stack", "Small", "Corner", "Duo outline", "Offset",
    "Stagger", "Duet", "Hanzi", "Headline", "Cover", "Block", "Info", "Doodle",
)

internal val LayoutGroups: List<Pair<String, List<Int>>> = listOf(
    "Classic" to listOf(LAYOUT_STACKED, LAYOUT_LINE, LAYOUT_TALL, LAYOUT_TALL_STACKED, LAYOUT_SMALL),
    "Duo" to listOf(LAYOUT_OUTLINE_DUO, LAYOUT_OFFSET, LAYOUT_CORNER),
    "Eastern aesthetics" to listOf(LAYOUT_STAGGER, LAYOUT_DUET, LAYOUT_HANZI),
    "Magazine" to listOf(LAYOUT_HEADLINE, LAYOUT_COVER, LAYOUT_BLOCK),
    "Info and doodle" to listOf(LAYOUT_INFO, LAYOUT_DOODLE),
)

/** What the clock shows. [hours] and [minutes] are always two characters. */
internal data class ClockTime(
    val hours: String,
    val minutes: String,
    val date: String,
    val weekday: String,
    val month: String,
    val day: String,
    val battery: Int,
)

internal class ClockShape(val path: Path, val area: RectF, val color: Int, val outline: Boolean = false)

internal class ClockLabel(
    val text: String,
    val x: Float,
    val y: Float,
    val size: Float,
    val align: Paint.Align,
    val face: Typeface,
    val color: Int = -1,
    val alpha: Float = 1f,
    val spacing: Float = 0f,
)

internal class ClockArt(val shapes: List<ClockShape>, val labels: List<ClockLabel>)

internal val HyperClockFonts: List<Typeface> by lazy {
    fun face(family: String, style: Int = Typeface.NORMAL) = Typeface.create(family, style)
    listOf(
        face("sans-serif-light"),
        face("sans-serif-condensed", Typeface.BOLD),
        face("sans-serif-black"),
        face("serif", Typeface.BOLD),
        face("sans-serif-thin"),
        face("monospace", Typeface.BOLD),
        face("sans-serif-condensed-light"),
        face("serif"),
        face("casual"),
        face("cursive", Typeface.BOLD),
        face("serif-monospace"),
        face("sans-serif-smallcaps"),
    )
}

/** [text] stretched to fill [box]. The scale comes from zeros, so a "1" is not pulled wide. */
internal fun hyperDigits(text: String, face: Typeface, box: RectF): Path {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = face; textSize = 200f }
    val zeros = text.map { if (it.isDigit()) '0' else it }.joinToString("")
    val reference = RectF()
    Path().also { paint.getTextPath(zeros, 0, zeros.length, 0f, 0f, it) }.computeBounds(reference, true)
    val path = Path()
    paint.getTextPath(text, 0, text.length, 0f, 0f, path)
    val own = RectF()
    path.computeBounds(own, true)
    path.transform(
        Matrix().apply {
            postTranslate(-own.centerX(), -reference.centerY())
            postScale(box.width() / reference.width().coerceAtLeast(1f), box.height() / reference.height().coerceAtLeast(1f))
            postTranslate(box.centerX(), box.centerY())
        },
    )
    return path
}

/** Words pulled to exactly fill [box]. */
private fun stretched(text: String, face: Typeface, box: RectF): Path = fitted(text, face, box, keepShape = false)

/** Text inside [box]; with [keepShape] it is scaled evenly and centred. */
private fun fitted(text: String, face: Typeface, box: RectF, keepShape: Boolean = true): Path {
    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = face; textSize = 200f }
    val path = Path()
    paint.getTextPath(text, 0, text.length, 0f, 0f, path)
    val own = RectF()
    path.computeBounds(own, true)
    if (own.width() <= 0f || own.height() <= 0f) return path
    var sx = box.width() / own.width()
    var sy = box.height() / own.height()
    if (keepShape) {
        sx = minOf(sx, sy)
        sy = sx
    }
    path.transform(
        Matrix().apply {
            postTranslate(-own.centerX(), -own.centerY())
            postScale(sx, sy)
            postTranslate(box.centerX(), box.centerY())
        },
    )
    return path
}

private fun bolder(path: Path, amount: Float): Path {
    if (amount < 0.5f) return path
    val ring = Path()
    Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = amount
        strokeJoin = Paint.Join.ROUND
        strokeCap = Paint.Cap.ROUND
    }.getFillPath(path, ring)
    ring.op(path, Path.Op.UNION)
    return ring
}

private fun tall(text: String, box: RectF, weight: Float): Path {
    val path = tallClockPath(text, box.width(), box.height(), 1.05f, 0.85f + weight * 0.95f, 0.8f)
    path.offset(box.left, box.top)
    return path
}

private val HanDigits = listOf("零", "一", "二", "三", "四", "五", "六", "七", "八", "九")

/** 0..59 in Chinese numerals. */
internal fun hanNumber(n: Int): String = when {
    n < 10 -> HanDigits[n.coerceAtLeast(0)]
    n < 20 -> "十" + if (n % 10 == 0) "" else HanDigits[n % 10]
    else -> HanDigits[(n / 10) % 10] + "十" + if (n % 10 == 0) "" else HanDigits[n % 10]
}

internal fun layoutHeight(layout: Int): Float = when (layout) {
    LAYOUT_LINE -> 0.42f
    LAYOUT_TALL -> 0.72f
    LAYOUT_TALL_STACKED -> 1.08f
    LAYOUT_SMALL -> 0.17f
    LAYOUT_CORNER -> 0.36f
    LAYOUT_STAGGER -> 1.1f
    LAYOUT_DUET -> 0.62f
    LAYOUT_HANZI -> 1.1f
    LAYOUT_HEADLINE -> 0.12f
    LAYOUT_COVER -> 0.5f
    LAYOUT_BLOCK -> 0.8f
    LAYOUT_INFO -> 0.6f
    LAYOUT_DOODLE -> 0.95f
    else -> 1f
}

internal fun hyperClockBox(style: HyperLockStyle, width: Float, height: Float): RectF {
    val w = width * style.width
    val h = height * style.height * layoutHeight(style.layout)
    val top = height * style.top
    return RectF((width - w) / 2f, top, (width + w) / 2f, minOf(top + h, maxOf(height * 0.86f, top + h * 0.5f)))
}

/** The headline of the magazine layouts, at most two lines. */
private fun headline(style: HyperLockStyle, time: ClockTime): List<String> {
    val words = style.signature.ifBlank { time.weekday }.trim().split(Regex("\\s+"))
    if (words.size < 2) return words
    val half = (words.size + 1) / 2
    return listOf(words.take(half).joinToString(" "), words.drop(half).joinToString(" "))
}

private val DoodleWords = listOf(
    "HELLO", "GOOD LUCK", "好运", "SMILE", "DREAM BIG", "大吉", "TICK TOCK", "平安", "LUCKY DAY", "喜乐",
    "STAY CHILL", "加油", "NICE ONE", "顺利", "WOW", "开心",
)

/**
 * The variant [style] asks for, laid into [box] on a screen [width] by [height]. Where the date goes is
 * decided by [dateSpot].
 */
internal fun buildClockArt(style: HyperLockStyle, time: ClockTime, box: RectF, width: Float, height: Float): ClockArt {
    val face = HyperClockFonts[style.font.coerceIn(0, HyperClockFonts.lastIndex)]
    val hc = style.hourColor
    val mc = style.minuteColor
    val shapes = ArrayList<ClockShape>()
    val labels = ArrayList<ClockLabel>()
    val bw = box.width()
    val bh = box.height()
    val extra = style.weight.coerceIn(0f, 1f) * minOf(width * 0.022f, bh * 0.05f)
    val h24 = time.hours
    val short = h24.trimStart('0').ifEmpty { "0" }
    val line = "$short:${time.minutes}"
    val medium = Typeface.create("sans-serif-medium", Typeface.NORMAL)

    fun add(path: Path, area: RectF, color: Int, outline: Boolean = false, bold: Float = extra) {
        shapes += ClockShape(bolder(path, bold), area, color, outline)
    }
    fun digits(text: String, area: RectF, color: Int, outline: Boolean = false) =
        add(hyperDigits(text, face, area), area, color, outline)

    when (style.layout) {
        LAYOUT_LINE -> digits("$h24:${time.minutes}", box, hc)
        LAYOUT_SMALL -> add(fitted(line, face, box), box, hc)
        LAYOUT_TALL -> shapes += ClockShape(tall(line, box, style.weight), box, hc)
        LAYOUT_TALL_STACKED -> {
            val top = RectF(box.left, box.top, box.right, box.top + bh * 0.485f)
            val bottom = RectF(box.left, box.bottom - bh * 0.485f, box.right, box.bottom)
            shapes += ClockShape(tall(h24, top, style.weight), top, hc)
            shapes += ClockShape(tall(time.minutes, bottom, style.weight), bottom, mc)
        }
        LAYOUT_CORNER -> {
            val left = width * 0.09f
            digits(line, RectF(left, box.top, left + bw * 0.82f, box.bottom), hc)
        }
        LAYOUT_OFFSET -> {
            digits(h24, RectF(box.left - bw * 0.04f, box.top, box.left + bw * 0.66f, box.top + bh * 0.5f), hc)
            digits(time.minutes, RectF(box.right - bw * 0.66f, box.top + bh * 0.5f, box.right + bw * 0.04f, box.bottom), mc)
        }
        LAYOUT_STAGGER -> {
            val cw = bw * 0.42f
            val ch = bh * 0.31f
            val xs = floatArrayOf(0.14f, 0.46f, 0.08f, 0.42f)
            val ys = floatArrayOf(0f, 0.18f, 0.5f, 0.69f)
            (h24 + time.minutes).take(4).forEachIndexed { i, c ->
                val area = RectF(box.left + bw * xs[i], box.top + bh * ys[i], box.left + bw * xs[i] + cw, box.top + bh * ys[i] + ch)
                digits(c.toString(), area, if (i < 2) hc else mc)
            }
        }
        LAYOUT_DUET -> {
            val top = RectF(box.centerX() - bw * 0.23f, box.top, box.centerX() + bw * 0.23f, box.top + bh * 0.4f)
            val bottom = RectF(top.left, box.bottom - bh * 0.4f, top.right, box.bottom)
            digits(h24, top, hc)
            digits(time.minutes, bottom, mc)
            val rule = RectF(box.centerX() - bw * 0.12f, box.centerY() - bh * 0.008f, box.centerX() + bw * 0.12f, box.centerY() + bh * 0.008f)
            shapes += ClockShape(Path().apply { addRoundRect(rule, rule.height(), rule.height(), Path.Direction.CW) }, rule, hc)
        }
        LAYOUT_HANZI -> {
            val hour = hanNumber(h24.toIntOrNull() ?: 0) + "時"
            val minute = time.minutes.toIntOrNull() ?: 0
            val rest = if (minute == 0) "整" else (if (minute < 10) "零" else "") + hanNumber(minute) + "分"
            val cell = minOf(bh / maxOf(hour.length.toFloat(), rest.length + 0.5f), bw * 0.46f)
            val serif = Typeface.create("serif", Typeface.NORMAL)
            // Read right to left: the hour first
            fun column(text: String, x: Float, y: Float, color: Int) = text.forEachIndexed { i, c ->
                val area = RectF(x, y + i * cell, x + cell, y + (i + 1) * cell)
                area.inset(cell * 0.07f, cell * 0.07f)
                // "一" is a single stroke: fitting it by its own box would make it huge
                val path = if (c == '一') Path().apply {
                    addRoundRect(area.left, area.centerY() - cell * 0.05f, area.right, area.centerY() + cell * 0.05f, cell * 0.05f, cell * 0.05f, Path.Direction.CW)
                } else fitted(c.toString(), serif, area)
                add(path, area, color)
            }
            column(hour, box.centerX() + cell * 0.08f, box.top, hc)
            column(rest, box.centerX() - cell * 1.08f, box.top + cell * 0.5f, mc)
        }
        LAYOUT_HEADLINE -> {
            val clock = RectF(width * 0.09f, box.top, width * 0.09f + bw * 0.52f, box.bottom)
            add(fitted(line, face, clock), clock, hc)
            val right = width * 0.91f
            labels += ClockLabel(time.weekday.uppercase(), right, box.centerY() - width * 0.008f, width * 0.038f, Paint.Align.RIGHT, medium, spacing = 0.12f)
            if (time.date.isNotEmpty()) {
                labels += ClockLabel("${time.month} ${time.day}".uppercase(), right, box.centerY() + width * 0.045f, width * 0.038f, Paint.Align.RIGHT, medium, alpha = 0.75f, spacing = 0.12f)
            }
            val lines = headline(style, time)
            val row = width * 0.17f
            lines.forEachIndexed { i, text ->
                val top = height * 0.66f - (lines.size - 1 - i) * row
                val area = RectF(width * 0.08f, top, width * 0.92f, top + row * 0.82f)
                add(fitted(text, face, area), area, mc)
            }
        }
        LAYOUT_COVER -> {
            val lines = headline(style, time)
            val row = bh / lines.size
            lines.forEachIndexed { i, text ->
                val area = RectF(width * 0.07f, box.top + i * row, width * 0.93f, box.top + i * row + row * 0.86f)
                add(fitted(text.uppercase(), face, area), area, hc)
            }
            val y = maxOf(height * 0.68f, box.bottom + width * 0.1f)
            labels += ClockLabel(line, width / 2f, y, width * 0.1f, Paint.Align.CENTER, face, mc)
            if (time.date.isNotEmpty()) labels += ClockLabel(time.date, width / 2f, y + width * 0.06f, width * 0.042f, Paint.Align.CENTER, medium, alpha = 0.85f)
        }
        LAYOUT_BLOCK -> {
            val heavy = Typeface.create("sans-serif-condensed", Typeface.BOLD)
            val a = RectF(box.left, box.top, box.right, box.top + bh * 0.52f)
            val b = RectF(box.left, box.top + bh * 0.55f, box.right, box.top + bh * 0.78f)
            val c = RectF(box.left, box.top + bh * 0.81f, box.right, box.bottom)
            add(stretched("$h24 ${time.minutes}", face, a), a, hc)
            add(stretched(time.weekday.uppercase(), heavy, b), b, mc)
            add(stretched("${time.month} ${time.day}".uppercase(), heavy, c), c, mc, bold = 0f)
        }
        LAYOUT_INFO -> {
            val left = width * 0.09f
            val rows = listOf(line, "${time.day} ${time.month}".uppercase(), if (time.battery in 0..100) "${time.battery}%" else time.weekday)
            val row = bh / 3f
            val unit = minOf(row * 0.78f, width * 0.15f)
            val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply { typeface = face; textSize = 200f }
            val tallest = RectF()
            Path().also { paint.getTextPath("0", 0, 1, 0f, 0f, it) }.computeBounds(tallest, true)
            rows.forEachIndexed { i, text ->
                val wide = paint.measureText(text) * unit / tallest.height().coerceAtLeast(1f)
                val area = RectF(left, box.top + i * row, left + minOf(wide, width * 0.7f), box.top + i * row + unit)
                add(hyperDigits(text, face, area), area, if (i == 0) hc else mc)
            }
        }
        LAYOUT_DOODLE -> {
            val hand = Typeface.create("casual", Typeface.BOLD)
            val top = RectF(box.left, box.top, box.right, box.top + bh * 0.3f)
            add(stretched("$h24:${time.minutes}", face, top), top, hc)
            var y = top.bottom + bh * 0.025f
            val rows = floatArrayOf(0.12f, 0.08f, 0.14f, 0.07f, 0.11f, 0.085f)
            var word = time.minutes.toIntOrNull() ?: 0
            rows.forEach { part ->
                val rh = bh * part
                val split = box.left + bw * (0.34f + 0.3f * ((word % 3) / 2f))
                val first = RectF(box.left, y, split - bw * 0.015f, y + rh * 0.9f)
                val second = RectF(split + bw * 0.015f, y, box.right, y + rh * 0.9f)
                add(stretched(DoodleWords[word % DoodleWords.size], hand, first), first, mc, bold = 0f)
                add(stretched(DoodleWords[(word + 5) % DoodleWords.size], face, second), second, hc, bold = 0f)
                word += 3
                y += rh
            }
        }
        else -> {
            val part = if (style.effect == EFFECT_OVERLAP) 0.6f else 0.485f
            val top = RectF(box.left, box.top, box.right, box.top + bh * part)
            val bottom = RectF(box.left, box.bottom - bh * part, box.right, box.bottom)
            digits(h24, top, hc)
            digits(time.minutes, bottom, mc, outline = style.layout == LAYOUT_OUTLINE_DUO)
        }
    }
    return ClockArt(shapes, labels)
}

/** Where the date line sits: x, baseline and alignment. Null when the layout writes the date itself. */
internal fun dateSpot(style: HyperLockStyle, box: RectF, width: Float): Triple<Float, Float, Paint.Align>? = when (style.layout) {
    LAYOUT_HEADLINE, LAYOUT_COVER, LAYOUT_BLOCK, LAYOUT_INFO -> null
    LAYOUT_CORNER -> Triple(width * 0.09f, box.top - width * 0.045f, Paint.Align.LEFT)
    else -> Triple(width / 2f, box.top - width * 0.045f, Paint.Align.CENTER)
}

/** True for layouts whose own headline is the signature, so it is not written a second time. */
internal fun usesSignature(layout: Int): Boolean = layout == LAYOUT_HEADLINE || layout == LAYOUT_COVER
