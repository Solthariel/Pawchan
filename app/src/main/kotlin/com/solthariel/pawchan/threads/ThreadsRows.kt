package com.solthariel.pawchan.threads

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.solthariel.pawchan.catalog.CatalogIconButton
import com.solthariel.pawchan.core.ui.APP_TOOLBAR_BUTTON_SIZE
import com.solthariel.pawchan.core.ui.UiIconKind
import com.solthariel.pawchan.core.ui.modelLabel
import com.solthariel.pawchan.R.string as L

/**
 * Тред одной строкой: сайт, название и счётчик; долгое нажатие — меню.
 * Фон у строк всех вкладок общий, как в «Истории»: открытая страница отмечена цветом названия и значка.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
internal fun ThreadRow(
    row: ThreadRowUi,
    current: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    mode: ThreadRowMode = ThreadRowMode(),
    counterWidth: Dp? = null,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .height(THREADS_ROW_HEIGHT)
            .testTag("thread-row")
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(start = THREADS_ROW_START, end = THREADS_ROW_END),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ThreadRowLeading(row.address, row.source, current, if (mode.selecting) onClick else null)
        Text(
            row.title,
            Modifier.weight(1f),
            style = MaterialTheme.typography.bodyLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            color = if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
        )
        ThreadCounterColumn(row.counter, row.reply, counterWidth)
        if (mode.selecting) {
            Box(Modifier.size(THREADS_TRAILING_WIDTH), contentAlignment = Alignment.Center) {
                if (mode.selected) {
                    CatalogIconButton(
                        UiIconKind.CHECK,
                        LocalResources.current.getString(L.ui_clear_selection),
                        onClick = onClick,
                    )
                }
            }
        }
    }
}

/**
 * Правая колонка счётчика остаётся на одной вертикали во всех строках вкладок.
 * Длинное число расширяет колонку сразу во всех строках.
 */
@Composable
private fun ThreadCounterColumn(
    counter: ThreadCounter,
    reply: Boolean,
    width: Dp?,
) {
    val cell = width ?: COUNTER_MIN_WIDTH
    Box(
        Modifier.width(maxOf(THREADS_TRAILING_WIDTH, cell)),
        contentAlignment = Alignment.CenterEnd,
    ) {
        ThreadCounterCell(counter, reply, cell)
    }
}

/**
 * Постоянная ячейка счётчика строки: скруглённая плашка, ноль приглушён,
 * ненулевое число — акцентным цветом (ответы вам — цветом ошибки, как бейдж «Тредов»).
 * Ширина общая для всех строк экрана и растёт по самому длинному числу.
 */
@Composable
internal fun ThreadCounterCell(
    counter: ThreadCounter,
    reply: Boolean,
    width: Dp,
) {
    val colors = MaterialTheme.colorScheme
    val active = !counter.deleted && (counter.count > 0 || counter.error)
    val container =
        when {
            !active -> colors.surfaceVariant
            reply -> colors.error
            else -> colors.primary
        }
    val content =
        when {
            !active -> colors.onSurfaceVariant.copy(alpha = MUTED_ZERO_ALPHA)
            reply -> colors.onError
            else -> colors.onPrimary
        }
    Box(
        Modifier
            .height(COUNTER_HEIGHT)
            .requiredWidth(width)
            .background(container, RoundedCornerShape(4.dp)),
        contentAlignment = Alignment.Center,
    ) {
        val label = counter.cellLabel
        if (label.isEmpty()) {
            Box(Modifier.size(6.dp).background(content, CircleShape))
        } else {
            Text(label, style = MaterialTheme.typography.labelMedium, color = content, maxLines = 1)
        }
    }
}

/** Ширина ячейки по самому длинному числу среди строк всех вкладок: 0 → 10 → 100 расширяют все ячейки сразу. */
@Composable
internal fun rememberThreadCounterWidth(sections: List<List<ThreadRowUi>>): Dp {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelMedium
    val density = LocalDensity.current
    val widest = sections.flatten().maxOfOrNull { it.counter.cellLabel.length } ?: 1
    return remember(widest, style, density) {
        val text = measurer.measure("0".repeat(widest.coerceAtLeast(1)), style, maxLines = 1)
        val measured = with(density) { text.size.width.toDp() } + COUNTER_HORIZONTAL_PADDING * 2
        measured.coerceAtLeast(COUNTER_HEIGHT)
    }
}

/** Строка-заглушка вкладки: пусто, загрузка или нет совпадений. */
@Composable
internal fun ThreadsEmptyRow(text: String) {
    Text(
        modelLabel(text),
        Modifier.fillMaxWidth().padding(horizontal = THREADS_ROW_START, vertical = 12.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

private val THREADS_ROW_HEIGHT = 48.dp

/** Край плашки вкладок: по нему выровнены линии между строками. */
internal val THREADS_EDGE = 16.dp

/** Превью стоит заподлицо с левым краем плашки вкладок, как строки истории. */
internal val THREADS_ROW_START = THREADS_EDGE

/** Ячейка слева от названия: значок сайта или превью ОП; название начинается сразу за ней. */
internal val THREADS_LEADING_WIDTH = 40.dp
internal val THREADS_ICON_SIZE = 24.dp

/** Линии между строками начинаются под названием, а не под превью: так строки читаются как список с картинками. */
internal val THREADS_TITLE_START = THREADS_ROW_START + THREADS_LEADING_WIDTH
internal val HISTORY_TITLE_START = THREADS_EDGE + THREADS_LEADING_WIDTH

/** Счётчик заканчивается ровно на правом краю плашки и линий между строками, при любой ширине числа. */
private val THREADS_ROW_END = THREADS_EDGE
private val COUNTER_HEIGHT = 26.dp
private val COUNTER_MIN_WIDTH = 26.dp
private val COUNTER_HORIZONTAL_PADDING = 6.dp
private const val MUTED_ZERO_ALPHA = 0.6f

/** Крайняя колонка для отметки выбора. */
private val THREADS_TRAILING_WIDTH = APP_TOOLBAR_BUTTON_SIZE
