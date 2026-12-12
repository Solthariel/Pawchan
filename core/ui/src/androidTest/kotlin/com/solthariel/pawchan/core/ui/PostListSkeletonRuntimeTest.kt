package com.solthariel.pawchan.core.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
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
                Column(Modifier.verticalScroll(rememberScrollState())) {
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

    @Test
    fun previewTileAndDividerMatchTheRealThread() {
        compose.setContent { MaterialTheme { PostListSkeleton(Modifier.width(400.dp), posts = 2) } }
        val density = compose.density
        val tile = compose.onAllNodesWithTag(SKELETON_IMAGE_TAG).onFirst().fetchSemanticsNode()
        val expected = with(density) { ((400.dp - 16.dp - 18.dp) / 4).toPx() }
        assertEquals(expected, tile.size.width.toFloat(), 1.5f)
        val line = compose.onAllNodesWithTag("post-list-divider").onFirst().fetchSemanticsNode()
        assertEquals(with(density) { 8.dp.toPx() }, line.positionInRoot.x, 1.5f)
        assertEquals(with(density) { 384.dp.toPx() }, line.size.width.toFloat(), 1.5f)
    }

    private fun heightOf(tag: String): Int {
        val node = compose.onNodeWithTag(tag).fetchSemanticsNode()
        return node.size.height
    }
}
