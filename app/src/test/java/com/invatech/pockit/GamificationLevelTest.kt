package com.invatech.pockit

import com.invatech.pockit.data.gamification.levelForXp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GamificationLevelTest {
    @Test fun levelBoundariesAreStable() {
        assertEquals(1, levelForXp(0).number)
        assertEquals(2, levelForXp(300).number)
        assertEquals(3, levelForXp(800).number)
        assertEquals(4, levelForXp(1500).number)
        assertEquals(5, levelForXp(2500).number)
        assertNull(levelForXp(2500).nextLevelXp)
    }

    @Test fun progressIsRelativeToCurrentLevel() {
        assertEquals(.5f, levelForXp(550).progress, .001f)
        assertEquals(1f, levelForXp(5000).progress, .001f)
    }
}
