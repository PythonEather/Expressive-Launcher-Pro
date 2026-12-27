@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class, androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.expressivelauncher.ui.home

import com.example.expressivelauncher.ui.components.softFill
import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.expressivelauncher.data.LockNotificationItem
import com.example.expressivelauncher.data.LockNotifications
import com.example.expressivelauncher.data.LockScreenOptions
import com.example.expressivelauncher.data.LockShortcut
import com.example.expressivelauncher.ui.LocalHaptics
import com.example.expressivelauncher.ui.components.BuiltinWallpaper
import com.example.expressivelauncher.ui.components.HapticGroup
import com.example.expressivelauncher.ui.components.HapticKind
import java.io.File
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private sealed interface HyperStage {
    data object View : HyperStage
    data object Pick : HyperStage
    data class Edit(val start: HyperLockStyle, val saved: Int?) : HyperStage
}

private data class LockNow(val hours: String, val minutes: String, val date: String)

private val Accent = Color(0xFF3482FF)
private val Panel = Color(0xF01D1E24)
private val Chip = Color(0x24FFFFFF)

private val Classic: List<HyperLockStyle> by lazy {
    val walls = BuiltinWallpaper.entries
    fun wall(i: Int) = "preset:${walls[i % walls.size].name}"
    listOf(
        HyperLockStyle(font = 1, width = 0.72f, height = 0.46f, hourColor = 0xFFFFF2B0.toInt(), minuteColor = 0xFFFFF2B0.toInt(), wall = wall(0)),
        HyperLockStyle(font = 0, effect = EFFECT_GLASS, alpha = 0.5f, width = 0.7f, height = 0.4f, wall = wall(1)),
        HyperLockStyle(font = 4, layout = 1, width = 0.84f, height = 0.42f, wall = wall(2)),
        HyperLockStyle(font = 2, effect = EFFECT_OVERLAP, width = 0.66f, height = 0.38f, minuteColor = 0xFFFFB74D.toInt(), wall = wall(3)),
        HyperLockStyle(font = 3, effect = EFFECT_OUTLINE, width = 0.58f, height = 0.34f, wall = wall(4)),
    )
}

