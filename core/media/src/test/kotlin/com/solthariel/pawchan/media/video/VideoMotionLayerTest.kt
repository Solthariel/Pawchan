package com.solthariel.pawchan.media.video

import androidx.compose.ui.geometry.Offset
import com.solthariel.pawchan.media.ImageTransform
import org.junit.Assert.assertEquals
import org.junit.Test

class VideoMotionLayerTest {
    @Test
    fun swipeAndCloseGestureMoveTheProgressTogetherWithTheFrame() {
        val layer = videoMotionLayer(0.5f, ImageTransform(), Offset(40f, 200f))
        assertEquals(0.5f, layer.scale, 0f)
        assertEquals(Offset(20f, 100f), layer.offset)
    }

    @Test
    fun restingFrameKeepsTheProgressInPlace() {
        val layer = videoMotionLayer(1f, ImageTransform(), Offset.Zero)
        assertEquals(1f, layer.scale, 0f)
        assertEquals(Offset.Zero, layer.offset)
    }
}
