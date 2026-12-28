@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package com.example.expressivelauncher.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.expressivelauncher.ui.LocalHaptics
import com.example.expressivelauncher.ui.components.BuiltinWallpaper
import com.example.expressivelauncher.ui.components.HapticGroup
import com.example.expressivelauncher.ui.components.HapticKind
import java.util.Date
import kotlin.math.abs

private fun wall(i: Int) = "preset:${BuiltinWallpaper.entries[i % BuiltinWallpaper.entries.size].name}"

private const val Cream = 0xFFFFF2B0.toInt()
private const val Lime = 0xFFE6FF9E.toInt()
private const val Sky = 0xFFBFDFFF.toInt()
private const val Rose = 0xFFFFC4E1.toInt()
private const val Amber = 0xFFFFB74D.toInt()

/** The ready-made looks, one shelf per group. */
private val Shelves: List<Pair<String, List<HyperLockStyle>>> by lazy {
    listOf(
        "Classic" to listOf(
            HyperLockStyle(font = 1, width = 0.72f, height = 0.46f, hourColor = Cream, minuteColor = Cream, wall = wall(0)),
            HyperLockStyle(layout = LAYOUT_TALL, width = 0.82f, height = 0.42f, weight = 0.15f, wall = wall(5)),
            HyperLockStyle(layout = LAYOUT_TALL, effect = EFFECT_GLASS, alpha = 0.5f, width = 0.86f, height = 0.52f, weight = 0.8f, wall = wall(1)),
            HyperLockStyle(layout = LAYOUT_TALL_STACKED, width = 0.66f, height = 0.4f, weight = 0.35f, wall = wall(2)),
            HyperLockStyle(font = 4, layout = LAYOUT_LINE, width = 0.84f, height = 0.42f, wall = wall(2)),
            HyperLockStyle(font = 0, layout = LAYOUT_SMALL, width = 0.6f, height = 0.34f, wall = wall(3)),
        ),
        "Duo" to listOf(
            HyperLockStyle(font = 2, layout = LAYOUT_OUTLINE_DUO, width = 0.68f, height = 0.4f, wall = wall(1)),
            HyperLockStyle(font = 1, layout = LAYOUT_OFFSET, width = 0.76f, height = 0.4f, minuteColor = Amber, wall = wall(3)),
            HyperLockStyle(font = 2, effect = EFFECT_OVERLAP, width = 0.66f, height = 0.38f, minuteColor = Amber, wall = wall(3)),
            HyperLockStyle(font = 6, layout = LAYOUT_CORNER, width = 0.62f, height = 0.38f, hourColor = Sky, wall = wall(0)),
            HyperLockStyle(font = 2, effect = EFFECT_GRADIENT, width = 0.72f, height = 0.46f, wall = wall(5)),
        ),
        "Eastern aesthetics" to listOf(
            HyperLockStyle(font = 3, layout = LAYOUT_STAGGER, width = 0.7f, height = 0.4f, wall = wall(4)),
            HyperLockStyle(font = 7, layout = LAYOUT_DUET, width = 0.6f, height = 0.34f, wall = wall(0)),
            HyperLockStyle(font = 7, layout = LAYOUT_HANZI, width = 0.56f, height = 0.4f, wall = wall(3)),
            HyperLockStyle(font = 3, layout = LAYOUT_STAGGER, effect = EFFECT_GLASS, alpha = 0.5f, width = 0.72f, height = 0.42f, wall = wall(1)),
        ),
        "Magazine" to listOf(
            HyperLockStyle(font = 3, layout = LAYOUT_HEADLINE, width = 0.7f, height = 0.34f, signature = "Stay Wild", wall = wall(3)),
            HyperLockStyle(font = 7, layout = LAYOUT_COVER, width = 0.7f, height = 0.34f, signature = "Golden Hour", hourColor = Cream, minuteColor = Cream, wall = wall(4)),
            HyperLockStyle(font = 1, layout = LAYOUT_BLOCK, width = 0.72f, height = 0.4f, hourColor = Lime, wall = wall(5)),
            HyperLockStyle(font = 2, layout = LAYOUT_COVER, width = 0.7f, height = 0.34f, wall = wall(2)),
        ),
        "Info and doodle" to listOf(
            HyperLockStyle(font = 6, layout = LAYOUT_INFO, width = 0.6f, height = 0.34f, wall = wall(0)),
            HyperLockStyle(font = 1, layout = LAYOUT_DOODLE, width = 0.76f, height = 0.42f, wall = wall(4)),
            HyperLockStyle(font = 2, layout = LAYOUT_DOODLE, width = 0.82f, height = 0.46f, hourColor = Rose, minuteColor = -1, wall = wall(5)),
            HyperLockStyle(font = 8, effect = EFFECT_NEON, width = 0.66f, height = 0.4f, wall = wall(5)),
        ),
    )
}

/**
 * "My sets" and the ready-made shelves. Sideways moves along a shelf, up and down changes shelf.
 * [onApply] and [onCustomize] get the saved position, or null for a ready-made look.
 */
