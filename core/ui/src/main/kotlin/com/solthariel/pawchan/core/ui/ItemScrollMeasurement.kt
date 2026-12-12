package com.solthariel.pawchan.core.ui

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first

/**
 * Замер хвоста заново, когда изменилось число постов или высота окна. Замер прыгает в конец списка и обратно,
 * поэтому, пока список листают пальцем, по инерции или ползунком, он ждёт остановки: иначе он отменял прокрутку
 * и возвращал список назад (новые посты в длинном треде приходят прямо во время чтения). Остановка без новых
 * постов замер не повторяет.
 */
@Composable
internal fun BindItemScrollMeasurement(
    state: LazyListState,
    session: ItemScrollSession,
    gesture: FastScrollGesture,
    mode: FastScrollMode,
) {
    LaunchedEffect(state, session, gesture, mode) {
        if (mode == FastScrollMode.ITEMS) {
            snapshotFlow { state.layoutInfo.totalItemsCount to state.layoutInfo.viewportSize }
                .distinctUntilChanged()
                .collectLatest { (count, _) ->
                    if (count > 0) {
                        snapshotFlow { state.isScrollInProgress || gesture.dragging }.first { busy -> !busy }
                        session.begin()
                    }
                }
        }
    }
}
