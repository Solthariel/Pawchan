package com.solthariel.pawchan

import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.click
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.dp
import com.solthariel.pawchan.core.ui.AppNoticeHost
import com.solthariel.pawchan.domain.model.PostDocument
import com.solthariel.pawchan.domain.model.PostId
import com.solthariel.pawchan.domain.model.PostLink
import com.solthariel.pawchan.domain.model.PostTextRun
import com.solthariel.pawchan.domain.model.RemoteUrl
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.domain.settings.ThemePreference
import com.solthariel.pawchan.thread.FilePostLookup
import com.solthariel.pawchan.thread.LocalPostLinkAddress
import com.solthariel.pawchan.thread.LocalPostPreview
import com.solthariel.pawchan.thread.PostLinkBindings
import com.solthariel.pawchan.thread.PostLinkResolver
import com.solthariel.pawchan.thread.PostLinkTarget
import com.solthariel.pawchan.thread.PostMenuTransfer
import com.solthariel.pawchan.thread.RichPostText
import com.solthariel.pawchan.thread.RichPostTextUi
import com.solthariel.pawchan.thread.ThreadPostLinkHost
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Rule
import org.junit.Test

class PostLinkMenuRuntimeTest {
    @get:Rule val compose = createComposeRule()

    @Test
    fun holdingReferenceShowsCopyWithoutShareAndWithoutOpeningPreview() {
        val model =
            RichPostTextUi.create(
                PostDocument(listOf(PostTextRun(">>456", link = PostLink.Reference(requireNotNull(PostId.parse(456L)))))),
            )
        var opened = 0
        compose.setContent {
            ThreadTestTheme(ThemePreference.DARK) {
                ThreadTestLinkHost {
                    CompositionLocalProvider(LocalPostLinkAddress provides defaultThreadAddress(123L)) {
                        RichPostText(model, { opened++ })
                    }
                }
            }
        }
        compose.onNodeWithText(">>456").performTouchInput { longClick(center) }
        compose.onNodeWithText("Копировать ссылку").assertExists()
        compose.onNodeWithText("Отправить ссылку").assertDoesNotExist()
        compose.runOnIdle { assertEquals(0, opened) }
        val menu = compose.onNodeWithTag("post-link-menu").fetchSemanticsNode().boundsInRoot
        val row = compose.onNodeWithText("Копировать ссылку").fetchSemanticsNode().boundsInRoot
        compose.runOnIdle {
            assertTrue("Menu must wrap two rows without an empty footer", menu.height <= row.height * 3)
            val padding = with(compose.density) { 16.dp.toPx() }
            assertEquals(menu.width - padding, row.width, 1f)
        }
        compose.onNodeWithText("Копировать ссылку").performTouchInput {
            click(Offset(width - 2f, center.y))
        }
        compose.onNodeWithText("Копировать ссылку").assertDoesNotExist()
    }

    private val thread = defaultThreadAddress(200)
    private val url = "https://2ch.hk/b/res/200.html#205"

    private fun linkModel() =
        RichPostTextUi.create(
            PostDocument(listOf(PostTextRun("ссылка", link = PostLink.External(requireNotNull(RemoteUrl.parse(url)))))),
        )

    private fun resolver(target: PostLinkTarget) =
        object : PostLinkResolver {
            override fun postUrl(
                address: ThreadAddress,
                postId: Long,
            ): String = url

            override fun resolve(
                link: PostLink,
                context: ThreadAddress?,
            ): PostLinkTarget = target
        }

    private fun show(
        bindings: PostLinkBindings,
        previews: MutableList<PostLink.Reference>?,
    ) {
        val router: ((PostLink.Reference) -> Unit)? = previews?.let { list -> { reference -> list += reference } }
        compose.setContent {
            ThreadTestTheme(ThemePreference.DARK) {
                AppNoticeHost {
                    ThreadPostLinkHost(bindings) {
                        CompositionLocalProvider(LocalPostPreview provides router) { RichPostText(linkModel(), {}) }
                    }
                }
            }
        }
        compose.onNodeWithText("ссылка").performTouchInput { longClick(center) }
    }

    private val transfer =
        object : PostMenuTransfer {
            override fun copy(text: String) = Unit
        }

    @Test
    fun openPostInTheMenuShowsThePostOverTheScreenAndDoesNotNavigate() {
        val previews = mutableListOf<PostLink.Reference>()
        var navigated = 0
        val bindings =
            PostLinkBindings(
                resolver(PostLinkTarget(url, thread, postId = 205)),
                transfer,
                onOpenThread = { _, _ -> navigated++ },
            )
        show(bindings, previews)
        compose.onNodeWithText("Открыть пост").performClick()
        compose.runOnIdle {
            assertEquals(listOf(PostLink.Reference(requireNotNull(PostId.parse(205L)), thread)), previews)
            assertEquals(0, navigated)
        }
    }

    @Test
    fun openThreadInTheMenuPreviewsTheOpeningPostToo() {
        val previews = mutableListOf<PostLink.Reference>()
        val bindings = PostLinkBindings(resolver(PostLinkTarget(url, thread)), transfer, onOpenThread = { _, _ -> })
        show(bindings, previews)
        compose.onNodeWithText("Открыть тред").performClick()
        compose.runOnIdle {
            assertEquals(listOf(PostLink.Reference(requireNotNull(PostId.parse(200L)), thread)), previews)
        }
    }

