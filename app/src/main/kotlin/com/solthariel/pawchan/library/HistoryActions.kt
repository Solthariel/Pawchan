package com.solthariel.pawchan.library

import com.solthariel.pawchan.domain.model.ThreadAddress

/** Что экран делает с самой историей: перечитать её после очистки и убрать выбранные треды. */
internal data class HistoryActions(
    val onCleared: () -> Unit = {},
    val remove: (Set<ThreadAddress>) -> Unit = {},
)
