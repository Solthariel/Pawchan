package com.solthariel.pawchan.core.ui

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

internal fun pullRefreshCenterY(
    strain: Float,
    height: Float,
    style: PullRefreshStyle,
    side: PullRefreshSide,
): Float {
    val fromEdge = style.travel * strain.coerceIn(0f, 1f) - style.radius
    return if (side == PullRefreshSide.TOP) fromEdge else height - style.bottomInset - fromEdge
}

/** Нижний отступ индикатора: над плавающей панелью высотой [overlay], а без панели от самого края области. */
internal fun pullRefreshBottomInset(overlay: Dp): Dp = if (overlay > 0.dp) overlay + PULL_REFRESH_BAR_GAP else overlay

internal data class PullRefreshStyle(
    val radius: Float,
    val travel: Float,
    val ringRadius: Float,
    val colors: PullRefreshColors,
    val bottomInset: Float,
)

internal data class PullRefreshColors(
    val background: Color,
    val foreground: Color,
)

/** Радиус диска индикатора и расстояние от края области до дальнего края диска, когда он остановился. */
internal val PULL_REFRESH_RADIUS = 20.dp
internal val PULL_REFRESH_TRAVEL = 64.dp
private val PULL_REFRESH_BAR_GAP = 6.dp

/**
 * Высота над плавающей панелью, на которой останавливается нижний край нижнего индикатора обновления.
 * Плашки уведомлений стоят на ней же: сообщение появляется там, где закончился жест.
 */
val PULL_REFRESH_REST_ABOVE_BAR: Dp = PULL_REFRESH_BAR_GAP + PULL_REFRESH_TRAVEL - PULL_REFRESH_RADIUS * 2
