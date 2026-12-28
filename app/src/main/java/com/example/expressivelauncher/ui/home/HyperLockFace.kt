package com.example.expressivelauncher.ui.home

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.BitmapShader
import android.graphics.ImageDecoder
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.os.BatteryManager
import android.os.Build
import android.text.format.DateFormat
import android.util.LruCache
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import com.example.expressivelauncher.ui.components.BoxBlur
import com.example.expressivelauncher.ui.components.BuiltinWallpaper
import com.example.expressivelauncher.ui.components.GpuBlur
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal val DateStyleNames = listOf("Fri 14 Aug", "Aug 14, Fri", "Friday", "14/8", "Off")
private val DatePatterns = listOf("EEE d MMM", "MMM d EEE", "EEEE", "d/M", "")

internal fun hyperDate(date: Date, style: Int): String {
    val pattern = DatePatterns.getOrElse(style) { DatePatterns[0] }
    if (pattern.isEmpty()) return ""
    return SimpleDateFormat(DateFormat.getBestDateTimePattern(Locale.getDefault(), pattern), Locale.getDefault()).format(date)
}

/** Everything the clock may show at [date]; the date line itself depends on the style, see [hyperDate]. */
internal fun clockTime(context: Context, date: Date, is24: Boolean): ClockTime {
    fun text(pattern: String) = SimpleDateFormat(pattern, Locale.getDefault()).format(date)
    val battery = context.getSystemService(BatteryManager::class.java)
        ?.getIntProperty(BatteryManager.BATTERY_PROPERTY_CAPACITY) ?: -1
    return ClockTime(
        text(if (is24) "HH" else "hh"), text("mm"), "", text("EEEE"), text("MMM"), text("d"), battery,
    )
}

private fun decodePhoto(file: File): Bitmap? = runCatching {
    if (Build.VERSION.SDK_INT >= 28) {
        ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val long = maxOf(info.size.width, info.size.height)
            if (long > 2400) decoder.setTargetSampleSize((long + 2399) / 2400)
        }
    } else {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, bounds)
        val long = maxOf(bounds.outWidth, bounds.outHeight)
        BitmapFactory.decodeFile(file.path, BitmapFactory.Options().apply { inSampleSize = ((long + 2399) / 2400).coerceAtLeast(1) })
    }
}.getOrNull()

/** The style gallery shows the same few built-in pictures on many cards, so each is drawn once. */
private val presetWalls = LruCache<String, Bitmap>(6)

@Composable
internal fun rememberHyperWall(wall: String, fallback: ImageBitmap?): Bitmap? {
    val context = LocalContext.current
    val own by produceState<Bitmap?>(presetWalls.get(wall), wall) {
        value = presetWalls.get(wall) ?: withContext(Dispatchers.IO) {
            when {
                wall.startsWith("preset:") -> BuiltinWallpaper.entries
                    .firstOrNull { it.name == wall.removePrefix("preset:") }?.render(720, 1600)
                    ?.also { presetWalls.put(wall, it) }
                wall.startsWith("file:") -> decodePhoto(File(context.filesDir, wall.removePrefix("file:")))
                else -> null
            }
        }
    }
    return own ?: fallback?.asAndroidBitmap()
}

/** The blurred copy behind glass digits: an OpenGL ES 2 shader, with a CPU blur if the GPU refuses. */
@Composable
internal fun rememberHyperBlur(source: Bitmap?, needed: Boolean): Bitmap? {
    val blurred by produceState<Bitmap?>(null, source, needed) {
        value = if (source == null || !needed) null else GpuBlur.blur(source, 8) ?: withContext(Dispatchers.Default) {
            runCatching {
                val soft = source.copy(Bitmap.Config.ARGB_8888, false)
                val small = Bitmap.createScaledBitmap(soft, (soft.width / 10).coerceAtLeast(16), (soft.height / 10).coerceAtLeast(16), true)
                    .copy(Bitmap.Config.ARGB_8888, true)
                BoxBlur.blur(small, 5)
                small
            }.getOrNull()
        }
    }
    return blurred
}

internal fun wallMatrix(picture: Bitmap, width: Float, height: Float, style: HyperLockStyle): Matrix {
    val scale = maxOf(width / picture.width, height / picture.height) * style.zoom
    val spareX = (picture.width * scale - width) / 2f
    val spareY = (picture.height * scale - height) / 2f
    return Matrix().apply {
        setScale(scale, scale)
        postTranslate(
            -spareX + (style.panX * width).coerceIn(-spareX.coerceAtLeast(0f), spareX.coerceAtLeast(0f)),
            -spareY + (style.panY * height).coerceIn(-spareY.coerceAtLeast(0f), spareY.coerceAtLeast(0f)),
        )
    }
}

