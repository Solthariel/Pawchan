package com.solthariel.pawchan.data.preferences

import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import com.solthariel.pawchan.domain.settings.AttachmentDefaults
import com.solthariel.pawchan.domain.settings.ClientPreferences
import com.solthariel.pawchan.domain.settings.ComposerField
import com.solthariel.pawchan.domain.settings.ComposerPreferences
import com.solthariel.pawchan.domain.settings.ImageEncodingDefaults
import com.solthariel.pawchan.domain.settings.ImagePreferences
import com.solthariel.pawchan.domain.settings.ImagePreload
import com.solthariel.pawchan.domain.settings.MediaPreferences
import com.solthariel.pawchan.domain.settings.NavigationPreferences
import com.solthariel.pawchan.domain.settings.ReadingPreferences
import com.solthariel.pawchan.domain.settings.ReadingResumePreferences
import com.solthariel.pawchan.domain.settings.ReencodeFormat
import com.solthariel.pawchan.domain.settings.UploadNameMode
import com.solthariel.pawchan.domain.settings.UploadNaming
import com.solthariel.pawchan.domain.settings.VideoAutoplayPreferences
import com.solthariel.pawchan.domain.settings.VideoCompletion
import com.solthariel.pawchan.domain.settings.VideoPlaybackSpeed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class ClientPreferencesStoreTest {
    @Test
    fun oldInstallKeepsCompatibleDefaults() {
        val restored = emptyPreferences().readClientPreferences()
        assertEquals(ClientPreferences(), restored)
        assertFalse(restored.connection.automaticFallback)
    }

    @Test
    fun missingOrBrokenMirrorFallsBackToTheDefaultDomainAndASavedOneIsKept() {
        assertEquals("2ch.org", emptyPreferences().readClientPreferences().mirror)
        val broken = mutablePreferencesOf(stringPreferencesKey("forum_mirror") to "https://2ch.su/b")
        assertEquals("2ch.org", broken.readClientPreferences().mirror)
        val saved = mutablePreferencesOf(stringPreferencesKey("forum_mirror") to "2ch.su")
        assertEquals("2ch.su", saved.readClientPreferences().mirror)
    }

    @Test
    fun allNewOptionsRoundTripTogether() {
        val expected =
            ClientPreferences(
                composer =
                    ComposerPreferences(
                        hiddenFields = setOf(ComposerField.EMAIL, ComposerField.SUBJECT),
                        defaultSage = true,
                        capitalizeSentences = true,
                        attachments =
                            AttachmentDefaults(
                                uniqueHash = true,
                                removeMetadata = true,
                                spoiler = true,
                                naming = UploadNaming(UploadNameMode.CUSTOM, "кот"),
                                reencoding = ImageEncodingDefaults(ReencodeFormat.PNG, 72, 4),
                            ),
                    ),
                media =
                    MediaPreferences(
                        autoplay = VideoAutoplayPreferences(onOpen = false, afterScroll = false),
                        syncThreadPosition = true,
                        completion = VideoCompletion.REPEAT,
                        clearCacheOnExit = true,
                        preloadVideo = ImagePreload.WIFI,
                        images = ImagePreferences(animateOpening = false),
                        startSpeed = VideoPlaybackSpeed.ONE_THREE_QUARTERS,
                    ),
                reading =
                    ReadingPreferences(
                        resume = ReadingResumePreferences(false, false),
                        navigation = NavigationPreferences(35, 60, forumSwipe = false),
                        followRollovers = true,
                        rolloverThreads = setOf("dvach/sp/3363278", "4chan/g/123"),
                        disabledRolloverThreads = setOf("4chan/g/123"),
                        keepOldRolloverFavorite = true,
                    ),
                connection =
                    com.solthariel.pawchan.domain.settings
                        .ForumConnectionPreferences("2ch.org", automaticFallback = true),
            )
        val stored = mutablePreferencesOf()
        stored.writeClientPreferences(expected)
        assertEquals(expected, stored.readClientPreferences())
    }

    @Test
    fun storedAutomaticFallbackFalseStaysDisabled() {
        val stored = mutablePreferencesOf(booleanPreferencesKey("forum_auto_mirror") to false)
        assertEquals(false, stored.readClientPreferences().connection.automaticFallback)
    }

    @Test
    fun unknownVideoSpeedFallsBackToNormal() {
        val saved = mutablePreferencesOf(stringPreferencesKey("media_video_start_speed") to "FUTURE")
        assertEquals(VideoPlaybackSpeed.NORMAL, saved.readClientPreferences().media.startSpeed)
    }

    @Test
    fun oldGlobalSettingDoesNotEnableNewRollover() {
        val old = mutablePreferencesOf(booleanPreferencesKey("reading_follow_rollovers") to true)
        assertEquals(false, old.readClientPreferences().reading.followRollovers)
        assertEquals(emptySet<String>(), old.readClientPreferences().reading.rolloverThreads)
    }

    @Test
    fun malformedNumbersAreClampedAndUnknownEnumsDoNotCrash() {
        val stored =
            mutablePreferencesOf(
                intPreferencesKey("attachment_quality") to -5,
                intPreferencesKey("attachment_divisor") to 3,
                stringPreferencesKey("attachment_reencode") to "FUTURE_FORMAT",
                stringPreferencesKey("attachment_name_mode") to "FUTURE_NAME",
                stringSetPreferencesKey("composer_hidden_fields") to setOf("EMAIL", "FUTURE_FIELD"),
            )
        val restored = stored.readClientPreferences()
        assertEquals(1, restored.composer.attachments.reencoding.quality)
        assertEquals(1, restored.composer.attachments.reencoding.divisor)
        assertEquals(ReencodeFormat.ORIGINAL, restored.composer.attachments.reencoding.format)
        assertEquals(UploadNameMode.ORIGINAL, restored.composer.attachments.naming.mode)
        assertEquals(setOf(ComposerField.EMAIL), restored.composer.hiddenFields)
    }

    @Test
    fun writingOneSettingDoesNotEraseUnrelatedPreferences() {
        val key = stringPreferencesKey("unrelated")
        val stored = mutablePreferencesOf(key to "keep")
        stored.writeClientPreferences(ClientPreferences())
        assertEquals("keep", stored[key])
    }
}
