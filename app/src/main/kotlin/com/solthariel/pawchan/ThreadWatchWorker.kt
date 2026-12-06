package com.solthariel.pawchan

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.solthariel.pawchan.data.database.RoomStorage
import com.solthariel.pawchan.data.network.DvachBoardDetailsApi
import com.solthariel.pawchan.data.network.DvachHttpClient
import com.solthariel.pawchan.data.network.DvachThreadApi
import com.solthariel.pawchan.data.network.proxy.ScopedProxySelector
import com.solthariel.pawchan.data.network.proxy.viaProxyRouter
import com.solthariel.pawchan.domain.proxy.ProxyService
import com.solthariel.pawchan.domain.thread.ThreadCheckPassRepository
import com.solthariel.pawchan.infrastructure.AndroidCookieJar
import com.solthariel.pawchan.infrastructure.CookieRuleStore
import com.solthariel.pawchan.watch.BackgroundCheckSettings
import com.solthariel.pawchan.watch.BackgroundSources
import com.solthariel.pawchan.watch.BackgroundWifiInterceptor
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import java.io.File
import java.io.IOException

internal class ThreadWatchWorker(
    appContext: Context,
    parameters: WorkerParameters,
    private val preferences: com.solthariel.pawchan.data.preferences.DataStoreSettingsRepository,
) : CoroutineWorker(appContext, parameters) {
    override suspend fun doWork(): Result {
        val behavior = preferences.appSettings.first().behavior
        val clientSettings = behavior.client
        val automation = clientSettings.automation
        if (!com.solthariel.pawchan.watch
                .backgroundNetworkAllowed(applicationContext, automation.wifiOnly)
        ) {
            return Result.success()
        }
        val checks = BackgroundCheckSettings(automation, clientSettings.reading.followRollovers)
        return runBackgroundWatch(clientSettings.mirror, checks)
    }

    private suspend fun runBackgroundWatch(
        mirror: String,
        checks: BackgroundCheckSettings,
    ): Result {
        val automation = checks.automation
        val router =
            try {
                workerProxyRoutes(
                    preferences,
                    mirror,
                    setOf(ProxyService.DVACH, ProxyService.FOUR_CHAN),
                )
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (_: IOException) {
                return Result.retry()
            }
        val storage = RoomStorage.create(applicationContext)
        val client = watchClient(mirror, automation.wifiOnly, router)
        val secondary =
            com.solthariel.pawchan.data.network.FourChanReadApi.create(
                if (automation.wifiOnly) BackgroundWifiInterceptor(applicationContext) else null,
                router = router,
            )
        return try {
            val sources =
                BackgroundSources(
                    ThreadCheckPassRepository(watchRepository(client, secondary)),
                    watchBoards(client, secondary),
                    preferences,
                )
            if (com.solthariel.pawchan.watch.runBackgroundChecks(
                    applicationContext,
                    sources,
                    client,
                    storage,
                    checks,
                    preferences.usage,
                )
            ) {
                Result.success()
            } else {
                Result.retry()
            }
        } finally {
            secondary.close()
            storage.close()
            client.dispatcher.executorService.shutdown()
            client.connectionPool.evictAll()
            client.cache?.close()
        }
    }

    private fun watchCookies(mirror: String): AndroidCookieJar {
        val rules = CookieRuleStore.get(applicationContext)
        return AndroidCookieJar(rules = rules::current).apply { selectOrigin(mirror) }
    }

    private fun watchClient(
        mirror: String,
        wifiOnly: Boolean,
        router: ScopedProxySelector,
    ): okhttp3.OkHttpClient =
        DvachHttpClient
            .create(watchCookies(mirror))
            .newBuilder()
            .viaProxyRouter(router)
            .addInterceptor(
                com.solthariel.pawchan.data.network
                    .MirrorRoutingInterceptor(mirror, onRouteHost = router::registerMirror),
            ).apply { if (wifiOnly) addNetworkInterceptor(BackgroundWifiInterceptor(applicationContext)) }
            .build()

    private fun watchRepository(
        client: okhttp3.OkHttpClient,
        secondary: com.solthariel.pawchan.data.network.FourChanReadApi,
    ): com.solthariel.pawchan.domain.thread.ThreadRepository =
        com.solthariel.pawchan.domain.thread.MissingAwareThreadRepository(
            com.solthariel.pawchan.infrastructure.sites.SiteThreadRouter(
                mapOf(
                    requireNotNull(
                        com.solthariel.pawchan.domain.model.SiteId
                            .parse("dvach"),
                    ) to DvachThreadApi.create(client),
                    requireNotNull(
                        com.solthariel.pawchan.domain.model.SiteId
                            .parse("4chan"),
                    ) to secondary,
                ),
            ),
            com.solthariel.pawchan.data.drafts
                .FileThreadDeletionStore(File(applicationContext.filesDir, "missing-threads")),
        )

    /** Сведения о досках для автопереката: те же сайты, что и у тредов. */
    private fun watchBoards(
        client: okhttp3.OkHttpClient,
        secondary: com.solthariel.pawchan.data.network.FourChanReadApi,
    ): com.solthariel.pawchan.domain.boards.BoardDetailsRepository =
        com.solthariel.pawchan.infrastructure.sites.SiteBoardDetailsRouter(
            mapOf(
                requireNotNull(
                    com.solthariel.pawchan.domain.model.SiteId
                        .parse("dvach"),
                ) to DvachBoardDetailsApi.create(client),
                requireNotNull(
                    com.solthariel.pawchan.domain.model.SiteId
                        .parse("4chan"),
                ) to secondary,
            ),
        )
}