@Composable
internal fun HyperLockScreen(
    options: LockScreenOptions,
    fallbackWall: ImageBitmap?,
    modifier: Modifier,
    onUnlock: (() -> Unit)?,
    authenticating: Boolean,
    editable: Boolean,
    onEditingChange: (Boolean) -> Unit,
) {
    val context = LocalContext.current
    val haptics = LocalHaptics.current
    val loaded = remember { HyperLockStore.load(context) }
    var sets by remember { mutableStateOf(loaded.first) }
    var active by remember { mutableIntStateOf(loaded.second) }
    var stage by remember { mutableStateOf<HyperStage>(HyperStage.View) }

    val (date, is24) = rememberTime(0)
    val now = remember(date, is24, options.date) {
        fun text(pattern: String) = SimpleDateFormat(pattern, Locale.getDefault()).format(date)
        LockNow(
            text(if (is24) "HH" else "hh"),
            text("mm"),
            if (options.date) text(DateFormat.getBestDateTimePattern(Locale.getDefault(), "EEE d MMM")) else "",
        )
    }

    fun go(next: HyperStage) {
        stage = next
        onEditingChange(next != HyperStage.View)
    }

    fun keep(list: List<HyperLockStyle>, index: Int) {
        sets = list
        active = index
        HyperLockStore.save(context, list, index)
    }

    if (stage != HyperStage.View) {
        BackHandler { go(if (stage is HyperStage.Edit) HyperStage.Pick else HyperStage.View) }
    }

    AnimatedContent(
        targetState = stage,
        transitionSpec = {
            val inward = targetState != HyperStage.View
            (fadeIn(tween(220)) + scaleIn(spring(dampingRatio = 0.82f, stiffness = 260f), initialScale = if (inward) 1.18f else 0.86f)) togetherWith
                (fadeOut(tween(160)) + scaleOut(spring(dampingRatio = 1f, stiffness = 320f), targetScale = if (inward) 0.82f else 1.12f))
        },
        modifier = modifier.background(Color.Black),
        label = "hyperLock",
    ) { current ->
        when (current) {
            HyperStage.View -> LockView(
                style = sets[active.coerceIn(0, sets.lastIndex)],
                fallback = fallbackWall,
                now = now,
                options = options,
                authenticating = authenticating,
                onUnlock = onUnlock,
                onLongPress = if (editable) {
                    {
                        haptics.play(HapticKind.HEAVY, HapticGroup.TOUCH)
                        go(HyperStage.Pick)
                    }
                } else null,
            )
            HyperStage.Pick -> Picker(
                sets = sets,
                active = active,
                fallback = fallbackWall,
                now = now,
                onExit = { go(HyperStage.View) },
                onApply = { page ->
                    if (page < sets.size) keep(sets, page) else keep(sets + Classic[page - sets.size], sets.size)
                    go(HyperStage.View)
                },
                onCustomize = { page ->
                    go(
                        if (page < sets.size) HyperStage.Edit(sets[page], page)
                        else HyperStage.Edit(Classic[page - sets.size], null),
                    )
                },
                onDelete = { page ->
                    if (sets.size > 1 && page < sets.size) {
                        haptics.play(HapticKind.HEAVY, HapticGroup.TOUCH)
                        val left = sets.filterIndexed { i, _ -> i != page }
                        keep(left, (if (page < active) active - 1 else active).coerceIn(0, left.lastIndex))
                    }
                },
            )
            is HyperStage.Edit -> Editor(
                start = current.start,
                fallback = fallbackWall,
                now = now,
                onCancel = { go(HyperStage.Pick) },
                onApply = { style ->
                    val saved = current.saved
                    if (saved != null && saved < sets.size) keep(sets.mapIndexed { i, s -> if (i == saved) style else s }, saved)
                    else keep(sets + style, sets.size)
                    go(HyperStage.View)
                },
            )
        }
    }
}

// ---------- Lock screen ----------

