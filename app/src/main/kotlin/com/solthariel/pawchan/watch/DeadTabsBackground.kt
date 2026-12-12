package com.solthariel.pawchan.watch

import android.content.Context
import com.solthariel.pawchan.data.drafts.FileWorkspaceRepository
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.domain.thread.ThreadDeletionStore
import com.solthariel.pawchan.workspace.BoardListing
import com.solthariel.pawchan.workspace.DeadTabScan
import com.solthariel.pawchan.workspace.ThreadProbe
import java.io.File
import java.io.IOException

/**
 * Не чаще раза в сутки: тредов вне каталога проверяется немного, поэтому проход дёшев. Без списка избранного не
 * делаем ничего. Возвращает false, если проход не удался и будет повторён при следующей фоновой проверке.
 */
internal suspend fun runDeadTabScan(
    context: Context,
    sources: DeadTabSources,
    now: Long,
    favorites: suspend () -> Set<ThreadAddress>?,
): Boolean {
    val stamp = File(context.filesDir, DEAD_TAB_SCAN_STAMP)
    val last = stamp.takeIf { it.isFile }?.let { runCatching { it.readText().trim().toLong() }.getOrNull() } ?: 0L
    val due = now - last !in 0 until DEAD_TAB_SCAN_INTERVAL_MILLIS
    val keep = if (due) favorites() else emptySet()
    return when {
        !due -> true
        keep == null -> false
        else -> scanOnce(context, sources, keep, now, stamp)
    }
}

private suspend fun scanOnce(
    context: Context,
    sources: DeadTabSources,
    keep: Set<ThreadAddress>,
    now: Long,
    stamp: File,
): Boolean =
    try {
        val workspace = FileWorkspaceRepository(File(context.filesDir, "workspace"))
        DeadTabScan(workspace, sources.boards, sources.probe, sources.markers).run(keep, now)
        stamp.writeText(now.toString())
        true
    } catch (_: IOException) {
        false
    }

/** Откуда фоновый проход берёт каталоги досок, прямую проверку тредов и метки «удалён». */
internal data class DeadTabSources(
    val boards: BoardListing,
    val probe: ThreadProbe,
    val markers: ThreadDeletionStore,
)

private const val DEAD_TAB_SCAN_STAMP = "dead-tab-scan"
private const val DEAD_TAB_SCAN_INTERVAL_MILLIS = 20L * 60 * 60 * 1000
