package com.solthariel.pawchan.core.ui

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChangeIgnoreConsumed
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.abs

@Composable
fun BidirectionalPullRefreshBox(
    refreshing: Boolean,
    onRefresh: () -> Unit,
    options: PullRefreshOptions,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val gesture = remember { PullRefreshGesture() }
    val latestRefresh = rememberUpdatedState(refreshing)
    val latestAction = rememberUpdatedState(onRefresh)
    val tablet = LocalConfiguration.current.smallestScreenWidthDp >= TABLET_MINIMUM_WIDTH
    val density = LocalDensity.current.density
    val connection =
        remember(gesture, options.allowBottom) {
            pullRefreshConnection(
                gesture,
                options.allowBottom,
                busy = { latestRefresh.value || gesture.requested || gesture.horizontalDrag },
                request = { latestAction.value() },
            )
        }
    ObserveRefreshCompletion(gesture, refreshing)
    val visual = rememberPullRefreshVisual(gesture.release)
    Box(
        modifier =
            modifier
                .fillMaxSize()
                .clipToBounds()
                .onSizeChanged { gesture.updateHeight(it.height, tablet, density) }
                .pointerInput(gesture) { watchHorizontalDrag(gesture) }
                .nestedScroll(connection),
    ) {
        content()
        PullRefreshIndicator(
            gesture,
            visual,
            options.bottomInset,
            Modifier.matchParentSize().padding(top = LocalTopOverlayInset.current),
        )
    }
}

@Composable
private fun ObserveRefreshCompletion(
    gesture: PullRefreshGesture,
    refreshing: Boolean,
) {
    val latestRefresh = rememberUpdatedState(refreshing)
    LaunchedEffect(refreshing, gesture.requestId) {
        if (gesture.requested) {
            if (refreshing) {
                gesture.refreshingSeen = true
            } else if (gesture.refreshingSeen) {
                gesture.complete()
            } else {
                // A cache/429 result can complete before a frame observes refreshing=true.
                delay(QUICK_REFRESH_SETTLE_MILLIS)
                if (!latestRefresh.value) gesture.complete()
            }
        }
    }
}

/**
 * Observes every touch before children see it. A sideways swipe (forum switch, pager) that drifts
 * vertically at a list edge must not arm the pull, so it is cancelled as soon as the swipe wins.
 */
private suspend fun PointerInputScope.watchHorizontalDrag(gesture: PullRefreshGesture) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        gesture.horizontalDrag = false
        var total = Offset.Zero
        do {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            total += change.positionChangeIgnoreConsumed()
            val sideways = isSidewaysSwipe(total, viewConfiguration.touchSlop)
            if (sideways && !gesture.horizontalDrag) {
                gesture.horizontalDrag = true
                if (gesture.distance != 0f) gesture.release(busy = true)
            }
        } while (change.pressed)
    }
}

/** Свайп вбок (смена форума, листание) выигрывает, когда ушёл дальше порога касания и дальше, чем по вертикали. */
internal fun isSidewaysSwipe(
    total: Offset,
    touchSlop: Float,
): Boolean = abs(total.x) > touchSlop && abs(total.x) > abs(total.y)

private fun pullRefreshConnection(
    gesture: PullRefreshGesture,
    allowBottom: Boolean,
    busy: () -> Boolean,
    request: () -> Unit,
): NestedScrollConnection =
    object : NestedScrollConnection {
        override fun onPreScroll(
            available: Offset,
            source: NestedScrollSource,
        ): Offset {
            if (source != NestedScrollSource.UserInput || busy()) return Offset.Zero
            return Offset(0f, gesture.consumeClosing(available.y))
        }

        override fun onPostScroll(
            consumed: Offset,
            available: Offset,
            source: NestedScrollSource,
        ): Offset {
            if (source != NestedScrollSource.UserInput || busy()) return Offset.Zero
            return Offset(0f, gesture.consumeEdge(available.y, allowBottom))
        }

        override suspend fun onPreFling(available: Velocity): Velocity {
            val pulled = gesture.distance != 0f
            if (gesture.release(busy())) request()
            return if (pulled) Velocity(0f, available.y) else Velocity.Zero
        }
    }

private const val QUICK_REFRESH_SETTLE_MILLIS = 100L
private const val TABLET_MINIMUM_WIDTH = 600

data class PullRefreshOptions(
    val allowBottom: Boolean,
    val bottomInset: Dp = 0.dp,
)

/** Обновление на экране под плавающей панелью: нижний индикатор останавливается над ней. */
@Composable
fun overlayPullRefreshOptions(): PullRefreshOptions =
    PullRefreshOptions(allowBottom = true, bottomInset = pullRefreshBottomInset(LocalBottomOverlayInset.current))
