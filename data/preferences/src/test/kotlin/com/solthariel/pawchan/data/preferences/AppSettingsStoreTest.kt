package com.solthariel.pawchan.data.preferences

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.mutablePreferencesOf
import com.solthariel.pawchan.domain.filter.ContentFilterConditionSpec
import com.solthariel.pawchan.domain.filter.ContentFilterRule
import com.solthariel.pawchan.domain.model.DomainOutcome
import com.solthariel.pawchan.domain.settings.AppBehavior
import com.solthariel.pawchan.domain.settings.AppSettings
import com.solthariel.pawchan.domain.settings.AutohidePreferences
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class AppSettingsStoreTest {
    @get:Rule val temporary = TemporaryFolder()

    @Test
    fun olderFileWithOnlyAThreadPreferenceStillShowsHiddenPostRows() {
        val old = mutablePreferencesOf(booleanPreferencesKey("app_show_hidden_threads") to false)
        val behavior = old.toAppSettings().behavior
        assertEquals(false, behavior.showHiddenThreads)
        assertEquals(true, behavior.showHiddenPosts)
        assertEquals(false, behavior.hideSagePosts)
    }

    @Test
    fun theRemovedCollapseKeyIsErasedOnTheNextWrite() {
        val old = mutablePreferencesOf(intPreferencesKey("app_collapse_lines") to 25)
        assertEquals(true, old.contains(LEGACY_COLLAPSE_LINES))
        old.write(old.toAppSettings())
        assertEquals(false, old.contains(LEGACY_COLLAPSE_LINES))
    }

    @Test
    fun defaultsUntilChangedAndChangesSurviveReopening() =
        runBlocking {
            val file = File(temporary.root, "settings.preferences_pb")
            val firstJob = SupervisorJob()
            val first =
                AppSettingsStore(
                    PreferenceDataStoreFactory.create(scope = CoroutineScope(firstJob + Dispatchers.IO)) { file },
                )
            assertEquals(AppSettings(), first.appSettings.first())
            val outcome =
                first.updateAppSettings { it.copy(textSize = 99) }
            assertEquals(DomainOutcome.Success(Unit), outcome)
            firstJob.cancelAndJoin()
            val nextJob = SupervisorJob()
            try {
                val restored =
                    AppSettingsStore(
                        PreferenceDataStoreFactory.create(scope = CoroutineScope(nextJob + Dispatchers.IO)) { file },
                    ).appSettings.first()
                assertEquals(AppSettings.MAX_TEXT_SIZE, restored.textSize)
                // Размер текста ограничен допустимым диапазоном.
                assertEquals(AppSettings.MAX_TEXT_SIZE, restored.textSize)
            } finally {
                nextJob.cancelAndJoin()
            }
        }

    @Test
    fun contentRulesAndOtherBehaviorSurviveReopening() =
        runBlocking {
            val file = File(temporary.root, "filters.preferences_pb")
            val rules =
                listOf(
                    ContentFilterRule("rule", "dvach", condition = ContentFilterConditionSpec(values = listOf("OP"))),
                )
            val expected =
                AppSettings(
                    hideStickers = true,
                    hideMonkeyReplies = true,
                    behavior =
                        AppBehavior(
                            postCountEnabled = false,
                            videoStartMuted = true,
                            updateSavedCopies = false,
                            showHiddenThreads = true,
                            showHiddenPosts = false,
                            autohide = AutohidePreferences(hideSagePosts = true),
                            client =
                                com.solthariel.pawchan.domain.settings.ClientPreferences(
                                    media =
                                        com.solthariel.pawchan.domain.settings.MediaPreferences(
                                            autoplay =
                                                com.solthariel.pawchan.domain.settings.VideoAutoplayPreferences(
                                                    afterScroll = false,
                                                ),
                                            syncThreadPosition = true,
                                            clearCacheOnExit = true,
                                        ),
                                ),
                        ),
                ).withContentFilters(rules)
            val firstJob = SupervisorJob()
            try {
                val first =
                    AppSettingsStore(
                        PreferenceDataStoreFactory.create(scope = CoroutineScope(firstJob + Dispatchers.IO)) { file },
                    )
                assertEquals(DomainOutcome.Success(Unit), first.updateAppSettings { expected })
            } finally {
                firstJob.cancelAndJoin()
            }
            val nextJob = SupervisorJob()
            try {
                val restored =
                    AppSettingsStore(
                        PreferenceDataStoreFactory.create(scope = CoroutineScope(nextJob + Dispatchers.IO)) { file },
                    ).appSettings.first()
                assertEquals(expected, restored)
                assertEquals(rules, restored.contentFilters)
            } finally {
                nextJob.cancelAndJoin()
            }
        }
}