private fun mix(a: Float, b: Float, t: Float) = a + (b - a) * t

private fun mix(a: RectF, b: RectF, t: Float) =
    RectF(mix(a.left, b.left, t), mix(a.top, b.top, t), mix(a.right, b.right, t), mix(a.bottom, b.bottom, t))

/** Keeps the shapes of the last frame: they only change with the minute, the style or the box. */
private class ArtCache {
    private var key: Any? = null
    private var art: ClockArt? = null
    fun get(style: HyperLockStyle, time: ClockTime, box: RectF, w: Float, h: Float): ClockArt {
        val next = listOf(
            style.layout, style.font, style.weight, style.effect == EFFECT_OVERLAP, style.signature,
            style.hourColor, style.minuteColor, time, box.left, box.top, box.right, box.bottom, w, h,
        )
        return art?.takeIf { key == next } ?: buildClockArt(style, time, box, w, h).also {
            key = next
            art = it
        }
    }
}

/**
 * Wallpaper, date, clock and signature in one canvas.
 * [enter] runs 0..1 when the screen wakes, the way [wake] says. [lift] is how far the finger has pushed the
 * clock up, in pixels, and [leave] 0..1 the unlock zoom that goes with it. [compact] 0..1 shrinks the clock
 * into one small line at the top. [floor] is the lowest pixel the clock may reach.
 */
