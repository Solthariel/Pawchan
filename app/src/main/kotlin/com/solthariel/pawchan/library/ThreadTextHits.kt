package com.solthariel.pawchan.library

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import com.solthariel.pawchan.data.database.SqliteThreadTextIndex
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.domain.search.threadTextMatchExpression
import kotlinx.coroutines.delay

private const val SEARCH_DEBOUNCE_MILLIS = 250L
private const val MAX_TEXT_HIT_THREADS = 200

/** Threads whose already loaded posts contain [term]; empty for a term that is too short or until the answer. */
@Composable
internal fun rememberThreadTextHits(term: String): Set<ThreadAddress> {
    val context = LocalContext.current.applicationContext
    val index = remember(context) { SqliteThreadTextIndex.get(context) }
    val hits by produceState(emptySet<ThreadAddress>(), term) {
        if (threadTextMatchExpression(term) == null) {
            value = emptySet()
        } else {
            delay(SEARCH_DEBOUNCE_MILLIS)
            value = index.search(term, MAX_TEXT_HIT_THREADS).toSet()
        }
    }
    return hits
}
