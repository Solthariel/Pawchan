package com.solthariel.pawchan.workspace

import android.app.Application
import android.content.Context
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.solthariel.pawchan.archive.ArchiveController
import com.solthariel.pawchan.archive.ArchiveUpdatePreference
import com.solthariel.pawchan.archive.copiesDue
import com.solthariel.pawchan.domain.settings.AppSettingsRepository
import com.solthariel.pawchan.domain.settings.AutomationPreferences
import com.solthariel.pawchan.domain.thread.ThreadCheckPassRepository
import com.solthariel.pawchan.domain.thread.ThreadRepository
import com.solthariel.pawchan.domain.watch.ThreadWatchSubscription
import com.solthariel.pawchan.watch.ThreadWatchNotifier
import com.solthariel.pawchan.watch.liveCheckDelayMillis
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

private data class ForegroundSettings(
    val automation: AutomationPreferences?,
    val savedCopies: Boolean?,
)

internal class ReplyMonitorViewModel(
    application: Application,
    private val repository: ThreadRepository?,
    private val workspace: WorkspaceController,
    private val settings: AppSettingsRepository? = null,
    private val archives: ArchiveController? = null,
) : AndroidViewModel(application) {
    private var job: Job? = null

    fun setActive(active: Boolean) {
        if (!active) {
            job?.cancel()
            job = null
        } else if (job?.isActive != true) {
            job =
                viewModelScope.launch {
                    // Смена настроек перезапускает цикл сразу, а не после долгой паузы.
                    foregroundSettings().collectLatest { current ->
                        current.savedCopies?.let { archives?.updatesEnabled = it }
                        checkWhileOpen(current.automation)
                    }
                }
        }
    }

    /** Всё, от чего зависит открытый цикл: смена любого пункта запускает проход заново, а не через долгую паузу. */
    private fun foregroundSettings(): Flow<ForegroundSettings> =
        settings
            ?.appSettings
            ?.map { ForegroundSettings(it.behavior.client.automation, it.behavior.updateSavedCopies) }
            ?.distinctUntilChanged() ?: flowOf(ForegroundSettings(null, null))

    /** Одна проверка ответов и копий за проход; пауза между проходами задаётся в настройках. */
    private suspend fun checkWhileOpen(automation: AutomationPreferences?) {
        while (true) {
            val allowed =
                com.solthariel.pawchan.watch
                    .backgroundNetworkAllowed(getApplication(), automation?.wifiOnly == true)
            if (allowed) {
                // Один проход: тред, который нужен и ответам, и копиям, скачивается один раз.
                val pass = repository?.let(::ThreadCheckPassRepository)
                if (pass != null && automation?.replies != false) {
                    checkReplies(pass, automation?.notifications?.replies == true)
                }
                synchronizeCopiesWhenDue(pass, automation?.background?.copiesMinutes ?: 0)
            }
            workspace.reload()
            delay(liveCheckDelayMillis(automation))
        }
    }

    /** Копии обновляются не чаще своего интервала; срок общий с фоновой проверкой и идёт от успешного обновления. */
    private suspend fun synchronizeCopiesWhenDue(
        pass: ThreadRepository?,
        everyMinutes: Int,
    ) {
        val app = getApplication<Application>()
        val now = System.currentTimeMillis()
        val due = copiesDue(now, ArchiveUpdatePreference.lastChecked(app), everyMinutes)
        if (due && archives?.synchronize(pass) == true) ArchiveUpdatePreference.markChecked(app, now)
    }

    private suspend fun checkReplies(
        source: ThreadRepository,
        notify: Boolean,
    ) {
        val notifier = ThreadWatchNotifier(getApplication(), replies = true)
        checkWorkspaceReplies(
            workspace.repository,
            source,
            workspace.statistics,
            ReplyNotificationSync(getApplication()),
        ) { address, count ->
            if (notify) {
                notifier.onNewPosts(
                    ThreadWatchSubscription(address, null, null, 0L),
                    count,
                )
            }
        }
    }

    companion object {
        fun factory(
            context: Context,
            binding: WorkspaceBinding,
        ): ViewModelProvider.Factory =
            viewModelFactory {
                initializer {
                    ReplyMonitorViewModel(
                        context.applicationContext as Application,
                        binding.loaders.threadRepository,
                        binding.controller,
                        binding.appSettings,
                        binding.archives,
                    )
                }
            }
    }
}
