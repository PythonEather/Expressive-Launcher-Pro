package com.example.expressivelauncher.ui.home

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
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
import com.example.expressivelauncher.ui.components.hyperGlass
import com.example.expressivelauncher.ui.components.hyperSoftLight
import com.example.expressivelauncher.ui.components.softColor
import com.example.expressivelauncher.ui.components.softGlass
import com.example.expressivelauncher.ui.components.softGlassOn
import java.util.Locale
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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

internal val VaultInk = Color(0xFF17181C)

private const val DEFAULT_FEED = "https://feeds.bbci.co.uk/news/rss.xml"
private val FEEDS = listOf(
    "BBC News" to DEFAULT_FEED,
    "BBC Technology" to "https://feeds.bbci.co.uk/news/technology/rss.xml",
    "BBC Sport" to "https://feeds.bbci.co.uk/sport/rss.xml",
)

private class Feed(val open: Intent, val icon: ImageBitmap?)

private fun findFeed(context: Context, vararg packages: String): Feed? = packages.firstNotNullOfOrNull { name ->
    context.packageManager.getLaunchIntentForPackage(name)?.let { intent ->
        Feed(intent, runCatching { context.packageManager.getApplicationIcon(name).toBitmap(112, 112).asImageBitmap() }.getOrNull())
    }
}

private fun Context.open(intent: Intent) {
    runCatching { startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
}

/** The same frosted white, Soft Light face as the Hyper widgets. */
@Composable
private fun Modifier.vaultCard(shape: Shape = RoundedCornerShape(26.dp)): Modifier = this
    .clip(shape)
    .hyperGlass(shape, LocalSettings.current.hyperGlassTint)
    .background(Color.White.copy(alpha = 0.55f))
    .then(if (softGlassOn()) Modifier else Modifier.border(1.dp, Color.White.copy(alpha = 0.35f), shape))
    .hyperSoftLight(shape)
    // Text and pictures get their own layer: the glass can redraw while sliding without re-recording them
    .graphicsLayer { }

/** Blurred wallpaper with a light veil, standing still while the page slides over it. */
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
            drawRect(Color(0xFF2A2B33))
        } else {
            val dx = WallpaperBlur.parallax * (frame.wallWidth - screen.width).coerceAtLeast(0f)
            clipRect {
                translate((1f - state.progress) * size.width - dx, 0f) {
                    scale(1f / frame.scale, pivot = Offset.Zero) { drawImage(frame.image) }
                }
            }
            drawRect(Color.Black.copy(alpha = 0.18f))
        }
    }
}

