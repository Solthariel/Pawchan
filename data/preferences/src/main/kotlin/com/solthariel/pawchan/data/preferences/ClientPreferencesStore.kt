package com.solthariel.pawchan.data.preferences

import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.solthariel.pawchan.domain.settings.AttachmentDefaults
import com.solthariel.pawchan.domain.settings.AutoCloseTabs
import com.solthariel.pawchan.domain.settings.ClientPreferences
import com.solthariel.pawchan.domain.settings.ComposerField
import com.solthariel.pawchan.domain.settings.ComposerPreferences
import com.solthariel.pawchan.domain.settings.DEFAULT_FORUM_HOST
import com.solthariel.pawchan.domain.settings.ImageEncodingDefaults
import com.solthariel.pawchan.domain.settings.ImagePreferences
import com.solthariel.pawchan.domain.settings.ImagePreload
import com.solthariel.pawchan.domain.settings.MediaPreferences
import com.solthariel.pawchan.domain.settings.ReadingPreferences
import com.solthariel.pawchan.domain.settings.ReadingResumePreferences
import com.solthariel.pawchan.domain.settings.ReencodeFormat
import com.solthariel.pawchan.domain.settings.UploadNameMode
import com.solthariel.pawchan.domain.settings.UploadNaming
import com.solthariel.pawchan.domain.settings.VideoAutoplayPreferences
import com.solthariel.pawchan.domain.settings.VideoCompletion
import com.solthariel.pawchan.domain.settings.VideoPlaybackSpeed

internal fun Preferences.readClientPreferences(): ClientPreferences =
    ClientPreferences(
        connection =
            com.solthariel.pawchan.domain.settings.ForumConnectionPreferences(
                preferredHost =
                    this[MIRROR]?.takeIf {
                        com.solthariel.pawchan.domain.settings
                            .validMirrorHost(it)
                    } ?: DEFAULT_FORUM_HOST,
                automaticFallback = this[AUTO_MIRROR] ?: false,
            ),
        automation = readAutomation(),
        downloads = readDownloads(),
        storage = readStorage(),
        composer =
            ComposerPreferences(
                hiddenFields =
                    (this[HIDDEN_FIELDS].orEmpty())
                        .mapNotNull { name ->
                            ComposerField.entries.firstOrNull { it.name == name }
                        }.toSet(),
                attachments = readAttachmentDefaults(),
                defaultSage = this[DEFAULT_SAGE] ?: false,
                capitalizeSentences = this[CAPITALIZE_SENTENCES] ?: false,
            ),
        media = readMediaPreferences(),
        reading =
            ReadingPreferences(
                navigation = readNavigation(),
                typography = readTypography(),
                resume =
                    ReadingResumePreferences(
                        restoreLastScreen = this[RESTORE_SCREEN] ?: true,
                        rememberPosition = this[READING_POSITION] ?: true,
                        autoCloseTabs = readAutoCloseTabs(),
                    ),
                followRollovers = this[FOLLOW_ROLLOVERS_V2] ?: false,
                rolloverThreads = this[ROLLOVER_THREADS].orEmpty(),
                disabledRolloverThreads = this[DISABLED_ROLLOVER_THREADS].orEmpty(),
                keepOldRolloverFavorite = this[KEEP_ROLLOVER_FAVORITE] ?: false,
            ),
    )

private fun Preferences.readMediaPreferences(): MediaPreferences =
    MediaPreferences(
        autoplay =
            VideoAutoplayPreferences(
                onOpen = this[PLAY_ON_OPEN] ?: true,
                afterScroll = this[PLAY_AFTER_SCROLL] ?: true,
            ),
        syncThreadPosition = this[SYNC_THREAD] ?: false,
        completion =
            VideoCompletion.entries.firstOrNull { it.name == this[COMPLETION] } ?: VideoCompletion.STOP,
        clearCacheOnExit = this[CLEAR_ON_EXIT] ?: false,
        preloadVideo = videoPreloadOf(this[PRELOAD_VIDEO_MODE], this[PRELOAD_VIDEO]),
        images =
            ImagePreferences(
                preload = ImagePreload.entries.firstOrNull { it.name == this[PRELOAD_IMAGES] } ?: ImagePreload.ALWAYS,
                animateOpening = this[ANIMATE_IMAGE_OPENING] ?: true,
            ),
        startSpeed =
            VideoPlaybackSpeed.entries.firstOrNull { it.name == this[VIDEO_START_SPEED] }
                ?: VideoPlaybackSpeed.NORMAL,
    )

