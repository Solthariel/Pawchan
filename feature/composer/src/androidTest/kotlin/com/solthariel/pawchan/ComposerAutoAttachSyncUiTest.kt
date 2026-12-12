package com.solthariel.pawchan

import android.net.Uri
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.test.junit4.v2.createComposeRule
import com.solthariel.pawchan.composer.ComposerAttachment
import com.solthariel.pawchan.composer.ComposerAutoAttach
import com.solthariel.pawchan.composer.ComposerAutoAttachEffect
import com.solthariel.pawchan.composer.ComposerDraftActivity
import com.solthariel.pawchan.composer.ComposerDraftState
import com.solthariel.pawchan.composer.LocalComposerAutoAttach
import com.solthariel.pawchan.domain.posting.ReplyAttachment
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * Служба автоприкрепления узнаёт, что файл убрали, только из имён файлов, которые ей сообщает форма. Эти тесты
 * держат форму честной: «Удалить все», корзина на картинке и замена файла дают службе актуальный набор имён.
 */
class ComposerAutoAttachSyncUiTest {
    @get:Rule val compose = createComposeRule()

    private class Recorder : ComposerAutoAttach {
        val reports = mutableListOf<Set<String>>()

        override suspend fun next(): Uri? = null

        override fun attached(names: Set<String>) {
            reports += names
        }
    }

    private fun file(name: String) = ComposerAttachment(ReplyAttachment(name, "image/png", ByteArray(4)))

    private fun draft(vararg names: String) = ComposerDraftState(attachments = names.map(::file))

    private fun show(
        recorder: Recorder,
        state: MutableState<ComposerDraftState>,
    ) {
        compose.setContent {
            CompositionLocalProvider(LocalComposerAutoAttach provides recorder) {
                ComposerAutoAttachEffect(state.value, null, true) {}
            }
        }
    }

    /** «Удалить все» через кнопку формы оставляет черновик без файлов: служба получает пустой набор. */
    @Test
    fun clearingEverythingReportsAnEmptySet() {
        val recorder = Recorder()
        val state = mutableStateOf(draft("a.png"))
        show(recorder, state)
        compose.waitUntil(5_000L) { recorder.reports.isNotEmpty() }
        compose.runOnIdle { state.value = draft() }
        compose.waitUntil(5_000L) { recorder.reports.lastOrNull() == emptySet<String>() }
        assertEquals(setOf("a.png"), recorder.reports.first())
    }

    /** Корзина на одной из двух картинок: служба видит, что осталась только вторая. */
    @Test
    fun removingOneOfTwoFilesReportsTheOtherOne() {
        val recorder = Recorder()
        val state = mutableStateOf(draft("a.png", "b.png"))
        show(recorder, state)
        compose.waitUntil(5_000L) { recorder.reports.isNotEmpty() }
        compose.runOnIdle { state.value = draft("b.png") }
        compose.waitUntil(5_000L) { recorder.reports.lastOrNull() == setOf("b.png") }
        assertTrue(recorder.reports.none { it.isEmpty() })
    }

    /** Пока файлы читаются, набор не сообщается: недогруженный черновик не должен «снять» предложение. */
    @Test
    fun nothingIsReportedWhileFilesAreStillLoading() {
        val recorder = Recorder()
        val loading = draft().withImportId(7L, ComposerDraftActivity.LOADING_FILES)
        show(recorder, mutableStateOf(loading))
        compose.waitForIdle()
        assertTrue(recorder.reports.isEmpty())
    }
}