@Composable
private fun LockView(
    style: HyperLockStyle,
    fallback: ImageBitmap?,
    now: LockNow,
    options: LockScreenOptions,
    authenticating: Boolean,
    onUnlock: (() -> Unit)?,
    onLongPress: (() -> Unit)?,
) {
    val context = LocalContext.current
    val haptics = LocalHaptics.current
    val scope = rememberCoroutineScope()
    val wall = rememberHyperWall(style.wall, fallback)
    val notifications by LockNotifications.items.collectAsState()
    val unlock by rememberUpdatedState(onUnlock)
    val longPress by rememberUpdatedState(onLongPress)
    val lift = remember { Animatable(0f) }
    val enter = remember { Animatable(0f) }
    var wake by remember { mutableIntStateOf(0) }
    var tries by remember { mutableIntStateOf(0) }
    var torch by remember { mutableStateOf(false) }
    val owner = LocalLifecycleOwner.current

    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) wake++ }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) { wake++ }
        }
        owner.lifecycle.addObserver(observer)
        ContextCompat.registerReceiver(context, receiver, IntentFilter(Intent.ACTION_SCREEN_ON), ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            context.unregisterReceiver(receiver)
        }
    }
    LaunchedEffect(wake) {
        lift.snapTo(0f)
        enter.snapTo(0f)
        enter.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = 110f))
    }
    // The unlock was cancelled or is still waiting: bring the screen back
    LaunchedEffect(authenticating, tries) {
        if (!authenticating && tries > 0) {
            delay(700)
            lift.animateTo(0f, spring(dampingRatio = 0.75f, stiffness = 220f))
        }
    }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val height = constraints.maxHeight.toFloat()
        fun open() {
            val action = unlock ?: return
            haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
            scope.launch {
                lift.animateTo(-height * 0.5f, spring(dampingRatio = 1f, stiffness = 380f))
                tries++
                action()
            }
        }
        val gestures = Modifier
            .pointerInput(Unit) { detectTapGestures(onLongPress = { longPress?.invoke() }) }
            .pointerInput(height) {
                val speed = VelocityTracker()
                var total = 0f
                detectVerticalDragGestures(
                    onDragStart = { total = 0f; speed.resetTracking() },
                    onDragEnd = {
                        val fling = speed.calculateVelocity().y
                        if (total < -height * 0.18f || (fling < -1400f && total < -40f)) open()
                        else scope.launch { lift.animateTo(0f, spring(dampingRatio = 0.7f, stiffness = 260f)) }
                    },
                    onDragCancel = { scope.launch { lift.animateTo(0f) } },
                ) { change, dy ->
                    change.consume()
                    total = (total + dy).coerceAtMost(0f)
                    // The finger is tracked by total travel, since the views under it move too
                    speed.addPosition(change.uptimeMillis, Offset(0f, total))
                    scope.launch { lift.snapTo(total) }
                }
            }

        HyperLockFace(
            style, wall, now.hours, now.minutes, now.date,
            Modifier.fillMaxSize().then(gestures),
            enter = { enter.value },
            lift = { lift.value },
        )

        Column(
            Modifier.fillMaxSize().navigationBarsPadding().graphicsLayer {
                translationY = lift.value + (1f - enter.value) * 90.dp.toPx()
                alpha = enter.value.coerceIn(0f, 1f) * (1f + lift.value / (height * 0.4f)).coerceIn(0f, 1f)
            },
            verticalArrangement = Arrangement.Bottom,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            if (notifications.isNotEmpty()) {
                Alerts(notifications, style.alerts, onOpen = { item ->
                    runCatching { item.contentIntent?.send() }
                    open()
                })
                Spacer(Modifier.height(12.dp))
            }
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 36.dp, vertical = 22.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Shortcut(options.leftShortcut, torch) {
                    executeLockShortcut(options.leftShortcut, context, scope, torch, { torch = it }, ::open)
                }
                if (options.unlockStyle.hasButton) {
                    RoundButton(false, ::open) { Icon(Icons.Rounded.Fingerprint, "Unlock", tint = Color.White, modifier = Modifier.size(30.dp)) }
                } else {
                    Text("Swipe up to unlock", color = Color.White.copy(alpha = 0.7f), fontSize = 12.sp)
                }
                Shortcut(options.rightShortcut, torch) {
                    executeLockShortcut(options.rightShortcut, context, scope, torch, { torch = it }, ::open)
                }
            }
        }
    }
}