private fun Preferences.readAttachmentDefaults(): AttachmentDefaults =
    AttachmentDefaults(
        uniqueHash = this[UNIQUE_HASH] ?: false,
        removeMetadata = this[REMOVE_METADATA] ?: false,
        spoiler = this[SPOILER] ?: false,
        naming =
            UploadNaming(
                mode = UploadNameMode.entries.firstOrNull { it.name == this[NAME_MODE] } ?: UploadNameMode.ORIGINAL,
                customBase = this[CUSTOM_NAME] ?: "image",
            ),
        reencoding =
            ImageEncodingDefaults(
                format = ReencodeFormat.entries.firstOrNull { it.name == this[REENCODE] } ?: ReencodeFormat.ORIGINAL,
                quality = (this[QUALITY] ?: DEFAULT_IMAGE_QUALITY).coerceIn(1, MAX_IMAGE_QUALITY),
                divisor = (this[DIVISOR] ?: 1).takeIf { it in IMAGE_DIVISORS } ?: 1,
            ),
    )

internal fun MutablePreferences.writeClientPreferences(value: ClientPreferences) {
    this[AUTO_MIRROR] = value.connection.automaticFallback
    writeNavigation(value.reading.navigation)
    writeTypography(value.reading.typography)
    this[MIRROR] = value.mirror.takeIf {
        com.solthariel.pawchan.domain.settings
            .validMirrorHost(it)
    } ?: DEFAULT_FORUM_HOST
    this[HIDDEN_FIELDS] =
        value.composer.hiddenFields
            .map { it.name }
            .toSet()
    this[DEFAULT_SAGE] = value.composer.defaultSage
    this[CAPITALIZE_SENTENCES] = value.composer.capitalizeSentences
    writeAttachmentDefaults(value.composer.attachments)
    writeAutomation(value.automation)
    writeDownloads(value.downloads)
    writeStorage(value.storage)
    this[PRELOAD_IMAGES] = value.media.images.preload.name
    this[PLAY_AFTER_SCROLL] = value.media.autoplay.afterScroll
    this[SYNC_THREAD] = value.media.syncThreadPosition
    this[COMPLETION] = value.media.completion.name
    this[CLEAR_ON_EXIT] = value.media.clearCacheOnExit
    writeVideoPreload(value.media.preloadVideo)
    this[PLAY_ON_OPEN] = value.media.autoplay.onOpen
    this[ANIMATE_IMAGE_OPENING] = value.media.images.animateOpening
    this[VIDEO_START_SPEED] = value.media.startSpeed.name
    this[RESTORE_SCREEN] = value.reading.resume.restoreLastScreen
    this[READING_POSITION] = value.reading.resume.rememberPosition
    this[FOLLOW_ROLLOVERS] = value.reading.followRollovers
    this[FOLLOW_ROLLOVERS_V2] = value.reading.followRollovers
    this[ROLLOVER_THREADS] = value.reading.rolloverThreads
    this[DISABLED_ROLLOVER_THREADS] = value.reading.disabledRolloverThreads
    this[KEEP_ROLLOVER_FAVORITE] = value.reading.keepOldRolloverFavorite
    this[AUTO_CLOSE_TABS] = value.reading.resume.autoCloseTabs.name
}

private fun MutablePreferences.writeAttachmentDefaults(value: AttachmentDefaults) {
    this[UNIQUE_HASH] = value.uniqueHash
    this[REMOVE_METADATA] = value.removeMetadata
    this[SPOILER] = value.spoiler
    this[NAME_MODE] = value.naming.mode.name
    this[CUSTOM_NAME] = value.naming.customBase
    this[REENCODE] = value.reencoding.format.name
    this[QUALITY] = value.reencoding.quality.coerceIn(1, MAX_IMAGE_QUALITY)
    this[DIVISOR] = value.reencoding.divisor.takeIf { it in IMAGE_DIVISORS } ?: 1
}

