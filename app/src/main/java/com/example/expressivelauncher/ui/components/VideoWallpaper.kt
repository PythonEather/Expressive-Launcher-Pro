package com.example.expressivelauncher.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.net.Uri
import android.os.Handler
import android.os.HandlerThread
import android.os.Looper
import android.os.PowerManager
import android.view.Surface
import android.view.TextureView
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.viewinterop.AndroidView
import com.example.expressivelauncher.ui.LocalSettings
import java.io.File
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * A muted looping video as the home screen wallpaper. The launcher draws it itself, so unlike a system live
 * wallpaper it has every frame and can blur it live on any Android version.
 */
object VideoWallpaper {
    private const val MAX_BYTES = 150L * 1024 * 1024

    fun file(context: Context) = File(context.filesDir, "launcher_video.mp4")

    var version by mutableIntStateOf(0)
        private set

    /** Set by MainActivity: the setting is on and the clip exists. */
    var active by mutableStateOf(false)

    /** A bright clip needs dark status bar icons. */
    var light by mutableStateOf(false)
        private set

    fun hasFile(context: Context) = file(context).let { it.exists() && it.length() > 0 }

    /** Copies the picked clip and checks that it has a video track. */
    suspend fun save(context: Context, uri: Uri): Boolean {
        val ok = withContext(Dispatchers.IO) {
            val tmp = File(context.filesDir, "launcher_video.tmp")
            try {
                var total = 0L
                requireNotNull(context.contentResolver.openInputStream(uri)).use { input ->
                    tmp.outputStream().use { out ->
                        val buffer = ByteArray(65536)
                        while (true) {
                            val n = input.read(buffer)
                            if (n < 0) break
                            total += n
                            check(total <= MAX_BYTES) { "video is too big" }
                            out.write(buffer, 0, n)
                        }
                    }
                }
                val reader = MediaMetadataRetriever()
                try {
                    reader.setDataSource(tmp.absolutePath)
                    check(reader.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_VIDEO) == "yes")
                } finally {
                    reader.release()
                }
                check(tmp.renameTo(file(context)))
                true
            } catch (failure: Exception) {
                android.util.Log.w("VideoWallpaper", "import failed", failure)
                false
            } finally {
                tmp.delete()
            }
        }
        if (ok) {
            version++
            WallpaperGlass.invalidate()
        }
        return ok
    }

    /** The first frame, cropped like the playing video: panels that need a still picture use it. */
    fun still(context: Context, screen: IntSize): Bitmap? = runCatching {
        val reader = MediaMetadataRetriever()
        val frame = try {
            reader.setDataSource(file(context).absolutePath)
            reader.getFrameAtTime(0L)
        } finally {
            reader.release()
        } ?: return null
        val k = max(screen.width.toFloat() / frame.width, screen.height.toFloat() / frame.height)
        val w = (screen.width / k).roundToInt().coerceIn(1, frame.width)
        val h = (screen.height / k).roundToInt().coerceIn(1, frame.height)
        val cut = Bitmap.createBitmap(frame, (frame.width - w) / 2, (frame.height - h) / 2, w, h)
        val small = Bitmap.createScaledBitmap(cut, 16, 16, true)
        var sum = 0f
        for (y in 0 until 16) for (x in 0 until 16) {
            val c = small.getPixel(x, y)
            sum += (0.2126f * ((c shr 16) and 0xFF) + 0.7152f * ((c shr 8) and 0xFF) + 0.0722f * (c and 0xFF)) / 255f
        }
        light = sum / 256f > 0.5f
        cut
    }.getOrNull()
}

/** [blur] 0..1 is animated. [playing] false holds the current frame. */
@Composable
fun VideoWallpaperView(blur: Float, playing: Boolean, modifier: Modifier = Modifier) {
    val level by animateFloatAsState(blur, tween(250), label = "videoBlur")
    val strength = LocalSettings.current.blurStrength
    key(VideoWallpaper.version) {
        AndroidView(
            modifier = modifier,
            factory = { VideoWallpaperTexture(it, VideoWallpaper.file(it).absolutePath) },
            update = {
                it.strength = strength
                it.level = level
                it.playing = playing
            },
            onRelease = { it.shutDown() },
        )
    }
}

