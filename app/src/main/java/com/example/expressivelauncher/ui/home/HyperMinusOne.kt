package com.example.expressivelauncher.ui.home

import android.content.Context
import android.content.Intent
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalWindowInfo
import kotlin.math.roundToInt
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.example.expressivelauncher.R
import com.example.expressivelauncher.data.AppInfo
import com.example.expressivelauncher.data.displayLabel
import com.example.expressivelauncher.ui.LocalSettings
import com.example.expressivelauncher.ui.components.AppIconImage
import com.example.expressivelauncher.ui.components.WallpaperBlur
import com.example.expressivelauncher.ui.components.WallpaperGlass
import com.example.expressivelauncher.ui.components.softColor
import com.example.expressivelauncher.ui.components.softFill
import com.example.expressivelauncher.ui.components.softGlass
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** How far the -1 screen is pulled in: 0 hidden, 1 fully open. */
internal class MinusOneState(private val scope: CoroutineScope) {
    var progress by mutableFloatStateOf(0f)
        private set
    var dragging = false
        private set
    private var job: Job? = null

    fun dragBy(fraction: Float) {
        job?.cancel()
        dragging = true
        progress = (progress + fraction).coerceIn(0f, 1f)
    }

    /** [velocity] is in screen widths per second, positive towards open. */
    fun settle(velocity: Float) {
        dragging = false
        animateTo(if (velocity > 0.6f) 1f else if (velocity < -0.6f) 0f else if (progress > 0.35f) 1f else 0f)
    }

    fun close() {
        dragging = false
        animateTo(0f)
    }

    fun snapClosed() {
        job?.cancel()
        dragging = false
        progress = 0f
    }

    private fun animateTo(target: Float) {
        job?.cancel()
        job = scope.launch {
            animate(progress, target, animationSpec = spring(dampingRatio = 1f, stiffness = 500f)) { v, _ ->
                progress = v.coerceIn(0f, 1f)
            }
        }
    }
}

/** Put around the home pager: a swipe past the first page pulls the -1 screen in. */
@Composable
internal fun Modifier.minusOnePull(state: MinusOneState, enabled: () -> Boolean): Modifier {
    val allowed by rememberUpdatedState(enabled)
    var width by remember { mutableFloatStateOf(1f) }
    val connection = remember(state) {
        object : NestedScrollConnection {
            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput || state.progress <= 0f || available.x == 0f) return Offset.Zero
                state.dragBy(available.x / width)
                return Offset(available.x, 0f)
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput || available.x <= 0f || !allowed()) return Offset.Zero
                state.dragBy(available.x / width)
                return Offset(available.x, 0f)
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (state.progress <= 0f) return Velocity.Zero
                state.settle(available.x / width)
                return available
            }
        }
    }
    return this
        .onSizeChanged { width = it.width.toFloat().coerceAtLeast(1f) }
        // A gesture that ends without a fling must not leave the screen half way
        .pointerInput(state) {
            awaitPointerEventScope {
                while (true) {
                    val event = awaitPointerEvent(PointerEventPass.Final)
                    if (state.dragging && event.changes.all { !it.pressed }) state.settle(0f)
                }
            }
        }
        .nestedScroll(connection)
}

private val Dark = Color(0xFF111113)

private class Feed(val open: Intent, val icon: ImageBitmap?)

private fun findFeed(context: Context, vararg packages: String): Feed? = packages.firstNotNullOfOrNull { name ->
    context.packageManager.getLaunchIntentForPackage(name)?.let { intent ->
        Feed(intent, runCatching { context.packageManager.getApplicationIcon(name).toBitmap(112, 112).asImageBitmap() }.getOrNull())
    }
}