private val AUTO_MIRROR = booleanPreferencesKey("forum_auto_mirror")
private val DEFAULT_SAGE = booleanPreferencesKey("composer_default_sage")
private val CAPITALIZE_SENTENCES = booleanPreferencesKey("composer_capitalize_sentences")
private val FOLLOW_ROLLOVERS = booleanPreferencesKey("reading_follow_rollovers")
private val FOLLOW_ROLLOVERS_V2 = booleanPreferencesKey("reading_follow_rollovers_v2")
private val ROLLOVER_THREADS = stringSetPreferencesKey("reading_rollover_threads_v2")
private val DISABLED_ROLLOVER_THREADS = stringSetPreferencesKey("reading_rollover_disabled_v2")
private val KEEP_ROLLOVER_FAVORITE = booleanPreferencesKey("reading_rollover_keep_old_v2")
private val AUTO_CLOSE_TABS = stringPreferencesKey("reading_auto_close_tabs")
private val HIDDEN_FIELDS = stringSetPreferencesKey("composer_hidden_fields")
private val UNIQUE_HASH = booleanPreferencesKey("attachment_unique_hash")
private val REMOVE_METADATA = booleanPreferencesKey("attachment_remove_metadata")
private val SPOILER = booleanPreferencesKey("attachment_spoiler")
private val NAME_MODE = stringPreferencesKey("attachment_name_mode")
private val CUSTOM_NAME = stringPreferencesKey("attachment_custom_name")
private val REENCODE = stringPreferencesKey("attachment_reencode")
private val QUALITY = intPreferencesKey("attachment_quality")
private val DIVISOR = intPreferencesKey("attachment_divisor")
private val PLAY_AFTER_SCROLL = booleanPreferencesKey("media_play_after_scroll")
private val SYNC_THREAD = booleanPreferencesKey("media_sync_thread")
private val COMPLETION = stringPreferencesKey("media_video_completion")
private val CLEAR_ON_EXIT = booleanPreferencesKey("media_clear_cache_on_exit")
private val PRELOAD_VIDEO = booleanPreferencesKey("media_preload_video")
private val PRELOAD_VIDEO_MODE = stringPreferencesKey("media_preload_video_mode")
private val PRELOAD_IMAGES = stringPreferencesKey("media_preload_images")
private val PLAY_ON_OPEN = booleanPreferencesKey("media_play_on_open")
private val ANIMATE_IMAGE_OPENING = booleanPreferencesKey("media_animate_image_opening")
private val VIDEO_START_SPEED = stringPreferencesKey("media_video_start_speed")
private val RESTORE_SCREEN = booleanPreferencesKey("reading_restore_screen")
private val READING_POSITION = booleanPreferencesKey("reading_position")

private const val DEFAULT_IMAGE_QUALITY = 100
private const val MAX_IMAGE_QUALITY = 100
private const val QUARTER_DIVISOR = 4
private const val EIGHTH_DIVISOR = 8
private val IMAGE_DIVISORS = listOf(1, 2, QUARTER_DIVISOR, EIGHTH_DIVISOR)

private val MIRROR = stringPreferencesKey("forum_mirror")

private fun Preferences.readAutoCloseTabs(): AutoCloseTabs =
    AutoCloseTabs.entries.firstOrNull { it.name == this[AUTO_CLOSE_TABS] } ?: AutoCloseTabs.OFF

/** Выбор «выкл / Wi-Fi / любая сеть»; старый переключатель читается как «любая сеть» или «выкл». */
internal fun videoPreloadOf(
    mode: String?,
    legacy: Boolean?,
): ImagePreload =
    ImagePreload.entries.firstOrNull { it.name == mode }
        ?: if (legacy == true) ImagePreload.ALWAYS else ImagePreload.NEVER

/** Старый ключ тоже пишется: после отката на прошлую версию «вкл» остаётся «вкл». */
private fun MutablePreferences.writeVideoPreload(value: ImagePreload) {
    this[PRELOAD_VIDEO_MODE] = value.name
    this[PRELOAD_VIDEO] = value != ImagePreload.NEVER
}
