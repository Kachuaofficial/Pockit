package com.invatech.pockit

import com.invatech.pockit.data.gamification.SpinWheel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SpinWheelLandingTest {
    @Test
    fun usesServerIndexWhenItShowsTheAwardedPrize() {
        SpinWheel.segments.forEachIndexed { index, coins ->
            assertEquals(index, SpinWheel.landingIndex(index, coins))
        }
    }

    @Test
    fun awardedPrizeWinsOverMismatchedIndex() {
        // Server index 2 is the 10-coin segment, but 50 coins were awarded: land on 50.
        assertEquals(SpinWheel.segments.indexOf(50), SpinWheel.landingIndex(2, 50))
    }

    @Test
    fun missingOrInvalidIndexFallsBackToPrizeValue() {
        assertEquals(SpinWheel.segments.indexOf(10), SpinWheel.landingIndex(null, 10))
        assertEquals(SpinWheel.segments.indexOf(150), SpinWheel.landingIndex(42, 150))
    }

    @Test
    fun prizeNotOnWheelNeverPointsAtAnotherNumber() {
        assertNull(SpinWheel.landingIndex(2, 40))
        assertNull(SpinWheel.landingIndex(null, 35))
    }
}
