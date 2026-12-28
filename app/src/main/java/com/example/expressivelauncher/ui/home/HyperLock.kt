package com.example.expressivelauncher.ui.home

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.expressivelauncher.data.LockNotifications
import com.example.expressivelauncher.data.LockScreenOptions
import com.example.expressivelauncher.data.LockShortcut
import com.example.expressivelauncher.data.Permissions
import com.example.expressivelauncher.ui.LocalHaptics
import com.example.expressivelauncher.ui.components.HapticGroup
import com.example.expressivelauncher.ui.components.HapticKind
import java.util.Date
import kotlin.math.roundToInt
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private sealed interface HyperStage {
    data object View : HyperStage
    data object Pick : HyperStage
    data class Edit(val start: HyperLockStyle, val saved: Int?) : HyperStage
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
    val (now, is24) = rememberTime(0)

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

    val current = sets[active.coerceIn(0, sets.lastIndex)]
    run {
        AnimatedContent(
            targetState = stage,
            transitionSpec = {
                // Holding the screen shrinks it into the middle card of the gallery, and back
                val zoom = spring<Float>(dampingRatio = 0.86f, stiffness = 240f)
                val (from, to) = when {
                    initialState == HyperStage.View -> 1.5f to 0.65f
                    targetState == HyperStage.View -> 0.65f to 1.5f
                    targetState is HyperStage.Edit -> 0.88f to 1.12f
                    else -> 1.12f to 0.88f
                }
                (fadeIn(tween(220)) + scaleIn(zoom, initialScale = from)) togetherWith
                    (fadeOut(tween(170)) + scaleOut(zoom, targetScale = to))
            },
            modifier = modifier.background(Color.Black),
            label = "hyperLock",
        ) { shown ->
            when (shown) {
                HyperStage.View -> LockGlassScope(current, fallbackWall, options.hyperGlass) { LockView(
                    style = current,
                    fallback = fallbackWall,
                    now = now,
                    is24 = is24,
                    options = options,
                    authenticating = authenticating,
                    onUnlock = onUnlock,
                    onLongPress = if (editable) {
                        {
                            haptics.play(HapticKind.HEAVY, HapticGroup.TOUCH)
                            go(HyperStage.Pick)
                        }
                    } else null,
                ) }
                HyperStage.Pick -> HyperGallery(
                    sets = sets,
                    active = active,
                    fallback = fallbackWall,
                    now = now,
                    is24 = is24,
                    showDate = options.date,
                    glass = options.hyperGlass,
                    onExit = { go(HyperStage.View) },
                    onApply = { style, saved ->
                        if (saved != null) keep(sets, saved) else keep(sets + style, sets.size)
                        go(HyperStage.View)
                    },
                    onCustomize = { style, saved -> go(HyperStage.Edit(style, saved)) },
                    onDelete = { index ->
                        if (sets.size > 1 && index < sets.size) {
                            haptics.play(HapticKind.HEAVY, HapticGroup.TOUCH)
                            val left = sets.filterIndexed { i, _ -> i != index }
                            keep(left, (if (index < active) active - 1 else active).coerceIn(0, left.lastIndex))
                        }
                    },
                )
                is HyperStage.Edit -> HyperEditor(
                    start = shown.start,
                    fallback = fallbackWall,
                    now = now,
                    is24 = is24,
                    showDate = options.date,
                    glass = options.hyperGlass,
                    onCancel = { go(HyperStage.Pick) },
                    onApply = { style ->
                        val saved = shown.saved
                        if (saved != null && saved < sets.size) keep(sets.mapIndexed { i, s -> if (i == saved) style else s }, saved)
                        else keep(sets + style, sets.size)
                        go(HyperStage.View)
                    },
                )
            }
        }
    }
}

// ---------- Lock screen ----------

