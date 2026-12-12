package com.solthariel.pawchan.watch

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import com.solthariel.pawchan.ThreadWatchWorker
import com.solthariel.pawchan.domain.settings.AppSettings
import java.util.concurrent.TimeUnit

internal object ThreadWatchScheduler {
    /** Ставит периодическую работу по сохранённым настройкам или снимает её, когда проверять нечего. */
    fun schedule(
        context: Context,
        settings: AppSettings,
    ) {
        val manager = WorkManager.getInstance(context.applicationContext)
        if (!backgroundChecksWanted(settings)) {
            manager.cancelUniqueWork(UNIQUE_WORK_NAME)
            return
        }
        val constraints =
            Constraints
                .Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
        val automation = settings.behavior.client.automation
        val minutes = automation.backgroundMinutes.toLong()
        val request =
            PeriodicWorkRequestBuilder<ThreadWatchWorker>(
                minutes.coerceAtLeast(REPEAT_INTERVAL_MINUTES),
                TimeUnit.MINUTES,
            ).setConstraints(constraints)
                .setBackoffCriteria(
                    BackoffPolicy.EXPONENTIAL,
                    BACKOFF_MINUTES,
                    TimeUnit.MINUTES,
                ).build()
        manager.enqueueUniquePeriodicWork(UNIQUE_WORK_NAME, ExistingPeriodicWorkPolicy.UPDATE, request)
    }
}

private const val REPEAT_INTERVAL_MINUTES = 15L
private const val BACKOFF_MINUTES = 15L
private const val UNIQUE_WORK_NAME = "thread-watch"
