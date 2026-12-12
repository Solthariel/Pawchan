package com.solthariel.pawchan.core.ui

import androidx.compose.foundation.lazy.LazyListState
import kotlin.math.roundToInt

/** CONTENT keeps existing offset navigation; ITEMS snaps only fast-scroll requests to item starts. */
enum class FastScrollMode { CONTENT, ITEMS }

internal fun itemScrollTarget(
    progress: Float,
    itemCount: Int,
): FastScrollTarget =
    when {
        itemCount <= 0 || !progress.isFinite() -> {
            FastScrollTarget(0, 0)
        }

        progress >= 1f -> {
            FastScrollTarget(itemCount - 1, 0)
        }

        else -> {
            val lastStart = (itemCount - 1).coerceAtLeast(0)
            val index = (lastStart * progress.coerceIn(0f, 1f)).roundToInt().coerceIn(0, itemCount - 1)
            FastScrollTarget(index, 0)
        }
    }

internal fun itemScrollProgress(
    firstIndex: Int,
    itemCount: Int,
    canScrollBackward: Boolean,
    canScrollForward: Boolean,
    fraction: Float = 0f,
): Float =
    when {
        !canScrollBackward -> 0f
        !canScrollForward -> 1f
        else -> ((firstIndex + fraction) / (itemCount - 1).coerceAtLeast(1)).coerceIn(0f, 1f)
    }

/** Прочитанная доля поста: смещение внутри него к его высоте, от 0 до 1; без высоты 0. */
internal fun itemFraction(
    offset: Int,
    size: Int,
): Float = if (size > 0) (offset.toFloat() / size).coerceIn(0f, 1f) else 0f

/** Высота первого видимого поста из последнего измерения списка; 0, пока его нет среди видимых. */
internal fun LazyListState.firstVisibleItemSize(): Int =
    layoutInfo.visibleItemsInfo.firstOrNull { it.index == firstVisibleItemIndex }?.size ?: 0