@Composable
private fun RoundButton(lit: Boolean, onClick: () -> Unit, content: @Composable () -> Unit) {
    val press = remember { MutableInteractionSource() }
    val pressed by press.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 1.22f else 1f, spring(dampingRatio = 0.5f, stiffness = 500f), label = "lockButton")
    Box(
        Modifier.size(54.dp).graphicsLayer { scaleX = scale; scaleY = scale }.clip(CircleShape)
            .softFill(if (lit) Color.White else Color.Black.copy(alpha = 0.34f), CircleShape)
            .clickable(press, indication = null, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { content() }
}

@Composable
private fun Shortcut(shortcut: LockShortcut, torch: Boolean, onClick: () -> Unit) {
    if (shortcut == LockShortcut.NONE) {
        Spacer(Modifier.size(54.dp))
        return
    }
    val lit = shortcut == LockShortcut.FLASHLIGHT && torch
    RoundButton(lit, onClick) { Icon(shortcut.icon(), null, tint = if (lit) Color.Black else Color.White) }
}

@Composable
private fun Alerts(items: List<LockNotificationItem>, mode: Int, onOpen: (LockNotificationItem) -> Unit) {
    var open by remember(mode) { mutableStateOf(mode == 0) }
    AnimatedContent(
        targetState = open,
        transitionSpec = {
            (fadeIn(tween(200)) + slideInVertically(spring(dampingRatio = 0.8f, stiffness = 320f)) { it / 3 }) togetherWith fadeOut(tween(120))
        },
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp).animateContentSize(),
        label = "alerts",
    ) { expanded ->
        if (expanded) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                if (mode != 0) {
                    Text(
                        "Show less", color = Color.White, fontSize = 12.sp,
                        modifier = Modifier.padding(bottom = 6.dp).clip(CircleShape).softFill(Color.Black.copy(alpha = 0.34f), CircleShape)
                            .clickable { open = false }.padding(horizontal = 14.dp, vertical = 6.dp),
                    )
                }
                LazyColumn(Modifier.fillMaxWidth().heightIn(max = 280.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(items, key = { it.key }) { item ->
                        Box(Modifier.animateItem()) { AlertCard(item) { onOpen(item) } }
                    }
                }
            }
        } else if (mode == 2) {
            Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    if (items.size == 1) "1 notification" else "${items.size} notifications",
                    color = Color.White, fontSize = 13.sp,
                    modifier = Modifier.clip(CircleShape).softFill(Color.Black.copy(alpha = 0.4f), CircleShape)
                        .clickable { open = true }.padding(horizontal = 18.dp, vertical = 9.dp),
                )
            }
        } else {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                key(items.first().key) {
                    AlertCard(items.first()) { if (items.size == 1) onOpen(items.first()) else open = true }
                }
                repeat(minOf(items.size - 1, 2)) { depth ->
                    Box(
                        Modifier.fillMaxWidth(0.9f - depth * 0.1f).height(9.dp)
                            .clip(RoundedCornerShape(bottomStart = 18.dp, bottomEnd = 18.dp))
                            .softFill(Color(0xFF2A2B33).copy(alpha = 0.7f - depth * 0.2f), RoundedCornerShape(bottomStart = 18.dp, bottomEnd = 18.dp)),
                    )
                }
            }
        }
    }
}

