package com.solthariel.pawchan.autoattach

import com.solthariel.pawchan.domain.model.ThreadAddress

/** С этого числа паков в окне появляются поиск и «Выбрать все» / «Снять все». */
internal const val MANY_PACKS = 20

/** Набор, который правит окно: общий из настроек ([thread] null) или тот, что сейчас действует на доске. */
internal fun AutoAttachState.chosenPacks(thread: ThreadAddress?): Set<String> = thread?.let { packsFor(it) } ?: packs

/** Записывает набор туда, откуда окно открыто: в настройки или своим набором доски. */
internal fun AutoAttachState.withChosenPacks(
    address: ThreadAddress?,
    names: Set<String>,
): AutoAttachState = if (address == null) copy(packs = names) else withBoardPacks(address, names)

internal fun packsMatching(
    names: List<String>,
    query: String,
): List<String> {
    val needle = query.trim()
    return if (needle.isEmpty()) names else names.filter { it.contains(needle, ignoreCase = true) }
}

/** Все найденные паки уже включены: кнопка тогда снимает их, иначе включает. */
internal fun allChosen(
    visible: List<String>,
    chosen: Set<String>,
): Boolean = visible.isNotEmpty() && visible.all { it in chosen }

/** «Выбрать все» и «Снять все» трогают только найденные паки, остальные остаются как были. */
internal fun Set<String>.withAll(
    visible: List<String>,
    on: Boolean,
): Set<String> = if (on) this + visible else this - visible.toSet()

internal fun Set<String>.toggled(name: String): Set<String> = if (name in this) this - name else this + name
