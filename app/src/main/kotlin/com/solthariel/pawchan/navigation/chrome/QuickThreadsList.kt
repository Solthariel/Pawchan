package com.solthariel.pawchan.navigation.chrome

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.coerceAtLeast
import androidx.compose.ui.unit.dp
import com.solthariel.pawchan.core.ui.FAST_SCROLL_BAR_WIDTH
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.threads.THREADS_ROW_START
import com.solthariel.pawchan.threads.THREAD_PREVIEW_SIZE

/** Тред на полоске быстрых вкладок: адрес и название, которое читает экранный диктор. */
internal data class QuickThread(
    val address: ThreadAddress,
    val title: String,
)

/**
 * Порядок значков на полоске. Список «Страниц» перестраивается при каждом обновлении треда, а значки на
 * полоске должны стоять на месте, иначе рука не привыкает: известный тред остаётся там, где был, новый встаёт
 * первым, пропавший забывается. Живёт, пока открыто приложение.
 */
internal class QuickThreadsOrder {
    private var seen: List<ThreadAddress> = emptyList()

    /** [latest]: треды без повторов, самые свежие первыми. Возвращает тот же набор в устойчивом порядке. */
    fun arrange(latest: List<QuickThread>): List<QuickThread> {
        val present = latest.mapTo(hashSetOf()) { it.address }
        val kept = seen.filter { it in present }
        val known = kept.toHashSet()
        seen = latest.map { it.address }.filter { it !in known } + kept
        val rank = seen.withIndex().associate { (index, address) -> address to index }
        return latest.sortedBy { rank.getValue(it.address) }
    }
}

internal val LocalQuickThreadsOrder = compositionLocalOf { QuickThreadsOrder() }

/**
 * Что стоит на полоске, не больше [limit] значков. Без [favoritesFirst] это открытые страницы; с ним сначала
 * избранное, а свободные места добиваются страницами без повторов. Порядок внутри держит [order].
 */
internal fun quickThreadSlots(
    pages: List<QuickThread>,
    favorites: List<QuickThread>,
    favoritesFirst: Boolean,
    limit: Int,
    order: QuickThreadsOrder,
): List<QuickThread> {
    val all = (if (favoritesFirst) favorites + pages else pages).distinctBy { it.address }
    val arranged = order.arrange(all)
    val liked = favorites.mapTo(hashSetOf()) { it.address }
    val ranked = if (favoritesFirst) arranged.sortedBy { it.address !in liked } else arranged
    return ranked.take(limit.coerceAtLeast(0))
}

/** Полоска нужна, только если есть куда переходить: хотя бы два треда. */
internal fun quickThreadsWorthShowing(
    pages: List<QuickThread>,
    favorites: List<QuickThread>,
    favoritesFirst: Boolean,
): Boolean = (if (favoritesFirst) favorites + pages else pages).distinctBy { it.address }.size >= MIN_QUICK_THREADS

/**
 * Сколько значков помещается без прокрутки в ряд шириной [rowWidth]: целые ячейки по [QUICK_THREAD_CELL] (значок и
 * его зазор), не меньше трёх и не больше десяти. Значки идут слева с одним и тем же зазором, остаток ряда пустой.
 */
internal fun quickThreadsLimit(rowWidth: Dp): Int = (rowWidth / QUICK_THREAD_CELL).toInt().coerceIn(QUICK_SLOTS)

/** Сколько полоска добавляет к нижнему отступу: [QUICK_THREADS_EXTRA_INSET], пока она есть на экране. */
internal fun quickThreadsExtraInset(shown: Boolean): Dp = if (shown) QUICK_THREADS_EXTRA_INSET else 0.dp

/** Подпись счётчика новых постов на значке: больше сотни одним значком «99+». */
internal fun quickThreadBadge(count: Int): String = if (count > MAX_BADGE) "$MAX_BADGE+" else count.toString()

/** Значок такого же размера, как превью в списке тредов: сетка у списка и у полоски одна. */
internal val QUICK_THREAD_SIZE = THREAD_PREVIEW_SIZE

/** Зазор между значками один и тот же; нажимается вся ячейка: значок и по половине зазора с каждой стороны. */
internal val QUICK_THREAD_GAP = 11.dp
internal val QUICK_THREAD_CELL = QUICK_THREAD_SIZE + QUICK_THREAD_GAP

/** Подложка числа: половина её высоты лежит на значке, половина под ним. */
internal val QUICK_COUNT_SIZE = 16.dp
internal val QUICK_COUNT_OVERHANG = QUICK_COUNT_SIZE / 2

/** Отступ значка от верхнего края этажа; снизу отступа нет, там только свес числа. */
internal val QUICK_THREADS_VERTICAL_PADDING = 4.dp
internal val QUICK_THREADS_STRIP_HEIGHT = QUICK_THREADS_VERTICAL_PADDING + QUICK_THREAD_SIZE + QUICK_COUNT_OVERHANG

/** Высота полоски без пустых верхних 8dp нижней панели: полоска стоит на их месте, панель растёт вверх. */
internal val QUICK_THREADS_EXTRA_INSET = QUICK_THREADS_STRIP_HEIGHT - BOTTOM_BAR_TOP_GAP

/** Первый значок начинается там же, где превью в списке тредов. */
internal val QUICK_THREADS_START = THREADS_ROW_START

/**
 * Правый край ряда там же, где край счётчиков списка. Панель и так заканчивается на [FAST_SCROLL_BAR_WIDTH] раньше
 * края экрана, под рейку прокрутки, поэтому справа добавляется только то, чего не хватает до отступа списка.
 */
internal val QUICK_THREADS_END = (THREADS_ROW_START - FAST_SCROLL_BAR_WIDTH).coerceAtLeast(0.dp)

private const val MIN_QUICK_THREADS = 2
private const val MIN_QUICK_SLOTS = 3
private const val MAX_QUICK_SLOTS = 10
private val QUICK_SLOTS = MIN_QUICK_SLOTS..MAX_QUICK_SLOTS
private const val MAX_BADGE = 99