@Composable
internal fun HyperLockFace(
    style: HyperLockStyle,
    wall: Bitmap?,
    time: ClockTime,
    date: String,
    modifier: Modifier = Modifier,
    wake: Int = WAKE_ZOOM,
    enter: () -> Float = { 1f },
    lift: () -> Float = { 0f },
    compact: () -> Float = { 0f },
    floor: () -> Float = { Float.MAX_VALUE },
    leave: () -> Float = { 0f },
) {
    val blurred = rememberHyperBlur(wall, style.effect == EFFECT_GLASS)
    val cutout = rememberHyperCutout(wall, style.depth, style.reach)
    val picturePaint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }
    val cache = remember { ArtCache() }
    val smallCache = remember { ArtCache() }
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val t = enter()
        val shown = t.coerceIn(0f, 1f)
        val up = lift()
        val morph = compact().coerceIn(0f, 1f)
        drawIntoCanvas { canvas ->
            val c = canvas.nativeCanvas
            c.drawColor(0xFF000000.toInt())
            val zoom = 1f + (if (wake == WAKE_ZOOM) 0.1f * (1f - t) else 0f) + 0.08f * leave().coerceIn(0f, 1f)
            fun picture(bitmap: Bitmap, matrix: Matrix) {
                c.save()
                c.scale(zoom, zoom, w / 2f, h / 2f)
                picturePaint.alpha = (255 * if (wake == WAKE_ZOOM) 1f else shown).toInt()
                c.drawBitmap(bitmap, matrix, picturePaint)
                c.restore()
                picturePaint.alpha = 255
            }
            if (wall != null && !wall.isRecycled) picture(wall, wallMatrix(wall, w, h, style))
            if (cutout == null) {
                val shade = Paint().apply {
                    shader = LinearGradient(0f, 0f, 0f, h * 0.35f, 0x55000000, 0x00000000, Shader.TileMode.CLAMP)
                }
                c.drawRect(0f, 0f, w, h * 0.35f, shade)
            }

            val gone = (1f + up / (h * 0.45f)).coerceIn(0f, 1f)
            // "Rise" starts like an always-on display: the clock is already lit, small and high
            val fade = (if (wake == WAKE_RISE) 1f else (t * 1.3f).coerceIn(0f, 1f)) * gone
            val dy = up * 0.8f - (if (wake == WAKE_ZOOM) (1f - t) * h * 0.07f else 0f)
            val rise = if (wake == WAKE_RISE) 0.45f + 0.55f * t else 1f

            val full = hyperClockBox(style, w, h)
            if (style.layout != LAYOUT_HEADLINE && style.layout != LAYOUT_COVER) {
                full.bottom = full.bottom.coerceAtMost(maxOf(floor(), full.top + h * 0.09f))
            }
            val small = RectF(w * 0.31f, h * 0.105f, w * 0.69f, h * 0.17f)

            c.save()
            c.translate(0f, dy)
            c.scale(rise, rise, w / 2f, h * 0.1f)
            val words = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.WHITE
                setShadowLayer(w * 0.015f, 0f, 0f, 0x55000000)
            }
            fun write(text: String, x: Float, y: Float, size: Float, align: Paint.Align, face: Typeface, color: Int, alpha: Float, spacing: Float = 0f) {
                words.color = color
                words.alpha = (255 * (alpha * fade).coerceIn(0f, 1f)).toInt()
                words.textSize = size
                words.textAlign = align
                words.typeface = face
                words.letterSpacing = spacing
                c.drawText(text, x, y, words)
            }
            val medium = Typeface.create("sans-serif-medium", Typeface.NORMAL)

            /* Layouts made of one or two plain rows move into the small line; the others cross-fade into it. */
            val slides = style.layout in listOf(
                LAYOUT_STACKED, LAYOUT_LINE, LAYOUT_TALL, LAYOUT_SMALL, LAYOUT_OUTLINE_DUO, LAYOUT_OFFSET,
            )
            val twoRows = style.layout == LAYOUT_STACKED || style.layout == LAYOUT_OUTLINE_DUO || style.layout == LAYOUT_OFFSET
            val whole = if (slides) fade else fade * (1f - morph * 1.6f).coerceIn(0f, 1f)

            val box = if (slides && !twoRows) mix(full, small, morph) else full
            val art = cache.get(style, time, box, w, h)
            if (whole > 0.004f) {
                art.shapes.forEachIndexed { i, shape ->
                    c.save()
                    var path = shape.path
                    var area = shape.area
                    if (slides && twoRows && morph > 0f) {
                        // Two rows slide apart into "hours : minutes" on one line
                        val gap = w * 0.022f
                        val target = if (i == 0) RectF(small.left, small.top, w / 2f - gap, small.bottom)
                        else RectF(w / 2f + gap, small.top, small.right, small.bottom)
                        val now = mix(area, target, morph)
                        val move = Matrix().apply { setRectToRect(area, now, Matrix.ScaleToFit.FILL) }
                        path = Path().also { shape.path.transform(move, it) }
                        area = now
                    } else if (!slides) {
                        c.translate(0f, (small.top - full.top) * morph)
                    }
                    drawDigits(c, path, area, shape.color, shape.outline, style, whole, wall, blurred, w, h, dy)
                    c.restore()
                }
            }
            if (morph > 0.01f) {
                if (slides && twoRows) {
                    val dot = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = style.hourColor
                        alpha = (255 * style.alpha.coerceIn(0.15f, 1f) * fade * morph).toInt()
                    }
                    c.drawCircle(w / 2f, small.top + small.height() * 0.32f, w * 0.008f, dot)
                    c.drawCircle(w / 2f, small.top + small.height() * 0.68f, w * 0.008f, dot)
                } else if (!slides) {
                    val line = smallCache.get(style.copy(layout = LAYOUT_LINE), time, small, w, h)
                    line.shapes.forEach {
                        drawDigits(c, it.path, it.area, it.color, false, style, fade * morph, wall, blurred, w, h, dy)
                    }
                }
            }
            // The subject of the picture goes in front of the big clock
            if (cutout != null && !cutout.isRecycled && wall != null && morph < 0.99f) {
                c.restore()
                c.save()
                c.scale(zoom, zoom, w / 2f, h / 2f)
                picturePaint.alpha = (255 * (1f - morph) * gone * if (wake == WAKE_ZOOM) 1f else shown).toInt()
                val matrix = wallMatrix(wall, w, h, style).apply {
                    preScale(wall.width.toFloat() / cutout.width, wall.height.toFloat() / cutout.height)
                }
                c.drawBitmap(cutout, matrix, picturePaint)
                picturePaint.alpha = 255
                c.restore()
                c.save()
                c.translate(0f, dy)
                c.scale(rise, rise, w / 2f, h * 0.1f)
            }
            // Words stay in front of everything
            art.labels.forEach {
                write(it.text, it.x, it.y, it.size, it.align, it.face, it.color, it.alpha * (1f - morph), it.spacing)
            }
            if (date.isNotEmpty()) {
                val spot = dateSpot(style, box, w)
                if (spot != null) {
                    val x = mix(spot.first, w / 2f, morph)
                    val y = mix(spot.second, small.top - w * 0.045f, morph)
                    write(date, x, y, w * 0.046f, if (morph > 0.5f) Paint.Align.CENTER else spot.third, medium, -1, 0.92f)
                } else if (morph > 0.01f) {
                    write(date, w / 2f, small.top - w * 0.045f, w * 0.046f, Paint.Align.CENTER, medium, -1, 0.92f * morph)
                }
            }
            if (style.signature.isNotEmpty() && !usesSignature(style.layout)) {
                write(style.signature, w / 2f, full.bottom + w * 0.085f, w * 0.046f, Paint.Align.CENTER, medium, -1, 0.92f * (1f - morph))
            }
            c.restore()
        }
    }
}

