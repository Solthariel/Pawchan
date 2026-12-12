package com.solthariel.pawchan.threads

import com.solthariel.pawchan.library.HistoryRowActions

/** Меню строки вкладки «История» берёт те же действия «Тредов»: избранное и ссылка; убирает из истории. */
internal fun ThreadsScreenActions.historyRows(): HistoryRowActions =
    HistoryRowActions(
        remove = { address -> links.removeHistory(setOf(address)) },
        setFavorite = { entry, favorite ->
            setFavorite(ThreadRowUi(entry.address, threadTitle(entry.address, entry.subject)), favorite)
        },
        copyLink = copyLink,
    )
