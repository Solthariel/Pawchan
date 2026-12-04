package com.solthariel.pawchan.media.video

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.solthariel.pawchan.core.media.R.string as L

/**
 * Read-only timeline on the bottom edge of the video frame (its width), never under the system navigation.
 * No thumb, touch target or seeking semantics.
 */
@OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)
@Composable
internal fun VideoEdgeProgress(
    state: VideoPlaybackStatus,
    controlsVisible: Boolean,
    aspect: Double?,
    modifier: Modifier = Modifier,
    speed: Float = 1f,
) {
    val res = LocalResources.current
    if (!showVideoEdgeProgress(state, controlsVisible)) return
    val position = rememberSmoothVideoPosition(state, speed)
    val target = videoEdgeProgressFraction(state.timeline)
    val density = LocalDensity.current
    val direction = LocalLayoutDirection.current
    val bars = WindowInsets.navigationBarsIgnoringVisibility
    BoxWithConstraints(modifier.fillMaxSize()) {
        val width = constraints.maxWidth
        val height = constraints.maxHeight
        val safeRight = width - bars.getRight(density, direction)
        val safe = IntRect(bars.getLeft(density, direction), 0, safeRight, height - bars.getBottom(density))
        val thickness = with(density) { EDGE_PROGRESS_HEIGHT.roundToPx() }
        val rect = videoEdgeProgressRect(IntSize(width, height), aspect, safe, thickness)
        Canvas(
            Modifier
                .absoluteOffset { IntOffset(rect.left, rect.top) }
                .size(with(density) { rect.width.toDp() }, EDGE_PROGRESS_HEIGHT)
                .testTag("video-edge-progress")
                .semantics {
                    contentDescription = res.getString(L.ui_video_progress)
                    progressBarRangeInfo = ProgressBarRangeInfo(target, 0f..1f)
                },
        ) {
            drawRect(VIDEO_EDGE_INACTIVE_COLOR)
            val filled = size.width * videoEdgeProgressFraction(VideoTimeline(position.value, state.duration))
            val begin = videoSeekTrackBoundary(size.width, 0f, layoutDirection == LayoutDirection.Rtl)
            val left = if (layoutDirection == LayoutDirection.Rtl) begin - filled else begin
            drawRect(VIDEO_EDGE_ACTIVE_COLOR, topLeft = Offset(left, 0f), size = Size(filled, size.height))
        }
    }
}

/**
 * Нижний край кадра по его ширине: линия прилегает к нему вплотную.
 * Кадр вписан по центру, как в [videoContentSize], и стоит там же, куда его ставит Box с Alignment.Center.
 */
internal fun videoEdgeProgressRect(
    container: IntSize,
    aspect: Double?,
    safe: IntRect,
    thickness: Int,
): IntRect {
    val content = videoContentSize(container.width, container.height, aspect)
    // Нечётный остаток Alignment.Center округляет вверх; деление нацело оставляло под линией пиксель кадра.
    val frame = Alignment.Center.align(content, container, LayoutDirection.Ltr)
    val left = maxOf(frame.x, safe.left)
    val right = minOf(frame.x + content.width, safe.right)
    val bottom = minOf(frame.y + content.height, safe.bottom)
    return IntRect(left, bottom - thickness, maxOf(left, right), bottom)
}

internal fun showVideoEdgeProgress(
    state: VideoPlaybackStatus,
    controlsVisible: Boolean,
): Boolean = !controlsVisible && state.duration > 0L && state.stage != VideoStage.ERROR

internal fun videoEdgeProgressFraction(timeline: VideoTimeline): Float =
    if (timeline.duration > 0L) {
        (timeline.position.toDouble() / timeline.duration).coerceIn(0.0, 1.0).toFloat()
    } else {
        0f
    }

/** Не зависит от темы: чёрное заполнение видно на светлом кадре, светлый остаток на тёмном. */
internal val VIDEO_EDGE_ACTIVE_COLOR = Color.Black

internal val VIDEO_EDGE_INACTIVE_COLOR = Color.White.copy(alpha = 0.3f)

private val EDGE_PROGRESS_HEIGHT = 2.dp