internal class VideoWallpaperTexture(context: Context, private val path: String) :
    TextureView(context), TextureView.SurfaceTextureListener {

    private var player: MediaPlayer? = null // video thread only
    private var prepared = false // video thread only
    @Volatile private var generation = 0
    private var surface: Surface? = null
    private var pipe: VideoBlurPipe? = null
    private var videoW = 0
    private var videoH = 0
    @Volatile private var windowShown = true

    var level = 0f
        set(value) {
            field = value
            pipe?.level = value
        }
    var strength = 1f
        set(value) {
            field = value
            pipe?.strength = value
        }
    @Volatile var playing = true
        set(value) {
            if (field == value) return
            field = value
            applyPlaying()
        }

    init {
        surfaceTextureListener = this
        isOpaque = false
    }

    private fun shouldRun(): Boolean {
        val power = context.getSystemService(Context.POWER_SERVICE) as? PowerManager
        return playing && windowShown && power?.isPowerSaveMode != true
    }

    private fun applyPlaying() {
        video.post {
            val mp = player ?: return@post
            if (!prepared) return@post
            runCatching {
                if (shouldRun()) {
                    if (!mp.isPlaying) mp.start()
                } else if (mp.isPlaying) {
                    mp.pause()
                }
            }
        }
    }

    private fun start() {
        stop()
        val target = surface ?: return
        val gen = generation
        video.post {
            if (gen != generation) return@post
            runCatching {
                val mp = MediaPlayer()
                player = mp
                mp.setDataSource(path)
                mp.setSurface(target)
                mp.isLooping = true
                mp.setVolume(0f, 0f)
                mp.setOnVideoSizeChangedListener { _, w, h ->
                    main.post {
                        if (gen == generation) {
                            videoW = w
                            videoH = h
                            pipe?.video(w, h)
                            applyCover()
                        }
                    }
                }
                mp.setOnPreparedListener { ready ->
                    if (player !== ready) return@setOnPreparedListener
                    prepared = true
                    // Started even when it should hold still, so there is a first frame to show
                    runCatching { ready.start() }
                    video.postDelayed({ applyPlaying() }, 150)
                }
                mp.setOnErrorListener { failed, _, _ ->
                    if (player === failed) releasePlayer()
                    true
                }
                mp.prepareAsync()
            }.onFailure { releasePlayer() }
        }
    }

    private fun stop() {
        generation++
        video.post { releasePlayer() }
    }

    /** Video thread only. */
    private fun releasePlayer() {
        val mp = player ?: return
        player = null
        prepared = false
        runCatching { mp.reset() }
        runCatching { mp.release() }
    }

    private fun dropSurface() {
        val old = surface ?: return
        surface = null
        video.post { old.release() }
    }

    fun shutDown() {
        stop()
        dropSurface()
    }

    /** Without the GPU pipe the view stretches the video: scale it back to "cover". */
    private fun applyCover() {
        if (pipe != null || width <= 0 || height <= 0 || videoW <= 0 || videoH <= 0) return
        val scale = max(width.toFloat() / videoW, height.toFloat() / videoH)
        val m = android.graphics.Matrix()
        m.setScale(scale * videoW / width, scale * videoH / height, width / 2f, height / 2f)
        setTransform(m)
    }

    override fun onWindowVisibilityChanged(visibility: Int) {
        super.onWindowVisibilityChanged(visibility)
        windowShown = visibility == VISIBLE
        applyPlaying()
    }

    override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
        var made: VideoBlurPipe? = null
        made = VideoBlurPipe(
            st, w, h, resources.displayMetrics.density,
            onReady = { input ->
                if (pipe === made) {
                    surface = Surface(input)
                    made?.video(videoW, videoH)
                    start()
                }
            },
            onFail = {
                if (pipe === made) {
                    // Plays without blur
                    stop()
                    dropSurface()
                    made?.quit()
                    pipe = null
                    surfaceTexture?.let { surface = Surface(it) }
                    start()
                }
            },
        )
        made.strength = strength
        made.level = level
        pipe = made
    }

    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {
        pipe?.resize(w, h)
        applyCover()
    }

    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
        stop()
        dropSurface()
        val blur = pipe
        if (blur == null) {
            video.post { st.release() }
        } else {
            pipe = null
            blur.release()
        }
        return false
    }

    override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}

    private companion object {
        val main by lazy { Handler(Looper.getMainLooper()) }
        val video by lazy { Handler(HandlerThread("video-wallpaper").apply { start() }.looper) }
    }
}