@Composable
internal fun HyperGallery(
    sets: List<HyperLockStyle>,
    active: Int,
    fallback: ImageBitmap?,
    now: Date,
    is24: Boolean,
    showDate: Boolean,
    onExit: () -> Unit,
    onApply: (HyperLockStyle, Int?) -> Unit,
    onCustomize: (HyperLockStyle, Int?) -> Unit,
    onDelete: (Int) -> Unit,
) {
    val haptics = LocalHaptics.current
    val saved by rememberUpdatedState(sets)
    val count = Shelves.size + 1
    val shelves = rememberPagerState { count }
    val rows: List<PagerState> = (0 until count).map { shelf ->
        key(shelf) {
            rememberPagerState(initialPage = if (shelf == 0) active.coerceIn(0, sets.lastIndex) else 0) {
                if (shelf == 0) saved.size else Shelves[shelf - 1].second.size
            }
        }
    }
    val spot = shelves.currentPage to rows[shelves.currentPage].currentPage
    var first by remember { mutableStateOf(true) }
    LaunchedEffect(spot) {
        if (!first) haptics.play(HapticKind.TICK, HapticGroup.TOUCH)
        first = false
    }
    fun chosen(shelf: Int, page: Int): Pair<HyperLockStyle, Int?> =
        if (shelf == 0) sets[page.coerceIn(0, sets.lastIndex)] to page.coerceIn(0, sets.lastIndex)
        else Shelves[shelf - 1].second[page] to null

    Column(Modifier.fillMaxSize().background(Color(0xFF17181C)).systemBarsPadding(), horizontalAlignment = Alignment.CenterHorizontally) {
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
            LockPill("Exit", LockChip, onExit)
            LockPill("Apply", LockAccent) {
                val (style, index) = chosen(shelves.currentPage, rows[shelves.currentPage].currentPage)
                onApply(style, index)
            }
        }
        VerticalPager(
            state = shelves,
            modifier = Modifier.weight(1f).fillMaxWidth(),
            // the next shelf peeks in from below
            contentPadding = PaddingValues(bottom = 76.dp),
            pageSpacing = 10.dp,
        ) { shelf ->
            Column(
                Modifier.fillMaxSize().graphicsLayer {
                    val away = abs((shelves.currentPage - shelf) + shelves.currentPageOffsetFraction).coerceAtMost(1f)
                    alpha = 1f - 0.55f * away
                },
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    if (shelf == 0) "My sets" else Shelves[shelf - 1].first,
                    color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Medium,
                    modifier = Modifier.padding(bottom = 8.dp),
                )
                val row = rows[shelf]
                HorizontalPager(
                    state = row,
                    modifier = Modifier.weight(1f).fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 66.dp),
                    pageSpacing = 14.dp,
                ) { page ->
                    if (page >= if (shelf == 0) sets.size else Shelves[shelf - 1].second.size) return@HorizontalPager
                    val (style, index) = chosen(shelf, page)
                    SetCard(
                        style, fallback, now, is24, showDate, row, page,
                        onApply = { onApply(style, index) },
                        onDelete = { if (index != null) onDelete(index) },
                        onCustomize = { onCustomize(style, index) },
                    )
                }
            }
        }
        Text(
            if (shelves.currentPage == 0 && sets.size > 1) "Hold one of your sets to delete it" else "Swipe up and sideways for more",
            color = Color.White.copy(alpha = 0.5f), fontSize = 12.sp, modifier = Modifier.padding(14.dp),
        )
    }
}

@Composable
private fun SetCard(
    style: HyperLockStyle,
    fallback: ImageBitmap?,
    now: Date,
    is24: Boolean,
    showDate: Boolean,
    row: PagerState,
    page: Int,
    onApply: () -> Unit,
    onDelete: () -> Unit,
    onCustomize: () -> Unit,
) {
    val context = LocalContext.current
    val screen = LocalWindowInfo.current.containerSize
    val ratio = screen.width.toFloat() / screen.height.coerceAtLeast(1)
    val wall = rememberHyperWall(style.wall, fallback)
    val time = remember(now, is24) { clockTime(context, now, is24) }
    val date = remember(now, showDate, style.dateStyle) { if (showDate) hyperDate(now, style.dateStyle) else "" }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Box(
            Modifier.fillMaxHeight().aspectRatio(ratio, matchHeightConstraintsFirst = true)
                .graphicsLayer {
                    val away = abs((row.currentPage - page) + row.currentPageOffsetFraction).coerceAtMost(1f)
                    scaleX = 1f - 0.14f * away
                    scaleY = scaleX
                    alpha = 1f - 0.45f * away
                }
                .clip(RoundedCornerShape(28.dp))
                .combinedClickable(onClick = onApply, onLongClick = onDelete),
        ) {
            HyperLockFace(style, wall, time, date, Modifier.fillMaxSize())
            Box(Modifier.align(Alignment.BottomCenter).padding(14.dp)) {
                LockPill("Customize", Color.Black.copy(alpha = 0.45f), onCustomize)
            }
        }
    }
}

internal val LockAccent = Color(0xFF3482FF)
internal val LockChip = Color(0x24FFFFFF)

@Composable
internal fun LockPill(label: String, color: Color, onClick: () -> Unit) {
    val fill = when (color) {
        Color.Transparent -> Modifier.clip(CircleShape)
        LockAccent -> Modifier.clip(CircleShape).background(color)
        else -> Modifier.lockGlass(CircleShape, color)
    }
    Text(
        label, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium,
        modifier = fill.clickable(onClick = onClick).padding(horizontal = 20.dp, vertical = 10.dp),
    )
}