@Composable
private fun AlertCard(item: LockNotificationItem, onClick: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val slide = remember { Animatable(0f) }
    val click by rememberUpdatedState(onClick)
    val icon = remember(item.packageName) {
        runCatching { context.packageManager.getApplicationIcon(item.packageName).toBitmap(96, 96).asImageBitmap() }.getOrNull()
    }
    Row(
        Modifier.fillMaxWidth()
            .graphicsLayer {
                translationX = slide.value
                alpha = 1f - (abs(slide.value) / size.width.coerceAtLeast(1f)).coerceIn(0f, 1f)
            }
            .pointerInput(item.key) {
                var total = 0f
                detectHorizontalDragGestures(
                    onDragStart = { total = slide.value },
                    onDragEnd = {
                        scope.launch {
                            if (abs(total) > size.width * 0.35f) {
                                slide.animateTo(if (total > 0) size.width.toFloat() else -size.width.toFloat(), tween(160))
                                LockNotifications.dismiss(item.key)
                            } else {
                                slide.animateTo(0f, spring(dampingRatio = 0.7f, stiffness = 380f))
                            }
                        }
                    },
                    onDragCancel = { scope.launch { slide.animateTo(0f) } },
                ) { change, dx ->
                    change.consume()
                    total += dx
                    scope.launch { slide.snapTo(total) }
                }
            }
            .clip(RoundedCornerShape(22.dp))
            .softFill(Color(0xFF2A2B33).copy(alpha = 0.82f), RoundedCornerShape(22.dp))
            .clickable { click() }
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (icon != null) Image(icon, null, Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)))
        Column(Modifier.weight(1f)) {
            Text(item.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(item.text, color = Color.White.copy(alpha = 0.75f), fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}

// ---------- My sets and Classic ----------

@Composable
private fun Picker(
    sets: List<HyperLockStyle>,
    active: Int,
    fallback: ImageBitmap?,
    now: LockNow,
    onExit: () -> Unit,
    onApply: (Int) -> Unit,
    onCustomize: (Int) -> Unit,
    onDelete: (Int) -> Unit,
) {
    val haptics = LocalHaptics.current
    val pages = sets + Classic
    val pager = rememberPagerState(initialPage = active.coerceIn(0, sets.lastIndex)) { sets.size + Classic.size }
    val screen = LocalWindowInfo.current.containerSize
    val ratio = screen.width.toFloat() / screen.height.coerceAtLeast(1)
    LaunchedEffect(pager) {
        var first = true
        snapshotFlow { pager.currentPage }.collect {
            if (!first) haptics.play(HapticKind.TICK, HapticGroup.TOUCH)
            first = false
        }
    }
    Column(Modifier.fillMaxSize().background(Color(0xFF17181C)).systemBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            Pill("Exit", Chip, onExit)
            Pill("Apply", Accent) { onApply(pager.currentPage) }
        }
        AnimatedContent(pager.currentPage < sets.size, transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(120)) }, label = "group") {
            Text(if (it) "My sets" else "Classic", color = Color.White, fontSize = 20.sp)
        }
        HorizontalPager(
            state = pager,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 66.dp),
            pageSpacing = 14.dp,
        ) { page ->
            val style = pages.getOrNull(page) ?: return@HorizontalPager
            val wall = rememberHyperWall(style.wall, fallback)
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Box(
                    Modifier.fillMaxWidth().aspectRatio(ratio)
                        .graphicsLayer {
                            val away = abs((pager.currentPage - page) + pager.currentPageOffsetFraction).coerceAtMost(1f)
                            scaleX = 1f - 0.14f * away
                            scaleY = scaleX
                            alpha = 1f - 0.45f * away
                        }
                        .clip(RoundedCornerShape(28.dp))
                        .combinedClickable(
                            onClick = { onApply(page) },
                            onLongClick = { onDelete(page) },
                        ),
                ) {
                    HyperLockFace(style, wall, now.hours, now.minutes, now.date, Modifier.fillMaxSize())
                    Box(Modifier.align(Alignment.BottomCenter).padding(14.dp)) {
                        Pill("Customize", Color.Black.copy(alpha = 0.45f)) { onCustomize(page) }
                    }
                }
            }
        }
        Text(
            if (sets.size > 1) "Hold one of your sets to delete it" else "Swipe for more styles",
            color = Color.White.copy(alpha = 0.5f), fontSize = 12.sp, modifier = Modifier.padding(16.dp),
        )
    }
}

@Composable
private fun Pill(label: String, color: Color, onClick: () -> Unit) {
    Text(
        label, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium,
        modifier = Modifier.clip(CircleShape).softFill(color, CircleShape).clickable(onClick = onClick).padding(horizontal = 22.dp, vertical = 10.dp),
    )
}

// ---------- Editor ----------

