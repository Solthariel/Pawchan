package com.solthariel.pawchan

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.content.getSystemService
import androidx.test.core.app.ApplicationProvider
import com.solthariel.pawchan.watch.ThreadWatchChannels
import com.solthariel.pawchan.watch.ThreadWatchNotifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

/** Каналы уведомлений без вибрации: прежние удалены, у новых вибрация выключена явно. */
class ThreadWatchChannelsRuntimeTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val manager = checkNotNull(context.getSystemService<NotificationManager>())

    @Test fun legacyChannelsAreRemovedAndNewOnesAreQuiet() {
        ThreadWatchChannels.LEGACY.forEach { id ->
            manager.createNotificationChannel(NotificationChannel(id, id, NotificationManager.IMPORTANCE_DEFAULT))
        }
        ThreadWatchNotifier.createChannel(context)
        ThreadWatchChannels.LEGACY.forEach { assertNull(it, manager.getNotificationChannel(it)) }
        ThreadWatchChannels.IMPORTANCE.forEach { (id, importance) ->
            val channel = manager.getNotificationChannel(id)
            assertNotNull(id, channel)
            assertEquals(id, importance, channel.importance)
            assertFalse(id, channel.shouldVibrate())
        }
    }
}
