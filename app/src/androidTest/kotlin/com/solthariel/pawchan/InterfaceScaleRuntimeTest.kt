package com.solthariel.pawchan

import android.content.Context
import android.content.res.Configuration
import androidx.core.content.edit
import androidx.test.core.app.ApplicationProvider
import com.solthariel.pawchan.core.ui.MAX_INTERFACE_SCALE
import com.solthariel.pawchan.ui.InterfaceScalePreference
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

/** Масштаб меняет плотность контекста активности, а остальные размеры экрана остаются системными. */
class InterfaceScaleRuntimeTest {
    private val context = ApplicationProvider.getApplicationContext<Context>()
    private val store = context.getSharedPreferences(InterfaceScalePreference.STORE, Context.MODE_PRIVATE)

    @After fun clear() = store.edit(commit = true) { clear() }

    private fun choose(percent: Int) = store.edit(commit = true) { putInt(InterfaceScalePreference.KEY, percent) }

    @Test fun theDefaultScaleReturnsTheSameContext() {
        assertSame(context, InterfaceScalePreference.attach(context))
    }

    @Test fun aChosenScaleMultipliesTheDensity() {
        choose(130)
        val scaled = InterfaceScalePreference.attach(context)
        assertEquals(context.resources.displayMetrics.density * 1.3f, scaled.resources.displayMetrics.density, 0.02f)
    }

    @Test fun onlyDensityAndFontChangeEverythingElseStaysTheSystemsOne() {
        choose(130)
        val before = context.resources.configuration
        val after = InterfaceScalePreference.attach(context).resources.configuration
        assertEquals(before.orientation, after.orientation)
        assertEquals(before.screenWidthDp, after.screenWidthDp)
        assertEquals(before.uiMode, after.uiMode)
        assertEquals(before.locales, after.locales)
    }

    @Test fun theFontIsClampedTogetherWithTheScale() {
        choose(MAX_INTERFACE_SCALE)
        val large = context.createConfigurationContext(Configuration().apply { fontScale = 2f })
        val scaled = InterfaceScalePreference.attach(large)
        assertEquals(2f / (MAX_INTERFACE_SCALE / 100f), scaled.resources.configuration.fontScale, 0.01f)
    }

    @Test fun aStoredOddValueFallsBackToTheNearestStep() {
        choose(127)
        assertEquals(125, InterfaceScalePreference.selected(context))
        choose(128)
        assertEquals(130, InterfaceScalePreference.selected(context))
    }

    @Test fun aStoredValueAboveTheRangeFallsBackToTheLargestStep() {
        choose(150)
        assertEquals(MAX_INTERFACE_SCALE, InterfaceScalePreference.selected(context))
    }

    @Test fun aSystemDensityChangeStalesOnlyAScaledActivity() {
        assertEquals(false, InterfaceScalePreference.staleAfterDensityChange(context, 420, 480))
        choose(120)
        assertEquals(true, InterfaceScalePreference.staleAfterDensityChange(context, 420, 480))
        assertEquals(false, InterfaceScalePreference.staleAfterDensityChange(context, 420, 420))
    }
}
