package com.example.expressivelauncher.ui.home

import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Velocity
import kotlin.math.abs
import kotlin.math.sign
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * iPhone style ends: past the first or last page the pages stretch away under the finger and spring back.
 * With [pullFromStart] off, a swipe past the first page is left for the -1 screen.
 */
@Composable
internal fun Modifier.rubberBandPages(pullFromStart: Boolean): Modifier {
    var pulled by remember { mutableFloatStateOf(0f) }
    val scope = rememberCoroutineScope()
    val fromStart by rememberUpdatedState(pullFromStart)
    val connection = remember {
        object : NestedScrollConnection {
            private var back: Job? = null

            override fun onPreScroll(available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput || pulled == 0f || available.x == 0f) return Offset.Zero
                back?.cancel()
                // Pulling further is left to the pager, which gives it back below
                if (pulled * available.x > 0f) return Offset.Zero
                val used = if (abs(available.x) >= abs(pulled)) -pulled else available.x
                pulled += used
                return Offset(used, 0f)
            }

            override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource): Offset {
                if (source != NestedScrollSource.UserInput || available.x == 0f) return Offset.Zero
                if (available.x > 0f && !fromStart) return Offset.Zero
                back?.cancel()
                pulled += available.x
                return Offset(available.x, 0f)
            }

            override suspend fun onPreFling(available: Velocity): Velocity {
                if (pulled == 0f) return Velocity.Zero
                back?.cancel()
                back = scope.launch {
                    animate(pulled, 0f, animationSpec = spring(dampingRatio = 1f, stiffness = 400f)) { v, _ -> pulled = v }
                }
                return available
            }
        }
    }
    return nestedScroll(connection).graphicsLayer {
        val width = size.width.coerceAtLeast(1f)
        // The iOS rubber band curve: the further the finger, the less the page follows
        translationX = sign(pulled) * (1f - 1f / (abs(pulled) * 0.55f / width + 1f)) * width
    }
}