@Composable
private fun LockView(
    style: HyperLockStyle,
    fallback: ImageBitmap?,
    now: Date,
    is24: Boolean,
    options: LockScreenOptions,
    authenticating: Boolean,
    onUnlock: (() -> Unit)?,
    onLongPress: (() -> Unit)?,
) {
    val context = LocalContext.current
    val haptics = LocalHaptics.current
    val density = LocalDensity.current
    val scope = rememberCoroutineScope()
    val wall = rememberHyperWall(style.wall, fallback)
    val time = remember(now, is24) { clockTime(context, now, is24) }
    val date = remember(now, options.date, style.dateStyle) { if (options.date) hyperDate(now, style.dateStyle) else "" }
    val notifications by LockNotifications.items.collectAsState()
    val unlock by rememberUpdatedState(onUnlock)
    val longPress by rememberUpdatedState(onLongPress)
    val lift = remember { Animatable(0f) }
    val enter = remember { Animatable(0f) }
    var wake by remember { mutableIntStateOf(0) }
    var tries by remember { mutableIntStateOf(0) }
    var torch by remember { mutableStateOf(false) }
    var expanded by remember { mutableStateOf(false) }
    var stackHeight by remember { mutableIntStateOf(0) }
    val owner = LocalLifecycleOwner.current

    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) wake++ }
        val receiver = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                // Folded while the screen is off, so it never wakes up showing the open list
                if (i.action == Intent.ACTION_SCREEN_OFF) expanded = false else wake++
            }
        }
        owner.lifecycle.addObserver(observer)
        val screenChanges = IntentFilter(Intent.ACTION_SCREEN_ON).apply { addAction(Intent.ACTION_SCREEN_OFF) }
        ContextCompat.registerReceiver(context, receiver, screenChanges, ContextCompat.RECEIVER_NOT_EXPORTED)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            context.unregisterReceiver(receiver)
        }
    }
    LaunchedEffect(wake) {
        expanded = false
        lift.snapTo(0f)
        enter.snapTo(0f)
        // The always-on style rise is slower, so the small clock is seen before it grows
        enter.animateTo(1f, spring(dampingRatio = 0.8f, stiffness = if (style.wake == WAKE_RISE) 70f else 110f))
    }
    // The unlock was cancelled or is still waiting: bring the screen back
    LaunchedEffect(authenticating, tries) {
        if (!authenticating && tries > 0) {
            delay(700)
            lift.animateTo(0f, spring(dampingRatio = 0.75f, stiffness = 220f))
        }
    }
    LaunchedEffect(notifications.isEmpty()) { if (notifications.isEmpty()) expanded = false }
    if (expanded) BackHandler { expanded = false }

    // A long list, or an opened stack, shrinks the clock into one line at the top
    val crowded = notifications.isNotEmpty() && (expanded || (style.alerts == 0 && notifications.size > 1))
    val compact by animateFloatAsState(if (crowded) 1f else 0f, spring(dampingRatio = 0.86f, stiffness = 220f), label = "clockShrink")

    BoxWithConstraints(Modifier.fillMaxSize().lockGlassFrame()) {
        val width = constraints.maxWidth.toFloat()
        val height = constraints.maxHeight.toFloat()
        // A tall clock stops above the notifications
        val room = if (notifications.isEmpty() || crowded) height * 0.86f else height - stackHeight - width * 0.14f
        val floor by animateFloatAsState(room, spring(dampingRatio = 0.86f, stiffness = 220f), label = "clockFloor")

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
            .pointerInput(Unit) {
                // A tap on the wallpaper folds an opened stack
                detectTapGestures(onTap = { expanded = false }, onLongPress = { longPress?.invoke() })
            }
            .pointerInput(height) {
                val speed = VelocityTracker()
                var total = 0f
                detectVerticalDragGestures(
                    onDragStart = { total = 0f; speed.resetTracking() },
                    onDragEnd = {
                        val fling = speed.calculateVelocity().y
                        if (expanded && total > 48.dp.toPx()) {
                            expanded = false
                        } else if (total < -height * 0.18f || (fling < -1400f && total < -40f)) {
                            open()
                        } else {
                            scope.launch { lift.animateTo(0f, spring(dampingRatio = 0.7f, stiffness = 260f)) }
                        }
                    },
                    onDragCancel = { scope.launch { lift.animateTo(0f) } },
                ) { change, dy ->
                    change.consume()
                    total += dy
                    if (!expanded) total = total.coerceAtMost(0f)
                    // The finger is tracked by total travel, since the views under it move too
                    speed.addPosition(change.uptimeMillis, Offset(0f, total))
                    val up = total.coerceAtMost(0f)
                    scope.launch { lift.snapTo(up) }
                }
            }

        HyperLockFace(
            style, wall, time, date,
            Modifier.fillMaxSize().then(gestures),
            wake = style.wake,
            enter = { enter.value },
            lift = { lift.value },
            compact = { compact },
            floor = { floor },
            leave = { -lift.value / (height * 0.5f) },
        )

        Column(
            Modifier.fillMaxSize().navigationBarsPadding().offset {
                IntOffset(0, (lift.value + (1f - enter.value) * 24.dp.toPx()).roundToInt())
            }.graphicsLayer {
                alpha = enter.value.coerceIn(0f, 1f) * (1f + lift.value / (height * 0.4f)).coerceIn(0f, 1f)
            },
            verticalArrangement = Arrangement.Bottom,
        ) {
            Column(
                Modifier.fillMaxWidth().onSizeChanged { stackHeight = it.height },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (!Permissions.hasNotificationAccess(context)) {
                    Text(
                        "Notification access is off. Turn it on in Lock screen settings.",
                        color = Color.White, fontSize = 12.sp,
                        modifier = Modifier.padding(horizontal = 24.dp)
                            .lockGlass(CircleShape, Color.Black.copy(alpha = 0.45f))
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                    )
                }
                HyperNotifications(
                    items = notifications,
                    mode = style.alerts,
                    expanded = expanded,
                    onExpanded = {
                        haptics.play(HapticKind.TICK, HapticGroup.TOUCH)
                        expanded = it
                    },
                    listHeight = with(density) { (height * 0.56f).toDp() },
                    onOpen = { item ->
                        runCatching { item.contentIntent?.send() }
                        open()
                    },
                )
                Spacer(Modifier.height(12.dp))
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
}

@Composable
private fun RoundButton(lit: Boolean, onClick: () -> Unit, content: @Composable () -> Unit) {
    val press = remember { MutableInteractionSource() }
    val pressed by press.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 1.22f else 1f, spring(dampingRatio = 0.5f, stiffness = 500f), label = "lockButton")
    val fill = if (lit) Modifier.clip(CircleShape).background(Color.White) else Modifier.lockGlass(CircleShape, Color.Black.copy(alpha = 0.34f))
    Box(
        Modifier.size(54.dp).graphicsLayer { scaleX = scale; scaleY = scale }.then(fill)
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
