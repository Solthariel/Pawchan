package com.solthariel.pawchan

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.solthariel.pawchan.library.SelectionSlot
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class SelectionSlotUiTest {
    @get:Rule val compose = createComposeRule()

    @Composable
    private fun SlotRow(
        tag: String,
        selected: Boolean?,
    ) {
        Row(Modifier.width(300.dp)) {
            Text("значение", Modifier.weight(1f).testTag(tag))
            SelectionSlot(selected)
        }
    }

    /** Выбранная и невыбранная строка кончаются на одной вертикали: галочка не сдвигает текст. */
    @Test
    fun theValueStaysPutWhenARowGetsSelected() {
        compose.setContent {
            MaterialTheme {
                SlotRow("picked", true)
                SlotRow("plain", false)
            }
        }
        val picked = compose.onNodeWithTag("picked").fetchSemanticsNode().boundsInRoot
        val plain = compose.onNodeWithTag("plain").fetchSemanticsNode().boundsInRoot
        assertEquals(plain.right, picked.right, 0.5f)
    }

    /** Вне режима выбора колонки нет совсем, а в режиме выбора она ровно 48 dp. */
    @Test
    fun theSlotExistsOnlyWhileSelecting() {
        compose.setContent {
            MaterialTheme {
                SlotRow("normal", null)
                SlotRow("picking", false)
            }
        }
        val normal = compose.onNodeWithTag("normal").fetchSemanticsNode().boundsInRoot
        val picking = compose.onNodeWithTag("picking").fetchSemanticsNode().boundsInRoot
        val slot = with(compose.density) { 48.dp.toPx() }
        assertEquals(slot, normal.right - picking.right, 0.5f)
    }
}
