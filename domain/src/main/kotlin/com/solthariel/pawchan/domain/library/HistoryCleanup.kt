package com.solthariel.pawchan.domain.library

import com.solthariel.pawchan.domain.model.DomainOutcome
import com.solthariel.pawchan.domain.model.ThreadAddress

/** Clears visits without removing favorites, drafts, watched threads or saved copies. */
interface HistoryCleanup {
    suspend fun clearVisitHistory(): DomainOutcome<Unit>

    /** Removes only the given threads from the visit history; favorites among them stay favorites. */
    suspend fun removeVisits(threads: List<ThreadAddress>): DomainOutcome<Unit>
}
