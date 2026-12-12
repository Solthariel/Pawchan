package com.solthariel.pawchan.library

import com.solthariel.pawchan.domain.model.ThreadAddress

/** Что экран делает с самой историей: перечитать её после очистки и убрать выбранные треды. */
internal data class HistoryActions(
    val onCleared: () -> Unit = {},
    val remove: (Set<ThreadAddress>) -> Unit = {},
    /** Долгое нажатие на строку; null — меню нет. */
    val rows: HistoryRowActions? = null,
)

/** Что долгое нажатие на строку истории умеет: убрать из истории, поменять избранное, скопировать ссылку. */
internal data class HistoryRowActions(
    val remove: (ThreadAddress) -> Unit,
    val setFavorite: (LibraryEntryUi, Boolean) -> Unit,
    val copyLink: (ThreadAddress) -> Unit,
)
