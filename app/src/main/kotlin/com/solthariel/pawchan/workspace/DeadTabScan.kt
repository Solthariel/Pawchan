package com.solthariel.pawchan.workspace

import com.solthariel.pawchan.domain.model.BoardAddress
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.domain.thread.ThreadDeletionStore
import com.solthariel.pawchan.domain.workspace.OpenThread
import com.solthariel.pawchan.domain.workspace.ThreadEndingKind
import com.solthariel.pawchan.domain.workspace.ThreadSighting
import com.solthariel.pawchan.domain.workspace.WorkspaceRepository
import com.solthariel.pawchan.domain.workspace.after
import com.solthariel.pawchan.domain.workspace.protectedThreads
import com.solthariel.pawchan.domain.workspace.withEndings

/** Треды доски в каталоге: адрес → закрыт ли для постов; null, если доску не удалось прочитать. */
internal fun interface BoardListing {
    suspend fun listed(board: BoardAddress): Map<ThreadAddress, Boolean>?
}

/** Прямая проверка одного треда в обход метки «удалён». */
internal fun interface ThreadProbe {
    suspend fun probe(address: ThreadAddress): ThreadSighting
}

/**
 * Суточный проход по вкладкам: ищет треды, которых больше нет, и ставит вкладкам отметку конца. Закрывает вкладки
 * не он, а правило запуска ([com.solthariel.pawchan.domain.workspace.withoutDeadTabs]).
 */
internal class DeadTabScan(
    private val workspace: WorkspaceRepository,
    private val boards: BoardListing,
    private val probe: ThreadProbe,
    private val markers: ThreadDeletionStore,
) {
    /** [keep] не проверяется вообще: избранное и так опрашивается, а его вкладки не закрываются. */
    suspend fun run(
        keep: Set<ThreadAddress>,
        now: Long,
    ) {
        val state = workspace.load()
        val skipped = state.protectedThreads(keep)
        val sightings = collect(state.tabs.filter { it.address !in skipped })
        sightings.forEach { (address, sighting) ->
            if (sighting == ThreadSighting.Alive) markers.clear(address)
        }
        val after =
            workspace.update { current ->
                val known = current.tabs.associateBy { it.address }
                current.withEndings(
                    sightings.mapValues { (address, sighting) -> known[address]?.ending.after(sighting, now) },
                )
            }
        markers.prune(after.tabs.mapTo(keep.toMutableSet()) { it.address }, now - MARKER_TTL_MILLIS)
    }

    private suspend fun collect(tabs: List<OpenThread>): Map<ThreadAddress, ThreadSighting> {
        val result = LinkedHashMap<ThreadAddress, ThreadSighting>()
        var budget = PROBE_BUDGET
        for ((board, onBoard) in tabs.groupBy { it.address.board }) {
            val listed = boards.listed(board) ?: continue
            val absent = ArrayList<OpenThread>()
            for (tab in onBoard) {
                val closed = listed[tab.address]
                if (closed == null) absent += tab else result[tab.address] = closedOrAlive(closed)
            }
            val order = compareBy<OpenThread>({ it.ending == null }, { it.ending?.since ?: 0L })
            absent.sortedWith(order).take(budget).forEach { result[it.address] = probe.probe(it.address) }
            budget -= minOf(budget, absent.size)
        }
        return result
    }

    private fun closedOrAlive(closed: Boolean): ThreadSighting =
        if (closed) ThreadSighting.Ended(ThreadEndingKind.CLOSED) else ThreadSighting.Alive
}

/** Сколько тредов вне каталога проверяем напрямую за один проход. */
internal const val PROBE_BUDGET = 20

/** Метка «удалён» без вкладки, избранного и вашего поста живёт столько. */
internal const val MARKER_TTL_MILLIS = 30L * 24 * 60 * 60 * 1000