@Composable
private fun Editor(
    start: HyperLockStyle,
    fallback: ImageBitmap?,
    now: LockNow,
    onCancel: () -> Unit,
    onApply: (HyperLockStyle) -> Unit,
) {
    val context = LocalContext.current
    val haptics = LocalHaptics.current
    val scope = rememberCoroutineScope()
    var draft by remember { mutableStateOf(start) }
    var sheet by remember { mutableStateOf(false) }
    var writing by remember { mutableStateOf(false) }
    val wall = rememberHyperWall(draft.wall, fallback)
    val screen = LocalWindowInfo.current.containerSize
    val ratio = screen.width.toFloat() / screen.height.coerceAtLeast(1)
    // A small bounce whenever the look of the clock changes
    val pop = remember { Animatable(1f) }
    LaunchedEffect(draft.font, draft.layout, draft.effect) {
        pop.snapTo(0.6f)
        pop.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 300f))
    }
    val shrink by animateFloatAsState(if (sheet) 0.62f else 1f, spring(dampingRatio = 0.85f, stiffness = 280f), label = "preview")

    val use: (android.net.Uri?) -> Unit = { uri ->
        if (uri != null) scope.launch {
            val name = "hyper_lock_${System.currentTimeMillis()}.img"
            val copied = withContext(Dispatchers.IO) {
                runCatching {
                    context.contentResolver.openInputStream(uri)!!.use { input ->
                        File(context.filesDir, name).outputStream().use { input.copyTo(it) }
                    }
                }.isSuccess
            }
            if (copied) draft = draft.copy(wall = "file:$name", zoom = 1f, panX = 0f, panY = 0f)
        }
    }
    val photos = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia(), use)
    val files = rememberLauncherForActivityResult(ActivityResultContracts.GetContent(), use)
    fun launchPicker() {
        val ok = runCatching { photos.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }.isSuccess
        if (!ok) runCatching { files.launch("image/*") }
    }
    fun pickPhoto() {
        val keyguard = context.getSystemService(KeyguardManager::class.java)
        val activity = context.findActivity()
        // Android opens no gallery over a locked screen, so unlock first
        if (keyguard != null && keyguard.isKeyguardLocked && activity != null) {
            keyguard.requestDismissKeyguard(activity, object : KeyguardManager.KeyguardDismissCallback() {
                override fun onDismissSucceeded() { activity.runOnUiThread { launchPicker() } }
            })
        } else launchPicker()
    }

    Box(Modifier.fillMaxSize().background(Color(0xFF17181C))) {
        Column(Modifier.fillMaxSize().systemBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                Pill("Cancel", Chip, onCancel)
                Pill("Apply", Accent) { onApply(draft) }
            }
            Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.TopCenter) {
                BoxWithConstraints(
                    Modifier.fillMaxHeight().aspectRatio(ratio, matchHeightConstraintsFirst = true)
                        .graphicsLayer {
                            scaleX = shrink
                            scaleY = shrink
                            transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 0f)
                        }
                        .clip(RoundedCornerShape(30.dp)),
                ) {
                    val w = constraints.maxWidth.toFloat()
                    val h = constraints.maxHeight.toFloat()
                    HyperLockFace(
                        draft, wall, now.hours, now.minutes, now.date,
                        Modifier.fillMaxSize().pointerInput(w, h) {
                            detectTransformGestures { _, pan, zoom, _ ->
                                draft = draft.copy(
                                    zoom = (draft.zoom * zoom).coerceIn(1f, 3f),
                                    panX = (draft.panX + pan.x / w).coerceIn(-1f, 1f),
                                    panY = (draft.panY + pan.y / h).coerceIn(-1f, 1f),
                                )
                            }
                        },
                        enter = { pop.value },
                    )
                    Text(
                        "Zoom and pan with two fingers", color = Color.White.copy(alpha = 0.6f), fontSize = 10.sp,
                        modifier = Modifier.align(Alignment.TopCenter).padding(top = 10.dp),
                    )
                    val box = hyperClockBox(draft, w, h)
                    val density = LocalDensity.current
                    Box(
                        Modifier
                            .offset { IntOffset(box.left.roundToInt(), box.top.roundToInt()) }
                            .size(with(density) { box.width().toDp() }, with(density) { box.height().toDp() })
                            .border(1.dp, Color.White.copy(alpha = 0.7f), RoundedCornerShape(18.dp))
                            .pointerInput(h) {
                                detectDragGestures { change, delta ->
                                    change.consume()
                                    draft = draft.copy(top = (draft.top + delta.y / h).coerceIn(0.09f, 0.5f))
                                }
                            }
                            .clickable(remember { MutableInteractionSource() }, indication = null) {
                                haptics.play(HapticKind.CLICK, HapticGroup.TOUCH)
                                sheet = true
                            },
                    ) {
                        // Corner handle: drag to resize the clock
                        Canvas(
                            Modifier.align(Alignment.BottomEnd).size(40.dp).pointerInput(w, h) {
                                detectDragGestures { change, delta ->
                                    change.consume()
                                    val tall = if (draft.layout == 1) 0.42f else 1f
                                    draft = draft.copy(
                                        width = (draft.width + delta.x * 2f / w).coerceIn(0.3f, 0.92f),
                                        height = (draft.height + delta.y / h / tall).coerceIn(0.14f, 0.56f),
                                    )
                                }
                            },
                        ) {
                            drawArc(
                                Color.White, 0f, 90f, false,
                                topLeft = Offset(size.width * 0.1f, size.height * 0.1f),
                                size = androidx.compose.ui.geometry.Size(size.width * 0.8f, size.height * 0.8f),
                                style = Stroke(4.dp.toPx(), cap = StrokeCap.Round),
                            )
                        }
                    }
                    Text(
                        if (draft.signature.isEmpty()) "Tap to enter signature" else "Edit signature",
                        color = Color.White, fontSize = 10.sp,
                        modifier = Modifier.align(Alignment.TopCenter)
                            .offset { IntOffset(0, (box.bottom + w * 0.11f).roundToInt()) }
                            .clip(CircleShape).softFill(Color.Black.copy(alpha = 0.35f), CircleShape)
                            .clickable { writing = true }.padding(horizontal = 12.dp, vertical = 5.dp),
                    )
                }
            }
            Row(Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Pill("Photo", Chip) { pickPhoto() }
                Pill("Wallpaper", Chip) {
                    val walls = BuiltinWallpaper.entries
                    val at = walls.indexOfFirst { "preset:${it.name}" == draft.wall }
                    draft = draft.copy(wall = "preset:${walls[(at + 1) % walls.size].name}", zoom = 1f, panX = 0f, panY = 0f)
                }
                Pill("Clock", Accent) { sheet = true }
            }
        }
        AnimatedVisibility(
            visible = sheet,
            modifier = Modifier.align(Alignment.BottomCenter),
            enter = slideInVertically(spring(dampingRatio = 0.85f, stiffness = 300f)) { it } + fadeIn(),
            exit = slideOutVertically(tween(200)) { it } + fadeOut(),
        ) {
            ClockSheet(draft, onChange = { draft = it }, onClose = { sheet = false })
        }
    }
    if (sheet) BackHandler { sheet = false }
    if (writing) {
        var text by remember { mutableStateOf(draft.signature) }
        AlertDialog(
            onDismissRequest = { writing = false },
            title = { Text("Signature") },
            text = { OutlinedTextField(text, { text = it.take(40) }, singleLine = true) },
            confirmButton = { TextButton(onClick = { draft = draft.copy(signature = text.trim()); writing = false }) { Text("Done") } },
            dismissButton = { TextButton(onClick = { writing = false }) { Text("Cancel") } },
        )
    }
}

