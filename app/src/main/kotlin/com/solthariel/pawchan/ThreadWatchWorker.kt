package com.solthariel.pawchan

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.solthariel.pawchan.data.database.RoomStorage
import com.solthariel.pawchan.data.drafts.FileThreadDeletionStore
import com.solthariel.pawchan.data.network.DvachBoardDetailsApi
import com.solthariel.pawchan.data.network.DvachCatalogApi
import com.solthariel.pawchan.data.network.DvachHttpClient
import com.solthariel.pawchan.data.network.DvachThreadApi
import com.solthariel.pawchan.data.network.proxy.ScopedProxySelector
import com.solthariel.pawchan.data.network.proxy.viaProxyRouter
import com.solthariel.pawchan.data.network.withRevalidatingCache
import com.solthariel.pawchan.domain.model.SiteId
import com.solthariel.pawchan.domain.proxy.ProxyService
import com.solthariel.pawchan.domain.settings.AutoCloseTabs
import com.solthariel.pawchan.domain.thread.MissingAwareThreadRepository
import com.solthariel.pawchan.domain.thread.ThreadCheckPassRepository
import com.solthariel.pawchan.domain.thread.ThreadDeletionStore
import com.solthariel.pawchan.infrastructure.AndroidCookieJar
import com.solthariel.pawchan.infrastructure.CookieRuleStore
import com.solthariel.pawchan.infrastructure.sites.SiteCatalogRouter
import com.solthariel.pawchan.watch.BackgroundCheckSettings
import com.solthariel.pawchan.watch.BackgroundSources
import com.solthariel.pawchan.watch.BackgroundWifiInterceptor
import com.solthariel.pawchan.watch.DeadTabSources
import com.solthariel.pawchan.watch.backgroundChecksWanted
import com.solthariel.pawchan.watch.backgroundNetworkAllowed
import com.solthariel.pawchan.workspace.NoBoardDirectory
import com.solthariel.pawchan.workspace.asBoardListing
import com.solthariel.pawchan.workspace.asThreadProbe
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.first
import okhttp3.Cache
import java.io.File
import java.io.IOException

internal class ThreadWatchWorker(
    appContext: Context,
    parameters: WorkerParameters,
    private val preferences: com.solthariel.pawchan.data.preferences.DataStoreSettingsRepository,
) : CoroutineWorker(appContext, parameters) {
    override suspend fun doWork(): Result {
        val settings = preferences.appSettings.first()
        val clientSettings = settings.behavior.client
        val automation = clientSettings.automation
        // Работа могла стартовать до того, как её сняли: без включённых проверок ничего не создаём и не качаем.
        if (!backgroundChecksWanted(settings) || !backgroundNetworkAllowed(applicationContext, automation.wifiOnly)) {
            return Result.success()
        }
        val checks =
            BackgroundCheckSettings(
                automation,
                clientSettings.reading.followRollovers,
                clientSettings.reading.resume.autoCloseTabs,
            )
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
        val threadCache = Cache(File(applicationContext.cacheDir, THREAD_CACHE_DIRECTORY), THREAD_CACHE_BYTES)
        val secondary =
            com.solthariel.pawchan.data.network.FourChanReadApi.create(
                if (automation.wifiOnly) BackgroundWifiInterceptor(applicationContext) else null,
                router = router,
                diskCache = threadCache,
            )
        return try {
            val deleted = FileThreadDeletionStore(File(applicationContext.filesDir, "missing-threads"))
            val threads = watchRepository(client.withRevalidatingCache(threadCache), secondary, deleted)
            val sources =
                BackgroundSources(
                    ThreadCheckPassRepository(threads),
                    watchBoards(client, secondary),
                    preferences,
                    deadTabSources(checks, threads, client, secondary, deleted),
                )
            com.solthariel.pawchan.watch.runBackgroundChecks(
                applicationContext,
                sources,
                client,
                storage,
                checks,
                preferences.usage,
            )
            // Неудачный проход не повторяется с нарастающей паузой: следующий придёт через выбранный интервал.
            Result.success()
        } finally {
            closeQuietly(threadCache)
            secondary.close()
            storage.close()
            client.dispatcher.executorService.shutdown()
            client.connectionPool.evictAll()
            client.cache?.close()
        }
    }

    private fun closeQuietly(cache: Cache) {
        try {
            cache.close()
        } catch (_: IOException) {
            // Кэш лишь ускоряет проверку: незакрытый журнал будет восстановлен при следующем открытии.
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
        deleted: ThreadDeletionStore,
    ): MissingAwareThreadRepository =
        MissingAwareThreadRepository(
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
            deleted,
        )

    /** Каталоги досок и прямая проверка тредов для автозакрытия вкладок; null, пока оно выключено. */
    private fun deadTabSources(
        checks: BackgroundCheckSettings,
        threads: MissingAwareThreadRepository,
        client: okhttp3.OkHttpClient,
        secondary: com.solthariel.pawchan.data.network.FourChanReadApi,
        deleted: ThreadDeletionStore,
    ): DeadTabSources? {
        if (checks.autoCloseTabs == AutoCloseTabs.OFF) return null
        val dvach = requireNotNull(SiteId.parse("dvach"))
        val fourChan = requireNotNull(SiteId.parse("4chan"))
        val catalogs =
            SiteCatalogRouter(mapOf(dvach to DvachCatalogApi.create(client, NoBoardDirectory), fourChan to secondary))
        return DeadTabSources(catalogs.asBoardListing(), threads.asThreadProbe(), deleted)
    }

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

private const val THREAD_CACHE_DIRECTORY = "background-threads"
private const val THREAD_CACHE_BYTES = 48L * 1024L * 1024L
