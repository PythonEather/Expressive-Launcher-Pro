package com.example.expressivelauncher.ui.home

import android.content.Context
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.drawable.toBitmap
import com.example.expressivelauncher.data.LockNotificationItem
import com.example.expressivelauncher.data.LockNotifications
import kotlin.math.abs
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val CardShape = RoundedCornerShape(26.dp)
private val CardPlain = Color(0xD12A2B33)
private val CardVeil = Color(0x3D000000)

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
private fun SmallAppIcon(packageName: String, size: Dp) {
    val icon = rememberAppIcon(packageName)
    if (icon != null) Image(icon, null, Modifier.size(size).clip(RoundedCornerShape(size * 0.28f)))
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
    AnimatedContent(
        targetState = mode == 0 || expanded,
        transitionSpec = {
            val origin = TransformOrigin(0.5f, 1f)
            (fadeIn(tween(180)) + slideInVertically(spring(dampingRatio = 0.82f, stiffness = 340f)) { it / 5 } +
                scaleIn(spring(dampingRatio = 0.8f, stiffness = 340f), 0.93f, origin)) togetherWith
                (fadeOut(tween(110)) + scaleOut(tween(150), 0.95f, origin)) using SizeTransform(clip = false)
        },
        contentAlignment = Alignment.BottomCenter,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp),
        label = "hyperAlerts",
    ) { open ->
        when {
            items.isEmpty() -> Spacer(Modifier.fillMaxWidth())
            open -> OpenList(items, mode, listHeight, { onExpanded(false) }, onOpen)
            mode == 2 -> Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                Text(
                    if (items.size == 1) "1 notification" else "${items.size} notifications",
                    color = Color.White, fontSize = 13.sp,
                    modifier = Modifier.lockGlass(CircleShape, Color(0x80000000))
                        .clickable { onExpanded(true) }.padding(horizontal = 18.dp, vertical = 9.dp),
                )
            }
            items.size == 1 -> Card(items.first()) { onOpen(items.first()) }
            else -> Stack(items) { onExpanded(true) }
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
        SmallAppIcon(items.first().packageName, 44.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            items.take(3).forEach { item ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SmallAppIcon(item.packageName, 13.dp)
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
private fun OpenList(
    items: List<LockNotificationItem>,
    mode: Int,
    listHeight: Dp,
    onClose: () -> Unit,
    onOpen: (LockNotificationItem) -> Unit,
) {
    val context = LocalContext.current
    val close by rememberUpdatedState(onClose)
    val threshold = with(LocalDensity.current) { 56.dp.toPx() }
    // Pulling the list down past its top closes it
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
    // Only the cards there at opening time fly in; ones scrolled to later are simply there
    var fresh by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        delay(450)
        fresh = false
    }
    val groups = items.groupBy { it.packageName }.values.toList()
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier.fillMaxWidth().padding(bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        ) {
            if (mode != 0) RoundChip(Icons.Rounded.KeyboardArrowDown, "Show less") { close() }
            RoundChip(Icons.Rounded.Close, "Clear all") { LockNotifications.clearAll() }
        }
        LazyColumn(
            Modifier.fillMaxWidth().heightIn(max = listHeight).nestedScroll(pullDown),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            groups.forEach { group ->
                if (group.size > 1) item(key = "header:" + group.first().packageName) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp).animateItem(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${appName(context, group.first().packageName)} (${group.size})",
                            color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f),
                        )
                        RoundChip(Icons.Rounded.Close, "Clear this app") { group.forEach { LockNotifications.dismiss(it.key) } }
                    }
                }
                itemsIndexed(group, key = { _, it -> it.key }) { index, item ->
                    val appear = remember { Animatable(if (fresh) 0f else 1f) }
                    LaunchedEffect(Unit) {
                        if (appear.value < 1f) {
                            delay(index.coerceAtMost(6) * 24L)
                            appear.animateTo(1f, spring(dampingRatio = 0.78f, stiffness = 380f))
                        }
                    }
                    Box(
                        Modifier.animateItem().graphicsLayer {
                            translationY = (1f - appear.value) * 36.dp.toPx()
                            alpha = appear.value.coerceIn(0f, 1f)
                        },
                    ) { Card(item) { onOpen(item) } }
                }
            }
        }
    }
}

@Composable
private fun RoundChip(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(32.dp).lockGlass(CircleShape, Color(0x80000000)).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, tint = Color.White, modifier = Modifier.size(18.dp)) }
}

@Composable
private fun Card(item: LockNotificationItem, onClick: () -> Unit) {
    val scope = rememberCoroutineScope()
    val slide = remember { Animatable(0f) }
    val click by rememberUpdatedState(onClick)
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
