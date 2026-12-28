package com.example.expressivelauncher.ui.home

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.Rect
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import kotlin.math.abs
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/*
 * The depth effect without a neural network: the background is grown from the top and side edges through
 * similar colours, and whatever it cannot reach is the subject. Works best with a calm sky or plain backdrop.
 */

private fun distance(a: Int, b: Int): Int =
    (abs((a shr 16 and 255) - (b shr 16 and 255)) * 3 + abs((a shr 8 and 255) - (b shr 8 and 255)) * 4 +
        abs((a and 255) - (b and 255)) * 2) / 9

/** Alpha per pixel, 255 where the subject is. Null when the picture has no clear subject. */
internal fun subjectMask(pixels: IntArray, w: Int, h: Int, reach: Float): IntArray? {
    val step = 3 + (reach.coerceIn(0f, 1f) * 14f).toInt()
    val wide = 30 + (reach.coerceIn(0f, 1f) * 110f).toInt()
    val back = BooleanArray(w * h)
    val queue = IntArray(w * h)
    val origin = IntArray(w * h)
    var tail = 0
    fun seed(i: Int) {
        if (!back[i]) {
            back[i] = true
            origin[i] = pixels[i]
            queue[tail++] = i
        }
    }
    for (x in 0 until w) seed(x)
    for (y in 1 until h * 7 / 10) {
        seed(y * w)
        seed(y * w + w - 1)
    }
    var head = 0
    while (head < tail) {
        val i = queue[head++]
        val x = i % w
        fun visit(j: Int) {
            // close to its neighbour, and not too far from the edge colour this path started at
            if (!back[j] && distance(pixels[i], pixels[j]) <= step && distance(origin[i], pixels[j]) <= wide) {
                back[j] = true
                origin[j] = origin[i]
                queue[tail++] = j
            }
        }
        if (x > 0) visit(i - 1)
        if (x < w - 1) visit(i + 1)
        if (i >= w) visit(i - w)
        if (i < w * (h - 1)) visit(i + w)
    }
    val upper = w * (h * 6 / 10)
    var subject = 0
    for (i in 0 until upper) if (!back[i]) subject++
    val share = subject.toFloat() / upper.coerceAtLeast(1)
    if (share < 0.02f || share > 0.85f) return null
    // soften the edge with a 3x3 average
    val out = IntArray(w * h)
    for (y in 0 until h) for (x in 0 until w) {
        var sum = 0
        for (dy in -1..1) for (dx in -1..1) {
            val j = (y + dy).coerceIn(0, h - 1) * w + (x + dx).coerceIn(0, w - 1)
            if (!back[j]) sum++
        }
        out[y * w + x] = sum * 255 / 9
    }
    return out
}

/** The subject of [wall] on a see-through background, or null. */
internal fun depthCutout(wall: Bitmap, reach: Float): Bitmap? = runCatching {
    val sw = 180
    val sh = (sw.toLong() * wall.height / wall.width).toInt().coerceIn(90, 480)
    val soft = wall.copy(Bitmap.Config.ARGB_8888, false)
    val small = Bitmap.createScaledBitmap(soft, sw, sh, true)
    val pixels = IntArray(sw * sh)
    small.getPixels(pixels, 0, sw, 0, 0, sw, sh)
    val mask = subjectMask(pixels, sw, sh, reach) ?: return@runCatching null
    val alpha = Bitmap.createBitmap(IntArray(sw * sh) { mask[it] shl 24 }, sw, sh, Bitmap.Config.ARGB_8888)
    val cw = minOf(wall.width, 720)
    val ch = (cw.toLong() * wall.height / wall.width).toInt()
    val out = Bitmap.createBitmap(cw, ch, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(out)
    val paint = Paint(Paint.FILTER_BITMAP_FLAG)
    canvas.drawBitmap(soft, null, Rect(0, 0, cw, ch), paint)
    paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
    canvas.drawBitmap(alpha, null, Rect(0, 0, cw, ch), paint)
    out
}.getOrNull()

@Composable
internal fun rememberHyperCutout(wall: Bitmap?, needed: Boolean, reach: Float): Bitmap? {
    val cutout by produceState<Bitmap?>(null, wall, needed, reach) {
        value = if (wall == null || !needed || wall.isRecycled) null else withContext(Dispatchers.Default) { depthCutout(wall, reach) }
    }
    return cutout
}
