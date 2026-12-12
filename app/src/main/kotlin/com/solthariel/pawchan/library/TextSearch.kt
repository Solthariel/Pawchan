package com.solthariel.pawchan.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import com.solthariel.pawchan.domain.model.ThreadAddress

/** What the search besides the typed term decides: do titles count, and which threads the text index found. */
internal data class TextSearch(
    val hits: Set<ThreadAddress> = emptySet(),
    val titles: Boolean = true,
)

/** The index is asked only when the chosen scope reads the text. */
@Composable
internal fun rememberTextSearch(
    term: String,
    scope: ThreadSearchScope,
): TextSearch {
    val hits = if (scope.usesText) rememberThreadTextHits(term) else emptySet()
    return remember(hits, scope) { TextSearch(hits, scope.usesTitles) }
}
