package com.solthariel.pawchan.threads

import androidx.compose.runtime.Composable
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.library.ListPicking
import com.solthariel.pawchan.library.SelectionToolbar

/** The bar over the tabs: the selection bar while rows are picked, the ordinary toolbar otherwise. */
@Composable
internal fun ThreadsTopBar(
    picking: ListPicking<ThreadAddress>,
    input: ThreadsScreenInput,
    query: String?,
    onQuery: (String?) -> Unit,
    actions: ThreadsScreenActions,
    toolbarActions: ThreadsToolbarActions,
) {
    if (picking.state.active) {
        SelectionToolbar(picking)
    } else {
        ThreadsToolbar(input.refreshing, query, onQuery, actions, input.pages.isNotEmpty(), toolbarActions)
    }
}
