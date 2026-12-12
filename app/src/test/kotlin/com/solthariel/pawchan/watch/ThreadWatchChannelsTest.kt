package com.solthariel.pawchan.watch

import android.app.NotificationManager
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Test

class ThreadWatchChannelsTest {
    @Test
    fun newChannelsDoNotReuseTheLegacyIds() {
        assertFalse(ThreadWatchChannels.POSTS in ThreadWatchChannels.LEGACY)
        assertFalse(ThreadWatchChannels.REPLIES in ThreadWatchChannels.LEGACY)
        assertNotEquals(ThreadWatchChannels.POSTS, ThreadWatchChannels.REPLIES)
    }

    @Test
    fun newPostsAreQuietAndRepliesStayAudible() {
        assertEquals(
            NotificationManager.IMPORTANCE_LOW,
            ThreadWatchChannels.IMPORTANCE.getValue(ThreadWatchChannels.POSTS),
        )
        assertEquals(
            NotificationManager.IMPORTANCE_DEFAULT,
            ThreadWatchChannels.IMPORTANCE.getValue(ThreadWatchChannels.REPLIES),
        )
    }

    @Test
    fun theLegacyIdsAreTheOnesTheOldBuildCreated() {
        assertEquals(listOf("thread-watch", "thread-replies"), ThreadWatchChannels.LEGACY)
    }
}