    @Test
    fun withoutAPreviewRouterTheMenuStillNavigates() {
        var navigated: Pair<ThreadAddress, Long?>? = null
        val bindings =
            PostLinkBindings(
                resolver(PostLinkTarget(url, thread, postId = 205)),
                transfer,
                onOpenThread = { address, post -> navigated = address to post },
            )
        show(bindings, previews = null)
        compose.onNodeWithText("Открыть пост").performClick()
        compose.runOnIdle { assertEquals(thread to 205L, navigated) }
    }

    @Test
    fun fileLinkFindsItsPostInTheScreenLayerAndPreviewsIt() {
        val previews = mutableListOf<PostLink.Reference>()
        val bindings =
            PostLinkBindings(
                resolver(PostLinkTarget(url, fileThread = thread)),
                transfer,
                findFilePost = { _, _ -> FilePostLookup.Found(205) },
            )
        show(bindings, previews)
        compose.onNodeWithText("Открыть пост").performClick()
        compose.waitUntil(timeoutMillis = 5_000) { previews.isNotEmpty() }
        compose.runOnIdle {
            assertEquals(listOf(PostLink.Reference(requireNotNull(PostId.parse(205L)), thread)), previews)
        }
    }

    private fun noticeCount() = compose.onAllNodesWithTag(NOTICE, useUnmergedTree = true).fetchSemanticsNodes().size

    private fun noticeTexts() =
        compose
            .onAllNodes(hasAnyAncestor(hasTestTag(NOTICE)) and hasText(HINT), useUnmergedTree = true)
            .fetchSemanticsNodes()
            .map { it.config[SemanticsProperties.Text].joinToString("") }

    private fun allTexts() =
        compose
            .onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.Text), useUnmergedTree = true)
            .fetchSemanticsNodes()
            .map { it.config[SemanticsProperties.Text].joinToString("") }

    @Test
    fun theMenuStaysOpenWhileTheFileIsSearchedAndClosesWithTheResult() {
        val previews = mutableListOf<PostLink.Reference>()
        val answer = CompletableDeferred<FilePostLookup>()
        val bindings =
            PostLinkBindings(
                resolver(PostLinkTarget(url, fileThread = thread)),
                transfer,
                findFilePost = { _, _ -> answer.await() },
            )
        show(bindings, previews)
        compose.onNodeWithText("Открыть пост").performClick()
        // Пока идёт поиск, меню (а с ним и затемнение страницы) на месте, строка недоступна, превью ещё нет.
        compose.onNodeWithTag("post-link-menu").assertExists()
        compose.onNodeWithText("Открыть пост").assertIsNotEnabled()
        compose.runOnIdle { assertEquals(emptyList<PostLink.Reference>(), previews) }
        answer.complete(FilePostLookup.Found(205))
        compose.waitUntil(timeoutMillis = 5_000) { previews.isNotEmpty() }
        compose.waitUntil(timeoutMillis = 5_000) {
            compose.onAllNodesWithTag("post-link-menu").fetchSemanticsNodes().isEmpty()
        }
    }

    @Test
    fun fileLinkWithoutAPostOnlyShowsAHint() {
        val previews = mutableListOf<PostLink.Reference>()
        var navigated = 0
        val bindings =
            PostLinkBindings(
                resolver(PostLinkTarget(url, fileThread = thread)),
                transfer,
                onOpenThread = { _, _ -> navigated++ },
                findFilePost = { _, _ -> FilePostLookup.Missing },
            )
        show(bindings, previews)
        compose.onNodeWithText("Открыть пост").performClick()
        // Поиск идёт в корутине после закрытия меню: плашку ждём, а не читаем сразу после нажатия.
        val appeared = runCatching { compose.waitUntil(timeoutMillis = 5_000) { noticeCount() > 0 } }.isSuccess
        if (!appeared) fail("no notice pill appeared; texts in the tree: ${allTexts()}")
        assertEquals(listOf(HINT), noticeTexts())
        // Окон может быть два, пока закрывается меню; экран — то, что больше.
        val roots = compose.onAllNodes(isRoot()).fetchSemanticsNodes().map { it.boundsInRoot }
        val screen = roots.maxBy { it.width * it.height }
        val pill = compose.onNodeWithText(HINT).fetchSemanticsNode().boundsInRoot
        val horizontal = pill.left >= screen.left && pill.right <= screen.right
        val vertical = pill.top >= screen.top && pill.bottom <= screen.bottom
        assertTrue("the hint must lie on the screen: hint=$pill screen=$screen", horizontal && vertical)
        assertTrue("the hint has no size: $pill", pill.width > 0f && pill.height > 0f)
        compose.runOnIdle {
            assertEquals(emptyList<PostLink.Reference>(), previews)
            assertEquals(0, navigated)
        }
    }
}

private const val HINT = "Пост с этим файлом не найден"
private const val NOTICE = "app-notice"
