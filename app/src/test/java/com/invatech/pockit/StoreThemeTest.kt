package com.invatech.pockit

/* Store theme availability and spin wheel invariants shared with functions/gamification-policy.js. */

import com.invatech.pockit.data.gamification.SpinWheel
import com.invatech.pockit.data.gamification.StoreTheme
import com.invatech.pockit.data.gamification.ThemeAvailability
import com.invatech.pockit.data.gamification.availability
import com.invatech.pockit.ui.theme.DarkPockitPalette
import com.invatech.pockit.ui.theme.LightPockitPalette
import com.invatech.pockit.ui.theme.withTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class StoreThemeTest {
    @Test
    fun spinWheelHasEightCoinSegmentsMatchingServerOrder() {
        assertEquals(listOf(20, 100, 10, 50, 250, 30, 75, 150), SpinWheel.segments)
    }

    @Test
    fun availabilityFollowsActiveOwnedLevelAndDefault() {
        val active = StoreTheme.MINT
        assertEquals(ThemeAvailability.ACTIVE, StoreTheme.MINT.availability(active, setOf("MINT"), 0))
        assertEquals(ThemeAvailability.OWNED, StoreTheme.SUNSHINE.availability(active, emptySet(), 0))
        assertEquals(ThemeAvailability.UNLOCKABLE, StoreTheme.OCEAN.availability(active, emptySet(), 0))
        assertEquals(ThemeAvailability.LEVEL_LOCKED, StoreTheme.AURORA.availability(active, emptySet(), 299))
        assertEquals(ThemeAvailability.UNLOCKABLE, StoreTheme.AURORA.availability(active, emptySet(), 300))
        assertEquals(ThemeAvailability.LEVEL_LOCKED, StoreTheme.CORAL.availability(active, emptySet(), 299))
        assertEquals(ThemeAvailability.UNLOCKABLE, StoreTheme.CORAL.availability(active, emptySet(), 300))
        assertEquals(ThemeAvailability.OWNED, StoreTheme.GRAPHITE.availability(active, setOf("GRAPHITE"), 0))
    }

    @Test
    fun unknownThemeIdFallsBackToDefault() {
        assertEquals(StoreTheme.SUNSHINE, StoreTheme.fromId("SEASONAL"))
        assertEquals(StoreTheme.SUNSHINE, StoreTheme.fromId(null))
        assertEquals(LightPockitPalette, LightPockitPalette.withTheme("SEASONAL"))
    }

    @Test
    fun everyStoreThemeColorsTheFullSurfaceHierarchyButKeepsBalanceHero() {
        for (base in listOf(LightPockitPalette, DarkPockitPalette)) {
            for (theme in StoreTheme.entries.filter { it != StoreTheme.SUNSHINE }) {
                val themed = base.withTheme(theme.name)
                assertNotEquals("${theme.name} background", base.background, themed.background)
                assertNotEquals("${theme.name} surface", base.surface, themed.surface)
                assertNotEquals("${theme.name} elevated", base.elevated, themed.elevated)
                assertNotEquals("${theme.name} border", base.border, themed.border)
                assertEquals("${theme.name} balance hero", base.hero, themed.hero)
                assertEquals("${theme.name} balance text", base.onHero, themed.onHero)
                assertEquals("${theme.name} success", base.success, themed.success)
                assertEquals("${theme.name} danger", base.danger, themed.danger)
            }
        }
    }
}
