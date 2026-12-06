package com.invatech.pockit

import com.invatech.pockit.ui.navigation.EXIT_CONFIRM_WINDOW_MS
import com.invatech.pockit.ui.navigation.shouldExitOnBack
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DoubleBackToExitTest {
    @Test
    fun firstPressNeverExits() = assertFalse(shouldExitOnBack(lastPressAt = null, now = 10_000L))

    @Test
    fun secondPressInsideWindowExits() {
        assertTrue(shouldExitOnBack(lastPressAt = 10_000L, now = 10_500L))
        assertTrue(shouldExitOnBack(lastPressAt = 10_000L, now = 10_000L + EXIT_CONFIRM_WINDOW_MS))
    }

    @Test
    fun secondPressAfterWindowOnlyRearms() =
        assertFalse(shouldExitOnBack(lastPressAt = 10_000L, now = 10_001L + EXIT_CONFIRM_WINDOW_MS))
}
