package com.solthariel.pawchan

import com.solthariel.pawchan.domain.filter.ContentFilterConditionSpec
import com.solthariel.pawchan.domain.filter.ContentFilterOptions
import com.solthariel.pawchan.domain.filter.ContentFilterRule
import com.solthariel.pawchan.domain.filter.ContentFilterTargets
import com.solthariel.pawchan.domain.model.BoardAddress
import com.solthariel.pawchan.domain.model.BoardId
import com.solthariel.pawchan.domain.model.PostDocument
import com.solthariel.pawchan.domain.model.PostLink
import com.solthariel.pawchan.domain.model.PostTextRun
import com.solthariel.pawchan.domain.model.SiteId
import com.solthariel.pawchan.domain.model.ThreadAddress
import com.solthariel.pawchan.domain.model.ThreadId
import com.solthariel.pawchan.domain.model.WebUrl
import com.solthariel.pawchan.thread.ThreadPostVisibility
import com.solthariel.pawchan.thread.ThreadUiState
import com.solthariel.pawchan.thread.filteredContent
import com.solthariel.pawchan.thread.threadMenuStatistics
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ThreadPointCutTest {
    private val address =
        ThreadAddress(
            BoardAddress(checkNotNull(SiteId.parse("2ch")), checkNotNull(BoardId.parse("b"))),
            checkNotNull(ThreadId.parse(1)),
        )

    private fun rule(targets: ContentFilterTargets = ContentFilterTargets()) =
        ContentFilterRule(
            "point",
            "2ch",
            targets = targets,
            condition = ContentFilterConditionSpec(values = listOf("саша")),
            options = ContentFilterOptions(pointHiding = true),
        )

    private fun content(vararg texts: String) =
        toolsContent(texts.mapIndexed { index, text -> toolsPost(index + 1L, text) }).copy(address = address)

    private fun filtered(
        raw: ThreadUiState.Content,
        rule: ContentFilterRule = rule(),
        revealed: Set<Long> = emptySet(),
    ) = raw.filteredContent(listOf(rule), revealed) as ThreadUiState.Content

    private fun hitsOf(result: ThreadUiState.Content) = result.presentation.contentFilters.hits

    @Test fun matchIsCutFromTheShownTextAndThePostStaysVisible() {
        val raw = content("оп", "шла саша по шоссе")
        val result = filtered(raw)
        val post = result.posts[1]
        assertEquals("шла по шоссе", post.document.plainText)
        assertFalse(post.metadata.hidden)
        assertNull(post.metadata.contentFilterLabel)
        assertEquals("шла саша по шоссе", raw.posts[1].document.plainText)
    }

    @Test fun cutPostIsCountedAsAHitButNotAsHidden() {
        val result = filtered(content("оп", "шла саша по шоссе"))
        val hit = hitsOf(result).single()
        assertEquals("point", hit.ruleId)
        assertEquals(2L, hit.postId)
        assertFalse(hit.originalPost)
        assertEquals(0, result.presentation.filteredComments)
    }

    @Test fun postWithoutTheWordIsUntouched() {
        val raw = content("оп", "шла по шоссе")
        val result = filtered(raw)
        assertEquals(raw.posts[1].document, result.posts[1].document)
        assertTrue(hitsOf(result).isEmpty())
    }

    @Test fun aPostWithNothingLeftStaysVisibleAndIsCountedAsACut() {
        // Точечное правило никогда не скрывает пост: от «саша» не осталось текста, а карточка остаётся в ленте.
        val result = filtered(content("оп", "саша"))
        val post = result.posts[1]
        assertFalse(post.metadata.hidden)
        assertEquals("", post.document.plainText.trim())
        assertNull(post.metadata.contentFilterLabel)
        assertNull(post.metadata.contentFilterId)
        assertEquals(0, result.presentation.filteredComments)
        assertEquals(2L, hitsOf(result).single().postId)
        assertEquals(1, result.presentation.contentFilters.pointCutPosts)
        val filters = result.presentation.contentFilters
        assertTrue(filters.omittedPosts.isEmpty())
    }

    @Test fun revealingAnEmptiedPostShowsTheWholeOriginal() {
        val result = filtered(content("оп", "саша"), revealed = setOf(2L))
        assertFalse(result.posts[1].metadata.hidden)
        assertEquals("саша", result.posts[1].document.plainText)
    }

    @Test fun openingPostIsCutOnlyWhenTheScopeIncludesIt() {
        val raw = content("саша пришёл", "шла саша")
        val all = filtered(raw)
        assertEquals("пришёл", all.posts[0].document.plainText)
        val opOnly = filtered(raw, rule(ContentFilterTargets(threads = true, comments = false)))
        assertEquals("пришёл", opOnly.posts[0].document.plainText)
        assertEquals("шла саша", opOnly.posts[1].document.plainText)
        val commentsOnly = filtered(raw, rule(ContentFilterTargets(threads = false, comments = true)))
        assertEquals("саша пришёл", commentsOnly.posts[0].document.plainText)
        assertEquals("шла", commentsOnly.posts[1].document.plainText)
        assertTrue(hitsOf(commentsOnly).none { it.originalPost })
        assertTrue(hitsOf(all).any { it.originalPost })
    }

    @Test fun manuallyHiddenPostIsNotCutAndFilterSamplesKeepTheOriginalText() {
        val raw = content("оп", "шла саша по шоссе")
        val manual = raw.posts[1]
        val hiddenPost = manual.copy(metadata = manual.metadata.copy(visibility = ThreadPostVisibility(hidden = true)))
        val result = filtered(raw.copy(posts = listOf(raw.posts[0], hiddenPost)))
        assertEquals("шла саша по шоссе", result.posts[1].document.plainText)
        assertEquals("шла саша по шоссе", filtered(raw).presentation.filterSamples[1].text)
    }

    @Test fun aRuleThatOnlyMatchedAProtectedAnswerIsNotCreditedWithACutAnotherRuleMade() {
        val raw = content("оп", "x")
        val document = PostDocument(listOf(PostTextRun("шла саша "), PostTextRun("бот ответил", monkeyBlock = 1)))
        val post = raw.posts[1].copy(document = document)
        val botRule = rule().copy(id = "bot", condition = ContentFilterConditionSpec(values = listOf("бот")))
        val result =
            raw.copy(posts = listOf(raw.posts[0], post)).filteredContent(listOf(botRule, rule()), emptySet())
                as ThreadUiState.Content
        assertEquals("шла бот ответил", result.posts[1].document.plainText)
        assertEquals("point", hitsOf(result).single().ruleId)
    }

    @Test fun aMatchInsideAWebLinkCutsTheWholeLinkAndTheRuleIsCredited() {
        val raw = content("оп", "x")
        val address = checkNotNull(WebUrl.parse("http://a.example/саша/page"))
        val link = PostTextRun(address.value, link = PostLink.Web(address))
        val document = PostDocument(listOf(PostTextRun("шла "), link, PostTextRun(" по шоссе")))
        val post = raw.posts[1].copy(document = document)
        val result = raw.copy(posts = listOf(raw.posts[0], post)).filteredContent(listOf(rule()), emptySet())
        val shown = (result as ThreadUiState.Content).posts[1]
        assertEquals("шла по шоссе", shown.document.plainText)
        assertFalse(shown.metadata.hidden)
        assertEquals("point", hitsOf(result).single().ruleId)
    }

    @Test fun theMenuCountsPostsWithACutSeparatelyFromHiddenPosts() {
        val result = filtered(content("оп", "шла саша по шоссе", "шла саша", "шла по шоссе"))
        assertEquals(2, result.presentation.contentFilters.pointCutPosts)
        val statistics = threadMenuStatistics(result)
        assertEquals("2", statistics.pointCuts)
        assertEquals("0", statistics.hidden)
    }

    @Test fun aPostEmptiedByTheCutIsAPointCutNotAHiddenPost() {
        val result = filtered(content("оп", "саша", "шла саша"))
        val statistics = threadMenuStatistics(result)
        assertEquals("0", statistics.hidden)
        assertEquals("2", statistics.pointCuts)
    }

    @Test fun theOpeningPostCutByTheRuleIsCountedToo() {
        val result = filtered(content("саша пришёл", "шла по шоссе"))
        assertEquals("1", threadMenuStatistics(result).pointCuts)
    }

    @Test fun withoutPointRulesOrMatchesTheCountIsZeroAndTheRowStays() {
        assertEquals("0", threadMenuStatistics(content("оп", "шла по шоссе")).pointCuts)
        assertEquals("0", threadMenuStatistics(filtered(content("оп", "шла по шоссе"))).pointCuts)
    }

    @Test fun revealedAndManuallyHiddenPostsAreNotCountedAsCuts() {
        val raw = content("оп", "шла саша", "и саша")
        val revealed = filtered(raw, revealed = setOf(2L))
        assertEquals("1", threadMenuStatistics(revealed).pointCuts)
        val manual = raw.posts[1].copy(metadata = raw.posts[1].metadata.copy(visibility = ThreadPostVisibility(true)))
        val hidden = filtered(raw.copy(posts = listOf(raw.posts[0], manual, raw.posts[2])))
        assertEquals("1", threadMenuStatistics(hidden).pointCuts)
    }

    @Test fun ruleThatCutsTheSameTextFirstKeepsTheCredit() {
        val raw = content("оп", "шла саша по шоссе")
        val first = rule().copy(id = "first")
        val second = rule().copy(id = "second")
        val result = raw.filteredContent(listOf(first, second), emptySet()) as ThreadUiState.Content
        assertEquals("first", hitsOf(result).single().ruleId)
    }
}
