package com.solthariel.pawchan.core.ui

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Высота плавающей панели навигации, которая лежит поверх содержимого экрана. Её задаёт владелец панели
 * (app), а список экрана добавляет её к нижнему отступу: последний элемент докручивается выше панели,
 * плашки и индикаторы не прячутся под ней. Ноль — панели нет или она скрыта (например, под клавиатурой).
 */
val LocalBottomOverlayInset = staticCompositionLocalOf { 0.dp }

/** System navigation area excluded from the workspace's scrollbar, not the floating app bar. */
val LocalScrollbarBottomInset = staticCompositionLocalOf { 0.dp }

/**
 * Уровень плашек уведомлений над системной навигацией, если его задаёт экран с плавающей панелью: высота
 * панели и зазор до места, где останавливается нижний индикатор обновления. Слой уведомлений отступает от
 * системной навигации сам, поэтому её высота сюда не входит. Не задан: плашка стоит в 12dp над
 * [LocalBottomOverlayInset]. Окно или редактор со своей нижней панелью сбрасывают уровень.
 */
val LocalNoticeBottomInset = staticCompositionLocalOf { Dp.Unspecified }

/**
 * На сколько окну поверх экрана подняться из-за полоски быстрых вкладок: на её высоту над обычной панелью. Ноль без
 * полоски: окно стоит как прежде. Окно или редактор со своей нижней панелью сбрасывают значение.
 */
val LocalBottomOverlayStripLift = staticCompositionLocalOf { 0.dp }
