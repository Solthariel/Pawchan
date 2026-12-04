package com.solthariel.pawchan.library

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Выбранные строки списка в режиме «Выделить»: их убирают разом. */
internal data class ListSelection<K>(
    val keys: Set<K> = emptySet(),
) {
    fun toggled(key: K): ListSelection<K> = copy(keys = if (key in keys) keys - key else keys + key)

    /** «Выделить все»: все показанные строки; если они уже выбраны — выделение снимается. */
    fun withAll(visible: Collection<K>): ListSelection<K> =
        copy(keys = if (visible.isNotEmpty() && keys.containsAll(visible)) emptySet() else visible.toSet())

    /** Строки, которых в списке уже нет или которые скрыл поиск, выбранными не считаются. */
    fun within(visible: Collection<K>): Set<K> = keys.intersect(visible.toSet())
}

/** Режим выделения одного списка: пока строки не выбирают, выделения нет вовсе. */
internal class ListSelectionState<K> {
    var selection by mutableStateOf<ListSelection<K>?>(null)
        private set

    /** Показан вопрос «Удалить выбранное?». */
    var confirming by mutableStateOf(false)
        private set

    val active: Boolean
        get() = selection != null

    fun start() {
        selection = ListSelection()
    }

    fun stop() {
        selection = null
        confirming = false
    }

    fun toggle(key: K) {
        selection = selection?.toggled(key)
    }

    fun selectAll(visible: Collection<K>) {
        selection = selection?.withAll(visible)
    }

    fun askDelete() {
        confirming = true
    }

    fun dismissDelete() {
        confirming = false
    }
}

/** Что строке нужно от выделения: какие ключи выбраны и что делать по нажатию. */
internal class RowPicker<K>(
    val keys: Set<K>,
    val toggle: (K) -> Unit,
)

/** Выделение вместе со списком: ключи показанных строк и выбранные среди них. */
internal class ListPicking<K>(
    val state: ListSelectionState<K>,
    val visible: List<K>,
) {
    val picked: Set<K> = state.selection?.within(visible).orEmpty()

    /** null — обычный режим, строки открываются как всегда. */
    val picker: RowPicker<K>? = if (state.active) RowPicker(picked, state::toggle) else null

    fun selectAll() = state.selectAll(visible)
}
