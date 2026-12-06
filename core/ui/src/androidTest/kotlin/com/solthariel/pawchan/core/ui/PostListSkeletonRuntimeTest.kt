package com.solthariel.pawchan.core.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

class PostListSkeletonRuntimeTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun fewerPostsMakeAShorterSkeletonAndTheCountIsClamped() {
        compose.setContent {
            MaterialTheme {
                Column {
                    PostListSkeleton(Modifier.fillMaxWidth().testTag("two"), posts = 2)
                    PostListSkeleton(Modifier.fillMaxWidth().testTag("all"), posts = 99)
                    PostListSkeleton(Modifier.fillMaxWidth().testTag("none"), posts = 0)
                }
            }
        }
        val two = heightOf("two")
        val all = heightOf("all")
        val none = heightOf("none")
        assertTrue("two posts are shorter than all of them", two < all)
        assertTrue("zero is raised to one post", none in 1 until two)
    }

    private fun heightOf(tag: String): Int {
        val node = compose.onNodeWithTag(tag).fetchSemanticsNode()
        return node.size.height
    }
}
