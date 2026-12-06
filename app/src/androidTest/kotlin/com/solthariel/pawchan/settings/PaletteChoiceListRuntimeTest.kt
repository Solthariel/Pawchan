package com.solthariel.pawchan.settings

import android.os.Build
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.isSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import com.solthariel.pawchan.domain.settings.ThemeColors
import com.solthariel.pawchan.domain.settings.ThemePalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class PaletteChoiceListRuntimeTest {
    @get:Rule val compose = createComposeRule()
    private val chosen = mutableListOf<ThemePalette>()
    private val available = availableThemePalettes(Build.VERSION.SDK_INT)

    @Test fun everyAvailablePaletteHasARowAndOnlyTheSavedOneIsSelected() {
        show(ThemePalette.TEAL)
        compose.onAllNodes(isSelectable()).assertCountEquals(available.size)
        compose.onAllNodes(isSelectable() and isSelected()).assertCountEquals(1)
        compose.onAllNodes(isSelectable())[available.indexOf(ThemePalette.TEAL)].assertIsSelected()
    }

    @Test fun tappingARowReportsThatPaletteAndNothingElse() {
        show(ThemePalette.TEAL)
        available.forEachIndexed { index, palette ->
            compose.onAllNodes(isSelectable())[index].performScrollTo().performClick()
            compose.runOnIdle { assertEquals(palette, chosen.last()) }
        }
        compose.runOnIdle { assertEquals(available, chosen) }
    }

    @Test fun anOldPaletteIsShownAsItsCurrentReplacement() {
        show(ThemePalette.ROSE)
        compose.onAllNodes(isSelectable() and isSelected()).assertCountEquals(1)
        compose.onAllNodes(isSelectable())[available.indexOf(ThemePalette.BURGUNDY)].assertIsSelected()
    }

    @Test fun everyPairOfPalettesIsSeparatedByAHorizontalDivider() {
        show(ThemePalette.TEAL)
        val dividers = compose.onAllNodesWithTag(PALETTE_DIVIDER_TAG)
        dividers.assertCountEquals(available.size - 1)
        val firstRow = compose.onAllNodes(isSelectable())[0].fetchSemanticsNode().boundsInRoot
        val secondRow = compose.onAllNodes(isSelectable())[1].fetchSemanticsNode().boundsInRoot
        val firstDivider = dividers[0].fetchSemanticsNode().boundsInRoot
        assertTrue(firstDivider.top >= firstRow.bottom - 1f)
        assertTrue(firstDivider.bottom <= secondRow.top + 1f)
    }

    private fun show(palette: ThemePalette) {
        compose.setContent {
            MaterialTheme {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    PaletteChoiceList(SettingsUiState(themeColors = ThemeColors(palette = palette))) { chosen += it }
                }
            }
        }
    }
}
