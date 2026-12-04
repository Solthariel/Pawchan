package com.solthariel.pawchan

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.systemBars
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import com.solthariel.pawchan.core.ui.AppNoticeHost
import com.solthariel.pawchan.core.ui.LocalBottomOverlayInset
import com.solthariel.pawchan.core.ui.LocalNoticeBottomInset
import com.solthariel.pawchan.domain.settings.ThemePreference
import com.solthariel.pawchan.thread.ThreadFreshPosts
import com.solthariel.pawchan.thread.ThreadRefreshNotice
import com.solthariel.pawchan.thread.ThreadRefreshNoticeBar
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test

class ThreadNoticeLevelRuntimeTest {
    @get:Rule val compose = createComposeRule()

    private val level = 86.dp

    @Test fun newPostsNoticeStandsOnTheScreenLevelAndDoesNotCountTheSystemNavigationTwice() {
        val fresh = ThreadFreshPosts()
        fresh.notice.value = ThreadRefreshNotice(newPosts = 1, replies = 0, deleted = 0, firstNew = 1L)
        var fromBottom = 0f
        compose.setContent {
            ThreadTestTheme(ThemePreference.DARK) {
                AppNoticeHost {
                    val density = LocalDensity.current
                    val system = WindowInsets.systemBars.getBottom(density)
                    SideEffect { fromBottom = system + with(density) { level.toPx() } }
                    // Панель экрана выше уровня на высоту системной навигации, как в приложении.
                    CompositionLocalProvider(
                        LocalBottomOverlayInset provides level + 18.dp,
                        LocalNoticeBottomInset provides level,
                    ) {
                        Box(Modifier.fillMaxSize().testTag("screen")) { ThreadRefreshNoticeBar(fresh) {} }
                    }
                }
            }
        }
        val screen = compose.onNodeWithTag("screen").fetchSemanticsNode().boundsInRoot
        val notice = compose.onNodeWithTag("app-notice").fetchSemanticsNode().boundsInRoot
        assertEquals(screen.bottom - fromBottom, notice.bottom, 1f)
    }
}
