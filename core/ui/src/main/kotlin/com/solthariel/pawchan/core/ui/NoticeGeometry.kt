package com.solthariel.pawchan.core.ui

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Расстояние от нижнего края экрана до системной плашки «Скопировано в буфер обмена.»: 64dp. */
internal val SYSTEM_NOTICE_OFFSET = 64.dp

/** Зазор над панелью приложения, когда она выше системного уровня. */
internal val NOTICE_BAR_GAP = 8.dp

/** Высота плашки подтверждения; чётная, чтобы края и скругление ложились на целые пиксели. */
internal val NOTICE_PILL_HEIGHT = 44.dp

/**
 * Расстояние от нижнего края экрана до нижнего края плашки подтверждения: как у системной, но не ниже панели
 * приложения. [overlayInset] — высота панели вместе с системной навигацией, у окон и редакторов он равен нулю.
 */
internal fun noticeScreenOffset(overlayInset: Dp): Dp = maxOf(SYSTEM_NOTICE_OFFSET, overlayInset + NOTICE_BAR_GAP)

/** Нижний отступ слоя плашек: системную навигацию слой отступает сам, поэтому её высота вычитается. */
internal fun noticeHostBottom(
    screenOffset: Dp,
    navigationInset: Dp,
): Dp = maxOf(0.dp, screenOffset - navigationInset)