private fun Context.open(intent: Intent) {
    runCatching { startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

/** Blurred wallpaper with a dark veil, standing still while the page slides over it, as in the drawer. */
@Composable
private fun Modifier.frostedWall(state: MinusOneState): Modifier {
    val context = LocalContext.current
    val screen = LocalWindowInfo.current.containerSize
    val strength = LocalSettings.current.blurStrength
    val key = WallpaperGlass.key
    LaunchedEffect(screen, strength, key) { WallpaperBlur.ensure(context, screen, strength) }
    return drawBehind {
        val frame = WallpaperBlur.frame
        if (frame == null) {
            drawRect(Dark)
        } else {
            val dx = WallpaperBlur.parallax * (frame.wallWidth - screen.width).coerceAtLeast(0f)
            clipRect {
                translate((1f - state.progress) * size.width - dx, 0f) {
                    scale(1f / frame.scale, pivot = Offset.Zero) { drawImage(frame.image) }
                }
            }
            drawRect(Color.Black.copy(alpha = 0.35f))
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun HyperMinusOne(state: MinusOneState, apps: List<AppInfo>, onLaunch: (AppInfo) -> Unit) {
    val shown by remember(state) { derivedStateOf { state.progress > 0.001f } }
    if (!shown) return
    val context = LocalContext.current
    val visible = remember(state) { derivedStateOf { state.progress > 0.5f } }
    val prefs = remember { context.getSharedPreferences("hyper_minus_one", Context.MODE_PRIVATE) }
    var keys by remember { mutableStateOf(prefs.getString("apps", "").orEmpty().split('\n').filter { it.isNotEmpty() }) }
    var adding by remember { mutableStateOf(false) }
    fun save(list: List<String>) {
        keys = list
        prefs.edit().putString("apps", list.joinToString("\n")).apply()
    }
    val discover = remember { findFeed(context, "com.google.android.googlequicksearchbox") }
    val vault = remember { findFeed(context, "com.mi.globalminusscreen", "com.mi.android.globalminusscreen", "com.miui.personalassistant") }
    var width by remember { mutableFloatStateOf(1f) }
    Column(
        Modifier
            .fillMaxSize()
            .onSizeChanged { width = it.width.toFloat().coerceAtLeast(1f) }
            // Moved by placement, not by a layer, so the glass pieces learn where they are and take the right colours
            .layout { measurable, constraints ->
                val placed = measurable.measure(constraints)
                layout(placed.width, placed.height) { placed.place(-((1f - state.progress) * placed.width).roundToInt(), 0) }
            }
            .frostedWall(state)
            .draggable(
                rememberDraggableState { state.dragBy(it / width) },
                Orientation.Horizontal,
                onDragStopped = { state.settle(it / width) },
            )
            .windowInsetsPadding(WindowInsets.systemBars)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            remember { LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, MMMM d")) },
            color = Color.White, fontSize = 24.sp,
        )
        Box(
            Modifier.fillMaxWidth().height(48.dp).clip(CircleShape).softFill(Dark, CircleShape)
                .clickable { context.open(Intent("android.search.action.GLOBAL_SEARCH")) }
                .padding(horizontal = 18.dp),
            contentAlignment = Alignment.CenterStart,
        ) { Text(stringResource(R.string.hyper_search), color = Color.White.copy(alpha = 0.6f)) }

        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            discover?.let { feed -> Shortcut(stringResource(R.string.hyper_discover), { context.open(feed.open) }) { FeedIcon(feed) } }
            vault?.let { feed -> Shortcut(stringResource(R.string.hyper_app_vault), { context.open(feed.open) }) { FeedIcon(feed) } }
            keys.forEach { key ->
                val app = apps.firstOrNull { it.key == key }
                // Hold to remove
                if (app != null) Shortcut(app.displayLabel, { onLaunch(app) }, { save(keys - key) }) { AppIconImage(app, 52.dp, showBadge = false) }
            }
            Shortcut(stringResource(R.string.hyper_add_app), { adding = true }) {
                Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).softFill(Dark, RoundedCornerShape(16.dp)), contentAlignment = Alignment.Center) {
                    Text("+", color = Color.White, fontSize = 26.sp)
                }
            }
        }

        val card: @Composable (String, Modifier) -> Unit = { kind, modifier ->
            BuiltinWidget("hyper:$kind@vault", 0, visible, modifier)
        }
        card("forecast", Modifier.fillMaxWidth().aspectRatio(2f))
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            card("date", Modifier.weight(1f).aspectRatio(1f))
            card("steps", Modifier.weight(1f).aspectRatio(1f))
        }
        card("events", Modifier.fillMaxWidth().aspectRatio(2f))
        card("music", Modifier.fillMaxWidth().aspectRatio(2f))
    }
    if (adding) AlertDialog(
        onDismissRequest = { adding = false },
        containerColor = softColor(Dark),
        modifier = Modifier.softGlass(MaterialTheme.shapes.extraLarge, Dark, blur = false),
        titleContentColor = Color.White,
        title = { Text(stringResource(R.string.hyper_add_app)) },
        text = {
            LazyColumn(Modifier.heightIn(max = 360.dp)) {
                items(apps.filter { it.key !in keys }, key = { it.key }) { app ->
                    Row(
                        Modifier.fillMaxWidth().clickable { save(keys + app.key); adding = false }.padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppIconImage(app, 36.dp, showBadge = false)
                        Text(app.displayLabel, Modifier.padding(start = 12.dp), color = Color.White)
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { adding = false }) { Text(stringResource(R.string.cancel)) } },
    )
}

@Composable
private fun FeedIcon(feed: Feed) {
    if (feed.icon != null) Image(feed.icon, null, Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)))
    else Box(Modifier.size(52.dp).clip(RoundedCornerShape(16.dp)).background(Dark))
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun Shortcut(label: String, onClick: () -> Unit, onHold: () -> Unit = {}, icon: @Composable () -> Unit) {
    Column(
        Modifier.width(72.dp).combinedClickable(onClick = onClick, onLongClick = onHold).padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        icon()
        Text(label, color = Color.White, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center)
    }
}
