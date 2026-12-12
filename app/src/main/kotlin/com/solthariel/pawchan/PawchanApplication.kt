package com.solthariel.pawchan

import android.app.Application
import android.content.Context
import androidx.work.Configuration
import com.solthariel.pawchan.backup.BackupRecovery
import com.solthariel.pawchan.data.preferences.DataStoreSettingsRepository
import com.solthariel.pawchan.diagnostics.CrashReports
import com.solthariel.pawchan.ffmpeg.deleteOrphanedVideoTemps
import com.solthariel.pawchan.locale.PawchanLocales
import com.solthariel.pawchan.media.video.MediaLocaleHost
import com.solthariel.pawchan.watch.SettingsWorkerFactory
import com.solthariel.pawchan.watch.ThreadWatchNotifier
import com.solthariel.pawchan.watch.ThreadWatchScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

class PawchanApplication :
    Application(),
    Configuration.Provider,
    MediaLocaleHost,
    com.solthariel.pawchan.media.video.MediaVideoHost {
    override val mediaVideoRuntime =
        com.solthariel.pawchan.media.video
            .MediaVideoRuntime()
    private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    internal val crashReports by lazy { CrashReports(this) }
    internal val backupRecovery by lazy {
        BackupRecovery(this, preferences, applicationScope) {
            downloadPermissions.start()
            ThreadWatchNotifier.createChannel(this)
            applicationScope.launch {
                ThreadWatchScheduler.schedule(this@PawchanApplication, preferences.appSettings.first())
            }
        }
    }
    internal val downloadPermissions by lazy {
        com.solthariel.pawchan.infrastructure.media
            .DownloadDirectoryPermissions(this, preferences, applicationScope)
    }
    internal val copyDirectoryStore by lazy {
        com.solthariel.pawchan.copyfiles
            .CopyDirectoryStore(contentResolver, downloadPermissions::useDirectory)
    }
    internal val zipRegistry by lazy {
        com.solthariel.pawchan.copyfiles
            .ZipRegistry(this, applicationScope)
    }
    internal val downloadStopMonitor by lazy {
        com.solthariel.pawchan.downloads
            .DownloadStopMonitor(this, downloadHistory, applicationScope)
    }
    internal val autoAttach by lazy {
        com.solthariel.pawchan.autoattach
            .AutoAttachService(this)
    }
    internal val downloadHistory by lazy {
        com.solthariel.pawchan.downloads
            .DownloadHistoryStore(this)
    }
    val preferences by lazy {
        DataStoreSettingsRepository
            .create(this)
    }
    override val workManagerConfiguration: Configuration
        get() =
            Configuration
                .Builder()
                .setWorkerFactory(
                    SettingsWorkerFactory(preferences),
                ).build()

    override fun onTerminate() {
        applicationScope.cancel()
        mediaVideoRuntime.close()
        super.onTerminate()
    }

    override fun localizedMediaContext(base: Context): Context = PawchanLocales.attach(base)

    override fun attachBaseContext(base: Context) = super.attachBaseContext(localizedMediaContext(base))

    override fun onCreate() {
        val startedAt = System.currentTimeMillis()
        super.onCreate()
        crashReports.install()
        backupRecovery.start()
        // Файлы загрузок видео, оставшиеся от убитого процесса: плееров ещё нет, значит, они ничьи. Граница берётся
        // здесь, а не в корутине: пока рабочий поток дойдёт до дела, уже открытое видео успеет создать свой файл.
        applicationScope.launch { deleteOrphanedVideoTemps(cacheDir, startedAt) }
        // Записи системы о прошлых запусках (нативные падения, зависания) становятся отчётами уже после запуска.
        applicationScope.launch { crashReports.collectExits() }
    }
}
