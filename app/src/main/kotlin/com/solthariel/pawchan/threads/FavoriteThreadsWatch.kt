package com.solthariel.pawchan.threads

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelStoreOwner
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.solthariel.pawchan.domain.model.DomainFailure
import com.solthariel.pawchan.domain.model.DomainOutcome
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.domain.thread.ThreadHistoryRepository
import com.solthariel.pawchan.domain.thread.ThreadRepository
import com.solthariel.pawchan.domain.workspace.observe
import com.solthariel.pawchan.domain.workspace.withSeen
import com.solthariel.pawchan.watch.FavoriteRollover
import com.solthariel.pawchan.workspace.LocalWorkspace
import com.solthariel.pawchan.workspace.WorkspaceController
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Счётчики избранного, «Страниц» и тредов с вашими постами: пока экран открыт, треды перепроверяются раз в
 * [FAVORITES_REFRESH_MS]; свежий ответ дописывается в историю треда, новые посты считаются от последнего
 * захода. Тред без отметки захода (добавлен из каталога) начинает с нуля. Объявленный в избранном треде
 * перекат переносит избранное на новый тред ([FavoriteRollover]). Счётчики и время последней проверки лежат
 * в [ThreadsWatchMemory]: возврат на экран раньше срока ничего не перепроверяет и не обнуляет.
 */
internal class FavoriteThreadsWatch(
    private val scope: CoroutineScope,
    private val history: ThreadHistoryRepository?,
    private val threads: ThreadRepository?,
    private val workspace: WorkspaceController?,
    private val memory: ThreadsWatchMemory = ThreadsWatchMemory(),
    private val now: () -> Long = System::currentTimeMillis,
) {
    val counters: Map<ThreadAddress, ThreadCounter>
        get() = memory.counters

    val refreshing: Boolean
        get() = memory.job?.isActive == true

    /** Сколько ждать до следующей проверки: ноль, если ещё не проверяли или [interval] уже прошёл. */
    fun untilNextCheck(interval: Long): Long {
        val checked = memory.checkedAt ?: return 0L
        return (interval - (now() - checked)).coerceAtMost(interval).coerceAtLeast(0L)
    }

    /** Счётчики по уже сохранённой истории, без сети. */
    suspend fun load(addresses: List<ThreadAddress>) {
        val history = history ?: return
        val seen = seen()
        memory.counters =
            addresses.associateWith { address ->
                val previous = counters[address] ?: ThreadCounter()
                val deleted = previous.deleted || threads?.isThreadDeleted(address) == true
                previous.copy(
                    count = if (deleted) 0 else newPostsCount(history.load(address), seen[address]),
                    deleted = deleted,
                    error = !deleted && previous.error,
                    running = false,
                )
            }
    }

    /** Проверка по сети. [rollover] — автоперекат избранного на время этой проверки; null — выключен. */
    fun refresh(
        addresses: List<ThreadAddress>,
        rollover: FavoriteRollover? = null,
    ) {
        val history = history
        val threads = threads
        if (history == null || threads == null || refreshing) return
        memory.checkedAt = now()
        memory.job =
            scope.launch {
                addresses.forEach { address ->
                    if (counters[address]?.deleted == true || threads.isThreadDeleted(address)) {
                        update(address) { it.copy(count = 0, running = false, deleted = true, error = false) }
                        return@forEach
                    }
                    update(address) { it.copy(running = true) }
                    val loaded = threads.loadThread(address)
                    val counter =
                        when (loaded) {
                            is DomainOutcome.Success -> {
                                val merged = history.mergeAndSave(loaded.value)
                                val last = merged.posts.maxOfOrNull { it.address.post.value }
                                if (last != null && seen()[address] == null) {
                                    workspace?.change { it.withSeen(address, last) }
                                }
                                if (ownPostsIn(address)) workspace?.change { it.observe(merged) }
                                rollover?.follow(merged)
                                ThreadCounter(newPostsCount(merged, seen()[address] ?: last))
                            }

                            is DomainOutcome.Failure -> {
                                val missing =
                                    counters[address]?.deleted == true || loaded.reason == DomainFailure.NotFound
                                (counters[address] ?: ThreadCounter()).copy(
                                    running = false,
                                    deleted = missing,
                                    error = !missing,
                                )
                            }
                        }
                    update(address) { counter }
                }
            }
    }

    /** Свои посты в треде: свежий ответ сразу попадает в «Ответы», а не ждёт фоновой проверки. */
    private fun ownPostsIn(address: ThreadAddress): Boolean =
        workspace
            ?.state
            ?.value
            ?.posts
            ?.any { it.own && it.post.address.thread == address } == true

    private fun seen(): Map<ThreadAddress, Long> =
        workspace
            ?.state
            ?.value
            ?.marks
            ?.seen
            .orEmpty()

    private fun update(
        address: ThreadAddress,
        transform: (ThreadCounter) -> ThreadCounter,
    ) {
        memory.counters = counters + (address to transform(counters[address] ?: ThreadCounter()))
    }
}

/** Проверка «Тредов» с памятью, которая живёт дольше экрана: её держит [ThreadsWatchViewModel]. */
@Composable
internal fun rememberFavoriteThreadsWatch(
    history: ThreadHistoryRepository?,
    threads: ThreadRepository?,
    workspace: WorkspaceController?,
    owner: ViewModelStoreOwner,
): FavoriteThreadsWatch {
    val holder = viewModel<ThreadsWatchViewModel>(viewModelStoreOwner = owner)
    return remember(holder, history, threads, workspace) {
        FavoriteThreadsWatch(holder.viewModelScope, history, threads, workspace, holder.memory)
    }
}

/**
 * Пока экран открыт: счётчики пересчитываются по сохранённой истории, а по сети треды проверяются не чаще
 * интервала из настроек. Срок считается от последней проверки, а не от захода на экран.
 */
@Composable
internal fun BindFavoriteThreadsWatch(
    watch: FavoriteThreadsWatch,
    addresses: List<ThreadAddress>,
    seen: Map<ThreadAddress, Long>,
    rollover: FavoriteRollover?,
) {
    LaunchedEffect(watch, addresses, seen) { watch.load(addresses) }
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val binding = LocalWorkspace.current
    val settings =
        binding
            ?.appSettings
            ?.appSettings
            ?.collectAsStateWithLifecycle(null)
            ?.value
    val automation = settings?.behavior?.client?.automation
    val context = androidx.compose.ui.platform.LocalContext.current
    LaunchedEffect(watch, addresses, lifecycle, automation, rollover) {
        val interval = automation?.openIntervalSeconds?.toLong()?.times(MILLIS_PER_SECOND) ?: FAVORITES_REFRESH_MS
        lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                delay(watch.untilNextCheck(interval))
                if (automation?.favorites != false &&
                    com.solthariel.pawchan.watch
                        .backgroundNetworkAllowed(context, automation?.wifiOnly == true)
                ) {
                    watch.refresh(addresses, rollover)
                }
                delay(interval)
            }
        }
    }
}

private const val FAVORITES_REFRESH_MS = 30_000L

private const val MILLIS_PER_SECOND = 1000L
