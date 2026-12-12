package com.solthariel.pawchan

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.text.AnnotatedString
import com.solthariel.pawchan.domain.model.PostDocument
import com.solthariel.pawchan.domain.settings.ThemePreference
import com.solthariel.pawchan.thread.HiddenPostCard
import com.solthariel.pawchan.thread.RichPostTextUi
import com.solthariel.pawchan.thread.ThreadPostDisplay
import com.solthariel.pawchan.thread.ThreadPostMetadataUi
import com.solthariel.pawchan.thread.ThreadPostUi
import com.solthariel.pawchan.thread.ThreadPostVisibility
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class HiddenPostCardUiTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun postHiddenByFilterLooksLikeAManuallyHiddenPostWithoutRuleLabelOrButton() {
        val filtered = ThreadPostVisibility(true, contentFilterLabel = "Спам-фильтр", contentFilterId = "rule-1")
        val byFilter = post(7, filtered)
        val manual = post(8, ThreadPostVisibility(true))
        compose.setContent {
            ThreadTestTheme(ThemePreference.DARK) {
                Column {
                    HiddenPostCard(byFilter, {}, {})
                    HiddenPostCard(manual, {}, {})
                }
            }
        }
        compose.onAllNodesWithText("Скрытый пост #7").assertCountEquals(1)
        compose.onAllNodesWithText("Скрытый пост #8").assertCountEquals(1)
        compose.onAllNodesWithText("Нажмите, чтобы показать", substring = true).assertCountEquals(0)
        compose.onAllNodesWithText("Спам-фильтр", substring = true).assertCountEquals(0)
        compose.onAllNodesWithText("Правило").assertCountEquals(0)
    }

    @Test
    fun tapShowsThePostAndLongPressOpensItsMenu() {
        var shown = 0
        var menu = 0
        compose.setContent {
            ThreadTestTheme(ThemePreference.DARK) {
                HiddenPostCard(post(9, ThreadPostVisibility(true)), { shown++ }, { menu++ })
            }
        }
        compose.onNodeWithText("Скрытый пост #9").performClick()
        compose.onNodeWithText("Скрытый пост #9").performTouchInput { longClick() }
        compose.runOnIdle {
            assertEquals(1, shown)
            assertEquals(1, menu)
        }
    }

    private fun post(
        id: Long,
        visibility: ThreadPostVisibility,
    ): ThreadPostUi {
        val document = PostDocument.plain("Текст поста")
        return ThreadPostUi(
            id,
            document,
            RichPostTextUi.create(document),
            ThreadPostMetadataUi(
                null,
                null,
                false,
                ThreadPostDisplay(index = id.toInt(), header = AnnotatedString("#$id")),
                visibility = visibility,
            ),
            emptyList(),
        )
    }
}
