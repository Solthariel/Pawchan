package com.solthariel.pawchan.workspace

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.solthariel.pawchan.domain.model.BoardPost
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.domain.model.ThreadSnapshot
import com.solthariel.pawchan.domain.settings.AutoCloseTabs
import com.solthariel.pawchan.domain.settings.ReadingPreferences
import com.solthariel.pawchan.domain.thread.ThreadHistoryRepository
import com.solthariel.pawchan.domain.workspace.OpenThread
import com.solthariel.pawchan.domain.workspace.WorkspaceRepository
import com.solthariel.pawchan.domain.workspace.WorkspaceState
import com.solthariel.pawchan.domain.workspace.markRead
import com.solthariel.pawchan.domain.workspace.observe
import com.solthariel.pawchan.domain.workspace.storePost
import com.solthariel.pawchan.domain.workspace.visit
import com.solthariel.pawchan.domain.workspace.withReadingPosition
import com.solthariel.pawchan.domain.workspace.withRoutes
import com.solthariel.pawchan.domain.workspace.withTabVisited
import com.solthariel.pawchan.domain.workspace.withoutDeadTabs
import com.solthariel.pawchan.navigation.AppRoute
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException

/** Application-lifecycle owner; persistent mutations are serialized and never replace damaged data. */
@OptIn(ExperimentalCoroutinesApi::class)
internal class WorkspaceController(
    private val scope: CoroutineScope,
    val repository: WorkspaceRepository,
    /** История просмотренных тредов (удалённые посты); null — не сохраняется. */
    val history: ThreadHistoryRepository? = null,
    val statistics: com.solthariel.pawchan.domain.statistics.UsageStatisticsRepository? = null,
    private val replyNotifications: ReplyNotificationSync? = null,
) {
    var readingPreferences =
        ReadingPreferences()
    private val mutex = Mutex()
    private val mutableState = MutableStateFlow(WorkspaceState())
    private val mutableReady = MutableStateFlow(false)
    private val mutableSettled = MutableStateFlow(false)
    private val mutableError = MutableStateFlow<String?>(null)
    val state = mutableState.asStateFlow()
    val pendingReply = MutableStateFlow<PendingPreviewReply?>(null)
    val display =
        state
            .map { Triple(it.posts, it.replies, it.media) }
            .distinctUntilChanged()
            .mapLatest { (posts, replies, media) ->
                withContext(Dispatchers.Default) {
                    prepareWorkspace(WorkspaceState(posts = posts, replies = replies, media = media))
                }
            }.stateIn(scope, SharingStarted.Eagerly, WorkspacePrepared())
    val ready = mutableReady.asStateFlow()

    /** Готов к показу: загружен и один раз за запуск просмотрен на мёртвые вкладки. */
    val shown =
        combine(mutableReady, mutableSettled) { isLoaded, isSettled -> isLoaded && isSettled }
            .stateIn(scope, SharingStarted.Eagerly, false)
    val error = mutableError.asStateFlow()
    val reading = WorkspaceReadingMemory()
    var latestSnapshot: ThreadSnapshot? = null
        private set
    var offlineAddress by mutableStateOf<ThreadAddress?>(null)
    var requestedPost: RequestedThreadPost? = null

    init {
        reload()
    }

    fun recordUsage(
        metric: com.solthariel.pawchan.domain.statistics.UsageMetric,
        amount: Long = 1L,
        identity: String,
    ) {
        scope.launch { statistics?.record(metric, amount, identity) }
    }

    fun reload() {
        scope.launch {
            mutex.withLock {
                try {
                    mutableState.value = repository.load()
                } catch (failure: IOException) {
                    mutableError.value = failure.message
                } finally {
                    mutableReady.value = true
                }
            }
        }
    }

    fun change(transform: (WorkspaceState) -> WorkspaceState) = changeState(null, transform)

    internal fun changeReplies(
        address: ThreadAddress,
        transform: (WorkspaceState) -> WorkspaceState,
    ) = changeState(address, transform)

    private fun changeState(
        address: ThreadAddress?,
        transform: (WorkspaceState) -> WorkspaceState,
    ) {
        scope.launch {
            mutex.withLock {
                try {
                    var before = mutableState.value
                    val update: suspend () -> WorkspaceState = {
                        val after =
                            repository.update { persisted ->
                                before = persisted
                                transform(persisted)
                            }
                        if (address != null) replyNotifications?.reconcile(address, after)
                        after
                    }
                    val after =
                        if (address != null && replyNotifications != null) {
                            replyNotifications.access(update)
                        } else {
                            update()
                        }
                    mutableState.value = after
                    recordWorkspaceChanges(statistics, before, after)
                    mutableError.value = null
                } catch (failure: IOException) {
                    mutableError.value = failure.message
                }
            }
        }
    }

    fun markVisibleReplies(
        address: ThreadAddress,
        ids: Set<Long>,
    ) {
        if (ids.isEmpty()) return
        changeReplies(address) { state ->
            val visible =
                state.replies.filter { it.post.address.thread == address && it.post.address.post.value in ids }
            state.markRead(visible.map { it.post.address }.toSet())
        }
    }

    fun observe(snapshot: ThreadSnapshot) {
        latestSnapshot = snapshot
        reading.remember(snapshot)
        changeReplies(snapshot.address) { state ->
            val old = state.tabs.firstOrNull { it.address == snapshot.address }
            val tab = old?.copy(title = snapshot.subject) ?: OpenThread(snapshot.address, snapshot.subject)
            state
                .observe(snapshot)
                .visit(snapshot)
                .copy(tabs = state.tabs.filterNot { it.address == snapshot.address } + tab)
                .withTabVisited(snapshot.address, System.currentTimeMillis())
        }
    }

    fun storeOwn(post: BoardPost) {
        change {
            it.storePost(post, latestSnapshot?.takeIf { it.address == post.address.thread }?.subject, own = true)
        }
    }

    fun position(
        address: ThreadAddress,
        postId: Long,
        offset: Int,
    ) {
        if (!readingPreferences.resume.rememberPosition) return
        reading.position(address, postId, offset)
        change { it.withReadingPosition(address, postId, offset).withTabVisited(address, System.currentTimeMillis()) }
    }

    /** Один раз за запуск, до показа интерфейса: закрывает вкладки давно подтверждённых мёртвых тредов. */
    suspend fun closeDeadTabs(
        level: AutoCloseTabs,
        favorites: Set<ThreadAddress>?,
        now: Long,
    ) {
        try {
            if (level != AutoCloseTabs.OFF && favorites != null) {
                mutex.withLock {
                    mutableState.value =
                        repository.update { state ->
                            state.withoutDeadTabs(level, favorites + state.currentThreads(), now)
                        }
                }
            }
        } catch (failure: IOException) {
            mutableError.value = failure.message
        } finally {
            mutableSettled.value = true
        }
    }

    fun closeTab(address: ThreadAddress) =
        change { state ->
            val route = AppRoute.thread(address)
            state.copy(tabs = state.tabs.filterNot { it.address == address }).withRoutes(
                last = state.lastRoute.takeUnless { it == route },
                reading = state.readingRoute.takeUnless { it == route },
            )
        }
}

/** Вкладки, на которые указывают последний и читаемый экраны: открытое сейчас и то, что откроется при запуске. */
private fun WorkspaceState.currentThreads(): Set<ThreadAddress> =
    tabs.map { it.address }.filterTo(HashSet()) { address ->
        AppRoute.thread(address).let { route -> route == lastRoute || route == readingRoute }
    }
