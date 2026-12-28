package com.example.expressivelauncher.ui.home

import android.content.Context
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.Layout
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.example.expressivelauncher.data.LockNotificationItem
import com.example.expressivelauncher.data.LockNotifications
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private val CardShape = RoundedCornerShape(26.dp)
private val CardPlain = Color(0xD12A2B33)
private val CardVeil = Color(0x1F000000)

private fun appName(context: Context, packageName: String): String = runCatching {
    val pm = context.packageManager
    pm.getApplicationLabel(pm.getApplicationInfo(packageName, 0)).toString()
}.getOrDefault("Notifications")

@Composable
private fun rememberAppIcon(packageName: String): ImageBitmap? {
    val context = LocalContext.current
    return remember(packageName) {
        runCatching { context.packageManager.getApplicationIcon(packageName).toBitmap(96, 96).asImageBitmap() }.getOrNull()
    }
}

@Composable
private fun SmallAppIcon(packageName: String, size: Dp, shape: Shape = RoundedCornerShape(size * 0.28f)) {
    val icon = rememberAppIcon(packageName)
    if (icon != null) Image(icon, null, Modifier.size(size).clip(shape))
    else Spacer(Modifier.size(size))
}

private fun age(time: Long): String {
    val minutes = (System.currentTimeMillis() - time) / 60_000L
    return when {
        minutes < 1 -> "now"
        minutes < 60 -> "${minutes}m"
        minutes < 1440 -> "${minutes / 60}h"
        else -> "${minutes / 1440}d"
    }
}

/**
 * Notifications of the Hyper lock screen. [mode] 0 is always a list, 1 is one stacked card, 2 is a count.
 * A stack or a count opens into a list grouped by app.
 */
@Composable
internal fun HyperNotifications(
    items: List<LockNotificationItem>,
    mode: Int,
    expanded: Boolean,
    onExpanded: (Boolean) -> Unit,
    listHeight: Dp,
    onOpen: (LockNotificationItem) -> Unit,
) {
    if (items.isEmpty()) return
    val context = LocalContext.current
    val open = mode == 0 || expanded || (items.size == 1 && mode != 2)
    // 0 is the folded stack, 1 is the list. Every card slides between the two, piling on the others.
    val progress = animateFloatAsState(
        if (open) 1f else 0f, spring(dampingRatio = 0.82f, stiffness = 170f), label = "stackOpen",
    )
    // A new arrival makes the stack bounce
    val bump = remember { Animatable(1f) }
    LaunchedEffect(items.first().key) {
        bump.snapTo(0.9f)
        bump.animateTo(1f, spring(dampingRatio = 0.55f, stiffness = 350f))
    }
    val scroll = rememberScrollState()
    LaunchedEffect(open) { if (!open) scroll.animateScrollTo(0) }
    val close by rememberUpdatedState({ onExpanded(false) })
    val threshold = with(LocalDensity.current) { 56.dp.toPx() }
    // Pulling the list down past its top folds it again
    val pullDown = remember(mode) {
        object : NestedScrollConnection {
            var pulled = 0f
            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (mode != 0 && source == NestedScrollSource.UserInput && available.y > 0f) {
                    pulled += available.y
                    if (pulled > threshold) {
                        pulled = 0f
                        close()
                    }
                } else if (consumed.y != 0f) pulled = 0f
                return Offset.Zero
            }
            override suspend fun onPreFling(available: Velocity): Velocity {
                pulled = 0f
                return Velocity.Zero
            }
        }
    }
    val apps = items.map { it.packageName }.distinct()
    val title = if (apps.size == 1) appName(context, apps.first()) else "Notifications"
    Box(
        Modifier.fillMaxWidth().padding(horizontal = 14.dp).heightIn(max = listHeight)
            // A long list fades out at its edges instead of being cut
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                val edge = 36.dp.toPx()
                if (open && scroll.canScrollBackward) drawRect(
                    Brush.verticalGradient(listOf(Color.Transparent, Color.Black), startY = 0f, endY = edge),
                    size = size.copy(height = edge), blendMode = BlendMode.DstIn,
                )
            }
            .nestedScroll(pullDown).verticalScroll(scroll, enabled = open),
    ) {
        Layout(
            modifier = Modifier.fillMaxWidth(),
            content = {
                // The fold button sits above the group name, as on HyperOS
                Column(Modifier.fillMaxWidth().padding(horizontal = 6.dp)) {
                    if (mode != 0) Box(Modifier.align(Alignment.End)) {
                        RoundChip(Icons.Rounded.KeyboardArrowUp, "Show less") { close() }
                    }
                    Text("$title(${items.size})", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                }
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    if (mode == 2) {
                        Text(
                            if (items.size == 1) "1 notification" else "${items.size} notifications",
                            color = Color.White, fontSize = 13.sp,
                            modifier = Modifier.lockGlass(CircleShape, Color(0x80000000))
                                .clickable { onExpanded(true) }.padding(horizontal = 18.dp, vertical = 9.dp),
                        )
                    } else {
                        Stack(items) { onExpanded(true) }
                    }
                }
                items.forEach { item ->
                    key(item.key) { Card(item) { onOpen(item) } }
                }
            },
        ) { measurables, constraints ->
            val width = constraints.maxWidth
            val loose = Constraints(minWidth = width, maxWidth = width)
            val header = measurables[0].measure(loose)
            val summary = measurables[1].measure(loose)
            val cards = measurables.drop(2).map { it.measure(loose) }
            val gap = 8.dp.roundToPx()
            val single = items.size == 1 && mode != 2
            val tops = IntArray(cards.size)
            var bottom = if (single) 0 else header.height + gap
            cards.forEachIndexed { i, card ->
                tops[i] = bottom
                bottom += card.height + gap
            }
            val full = (bottom - gap).coerceAtLeast(0)
            val now = progress.value.coerceAtLeast(0f)
            val part = now.coerceAtMost(1f)
            val height = (summary.height + (full - summary.height) * part).roundToInt().coerceAtLeast(0)
            layout(width, height) {
                val window = listHeight.roundToPx()
                val step = 10.dp.roundToPx()
                // The bottom of the visible part, now and once fully open
                val edge = scroll.value + minOf(height, window)
                val openEdge = scroll.value + minOf(full, window)
                val home = edge - summary.height
                if (!single && part > 0.5f) {
                    header.placeWithLayer(0, 0) { alpha = ((part - 0.5f) * 2f).coerceIn(0f, 1f) }
                }
                if (now > 0.001f) cards.forEachIndexed { i, card ->
                    // Folded: one deck, each lower card peeking out under the one above it
                    val folded = if (single) 0 else minOf(i, 2)
                    val foldedUp = if (single) card.height else card.height + (2 - folded) * step
                    // Open: cards that do not fit pile up at the bottom edge until scrolled into view
                    var openY = tops[i].toFloat()
                    var buried = 0f
                    val limit = openEdge - card.height - 2 * step
                    if (full > window && openY > limit) {
                        buried = (openY - limit) / (card.height + gap)
                        openY = limit + minOf(buried, 2f) * step
                    }
                    val up = foldedUp + (openEdge - openY - foldedUp) * now
                    val depth = folded + (buried - folded) * part
                    card.placeWithLayer(0, (edge - up).roundToInt(), zIndex = -i.toFloat()) {
                        transformOrigin = TransformOrigin(0.5f, 1f)
                        scaleX = 1f - 0.05f * depth.coerceIn(0f, 2f)
                        scaleY = scaleX
                        alpha = (part / 0.06f).coerceIn(0f, 1f) * (3f - depth).coerceIn(0f, 1f)
                    }
                }
                // The one-card summary only takes over once the cards are already piled
                if (now < 0.2f) {
                    summary.placeWithLayer(0, home, zIndex = 1f) {
                        alpha = (1f - part * 5f).coerceIn(0f, 1f)
                        scaleX = bump.value
                        scaleY = bump.value
                    }
                }
            }
        }
    }
}

