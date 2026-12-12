package com.solthariel.pawchan.core.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class PostCollapseTest {
    @Test
    fun onlyUnexpandedOpeningPostUsesTheFixedLineLimit() {
        assertEquals(20, POST_COLLAPSE_LINES)
        assertEquals(POST_COLLAPSE_LINES, postCollapseMaxLines(true, false))
        assertEquals(Int.MAX_VALUE, postCollapseMaxLines(false, false))
        assertEquals(Int.MAX_VALUE, postCollapseMaxLines(true, true))
        assertEquals(Int.MAX_VALUE, postCollapseMaxLines(false, true))
    }
}
