@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.example.expressivelauncher.ui.home

import com.example.expressivelauncher.ui.components.SoftSheet
import com.example.expressivelauncher.ui.components.softFill
import com.example.expressivelauncher.ui.components.hyperSoftLight
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.expressivelauncher.LauncherViewModel
import com.example.expressivelauncher.data.HomeItem
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Which stack view is open. */
internal data class StackView(val id: String, val edit: Boolean)

/** How far the top card of a stack is pulled: -1 is one card height up, 1 is down. */
internal object StackPull {
    var id by mutableStateOf<String?>(null)
        private set
    var from by mutableIntStateOf(0)
        private set
    var value by mutableFloatStateOf(0f)
        private set

    /** The stack whose cards are in the stack view, so its cell is hidden. */
    var openId by mutableStateOf<String?>(null)
    private var job: Job? = null

    /** A turn that is still animating; a new swipe applies it at once, so quick flicks are not lost. */
    private var pending: (() -> Unit)? = null
    private var next = 0

    fun clear() {
        value = 0f
        id = null
    }

    fun start(itemId: String, stackPos: Int) {
        job?.cancel()
        var at = stackPos
        pending?.let {
            it()
            if (id == itemId) at = next
        }
        pending = null
        value = 0f
        from = at
        id = itemId
    }

    fun drag(to: Float) {
        value = to.coerceIn(-1f, 1f)
    }

    /** [speed] is in card heights per second. A short pull or a flick turns the stack of [cards]. */
    fun release(scope: CoroutineScope, speed: Float, cards: Int, commit: (Boolean) -> Unit) {
        val start = value
        val flick = start + speed * 0.1f
        val turn = abs(flick) > 0.16f && flick * start > 0f
        val target = if (!turn) 0f else if (start < 0f) -1f else 1f
        if (turn) {
            val forward = start < 0f
            next = (from + if (forward) 1 else cards - 1) % cards
            pending = { commit(forward) }
        }
        job = scope.launch {
            animate(start, target, speed.coerceIn(-8f, 8f), spring(dampingRatio = 1f, stiffness = 500f, visibilityThreshold = 0.01f)) { v, _ ->
                value = v
            }
            // The pull stays until the new stack position arrives, so the old card cannot flash
            val apply = pending
            pending = null
            if (apply != null) apply() else id = null
        }
    }
}

/** A widget or a Hyper stack: the top card follows the finger and the next one waits underneath. */
@Composable
internal fun HyperStackBox(item: HomeItem, content: @Composable (HomeItem) -> Unit) {
    val pulling by remember(item.id, item.stackPos) { derivedStateOf { StackPull.id == item.id && StackPull.from == item.stackPos } }
    val hidden by remember(item.id) { derivedStateOf { StackPull.openId == item.id } }
    val up by remember { derivedStateOf { StackPull.value < 0f } }
    val under = if (pulling && item.stack.isNotEmpty()) item.rotated(up) else null
    val dots by animateFloatAsState(
        if (pulling) 1f else 0f,
        if (pulling) tween(120) else tween(260, delayMillis = 900),
        label = "stackDots",
    )
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = if (hidden) 0f else 1f }) {
        val topKey = "${item.widgetId}|${item.provider}"
        // Once the new position is on screen the finished pull is dropped
        LaunchedEffect(item.stackPos) {
            if (StackPull.id == item.id && StackPull.from != item.stackPos) StackPull.clear()
        }
        listOfNotNull(under, item).forEach { card ->
            val top = card === item
            val own = "${card.widgetId}|${card.provider}"
            // One key per card: the card underneath keeps its content when it becomes the top one
            key(if (!top && own == topKey) "$own#under" else own) {
                Box(
                    Modifier.fillMaxSize().graphicsLayer {
                        val v = if (pulling) StackPull.value else 0f
                        val p = abs(v).coerceIn(0f, 1f)
                        fun ease(t: Float) = t.coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }
                        if (top) {
                            // Lifts a little and melts away; the next card is already in place under it
                            translationY = v.coerceIn(-1f, 1f) * size.height * 0.55f
                            scaleX = 1f - 0.08f * p
                            scaleY = scaleX
                            alpha = 1f - ease((p - 0.08f) / 0.72f)
                        } else {
                            scaleX = 0.9f + 0.1f * p
                            scaleY = scaleX
                            alpha = ease((p - 0.04f) / 0.56f)
                        }
                    },
                ) { content(card) }
            }
        }
        if (item.stack.isNotEmpty()) {
            Column(
                Modifier.align(Alignment.CenterEnd).offset(x = 3.dp).graphicsLayer { alpha = dots },
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                repeat(item.stack.size + 1) { i ->
                    Box(Modifier.size(5.dp).clip(CircleShape).background(Color.White.copy(alpha = if (i == item.stackPos) 1f else 0.4f)))
                }
            }
        }
    }
}

