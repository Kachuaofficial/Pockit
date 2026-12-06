package com.invatech.pockit.domain.coach

/*
 * Feature discovery: on app open Momo suggests one Pockit feature the user has not explored yet.
 * Pure rules (no AI): a fixed catalogue, "explored" = the user opened that screen or used the
 * feature, round-robin rotation so the same tip is not repeated each launch, a cooldown between
 * shows, and "Got it" hides a tip forever. Tested in FeatureDiscoveryTest.
 */

/** A feature Momo can introduce. [route] is the in-app destination; [routes] mark it explored. */
enum class AppFeature(
    val id: String,
    val route: String,
    val title: String,
    val message: String,
    val routes: Set<String> = setOf(route)
) {
    MONEY_TOOLS("money_tools", "money_tools", "Meet Money tools", "Safe-to-spend, EMIs, goals and net worth, all on one page."),
    BUDGETS("budgets", "budgets", "Set a monthly budget", "Give each category a limit and I'll warn you before it runs out."),
    INSIGHTS("insights", "insights", "See where money goes", "Insights break your spending down by category and week."),
    GROUPS("groups", "groups", "Split bills with friends", "Make a Space for trips or flatmates and split expenses fairly.", setOf("groups", "space")),
    FRIENDS("friends", "friends", "Track udhaar easily", "Note who owes whom. Your friends don't even need Pockit."),
    GOALS("goals", "goals", "Save for something big", "Create a goal, add savings, and watch it fill up."),
    RECEIPT_SCAN("receipt_scan", "transaction/new/expense", "Scan a bill", "Snap a receipt while adding an expense and I'll fill in the amount.", emptySet()),
    DEBT("debt", "debt", "Never miss an EMI", "Add your loans and I'll remind you before every due date.", setOf("debt", "debt_add", "debt_calendar")),
    BILLS("bills", "bills", "Never miss a bill", "Add rent, Wi-Fi or Netflix and I'll remind you before each due date.", setOf("bills", "bills/new")),
    UPI("upi_review", "upi_review", "Auto-detect UPI payments", "Let Pockit spot UPI payments so you only review and save."),
    SPIN("spin", "spin", "Spin for free coins", "One free spin every day in the Store. Try your luck!"),
    THEMES("themes", "themes", "Make Pockit yours", "Unlock colour themes with the coins you earn."),
    WIDGET("widget", "perks/widget", "Add the home-screen widget", "See today's safe-to-spend without opening the app."),
    STORE("perks", "perks", "Visit the Store", "Earn coins with check-ins and spend them on themes and perks.", setOf("perks", "perks/widget")),
    REPORTS("advanced_reports", "advanced_reports", "Export your reports", "Download a CSV of your spending for any period."),
    COACH("coach", "coach", "I have more tips for you", "Open my coach page to see every tip in one place.");

    companion object {
        fun byId(id: String?): AppFeature? = entries.firstOrNull { it.id == id }

        /** Features marked explored by visiting [route] (exact match, ignoring arguments). */
        fun forRoute(route: String?): List<AppFeature> {
            if (route.isNullOrBlank()) return emptyList()
            return entries.filter { route in it.routes }
        }
    }
}

object FeatureDiscovery {
    /** Minimum time between two discovery tips, so frequent app switches don't nag. */
    const val COOLDOWN_MS = 3 * 60 * 60 * 1000L

    /**
     * The feature to suggest on this app open, or null. Skips explored and "Got it" features,
     * respects [COOLDOWN_MS] since [lastShownAt], and continues after [lastShownId] in catalogue
     * order so tips rotate instead of repeating.
     */
    fun next(
        explored: Set<String>,
        gotIt: Set<String>,
        lastShownId: String?,
        lastShownAt: Long,
        nowMillis: Long
    ): AppFeature? {
        if (lastShownAt > 0 && nowMillis - lastShownAt < COOLDOWN_MS) return null
        val candidates = AppFeature.entries.filter { it.id !in explored && it.id !in gotIt }
        if (candidates.isEmpty()) return null
        val all = AppFeature.entries
        val start = AppFeature.byId(lastShownId)?.let { all.indexOf(it) + 1 } ?: 0
        return (all.indices).map { all[(start + it) % all.size] }.first { it in candidates }
    }
}
