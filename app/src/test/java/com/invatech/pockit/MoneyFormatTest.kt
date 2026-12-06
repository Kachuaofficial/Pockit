package com.invatech.pockit

/*
 * Locks the single INR display format: Indian digit grouping, ₹ prefix, decimals only when paise exist.
 */

import com.invatech.pockit.domain.Money
import com.invatech.pockit.ui.space.util.formatMoney
import org.junit.Assert.assertEquals
import org.junit.Test

class MoneyFormatTest {
    @Test
    fun wholeRupeesHaveNoDecimals() {
        assertEquals("₹0", Money.format(0))
        assertEquals("₹500", Money.format(50_000))
        assertEquals("₹1,23,456", Money.format(12_345_600))
    }

    @Test
    fun paiseShowTwoDecimals() {
        assertEquals("₹12,345.50", Money.format(1_234_550))
        assertEquals("₹0.05", Money.format(5))
    }

    @Test
    fun negativeValuesKeepSignBeforeSymbol() {
        assertEquals("-₹1,500", Money.format(-150_000))
    }

    @Test
    fun legacyRupeeFormatterMatches() {
        assertEquals("₹12,345.50", formatMoney(12345.5))
        assertEquals("₹2,000", formatMoney(2000.0))
        assertEquals("₹0", formatMoney(Double.NaN))
    }

    @Test
    fun compactUsesIndianUnitsAndNeverRoundsUp() {
        assertEquals("₹950", Money.compact(95_000L))
        assertEquals("₹7.1K", Money.compact(7_150_00L))
        assertEquals("₹10K", Money.compact(10_000_00L))
        assertEquals("₹1.42L", Money.compact(1_42_999_00L))
        assertEquals("₹2.3Cr", Money.compact(2_30_00_000_00L))
        assertEquals("-₹18K", Money.compact(-18_000_00L))
    }
}
