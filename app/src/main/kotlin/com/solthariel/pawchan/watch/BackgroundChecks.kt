package com.solthariel.pawchan.watch

import android.content.Context
import com.solthariel.pawchan.data.database.RoomStorage
import com.solthariel.pawchan.data.drafts.FileWorkspaceRepository
import com.solthariel.pawchan.domain.boards.BoardDetailsRepository
import com.solthariel.pawchan.domain.settings.AutoCloseTabs
import com.solthariel.pawchan.domain.settings.AutomationPreferences
import com.solthariel.pawchan.domain.thread.ThreadRepository
import com.solthariel.pawchan.domain.watch.CheckWatchedThread
import com.solthariel.pawchan.domain.watch.ThreadWatchSubscription
import com.solthariel.pawchan.workspace.ReplyNotificationSync
import com.solthariel.pawchan.workspace.checkWorkspaceReplies
import com.solthariel.pawchan.workspace.favoriteAddresses
import okhttp3.OkHttpClient
import java.io.File

internal suspend fun runBackgroundChecks(
    context: Context,
    sources: BackgroundSources,
    client: OkHttpClient,
    storage: RoomStorage,
    checks: BackgroundCheckSettings,
    statistics: com.solthariel.pawchan.domain.statistics.UsageStatisticsRepository,
): Boolean {
    val automation = checks.automation
    val repository = sources.threads
    val runner =
        ThreadWatchBackgroundRunner(
            storage.watches,
            CheckWatchedThread(repository),
            if (automation.notifications.posts) ThreadWatchNotifier(context) else ThreadWatchEventSink { _, _ -> },
        )
    val archives =
        com.solthariel.pawchan.archive
            .checkWorkspaceArchives(context, repository, client, automation.background.copiesMinutes)
    val notifier = ThreadWatchNotifier(context, replies = true)
    val replies =
        !automation.replies ||
            checkWorkspaceReplies(
                FileWorkspaceRepository(File(context.filesDir, "workspace")),
                repository,
                statistics,
                ReplyNotificationSync(context),
            ) { address, count ->
                if (automation.notifications.replies) {
                    notifier.onNewPosts(ThreadWatchSubscription(address, null, null, 0L), count)
                }
            }
    // Бамп-лимит берётся у доски, как и при открытых «Тредах»: иначе в фоне перекат засчитался бы раньше.
    val rollover =
        if (checks.followRollovers) {
            FavoriteRollover(storage.library, repository, bumpLimit = { board ->
                sources.boards.bumpLimit(board)
            }, settings = sources.settings)
        } else {
            null
        }
    val favorites = !automation.favorites || refreshBackgroundFavorites(context, storage.library, repository, rollover)
    val watched = !automation.favorites || runner.run() == BackgroundWatchRunResult.SUCCESS
    val deadTabs =
        sources.deadTabs?.let { found ->
            runDeadTabScan(context, found, System.currentTimeMillis()) { storage.library.favoriteAddresses() }
        }
    return archives && replies && favorites && watched && deadTabs != false
}

/** Что проверять в фоне: автоматика и автоперекат избранного. */
internal data class BackgroundCheckSettings(
    val automation: AutomationPreferences,
    val followRollovers: Boolean = false,
    val autoCloseTabs: AutoCloseTabs = AutoCloseTabs.OFF,
)

/** Сеть фоновой проверки: треды и сведения о досках (бамп-лимит для автопереката). */
internal data class BackgroundSources(
    val threads: ThreadRepository,
    val boards: BoardDetailsRepository,
    val settings: com.solthariel.pawchan.domain.settings.AppSettingsRepository,
    val deadTabs: DeadTabSources? = null,
)