private fun drawDigits(
    c: android.graphics.Canvas,
    path: Path,
    area: RectF,
    color: Int,
    outline: Boolean,
    style: HyperLockStyle,
    fade: Float,
    wall: Bitmap?,
    blurred: Bitmap?,
    width: Float,
    height: Float,
    dy: Float,
) {
    val strength = style.alpha.coerceIn(0.15f, 1f) * fade
    val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    fun tint(a: Float) {
        paint.color = color
        paint.alpha = (255 * a.coerceIn(0f, 1f)).toInt()
    }
    fun stroke(size: Float) {
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = size
        paint.strokeJoin = Paint.Join.ROUND
    }
    if (outline || style.effect == EFFECT_OUTLINE) {
        tint(strength)
        stroke(width * 0.008f)
        c.drawPath(path, paint)
        return
    }
    when (style.effect) {
        EFFECT_BLEND -> {
            tint(strength)
            paint.xfermode = PorterDuffXfermode(PorterDuff.Mode.OVERLAY)
            c.drawPath(path, paint)
            paint.xfermode = null
            tint(strength * 0.35f)
            c.drawPath(path, paint)
        }
        EFFECT_GLASS -> {
            if (wall != null && blurred != null && !blurred.isRecycled) {
                val shader = BitmapShader(blurred, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP)
                shader.setLocalMatrix(
                    wallMatrix(wall, width, height, style).apply {
                        preScale(wall.width.toFloat() / blurred.width, wall.height.toFloat() / blurred.height)
                        // The glass shows the wallpaper right behind it, also while the clock moves
                        postTranslate(0f, -dy)
                    },
                )
                paint.shader = shader
                paint.alpha = (255 * fade).toInt()
                c.drawPath(path, paint)
                paint.shader = null
            }
            tint(strength * 0.3f)
            c.drawPath(path, paint)
            stroke(width * 0.005f)
            paint.alpha = (255 * fade).toInt()
            paint.shader = LinearGradient(
                area.left, area.top, area.right, area.bottom,
                intArrayOf(0xF0FFFFFF.toInt(), 0x30FFFFFF, 0x30FFFFFF, 0xB0FFFFFF.toInt()),
                floatArrayOf(0f, 0.35f, 0.65f, 1f), Shader.TileMode.CLAMP,
            )
            c.drawPath(path, paint)
        }
        EFFECT_OVERLAP -> {
            tint(strength * 0.72f)
            c.drawPath(path, paint)
        }
        EFFECT_GRADIENT -> {
            // From the clock colour down into a see-through tail; white picks up a cool blue
            val end = if (color == -1) 0xFF8FB8FF.toInt() else -1
            paint.shader = LinearGradient(0f, area.top, 0f, area.bottom, color, end, Shader.TileMode.CLAMP)
            paint.alpha = (255 * strength.coerceIn(0f, 1f)).toInt()
            c.drawPath(path, paint)
        }
        EFFECT_NEON -> {
            val glow = if (color == -1) 0xFF4FD8FF.toInt() else color
            tint(strength)
            paint.color = glow
            paint.alpha = (255 * strength.coerceIn(0f, 1f)).toInt()
            stroke(width * 0.009f)
            paint.setShadowLayer(width * 0.045f, 0f, 0f, glow)
            c.drawPath(path, paint)
            paint.clearShadowLayer()
            paint.color = android.graphics.Color.WHITE
            paint.alpha = (230 * strength.coerceIn(0f, 1f)).toInt()
            paint.strokeWidth = width * 0.0035f
            c.drawPath(path, paint)
        }
        else -> {
            tint(strength)
            c.drawPath(path, paint)
        }
    }
}
