package com.invatech.pockit

import com.invatech.pockit.data.intro.MomoIntroPolicy
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MomoIntroPolicyTest {
    @Test
    fun firstOpenAfterUpdateShowsIntro() = assertTrue(MomoIntroPolicy.shouldShow(seenVersion = 0, openedExternally = false))

    @Test
    fun seenCurrentVersionNeverShowsAgain() =
        assertFalse(MomoIntroPolicy.shouldShow(seenVersion = MomoIntroPolicy.CURRENT_VERSION, openedExternally = false))

    @Test
    fun deepLinkOrWidgetOpenDefersIntro() = assertFalse(MomoIntroPolicy.shouldShow(seenVersion = 0, openedExternally = true))

    @Test
    fun futureVersionBumpShowsNewIntroOnce() {
        assertTrue(MomoIntroPolicy.shouldShow(seenVersion = 1, openedExternally = false, current = 2))
        assertFalse(MomoIntroPolicy.shouldShow(seenVersion = 2, openedExternally = false, current = 2))
    }

    @Test
    fun seenVersionNeverMovesBackwards() {
        assertEquals(2, MomoIntroPolicy.nextSeenVersion(stored = 2, shown = 1))
        assertEquals(1, MomoIntroPolicy.nextSeenVersion(stored = 0, shown = 1))
    }

    @Test
    fun introStaysShortAndSafetyTimeoutIsLonger() {
        val auto = MomoIntroPolicy.SCENE_DURATIONS_MS.sum() + MomoIntroPolicy.LETS_GO_FALLBACK_MS
        assertTrue("intro runs ${auto}ms", auto in 12_000L..18_000L)
        assertTrue(MomoIntroPolicy.SAFETY_TIMEOUT_MS > auto * 2)
    }
}
