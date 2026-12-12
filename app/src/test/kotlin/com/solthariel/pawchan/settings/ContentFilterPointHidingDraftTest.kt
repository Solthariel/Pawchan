package com.solthariel.pawchan.settings

import androidx.compose.runtime.saveable.SaverScope
import com.solthariel.pawchan.domain.filter.ContentFilterConditionSpec
import com.solthariel.pawchan.domain.filter.ContentFilterMode
import com.solthariel.pawchan.domain.filter.ContentFilterRule
import com.solthariel.pawchan.domain.filter.contentFilterRecordValidationError
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ContentFilterPointHidingDraftTest {
    private val base = ContentFilterRule("id", "2ch", condition = ContentFilterConditionSpec(values = listOf("кот")))

    @Test fun switchIsOffByDefaultAndReachesTheRule() {
        val draft = ContentFilterDraft(base)
        assertFalse(draft.rule(base).options.pointHiding)
        draft.pointHiding = true
        assertTrue(draft.rule(base).options.pointHiding)
    }

    @Test fun existingPointRuleOpensWithTheSwitchOn() {
        val point = base.copy(options = base.options.copy(pointHiding = true))
        assertTrue(ContentFilterDraft(point).pointHiding)
    }

    @Test fun switchCountsAsAnEditAndSurvivesRestoringTheScreen() {
        val draft = ContentFilterDraft(base)
        val initial = draft.snapshot()
        draft.pointHiding = true
        assertNotEquals(initial, draft.snapshot())
        val scope =
            object : SaverScope {
                override fun canBeSaved(value: Any): Boolean = true
            }
        val saved = with(ContentFilterDraft.Saver) { checkNotNull(scope.save(draft)) }
        assertTrue(checkNotNull(ContentFilterDraft.Saver.restore(saved)).pointHiding)
    }

    @Test fun allConditionsModeIsRejectedWhilePointHidingIsOn() {
        val draft = ContentFilterDraft(base)
        draft.pointHiding = true
        draft.mode = ContentFilterMode.ALL_TERMS.name
        draft.text = "кот\nпёс"
        assertNotNull(contentFilterRecordValidationError(draft.rule(base)))
        draft.mode = ContentFilterMode.ANY_TERM.name
        assertNull(contentFilterRecordValidationError(draft.rule(base)))
        assertEquals(true, draft.rule(base).options.pointHiding)
    }
}
