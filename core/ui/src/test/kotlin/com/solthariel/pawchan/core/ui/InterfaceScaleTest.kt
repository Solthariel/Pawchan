package com.solthariel.pawchan.core.ui

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class InterfaceScaleTest {
    @Test
    fun stepsRunFromSeventyToOneThirtyByFiveAndHaveTheDefaultInTheMiddle() {
        assertEquals((70..130 step 5).toList(), INTERFACE_SCALE_STEPS)
        assertEquals(DEFAULT_INTERFACE_SCALE, INTERFACE_SCALE_STEPS[INTERFACE_SCALE_STEPS.lastIndex / 2])
        assertEquals(INTERFACE_SCALE_STEPS.indexOf(DEFAULT_INTERFACE_SCALE), INTERFACE_SCALE_STEPS.size / 2)
    }

    @Test
    fun valuesFromTheOldRangeAreKeptOrPulledIntoTheNewOne() {
        assertEquals(90, nearestInterfaceScale(90))
        assertEquals(120, nearestInterfaceScale(120))
        assertEquals(130, nearestInterfaceScale(140))
        assertEquals(130, nearestInterfaceScale(150))
    }

    @Test
    fun anyStoredValueSnapsToTheNearestStep() {
        assertEquals(100, nearestInterfaceScale(100))
        assertEquals(70, nearestInterfaceScale(0))
        assertEquals(130, nearestInterfaceScale(1000))
        assertEquals(105, nearestInterfaceScale(104))
        assertEquals(105, nearestInterfaceScale(106))
        assertEquals(95, nearestInterfaceScale(95))
        assertEquals(100, nearestInterfaceScale(102))
    }

    @Test
    fun theDefaultScaleChangesNothing() {
        assertNull(scaledDisplay(420, 1.3f, 100))
        assertNull(scaledDisplay(0, 1f, 130))
    }

    @Test
    fun densityGrowsWithTheScale() {
        assertEquals(294, scaledDisplay(420, 1f, 70)?.densityDpi)
        assertEquals(378, scaledDisplay(420, 1f, 90)?.densityDpi)
        assertEquals(546, scaledDisplay(420, 1f, 130)?.densityDpi)
    }

    @Test
    fun anOddValueIsScaledAsItsNearestStep() {
        assertEquals(scaledDisplay(420, 1f, 125), scaledDisplay(420, 1f, 127))
    }

    @Test
    fun textTogetherWithTheSystemFontNeverExceedsTwiceTheNormalSize() {
        assertEquals(1.3f, scaledDisplay(420, 1.3f, 130)?.fontScale ?: 0f, 0.001f)
        assertEquals(2f / 1.3f, scaledDisplay(420, 2f, 130)?.fontScale ?: 0f, 0.001f)
        INTERFACE_SCALE_STEPS.forEach { percent ->
            listOf(0.85f, 1f, 1.3f, 2f).forEach { font ->
                val shown = scaledDisplay(420, font, percent)?.fontScale ?: font
                assertTrue("$percent% at font $font", shown * percent / 100f <= MAX_INTERFACE_TEXT_SCALE + 0.001f)
            }
        }
    }
}