private val Swatches = listOf(
    -1, 0xFFFFF2B0.toInt(), 0xFFE6FF9E.toInt(), 0xFFB9FFC2.toInt(), 0xFFA8FFF0.toInt(), 0xFFBFDFFF.toInt(),
    0xFFD9C8FF.toInt(), 0xFFFFC4E1.toInt(), 0xFFFF8A65.toInt(), 0xFFFFC107.toInt(), 0xFF111111.toInt(),
)

@Composable
private fun ClockSheet(style: HyperLockStyle, onChange: (HyperLockStyle) -> Unit, onClose: () -> Unit) {
    var font by remember { mutableStateOf(true) }
    Column(
        Modifier.fillMaxWidth().fillMaxHeight(0.46f)
            .clip(RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)).softFill(Panel, RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp))
            // Touches stay on the sheet instead of reaching the preview behind it
            .clickable(remember { MutableInteractionSource() }, indication = null) {}
            .navigationBarsPadding().padding(horizontal = 18.dp, vertical = 12.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            Pill("✕", Chip, onClose)
            Row(Modifier.clip(CircleShape).softFill(Chip, CircleShape).padding(3.dp)) {
                Pill("Clock", if (!font) Chip else Color.Transparent) { font = false }
                Pill("Font", if (font) Chip else Color.Transparent) { font = true }
            }
            Spacer(Modifier.width(56.dp))
        }
        AnimatedContent(font, transitionSpec = { fadeIn(tween(180)) togetherWith fadeOut(tween(100)) }, label = "tab") { fonts ->
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Spacer(Modifier.height(4.dp))
                if (fonts) {
                    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        HyperClockFonts.indices.forEach { i -> FontChip(i, style.font == i) { onChange(style.copy(font = i)) } }
                    }
                    Label("Size")
                    Slider(
                        value = style.height,
                        onValueChange = {
                            val grow = it / style.height.coerceAtLeast(0.01f)
                            onChange(style.copy(height = it, width = (style.width * grow).coerceIn(0.3f, 0.92f)))
                        },
                        valueRange = 0.14f..0.56f,
                    )
                    Label("Effects")
                    Choices(listOf("Solid", "Blend", "Glass", "Outline", "Overlap"), style.effect) {
                        onChange(style.copy(effect = it, alpha = if (it == EFFECT_GLASS) 0.45f else 0.95f))
                    }
                    Label("Transparency")
                    Slider(value = 1.15f - style.alpha, onValueChange = { onChange(style.copy(alpha = 1.15f - it)) }, valueRange = 0.15f..1f)
                } else {
                    Label("Layout")
                    Choices(listOf("Stacked", "One line"), style.layout) { onChange(style.copy(layout = it)) }
                    Label("Hours")
                    Colors(style.hourColor) { onChange(style.copy(hourColor = it)) }
                    Label("Minutes")
                    Colors(style.minuteColor) { onChange(style.copy(minuteColor = it)) }
                    Label("Notifications")
                    Choices(listOf("List", "Stack", "Number"), style.alerts) { onChange(style.copy(alerts = it)) }
                }
            }
        }
    }
}

