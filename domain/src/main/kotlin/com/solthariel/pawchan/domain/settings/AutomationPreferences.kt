package com.solthariel.pawchan.domain.settings

/** Background intervals obey Android's minimum periodic work interval. */
data class AutomationPreferences(
    val openThread: Boolean = false,
    val openIntervalSeconds: Int = 30,
    val favorites: Boolean = true,
    val replies: Boolean = true,
    val background: BackgroundPreferences = BackgroundPreferences(),
    val notifications: NotificationPreferences = NotificationPreferences(),
) {
    val backgroundMinutes: Int get() = background.minutes
    val wifiOnly: Boolean get() = background.wifiOnly

    companion object {
        const val DEFAULT_OPEN_SECONDS = 30
        const val MIN_BACKGROUND_MINUTES = 15
        const val DEFAULT_LIVE_MINUTES = 5
        private const val SECONDS_15 = 15
        private const val SECONDS_60 = 60
        private const val SECONDS_120 = 120
        private const val MINUTES_30 = 30
        private const val MINUTES_60 = 60
        private const val MINUTES_180 = 180
        private const val MINUTES_360 = 360
        private const val MINUTES_1440 = 1440

        /** Копии обновляются с каждой проверкой (0), раз в час, раз в 6 часов или раз в сутки. */
        const val COPIES_EVERY_CHECK = 0
        val OPEN_INTERVALS = listOf(SECONDS_15, DEFAULT_OPEN_SECONDS, SECONDS_60, SECONDS_120)
        val BACKGROUND_INTERVALS = listOf(MIN_BACKGROUND_MINUTES, MINUTES_30, MINUTES_60, MINUTES_180)
        val LIVE_INTERVALS = listOf(DEFAULT_LIVE_MINUTES, MIN_BACKGROUND_MINUTES, MINUTES_30, MINUTES_60)
        val COPIES_INTERVALS = listOf(COPIES_EVERY_CHECK, MINUTES_60, MINUTES_360, MINUTES_1440)
    }
}

/**
 * Что приложение проверяет само. [enabled] выключает периодическую фоновую работу целиком, [minutes] и [wifiOnly]
 * относятся к ней; [liveMinutes] задаёт паузу между проверками ответов и копий, пока приложение открыто.
 * [copiesMinutes] отдельно реже обновляет копии: 0 значит с каждой проверкой, как раньше.
 */
data class BackgroundPreferences(
    val enabled: Boolean = true,
    val minutes: Int = AutomationPreferences.MIN_BACKGROUND_MINUTES,
    val wifiOnly: Boolean = false,
    val liveMinutes: Int = AutomationPreferences.DEFAULT_LIVE_MINUTES,
    val copiesMinutes: Int = AutomationPreferences.COPIES_EVERY_CHECK,
)

data class NotificationPreferences(
    val replies: Boolean = true,
    val posts: Boolean = true,
)

enum class ImagePreload { NEVER, WIFI, ALWAYS }

enum class DownloadNaming { ORIGINAL, DETAILED }

data class DownloadPreferences(
    val treeUri: String? = null,
    val naming: DownloadNaming = DownloadNaming.ORIGINAL,
)

data class StoragePreferences(
    val cacheMb: Int = DEFAULT_MB,
) {
    companion object {
        const val MIN_MB = 100
        const val DEFAULT_MB = 5_000
        const val MAX_MB = 10_000
    }
}
