package com.solthariel.pawchan.navigation

import androidx.navigation.NavController
import com.solthariel.pawchan.domain.model.ThreadAddress

/**
 * Тред уже открыт: без [reopen] ничего не происходит. С [reopen] (есть запрошенный пост) экран пересоздаётся, чтобы
 * встать на этот пост; его ViewModel и кэш остаются, а в стеке нет второго такого же треда.
 */
internal fun NavController.navigateThread(
    address: ThreadAddress,
    reopen: Boolean = false,
) {
    val current = currentBackStackEntry
    val sameThread =
        current?.destination?.route == AppRoute.THREAD &&
            current.arguments?.toThreadAddress() == address
    if (sameThread) {
        if (!reopen) return
        popBackStack()
    }
    // Все треды используют один destination. SingleTop заменил бы верхнюю запись
    // даже при другом адресе: A -> B -> C должно возвращаться как C -> B -> A.
    navigate(AppRoute.thread(address))
}

internal fun NavController.completeChallenge() {
    val handle = previousBackStackEntry?.savedStateHandle
    val nextToken = (handle?.get<Long>(AppRoute.CHALLENGE_RETRY_TOKEN) ?: 0L) + 1L
    handle?.set(AppRoute.CHALLENGE_RETRY_TOKEN, nextToken)
    popBackStack()
}
