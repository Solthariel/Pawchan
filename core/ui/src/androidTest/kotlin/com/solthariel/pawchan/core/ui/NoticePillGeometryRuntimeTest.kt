package com.solthariel.pawchan.core.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

/** Плашка подтверждения стоит на высоте системной «Скопировано в буфер обмена.»: 64dp от низа экрана, 44dp высотой. */
class NoticePillGeometryRuntimeTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun theConfirmationPillStandsSixtyFourDpAboveTheScreenBottom() {
        compose.setContent { Host(overlayInset = 0.dp) }
        compose.waitForIdle()
        assertEquals(64f, bottomGap(), 1f)
    }

    @Test
    fun aTallBarLiftsThePillEightDpAboveIt() {
        compose.setContent { Host(overlayInset = 80.dp) }
        compose.waitForIdle()
        assertEquals(88f, bottomGap(), 1f)
    }

    @Test
    fun theConfirmationPillIsFortyFourDpTallAndEvenOnOneLine() {
        compose.setContent { Host(overlayInset = 0.dp) }
        compose.waitForIdle()
        val bounds = compose.onNodeWithTag("app-notice").getBoundsInRoot()
        assertEquals(44f, bounds.height.value, 1f)
    }

    private fun bottomGap(): Float {
        val root = compose.onRoot().getBoundsInRoot()
        val pill = compose.onNodeWithTag("app-notice").getBoundsInRoot()
        return (root.bottom - pill.bottom).value
    }

    @Composable
    private fun Host(overlayInset: Dp) {
        MaterialTheme {
            CompositionLocalProvider(LocalBottomOverlayInset provides overlayInset) {
                AppNoticeHost {
                    val notify = rememberCompactNotifier()
                    LaunchedEffect(notify) { notify("Скопировано в буфер обмена.") }
                }
            }
        }
    }
}