/** The -1 screen, laid out like the HyperOS App vault. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun HyperMinusOne(state: MinusOneState, apps: List<AppInfo>, onLaunch: (AppInfo) -> Unit) {
    val shown by remember(state) { derivedStateOf { state.progress > 0.001f } }
    // Built once while the phone is idle, so the first pull only has to draw it
    var built by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        delay(1800)
        built = true
    }
    // The news is fetched only after the page has really been looked at
    var opened by remember { mutableStateOf(false) }
    LaunchedEffect(shown) { if (shown) opened = true }
    if (!shown && !built) return
    val context = LocalContext.current
    val visible = remember(state) { derivedStateOf { state.progress > 0.5f } }
    val prefs = remember { context.getSharedPreferences("hyper_minus_one", Context.MODE_PRIVATE) }
    fun stored(name: String, fallback: String) =
        prefs.getString(name, fallback).orEmpty().split('\n').filter { it.isNotEmpty() }
    var keys by remember { mutableStateOf(stored("apps", "")) }
    var widgets by remember { mutableStateOf(stored("widgets", "music\nevents")) }
    var feed by remember { mutableStateOf(prefs.getString("feed", DEFAULT_FEED).orEmpty()) }
    var adding by remember { mutableStateOf(false) }
    var picking by remember { mutableStateOf(false) }
    var choosingFeed by remember { mutableStateOf(false) }
    var editing by remember { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }
    fun saveApps(list: List<String>) {
        keys = list
        prefs.edit().putString("apps", list.joinToString("\n")).apply()
    }
    fun saveWidgets(list: List<String>) {
        widgets = list
        prefs.edit().putString("widgets", list.joinToString("\n")).apply()
    }
    val google = remember { findFeed(context, "com.google.android.googlequicksearchbox") }
    val xiaomi = remember { findFeed(context, "com.mi.globalminusscreen", "com.mi.android.globalminusscreen", "com.miui.personalassistant") }
    var width by remember { mutableFloatStateOf(1f) }

    Box(
        Modifier
            .fillMaxSize()
            .onSizeChanged { width = it.width.toFloat().coerceAtLeast(1f) }
            // Moved by placement, not by a layer, so the glass pieces learn where they are and take the right colours
            .layout { measurable, constraints ->
                val placed = measurable.measure(constraints)
                layout(placed.width, placed.height) {
                    // Not placed while closed: nothing is drawn and no touch lands on it
                    if (state.progress > 0.001f) placed.place(-((1f - state.progress) * placed.width).roundToInt(), 0)
                }
            }
            .frostedWall(state)
            .draggable(
                rememberDraggableState { state.dragBy(it / width) },
                Orientation.Horizontal,
                onDragStopped = { state.settle(it / width) },
            ),
    ) {
        Column(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars)
                .verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    Modifier.weight(1f).height(44.dp).vaultCard(CircleShape)
                        .clickable { context.open(Intent("android.search.action.GLOBAL_SEARCH")) }
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    google?.icon?.let { Image(it, null, Modifier.size(22.dp).clip(CircleShape)) }
                    Text(stringResource(R.string.hyper_search), color = VaultInk.copy(alpha = 0.55f))
                }
                if (editing) Box(
                    Modifier.height(44.dp).vaultCard(CircleShape).clickable { editing = false }.padding(horizontal = 18.dp),
                    contentAlignment = Alignment.Center,
                ) { Text(stringResource(R.string.hyper_vault_done), color = VaultInk, fontWeight = FontWeight.Bold) }
                else {
                    Box(Modifier.size(44.dp).vaultCard(CircleShape).clickable { picking = true }, contentAlignment = Alignment.Center) {
                        AddWidgetsGlyph()
                    }
                    Box {
                        Box(Modifier.size(44.dp).vaultCard(CircleShape).clickable { menu = true }, contentAlignment = Alignment.Center) {
                            Icon(Icons.Rounded.MoreVert, null, tint = VaultInk)
                        }
                        DropdownMenu(
                            expanded = menu,
                            onDismissRequest = { menu = false },
                            containerColor = softColor(MaterialTheme.colorScheme.surfaceContainer),
                            modifier = Modifier.softGlass(RoundedCornerShape(4.dp), MaterialTheme.colorScheme.surfaceContainer, blur = false),
                        ) {
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.hyper_vault_edit)) },
                                onClick = { menu = false; editing = true },
                            )
                            DropdownMenuItem(
                                text = { Text(stringResource(R.string.hyper_news_source)) },
                                onClick = { menu = false; choosingFeed = true },
                            )
                            if (xiaomi != null) DropdownMenuItem(
                                text = { Text(stringResource(R.string.hyper_app_vault)) },
                                onClick = { menu = false; context.open(xiaomi.open) },
                            )
                        }
                    }
                }
            }

            // Up to five apps in one card; hold to remove
            Row(
                Modifier.fillMaxWidth().vaultCard().padding(12.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val chosen = keys.mapNotNull { key -> apps.firstOrNull { it.key == key } }.take(5)
                chosen.forEach { app ->
                    Box(Modifier.combinedClickable(onClick = { onLaunch(app) }, onLongClick = { saveApps(keys - app.key) })) {
                        AppIconImage(app, 48.dp, showBadge = false)
                    }
                }
                if (chosen.size < 5) Box(
                    Modifier.size(48.dp).clip(RoundedCornerShape(16.dp)).background(Color.Black.copy(alpha = 0.10f))
                        .clickable { adding = true },
                    contentAlignment = Alignment.Center,
                ) { Text("+", color = VaultInk, fontSize = 26.sp) }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                WidgetStack(2, Modifier.weight(1f).aspectRatio(1f)) { page ->
                    BuiltinWidget(if (page == 0) "hyper:clock@vault" else "hyper:date@vault", 0, visible, Modifier.fillMaxSize())
                }
                WidgetStack(2, Modifier.weight(1f).aspectRatio(1f)) { page ->
                    if (page == 0) MemoryCard(visible, Modifier.fillMaxSize())
                    else BuiltinWidget("hyper:steps@vault", 0, visible, Modifier.fillMaxSize())
                }
            }

            if (feed.isNotEmpty() && opened) HyperFeed(
                url = feed,
                onOpen = { link -> context.open(Intent(Intent.ACTION_VIEW, android.net.Uri.parse(link))) },
                onDiscover = google?.let { app -> { context.open(app.open) } },
                modifier = Modifier.fillMaxWidth().vaultCard(),
            )

            AddedWidgets(widgets, visible, editing) { saveWidgets(widgets - it) }
        }

        if (picking) HyperWidgetPicker(
            groups = emptyList(),
            onDismiss = { picking = false },
            onPickPixel = { provider, _, _ ->
                val kind = provider.removePrefix("hyper:")
                if (kind !in widgets) saveWidgets(widgets + kind)
                picking = false
            },
            onPick = {},
        )
    }

    if (adding) AlertDialog(
        onDismissRequest = { adding = false },
        containerColor = softColor(MaterialTheme.colorScheme.surfaceContainerHigh),
        modifier = Modifier.softGlass(MaterialTheme.shapes.extraLarge, MaterialTheme.colorScheme.surfaceContainerHigh, blur = false),
        title = { Text(stringResource(R.string.hyper_add_app)) },
        text = {
            LazyColumn(Modifier.heightIn(max = 360.dp)) {
                items(apps.filter { it.key !in keys }, key = { it.key }) { app ->
                    Row(
                        Modifier.fillMaxWidth().clickable { saveApps(keys.filter { k -> apps.any { it.key == k } } + app.key); adding = false }
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AppIconImage(app, 36.dp, showBadge = false)
                        Text(app.displayLabel, Modifier.padding(start = 12.dp))
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = { adding = false }) { Text(stringResource(R.string.cancel)) } },
    )

    if (choosingFeed) {
        var custom by remember { mutableStateOf(if (FEEDS.any { it.second == feed }) "" else feed) }
        fun choose(url: String) {
            feed = url
            prefs.edit().putString("feed", url).apply()
            choosingFeed = false
        }
        val options = FEEDS + (stringResource(R.string.hyper_news_off) to "")
        AlertDialog(
            onDismissRequest = { choosingFeed = false },
            containerColor = softColor(MaterialTheme.colorScheme.surfaceContainerHigh),
            modifier = Modifier.softGlass(MaterialTheme.shapes.extraLarge, MaterialTheme.colorScheme.surfaceContainerHigh, blur = false),
            title = { Text(stringResource(R.string.hyper_news_source)) },
            text = {
                Column {
                    options.forEach { (name, url) ->
                        Text(
                            if (url == feed) "$name  \u2713" else name,
                            Modifier.fillMaxWidth().clickable { choose(url) }.padding(vertical = 12.dp),
                        )
                    }
                    OutlinedTextField(custom, { custom = it }, singleLine = true, label = { Text("RSS https://") })
                }
            },
            confirmButton = {
                TextButton(onClick = { if (custom.trim().startsWith("https://")) choose(custom.trim()) }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { choosingFeed = false }) { Text(stringResource(R.string.cancel)) } },
        )
    }
}

/** Widgets on top of each other: swipe up or down to change, dots at the side. */
@Composable
private fun WidgetStack(count: Int, modifier: Modifier, page: @Composable (Int) -> Unit) {
    val pager = rememberPagerState { count }
    Box(modifier) {
        VerticalPager(pager, Modifier.fillMaxSize().clip(RoundedCornerShape(26.dp)), pageSpacing = 8.dp) { page(it) }
        Column(
            Modifier.align(Alignment.CenterEnd).padding(end = 4.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            repeat(count) { i ->
                Box(Modifier.size(4.dp).clip(CircleShape).background(VaultInk.copy(alpha = if (i == pager.currentPage) 0.7f else 0.25f)))
            }
        }
    }
}

/** How much RAM is free right now. */
@Composable
private fun MemoryCard(visible: State<Boolean>, modifier: Modifier) {
    val context = LocalContext.current
    val memory by produceState(0L to 1L, visible.value) {
        val manager = context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
        do {
            val info = ActivityManager.MemoryInfo()
            manager.getMemoryInfo(info)
            value = info.availMem to info.totalMem.coerceAtLeast(1L)
            delay(3000)
        } while (visible.value)
    }
    val (free, total) = memory
    Column(
        modifier.vaultCard().clickable { context.open(Intent(Settings.ACTION_APPLICATION_SETTINGS)) }.padding(18.dp),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(String.format(Locale.getDefault(), "%.2f GB", free / 1_073_741_824f), color = VaultInk, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Text(stringResource(R.string.hyper_memory), color = VaultInk.copy(alpha = 0.6f))
        Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(Color.Black.copy(alpha = 0.10f))) {
            Box(Modifier.fillMaxHeight().fillMaxWidth((1f - free.toFloat() / total).coerceIn(0f, 1f)).background(Color(0xFF3482FF)))
        }
    }
}

/** The widgets the person added: small ones two to a row, wide ones on their own. */
@Composable
private fun AddedWidgets(ids: List<String>, visible: State<Boolean>, editing: Boolean, onRemove: (String) -> Unit) {
    val kinds = ids.mapNotNull { id -> KINDS.firstOrNull { it.id == id } }
    val rows = mutableListOf<List<Kind>>()
    kinds.forEach { k ->
        val last = rows.lastOrNull()
        if (k.w < 4 && last != null && last.size == 1 && last[0].w < 4) rows[rows.lastIndex] = last + k
        else rows.add(listOf(k))
    }
    rows.forEach { row ->
        key(row.joinToString { it.id }) {
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                row.forEach { k ->
                    Box(Modifier.weight(1f).aspectRatio(k.w.toFloat() / k.h)) {
                        BuiltinWidget("hyper:${k.id}@vault", 0, visible, Modifier.fillMaxSize())
                        if (editing) Box(
                            Modifier.align(Alignment.TopEnd).size(28.dp).clip(CircleShape).background(Color(0xFFF2554D))
                                .clickable { onRemove(k.id) },
                            contentAlignment = Alignment.Center,
                        ) { Box(Modifier.size(12.dp, 2.dp).background(Color.White)) }
                    }
                }
                if (row.size == 1 && row[0].w < 4) Spacer(Modifier.weight(1f))
            }
        }
    }
}

/** Three small squares and a plus: add widgets. */
@Composable
private fun AddWidgetsGlyph() {
    Canvas(Modifier.size(20.dp)) {
        val s = size.minDimension
        val line = s * 0.09f
        fun square(x: Float, y: Float) =
            drawRoundRect(VaultInk, Offset(s * x, s * y), Size(s * 0.32f, s * 0.32f), CornerRadius(s * 0.1f), style = Stroke(line))
        square(0.07f, 0.07f)
        square(0.61f, 0.07f)
        square(0.07f, 0.61f)
        drawLine(VaultInk, Offset(s * 0.77f, s * 0.58f), Offset(s * 0.77f, s * 0.96f), line, StrokeCap.Round)
        drawLine(VaultInk, Offset(s * 0.58f, s * 0.77f), Offset(s * 0.96f, s * 0.77f), line, StrokeCap.Round)
    }
}
