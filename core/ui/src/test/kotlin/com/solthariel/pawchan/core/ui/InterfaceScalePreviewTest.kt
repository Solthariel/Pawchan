package com.solthariel.pawchan.core.ui

import org.junit.Assert.assertEquals
import org.junit.Test

class InterfaceScalePreviewTest {
    @Test
    fun theExampleIsScaledByTheChosenStepOverTheScaleOnScreen() {
        assertEquals(1.3f, interfaceScalePreviewFactor(130, 100), 0.0001f)
        assertEquals(0.7f, interfaceScalePreviewFactor(70, 100), 0.0001f)
        assertEquals(1f, interfaceScalePreviewFactor(100, 100), 0f)
    }

    @Test
    fun aZeroScaleDoesNotDivideByZero() {
        assertEquals(130f, interfaceScalePreviewFactor(130, 0), 0.0001f)
    }

    @Test
    fun theFrameHoldsTheLargestStepAndDependsOnlyOnTheScaleOnScreen() {
        assertEquals(93.6f, interfaceScalePreviewHeight(100).value, 0.01f)
        assertEquals(72f, interfaceScalePreviewHeight(MAX_INTERFACE_SCALE).value, 0.01f)
        assertEquals(72f * 130 / 70, interfaceScalePreviewHeight(MIN_INTERFACE_SCALE).value, 0.01f)
    }
}