@Composable
private fun Label(text: String) = Text(text, color = Color.White.copy(alpha = 0.6f), fontSize = 12.sp)

@Composable
private fun Choices(labels: List<String>, selected: Int, onPick: (Int) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        labels.forEachIndexed { i, label ->
            Text(
                label, color = Color.White, fontSize = 13.sp,
                modifier = Modifier.clip(RoundedCornerShape(14.dp)).softFill(Chip, RoundedCornerShape(14.dp))
                    .border(2.dp, if (i == selected) Accent else Color.Transparent, RoundedCornerShape(14.dp))
                    .clickable { onPick(i) }.padding(horizontal = 16.dp, vertical = 10.dp),
            )
        }
    }
}

@Composable
private fun FontChip(index: Int, selected: Boolean, onClick: () -> Unit) {
    Canvas(
        Modifier.size(56.dp).clip(RoundedCornerShape(16.dp)).softFill(Chip, RoundedCornerShape(16.dp))
            .border(2.dp, if (selected) Accent else Color.Transparent, RoundedCornerShape(16.dp))
            .clickable(onClick = onClick),
    ) {
        val area = android.graphics.RectF(size.width * 0.22f, size.height * 0.3f, size.width * 0.78f, size.height * 0.7f)
        drawIntoCanvas {
            val paint = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE }
            it.nativeCanvas.drawPath(hyperDigits("35", HyperClockFonts[index], area), paint)
        }
    }
}

@Composable
private fun Colors(selected: Int, onPick: (Int) -> Unit) {
    Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Swatches.forEach { color ->
            Box(
                Modifier.size(30.dp).clip(CircleShape)
                    .border(2.dp, if (color == selected) Accent else Color.Transparent, CircleShape)
                    .padding(4.dp).clip(CircleShape).background(Color(color))
                    .clickable { onPick(color) },
            )
        }
    }
}