private fun cardKeys(order: List<String>) = order.mapIndexed { i, e -> "$e#${order.take(i).count { it == e }}" }

/** Every card of one stack in a column. Tap shows a card; in edit mode hold and drag to reorder. */
@Composable
internal fun HyperStackOverlay(
    vm: LauncherViewModel,
    item: HomeItem,
    origin: Rect,
    startEdit: Boolean,
    onClose: () -> Unit,
) {
    val scope = rememberCoroutineScope()
    val density = LocalDensity.current
    val progress = remember { Animatable(0f) }
    var edit by remember { mutableStateOf(startEdit) }
    var adding by remember { mutableStateOf(false) }
    var closing by remember { mutableStateOf(false) }
    val entries = item.entries()
    var order by remember(entries) { mutableStateOf(entries) }
    var dragKey by remember { mutableStateOf<String?>(null) }
    var dragY by remember { mutableFloatStateOf(0f) }

    DisposableEffect(item.id) {
        StackPull.openId = item.id
        onDispose { StackPull.openId = null }
    }
    LaunchedEffect(Unit) { progress.animateTo(1f, spring(dampingRatio = 0.82f, stiffness = 260f)) }
    fun close() {
        if (closing) return
        closing = true
        scope.launch {
            progress.animateTo(0f, spring(dampingRatio = 1f, stiffness = 420f))
            onClose()
        }
    }
    BackHandler { close() }

    BoxWithConstraints(Modifier.fillMaxSize()) {
        val screenW = constraints.maxWidth.toFloat()
        val screenH = constraints.maxHeight.toFloat()
        val fit = minOf(1f, screenH * 0.3f / origin.height.coerceAtLeast(1f))
        val cardW = origin.width * fit
        val cardH = origin.height * fit
        val gap = with(density) { 18.dp.toPx() }
        val step = cardH + gap
        val total = order.size * step - gap
        val first = maxOf(with(density) { 120.dp.toPx() }, (screenH - total) / 2f)
        val height = maxOf(screenH, first + total + with(density) { 60.dp.toPx() })
        val scroll = rememberScrollState()

        Box(
            Modifier.fillMaxSize()
                .graphicsLayer { alpha = progress.value.coerceIn(0f, 1f) }
                .background(Color.Black.copy(alpha = 0.14f)),
        )
        Box(Modifier.fillMaxSize().verticalScroll(scroll)) {
            Box(
                Modifier.fillMaxWidth().height(with(density) { height.toDp() })
                    .clickable(remember { MutableInteractionSource() }, indication = null) { close() },
            )
            val keys = cardKeys(order)
            order.forEachIndexed { index, entry ->
                val cardKey = keys[index]
                key(cardKey) {
                    val dragging = dragKey == cardKey
                    val x = (screenW - cardW) / 2f
                    val slot = first + index * step
                    val y by animateFloatAsState(
                        if (dragging) slot + dragY else slot,
                        if (dragging) snap() else spring(dampingRatio = 0.8f, stiffness = 380f),
                        label = "stackCard",
                    )
                    Box(
                        Modifier
                            .zIndex(if (dragging) 100f else (order.size - index).toFloat())
                            .offset { IntOffset(x.roundToInt(), y.roundToInt()) }
                            .size(with(density) { cardW.toDp() }, with(density) { cardH.toDp() })
                            .graphicsLayer {
                                // Cards fan out from the cell on the home screen and fold back into it
                                val p = progress.value
                                val left = 1f - p
                                transformOrigin = TransformOrigin(0f, 0f)
                                translationX = (origin.left - x) * left
                                translationY = (origin.top + scroll.value - slot) * left
                                val lift = if (dragging) 1.05f else 1f
                                scaleX = (1f + (origin.width / cardW - 1f) * left) * lift
                                scaleY = (1f + (origin.height / cardH - 1f) * left) * lift
                                alpha = if (index == 0) 1f else (p * 1.4f).coerceIn(0f, 1f)
                            },
                    ) {
                        StackCard(vm, entry)
                        Box(
                            Modifier.matchParentSize()
                                .clickable(remember { MutableInteractionSource() }, indication = null) {
                                    if (!edit) {
                                        vm.showInStack(item.id, index)
                                        close()
                                    }
                                }
                                .then(
                                    if (!edit) Modifier else Modifier.pointerInput(entries, cardKey) {
                                        detectDragGesturesAfterLongPress(
                                            onDragStart = { dragKey = cardKey; dragY = 0f },
                                            onDragEnd = { dragKey = null; vm.setStack(item.id, order) },
                                            onDragCancel = { dragKey = null; order = entries },
                                        ) { change, delta ->
                                            change.consume()
                                            dragY += delta.y
                                            val at = cardKeys(order).indexOf(cardKey)
                                            val to = (at + (dragY / step).roundToInt()).coerceIn(0, order.lastIndex)
                                            if (at >= 0 && to != at) {
                                                order = order.toMutableList().apply { add(to, removeAt(at)) }
                                                dragY -= (to - at) * step
                                            }
                                        }
                                    },
                                ),
                        )
                        if (edit) {
                            Box(
                                Modifier.align(Alignment.TopEnd).offset(8.dp, (-8).dp).size(26.dp).clip(CircleShape)
                                    .softFill(Color(0xFFFF453A), CircleShape).clickable { vm.removeFromStack(item.id, index) },
                                contentAlignment = Alignment.Center,
                            ) { Icon(Icons.Rounded.Remove, "Remove", tint = Color.White, modifier = Modifier.size(18.dp)) }
                        }
                    }
                }
            }
        }
        if (edit) {
            Row(
                Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).padding(16.dp)
                    .graphicsLayer { alpha = progress.value.coerceIn(0f, 1f) },
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                FilledTonalButton(onClick = { adding = true }, modifier = Modifier.hyperSoftLight(CircleShape, 4.dp)) { Icon(Icons.Rounded.Add, "Add widget") }
                Button(
                    onClick = { close() },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0A84FF), contentColor = Color.White), modifier = Modifier.hyperSoftLight(CircleShape, 4.dp)
                ) { Text("Done") }
            }
        }
    }
    if (adding) {
        SoftSheet(onDismissRequest = { adding = false }) {
            Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp).padding(bottom = 24.dp)) {
                HyperWidgetChooser { kind, _, _ ->
                    vm.addToStack(item.id, kind)
                    adding = false
                }
            }
        }
    }
}

