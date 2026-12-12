package com.solthariel.pawchan.watch

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.core.content.getSystemService
import com.solthariel.pawchan.R
import com.solthariel.pawchan.R.string as PlatformStrings

/**
 * Каналы наблюдения. Приложение само ничем не вибрирует, и каналы тоже: у обоих вибрация выключена явно.
 * Новые посты приходят без звука, ответы на свои посты со звуком по умолчанию. Прежние каналы удаляются, а их
 * настройки не переносятся: у них вибрация была не задана и на части телефонов включалась системой.
 */
internal object ThreadWatchChannels {
    const val POSTS = "thread-watch-v2"
    const val REPLIES = "thread-replies-v2"

    val LEGACY = listOf("thread-watch", "thread-replies")

    /** Важность каналов: новые посты тихие, ответы заметные. */
    val IMPORTANCE =
        mapOf(
            POSTS to NotificationManager.IMPORTANCE_LOW,
            REPLIES to NotificationManager.IMPORTANCE_DEFAULT,
        )

    fun create(context: Context) {
        val manager = context.getSystemService<NotificationManager>() ?: return
        LEGACY.filter { manager.getNotificationChannel(it) != null }.forEach(manager::deleteNotificationChannel)
        manager.createNotificationChannel(
            channel(POSTS, context.getString(R.string.watcher_channel_name)).apply {
                description = context.getString(R.string.watcher_channel_description)
            },
        )
        manager.createNotificationChannel(
            channel(REPLIES, context.getString(PlatformStrings.platform_replies_to_your_posts)),
        )
    }

    private fun channel(
        id: String,
        name: String,
    ): NotificationChannel =
        NotificationChannel(id, name, IMPORTANCE.getValue(id)).apply {
            enableVibration(false)
        }
}
