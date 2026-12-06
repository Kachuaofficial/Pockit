package com.invatech.pockit

import com.invatech.pockit.data.billing.ProPaywallPolicy
import com.invatech.pockit.data.billing.ProPaywallPolicy.Record
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProPaywallPolicyTest {
    private val day = 24L * 60 * 60 * 1000
    private val now = 100 * day
    private val eligible = Record(firstOpenAt = now - 10 * day, openCount = 10, lastShownAt = 0L, dismissCount = 0)

    private fun show(record: Record = eligible, isPro: Boolean? = false, plans: Boolean = true, online: Boolean = true, session: Boolean = false) =
        ProPaywallPolicy.shouldShow(record, now, isPro, plans, online, session)

    @Test fun eligibleUserSeesIt() = assertTrue(show())

    @Test fun neverForProOrUnknownStatus() {
        assertFalse(show(isPro = true))
        assertFalse(show(isPro = null))
    }

    @Test fun needsPlansNetworkAndFreshSession() {
        assertFalse(show(plans = false))
        assertFalse(show(online = false))
        assertFalse(show(session = true))
    }

    @Test fun notOnEarlyOpens() {
        assertFalse(show(eligible.copy(openCount = ProPaywallPolicy.MIN_OPENS - 1)))
        assertFalse(show(eligible.copy(firstOpenAt = now - day)))
        assertFalse(show(eligible.copy(firstOpenAt = 0L)))
    }

    @Test fun cooldownAndBackoff() {
        assertFalse(show(eligible.copy(lastShownAt = now - 2 * day)))
        assertTrue(show(eligible.copy(lastShownAt = now - (ProPaywallPolicy.COOLDOWN_DAYS + 1) * day)))
        val dismissed = eligible.copy(lastShownAt = now - (ProPaywallPolicy.COOLDOWN_DAYS + 1) * day, dismissCount = ProPaywallPolicy.BACKOFF_AFTER_DISMISSALS)
        assertFalse(show(dismissed))
        assertTrue(show(dismissed.copy(lastShownAt = now - (ProPaywallPolicy.BACKOFF_COOLDOWN_DAYS + 1) * day)))
    }

    @Test fun clockMovedBackCountsAsRecent() = assertFalse(show(eligible.copy(lastShownAt = now + day)))
}
