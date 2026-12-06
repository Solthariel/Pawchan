package com.solthariel.pawchan

import android.content.res.Configuration
import androidx.test.platform.app.InstrumentationRegistry
import com.solthariel.pawchan.settings.settingsLabel
import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

/** «15 минут» и «30 секунд» в выборе интервалов склоняются правилами языка, русский остаётся прежним. */
class SettingsCountedLabelRuntimeTest {
    private fun label(
        text: String,
        locale: Locale,
    ): String {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val configuration = Configuration(context.resources.configuration).apply { setLocale(locale) }
        return context.createConfigurationContext(configuration).resources.settingsLabel(text)
    }

    @Test fun russianKeepsTheOriginalText() {
        assertEquals("15 минут", label("15 минут", Locale.forLanguageTag("ru")))
        assertEquals("30 секунд", label("30 секунд", Locale.forLanguageTag("ru")))
    }

    @Test fun englishUsesSingularAndPlural() {
        assertEquals("1 minute", label("1 минут", Locale.ENGLISH))
        assertEquals("15 minutes", label("15 минут", Locale.ENGLISH))
        assertEquals("30 seconds", label("30 секунд", Locale.ENGLISH))
    }

    @Test fun polishUsesItsFourForms() {
        assertEquals("1 minuta", label("1 минут", Locale.forLanguageTag("pl")))
        assertEquals("2 minuty", label("2 минут", Locale.forLanguageTag("pl")))
        assertEquals("5 minut", label("5 минут", Locale.forLanguageTag("pl")))
    }

    @Test fun textWithoutAKnownUnitIsReturnedUnchanged() {
        assertEquals("15 часов", label("15 часов", Locale.ENGLISH))
    }
}
