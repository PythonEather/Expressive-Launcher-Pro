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
import android.os.Build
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

internal const val EFFECT_SOLID = 0
internal const val EFFECT_BLEND = 1
internal const val EFFECT_GLASS = 2
internal const val EFFECT_OUTLINE = 3
internal const val EFFECT_OVERLAP = 4

/** One saved Hyper lock screen. Sizes are fractions of the screen, so previews match the real thing. */
internal data class HyperLockStyle(
    val font: Int = 1,
    val layout: Int = 0,
    val effect: Int = EFFECT_SOLID,
    val alpha: Float = 0.95f,
    val hourColor: Int = -1,
    val minuteColor: Int = -1,
    val width: Float = 0.6f,
    val height: Float = 0.34f,
    val top: Float = 0.15f,
    val signature: String = "",
    /** 0 list, 1 stack, 2 number. */
    val alerts: Int = 1,
    /** Empty for the current lock wallpaper, "preset:NAME" or "file:NAME". */
    val wall: String = "",
    val zoom: Float = 1f,
    val panX: Float = 0f,
    val panY: Float = 0f,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("f", font).put("l", layout).put("e", effect).put("a", alpha.toDouble())
        .put("hc", hourColor).put("mc", minuteColor)
        .put("w", width.toDouble()).put("h", height.toDouble()).put("t", top.toDouble())
        .put("s", signature).put("n", alerts).put("p", wall)
        .put("z", zoom.toDouble()).put("x", panX.toDouble()).put("y", panY.toDouble())

    companion object {
        fun from(o: JSONObject) = HyperLockStyle(
            o.optInt("f", 1), o.optInt("l", 0), o.optInt("e", 0), o.optDouble("a", 0.95).toFloat(),
            o.optInt("hc", -1), o.optInt("mc", -1),
            o.optDouble("w", 0.6).toFloat(), o.optDouble("h", 0.34).toFloat(), o.optDouble("t", 0.15).toFloat(),
            o.optString("s", ""), o.optInt("n", 1), o.optString("p", ""),
            o.optDouble("z", 1.0).toFloat(), o.optDouble("x", 0.0).toFloat(), o.optDouble("y", 0.0).toFloat(),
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

@Composable
internal fun rememberHyperWall(wall: String, fallback: ImageBitmap?): Bitmap? {
    val context = LocalContext.current
    val own by produceState<Bitmap?>(null, wall) {
        value = withContext(Dispatchers.IO) {
            when {
                wall.startsWith("preset:") -> BuiltinWallpaper.entries
                    .firstOrNull { it.name == wall.removePrefix("preset:") }?.render(720, 1600)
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

internal val HyperClockFonts: List<Typeface> by lazy {
    listOf(
        Typeface.create("sans-serif-light", Typeface.NORMAL),
        Typeface.create("sans-serif-condensed", Typeface.BOLD),
        Typeface.create("sans-serif-black", Typeface.NORMAL),
        Typeface.create("serif", Typeface.BOLD),
        Typeface.create("sans-serif-thin", Typeface.NORMAL),
        Typeface.create("monospace", Typeface.BOLD),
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

internal fun hyperClockBox(style: HyperLockStyle, width: Float, height: Float): RectF {
    val w = width * style.width
    val h = height * style.height * if (style.layout == 1) 0.42f else 1f
    val top = height * style.top
    return RectF((width - w) / 2f, top, (width + w) / 2f, top + h)
}

private fun wallMatrix(picture: Bitmap, width: Float, height: Float, style: HyperLockStyle): Matrix {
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

/**
 * Wallpaper, date, clock and signature in one canvas. [enter] runs 0..1 when the screen wakes,
 * [lift] is how far the finger has pushed the clock up, in pixels.
 */
@Composable
internal fun HyperLockFace(
    style: HyperLockStyle,
    wall: Bitmap?,
    hours: String,
    minutes: String,
    date: String,
    modifier: Modifier = Modifier,
    enter: () -> Float = { 1f },
    lift: () -> Float = { 0f },
) {
    val blurred = rememberHyperBlur(wall, style.effect == EFFECT_GLASS)
    val picturePaint = remember { Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG) }
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        if (w <= 0f || h <= 0f) return@Canvas
        val t = enter()
        val up = lift()
        drawIntoCanvas { canvas ->
            val c = canvas.nativeCanvas
            c.drawColor(0xFF101018.toInt())
            if (wall != null && !wall.isRecycled) {
                c.save()
                val zoom = 1f + 0.1f * (1f - t)
                c.scale(zoom, zoom, w / 2f, h / 2f)
                c.drawBitmap(wall, wallMatrix(wall, w, h, style), picturePaint)
                c.restore()
            }
            val shade = Paint().apply {
                shader = LinearGradient(0f, 0f, 0f, h * 0.35f, 0x55000000, 0x00000000, Shader.TileMode.CLAMP)
            }
            c.drawRect(0f, 0f, w, h * 0.35f, shade)

            val fade = (t * 1.3f).coerceIn(0f, 1f) * (1f + up / (h * 0.45f)).coerceIn(0f, 1f)
            val dy = up * 0.8f - (1f - t) * h * 0.07f
            c.save()
            c.translate(0f, dy)
            val box = hyperClockBox(style, w, h)
            val words = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = android.graphics.Color.WHITE
                alpha = (235 * fade).toInt()
                textSize = w * 0.046f
                textAlign = Paint.Align.CENTER
                typeface = Typeface.create("sans-serif-medium", Typeface.NORMAL)
                setShadowLayer(w * 0.015f, 0f, 0f, 0x55000000)
            }
            if (date.isNotEmpty()) c.drawText(date, w / 2f, box.top - w * 0.045f, words)
            if (style.signature.isNotEmpty()) c.drawText(style.signature, w / 2f, box.bottom + w * 0.085f, words)

            val face = HyperClockFonts[style.font.coerceIn(0, HyperClockFonts.lastIndex)]
            val parts = if (style.layout == 1) {
                listOf(Triple("$hours:$minutes", box, style.hourColor))
            } else {
                val part = if (style.effect == EFFECT_OVERLAP) 0.6f else 0.485f
                listOf(
                    Triple(hours, RectF(box.left, box.top, box.right, box.top + box.height() * part), style.hourColor),
                    Triple(minutes, RectF(box.left, box.bottom - box.height() * part, box.right, box.bottom), style.minuteColor),
                )
            }
            parts.forEach { (text, area, color) ->
                val path = hyperDigits(text, face, area)
                drawDigits(c, path, area, color, style, fade, wall, blurred, w, h, dy)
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
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = width * 0.005f
            paint.alpha = (255 * fade).toInt()
            paint.shader = LinearGradient(
                area.left, area.top, area.right, area.bottom,
                intArrayOf(0xF0FFFFFF.toInt(), 0x30FFFFFF, 0x30FFFFFF, 0xB0FFFFFF.toInt()),
                floatArrayOf(0f, 0.35f, 0.65f, 1f), Shader.TileMode.CLAMP,
            )
            c.drawPath(path, paint)
        }
        EFFECT_OUTLINE -> {
            tint(strength)
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = width * 0.008f
            paint.strokeJoin = Paint.Join.ROUND
            c.drawPath(path, paint)
        }
        EFFECT_OVERLAP -> {
            tint(strength * 0.72f)
            c.drawPath(path, paint)
        }
        else -> {
            tint(strength)
            c.drawPath(path, paint)
        }
    }
}
