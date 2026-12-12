package com.solthariel.pawchan.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.util.Locale

class UpdateInlineStateTest {
    @Test fun checkDownloadAndInstallAreDistinctStages() {
        val release = UpdatePackage()
        assertEquals(R.string.update_check, UpdateUiState.Idle.inlineLabel())
        assertEquals(R.string.update_check, UpdateUiState.Checking.inlineLabel())
        assertEquals(R.string.update_check, UpdateUiState.UpToDate.inlineLabel())
        assertEquals(R.string.update_download, UpdateUiState.Available(release, null).inlineLabel())
        assertEquals(R.string.update_install, UpdateUiState.Ready(release, "verified.apk").inlineLabel())
        assertEquals(R.string.update_check, UpdateUiState.Error(UpdateError.GENERAL).inlineLabel())
    }

    @Test fun downloadKeepsTheLabelOfTheActionThatIsRunning() {
        assertEquals(R.string.update_download, UpdateUiState.Downloading(UpdatePackage(), 50).inlineLabel())
    }

    @Test fun onlyBusyStatesShowSomethingBesideTheLabel() {
        val release = UpdatePackage()
        assertEquals("…", UpdateUiState.Checking.sideProgress())
        assertEquals("50%", UpdateUiState.Downloading(release, 50).sideProgress(Locale.US))
        assertNull(UpdateUiState.Idle.sideProgress())
        assertNull(UpdateUiState.UpToDate.sideProgress())
        assertNull(UpdateUiState.Available(release, null).sideProgress())
        assertNull(UpdateUiState.Ready(release, "verified.apk").sideProgress())
        assertNull(UpdateUiState.Error(UpdateError.GENERAL).sideProgress())
    }

    @Test fun percentFollowsTheGivenLanguageAndNotTheMachineDefault() {
        val downloading = UpdateUiState.Downloading(UpdatePackage(), 50)
        val spaces = Regex("[\\s\\u00A0\\u202F]")
        listOf(Locale.US, Locale.FRANCE, Locale.GERMANY, Locale.forLanguageTag("ru-RU")).forEach { locale ->
            assertEquals("50%", downloading.sideProgress(locale)?.replace(spaces, ""))
        }
        val before = Locale.getDefault()
        try {
            Locale.setDefault(Locale.forLanguageTag("ru-RU"))
            assertEquals("50%", downloading.sideProgress(Locale.US))
        } finally {
            Locale.setDefault(before)
        }
    }
}
