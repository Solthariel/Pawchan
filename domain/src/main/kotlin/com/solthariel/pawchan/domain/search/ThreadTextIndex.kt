package com.solthariel.pawchan.domain.search

import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.domain.model.ThreadSnapshot

/** Offline full-text index of the posts that were already loaded; it is an aid, so a failure is never fatal. */
interface ThreadTextIndex {
    /** Adds the posts of [snapshot] that were not indexed yet. */
    suspend fun index(snapshot: ThreadSnapshot)

    /** Threads with a matching post, at most [limit]; empty for a query that is too short to be useful. */
    suspend fun search(
        query: String,
        limit: Int,
    ): List<ThreadAddress>
}