/** Android widgets have one live view, which stays on the home screen, so their card shows the name. */
@Composable
private fun StackCard(vm: LauncherViewModel, entry: String) {
    val provider = entry.substringAfter('|')
    if (isBuiltinWidget(provider)) {
        BuiltinWidget(provider, 0, null, Modifier.fillMaxSize().padding(4.dp))
    } else {
        val context = LocalContext.current
        val name = remember(entry) {
            val id = entry.substringBefore('|').toIntOrNull() ?: -1
            vm.widgets.info(id)?.loadLabel(context.packageManager) ?: "Widget"
        }
        Box(
            Modifier.fillMaxSize().padding(4.dp).clip(RoundedCornerShape(26.dp)).softFill(Color(0xFF2B2D36), RoundedCornerShape(26.dp)),
            contentAlignment = Alignment.Center,
        ) { Text(name, color = Color.White, textAlign = TextAlign.Center, modifier = Modifier.padding(12.dp)) }
    }
}

/** Icons of a big folder glide to their new places when the folder is resized. */
@Composable
internal fun Modifier.folderGlide(rect: Rect, box: Size, settled: Boolean): Modifier {
    val short = minOf(box.width, box.height)
    val spec = spring<Float>(dampingRatio = 0.78f, stiffness = 320f, visibilityThreshold = 0.001f)
    val x by animateFloatAsState(rect.left / box.width, spec, label = "iconX")
    val y by animateFloatAsState(rect.top / box.height, spec, label = "iconY")
    val side by animateFloatAsState(rect.width / short, spec, label = "iconSide")
    // Icons that show up after a resize pop in; on first draw they are already there
    val appear = remember { Animatable(if (settled) 0f else 1f) }
    LaunchedEffect(Unit) { appear.animateTo(1f, spring(dampingRatio = 0.7f, stiffness = 300f)) }
    return graphicsLayer {
        val k = side * short / rect.width.coerceAtLeast(1f)
        val a = 0.5f + 0.5f * appear.value
        transformOrigin = TransformOrigin(0f, 0f)
        scaleX = k * a
        scaleY = k * a
        translationX = x * box.width - rect.left + k * rect.width * (1f - a) / 2f
        translationY = y * box.height - rect.top + k * rect.width * (1f - a) / 2f
        alpha = appear.value.coerceIn(0f, 1f)
    }
}
