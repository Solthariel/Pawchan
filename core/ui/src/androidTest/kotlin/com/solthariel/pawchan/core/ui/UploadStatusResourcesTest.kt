package com.solthariel.pawchan.core.ui

import android.content.res.Configuration
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class UploadStatusResourcesTest {
    @Test fun progressLabelFormatsPercentInEverySupportedLanguage() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val languages = listOf("ru", "en", "de", "es", "fi", "fr", "it", "ja", "pl", "pt-BR")
        languages.forEach { language ->
            val configuration = Configuration(context.resources.configuration)
            configuration.setLocale(Locale.forLanguageTag(language))
            val resources = context.createConfigurationContext(configuration).resources
            val formatted = resources.getString(R.string.msg_f771223a80, "40")
            assertTrue(language, formatted.contains("40"))
            assertTrue(language, formatted.contains("%"))
            assertTrue(language, !formatted.contains("%%"))
        }
    }
}
