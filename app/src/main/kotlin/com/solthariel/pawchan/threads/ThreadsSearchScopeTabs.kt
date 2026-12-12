package com.solthariel.pawchan.threads

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.solthariel.pawchan.core.ui.UiChoiceSegments
import com.solthariel.pawchan.library.ThreadSearchScope
import com.solthariel.pawchan.R.string as L

/** On the row of the tabs while the search is open: where the search looks. */
@Composable
internal fun ThreadsSearchScopeTabs(
    scope: ThreadSearchScope,
    onScope: (ThreadSearchScope) -> Unit,
) {
    val res = LocalResources.current

    Row(Modifier.padding(horizontal = THREADS_EDGE, vertical = 4.dp).testTag(SEARCH_SCOPE_TAG)) {
        UiChoiceSegments(
            ThreadSearchScope.entries.map { res.getString(it.label()) },
            scope.ordinal,
            true,
            wrapLabels = true,
            onSelect = { onScope(ThreadSearchScope.entries[it]) },
        )
    }
}

internal const val SEARCH_SCOPE_TAG = "search-scope"

private fun ThreadSearchScope.label(): Int =
    when (this) {
        ThreadSearchScope.ALL -> L.ui_search_scope_all
        ThreadSearchScope.TITLES -> L.ui_search_scope_titles
        ThreadSearchScope.TEXT -> L.ui_search_scope_text
    }