/** One card for everything: the newest app's icon and a line for each of the three newest. */
@Composable
private fun Stack(items: List<LockNotificationItem>, onOpen: () -> Unit) {
    val open by rememberUpdatedState(onOpen)
    val pull = with(LocalDensity.current) { 28.dp.toPx() }
    Row(
        Modifier.fillMaxWidth()
            .lockGlass(CardShape, CardPlain, CardVeil)
            .pointerInput(Unit) {
                var total = 0f
                detectVerticalDragGestures(
                    onDragStart = { total = 0f },
                    onDragEnd = { if (total < -pull) open() },
                ) { change, dy ->
                    change.consume()
                    total += dy
                }
            }
            .clickable { open() }
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box {
            SmallAppIcon(items.first().packageName, 44.dp)
            // How many are folded into this card
            if (items.size > 1) Box(
                Modifier.align(Alignment.TopEnd).offset(5.dp, (-5).dp)
                    .size(17.dp).clip(CircleShape).background(Color.White),
                contentAlignment = Alignment.Center,
            ) {
                Text("${items.size}", color = Color(0xFF26272C), fontSize = 10.sp, lineHeight = 10.sp, fontWeight = FontWeight.SemiBold)
            }
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            items.take(3).forEach { item ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SmallAppIcon(item.packageName, 15.dp, CircleShape)
                    Text(
                        "${item.title}  ${item.text}".trim(), color = Color.White, fontSize = 13.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                }
            }
            if (items.size > 3) Text("+${items.size - 3} more", color = Color.White.copy(alpha = 0.65f), fontSize = 11.sp)
        }
    }
}

@Composable
private fun RoundChip(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(46.dp, 30.dp).lockGlass(CircleShape, Color(0x80000000)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, tint = Color.White, modifier = Modifier.size(18.dp)) }
}

@Composable
private fun Card(item: LockNotificationItem, onClick: () -> Unit) {
    val scope = rememberCoroutineScope()
    val slide = remember { Animatable(0f) }
    val shrink = remember { Animatable(1f) }
    val click by rememberUpdatedState(onClick)
    Row(
        Modifier.fillMaxWidth()
            .layout { measurable, constraints ->
                val placed = measurable.measure(constraints)
                layout(placed.width, (placed.height * shrink.value).roundToInt()) { placed.place(0, 0) }
            }
            .offset { IntOffset(slide.value.roundToInt(), 0) }
            .graphicsLayer {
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
                                shrink.animateTo(0f, tween(180))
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
            .lockGlass(CardShape, CardPlain, CardVeil)
            .clickable { click() }
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SmallAppIcon(item.packageName, 36.dp)
        Column(Modifier.weight(1f)) {
            Row {
                Text(
                    item.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                    maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false),
                )
                Text(" • ${age(item.postTime)}", color = Color.White.copy(alpha = 0.65f), fontSize = 12.sp, maxLines = 1)
            }
            Text(item.text, color = Color.White.copy(alpha = 0.8f), fontSize = 13.sp, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    }
}
