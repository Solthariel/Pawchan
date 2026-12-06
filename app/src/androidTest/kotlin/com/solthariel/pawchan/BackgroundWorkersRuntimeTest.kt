package com.solthariel.pawchan

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import androidx.work.testing.TestListenableWorkerBuilder
import com.solthariel.pawchan.watch.SettingsWorkerFactory
import org.junit.Assert.assertEquals
import org.junit.Test

/** Без записи в фабрике WorkManager не сможет создать воркер: конструкторы требуют общие настройки. */
class BackgroundWorkersRuntimeTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val factory = SettingsWorkerFactory((context.applicationContext as PawchanApplication).preferences)

    @Test fun factoryCreatesTheThreadWatchWorker() {
        val worker = TestListenableWorkerBuilder<ThreadWatchWorker>(context).setWorkerFactory(factory).build()
        assertEquals(ThreadWatchWorker::class.java, worker.javaClass)
    }

    @Test fun factoryCreatesTheArchiveMediaWorker() {
        val worker = TestListenableWorkerBuilder<ArchiveMediaWorker>(context).setWorkerFactory(factory).build()
        assertEquals(ArchiveMediaWorker::class.java, worker.javaClass)
    }

    @Test fun factoryCreatesTheMediaDownloadWorker() {
        val worker = TestListenableWorkerBuilder<MediaDownloadWorker>(context).setWorkerFactory(factory).build()
        assertEquals(MediaDownloadWorker::class.java, worker.javaClass)
    }
}
