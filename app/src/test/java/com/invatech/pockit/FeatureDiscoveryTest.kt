package com.invatech.pockit

/*
 * Feature-discovery rules: unexplored only, "Got it" is permanent, rotation and cooldown.
 */

import com.invatech.pockit.domain.coach.AppFeature
import com.invatech.pockit.domain.coach.FeatureDiscovery
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FeatureDiscoveryTest {
    private val now = 10_000_000_000L

    @Test
    fun firstOpenSuggestsFirstFeature() {
        assertEquals(AppFeature.entries.first(), FeatureDiscovery.next(emptySet(), emptySet(), null, 0L, now))
    }

    @Test
    fun skipsExploredAndGotItFeatures() {
        val next = FeatureDiscovery.next(setOf("money_tools"), setOf("budgets"), null, 0L, now)
        assertEquals(AppFeature.INSIGHTS, next)
    }

    @Test
    fun rotatesAfterLastShownAndWrapsAround() {
        assertEquals(AppFeature.GROUPS, FeatureDiscovery.next(emptySet(), emptySet(), "insights", 1L, now))
        val last = AppFeature.entries.last()
        assertEquals(AppFeature.entries.first(), FeatureDiscovery.next(emptySet(), emptySet(), last.id, 1L, now))
        // Only one candidate left: it is suggested again even if it was the last one shown.
        val allButGoals = AppFeature.entries.filter { it != AppFeature.GOALS }.map { it.id }.toSet()
        assertEquals(AppFeature.GOALS, FeatureDiscovery.next(allButGoals, emptySet(), "goals", 1L, now))
    }

    @Test
    fun cooldownBlocksBackToBackTips() {
        assertNull(FeatureDiscovery.next(emptySet(), emptySet(), "insights", now - 60_000L, now))
        assertEquals(AppFeature.GROUPS, FeatureDiscovery.next(emptySet(), emptySet(), "insights", now - FeatureDiscovery.COOLDOWN_MS, now))
    }

    @Test
    fun nothingLeftWhenEverythingExploredOrDismissed() {
        val half = AppFeature.entries.take(7).map { it.id }.toSet()
        val rest = AppFeature.entries.drop(7).map { it.id }.toSet()
        assertNull(FeatureDiscovery.next(half, rest, null, 0L, now))
    }

    @Test
    fun routesMarkFeaturesExplored() {
        assertEquals(listOf(AppFeature.GROUPS), AppFeature.forRoute("space"))
        assertEquals(setOf(AppFeature.WIDGET, AppFeature.STORE), AppFeature.forRoute("perks/widget").toSet())
        assertTrue(AppFeature.forRoute("transaction/new/expense").isEmpty()) // receipt scan counts only when used
        assertTrue(AppFeature.forRoute(null).isEmpty())
        assertEquals(AppFeature.entries.size, AppFeature.entries.map { it.id }.toSet().size)
    }
}
