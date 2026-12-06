package com.invatech.pockit.ui.space.util

/*
 * Rupee-valued display adapter for legacy shared-space models.
 * Delegates to the single app formatter in domain/Money so every screen shows the same INR style.
 */

import com.invatech.pockit.domain.Money

/** 12345.5 -> "₹12,345.50", 12345.0 -> "₹12,345" (Indian digit grouping). */
fun formatMoney(amount: Double): String = Money.formatRupees(amount)
