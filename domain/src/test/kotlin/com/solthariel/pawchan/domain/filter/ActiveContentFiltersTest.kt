package com.solthariel.pawchan.domain.filter

import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ActiveContentFiltersTest {
    private val permanent = builderRule()

    private fun expiring(atMillis: Long): ContentFilterRule =
        permanent.copy(id = "temporary", options = ContentFilterOptions(expiresAtMillis = atMillis))

    @Test fun ruleAppliesOnlyBeforeItsExpiration() {
        val rule = expiring(EXPIRES_AT)
        assertTrue(rule.appliesTo(builderBoard, EXPIRES_AT - 1))
        assertFalse(rule.appliesTo(builderBoard, EXPIRES_AT))
        assertTrue(permanent.appliesTo(builderBoard, Long.MAX_VALUE))
    }

    @Test fun expiredDisabledAndRetiredRulesAreNotActive() =
        runTest {
            val later = expiring(System.currentTimeMillis() + FAR_MILLIS)
            val rules =
                listOf(
                    permanent,
                    later,
                    expiring(0L),
                    permanent.copy(id = "disabled", enabled = false),
                    builderRule(ContentFilterMode.REGEX),
                )
            assertEquals(listOf(permanent, later), flowOf(rules).activeContentFilters().first())
        }

    @Test fun newRulesListReplacesTheWaitForTheOldOne() =
        runTest {
            val later = expiring(System.currentTimeMillis() + FAR_MILLIS)
            val states = flowOf(listOf(later), listOf(permanent)).activeContentFilters().toList()
            assertEquals(listOf(listOf(later), listOf(permanent)), states)
        }

    private companion object {
        const val EXPIRES_AT = 1_000L
        const val FAR_MILLIS = 3_600_000L
    }
}
