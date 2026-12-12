package com.solthariel.pawchan.domain.settings

/** Defaults for new interactions; existing drafts retain their per-file choices. */
data class ClientPreferences(
    val composer: ComposerPreferences = ComposerPreferences(),
    val media: MediaPreferences = MediaPreferences(),
    val reading: ReadingPreferences = ReadingPreferences(),
    val automation: AutomationPreferences = AutomationPreferences(),
    val downloads: DownloadPreferences = DownloadPreferences(),
    val storage: StoragePreferences = StoragePreferences(),
    val connection: ForumConnectionPreferences = ForumConnectionPreferences(),
) {
    val mirror: String get() = connection.preferredHost
}

/** Домен 2ch, с которого начинает новая установка; уже сохранённый домен при обновлении не меняется. */
const val DEFAULT_FORUM_HOST = "2ch.org"

data class ForumConnectionPreferences(
    val preferredHost: String = DEFAULT_FORUM_HOST,
    val automaticFallback: Boolean = false,
)

enum class ComposerField { NAME, EMAIL, SUBJECT, TAG }

enum class UploadNameMode { ORIGINAL, REMOVE, RANDOM, CUSTOM }

enum class ReencodeFormat { ORIGINAL, JPEG, PNG }

data class ComposerPreferences(
    val hiddenFields: Set<ComposerField> = emptySet(),
    val attachments: AttachmentDefaults = AttachmentDefaults(),
    val defaultSage: Boolean = false,
    /** Клавиатура начинает предложения с заглавной; по умолчанию выключено, как раньше. */
    val capitalizeSentences: Boolean = false,
)

data class AttachmentDefaults(
    val uniqueHash: Boolean = false,
    val removeMetadata: Boolean = false,
    val spoiler: Boolean = false,
    val naming: UploadNaming = UploadNaming(),
    val reencoding: ImageEncodingDefaults = ImageEncodingDefaults(),
)

data class UploadNaming(
    val mode: UploadNameMode = UploadNameMode.ORIGINAL,
    val customBase: String = "image",
)

data class ImageEncodingDefaults(
    val format: ReencodeFormat = ReencodeFormat.ORIGINAL,
    val quality: Int = 100,
    val divisor: Int = 1,
)

enum class VideoCompletion { STOP, REPEAT }

/** Playback speeds are stored by stable enum name and sent to the player in thousandths. */
enum class VideoPlaybackSpeed(
    val label: String,
) {
    NORMAL("1x"),
    ONE_QUARTER("1.25x"),
    FAST("1.5x"),
    ONE_THREE_QUARTERS("1.75x"),
    DOUBLE("2x"),
    QUARTER("0.25x"),
    SLOW("0.5x"),
    THREE_QUARTERS("0.75x"),
    ;

    val milli: Int get() = (label.removeSuffix("x").toFloat() * MILLI_PER_SPEED).toInt()

    fun next(): VideoPlaybackSpeed = entries[(ordinal + 1) % entries.size]
}

private const val MILLI_PER_SPEED = 1000f

data class ImagePreferences(
    val preload: ImagePreload = ImagePreload.ALWAYS,
    val animateOpening: Boolean = true,
)

data class ReadingResumePreferences(
    val restoreLastScreen: Boolean = true,
    val rememberPosition: Boolean = true,
    /** Какие вкладки мёртвых тредов закрываются сами; по умолчанию ничего. */
    val autoCloseTabs: AutoCloseTabs = AutoCloseTabs.OFF,
)

data class VideoAutoplayPreferences(
    val onOpen: Boolean = true,
    val afterScroll: Boolean = true,
)

data class MediaPreferences(
    val autoplay: VideoAutoplayPreferences = VideoAutoplayPreferences(),
    val syncThreadPosition: Boolean = false,
    val completion: VideoCompletion = VideoCompletion.STOP,
    val clearCacheOnExit: Boolean = false,
    val preloadVideo: ImagePreload = ImagePreload.NEVER,
    val images: ImagePreferences = ImagePreferences(),
    val startSpeed: VideoPlaybackSpeed = VideoPlaybackSpeed.NORMAL,
)

data class ReadingPreferences(
    val resume: ReadingResumePreferences = ReadingResumePreferences(),
    val navigation: NavigationPreferences = NavigationPreferences(),
    val typography: TypographyPreferences = TypographyPreferences(),
    /** Избранный тред сам сменяется новым, когда в нём объявляют перекат. */
    val followRollovers: Boolean = false,
    val rolloverThreads: Set<String> = emptySet(),
    val disabledRolloverThreads: Set<String> = emptySet(),
    val keepOldRolloverFavorite: Boolean = false,
)

/** Уровни вложены: каждый следующий закрывает всё, что закрывал предыдущий. */
enum class AutoCloseTabs { OFF, DELETED, ARCHIVED, CLOSED }
