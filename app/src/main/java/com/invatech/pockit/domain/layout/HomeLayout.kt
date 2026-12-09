package com.invatech.pockit.domain.layout

/*
 * Personal layout model for Customize Layout: which Home sections show and in what order, which
 * shortcuts appear on Home, and the order of the three middle bottom tabs. Everything is keyed by
 * stable string IDs so stored layouts survive renames; [LayoutCodec] drops unknown, duplicate or
 * retired IDs and falls back to [HomeLayout.DEFAULT]. Pure Kotlin (no Android) so it is unit tested.
 * Hiding something here only hides an entry point: no feature, data or route is removed.
 */

/** Optional Home sections. Balance, Add buttons, alerts and the ad slot are fixed and not listed. */
enum class HomeSection(val id: String, val title: String, val description: String) {
    SHORTCUTS("shortcuts", "Shortcuts", "Your favourite tools, one tap away"),
    COACH("coach", "Momo's tips", "Money nudges from your own numbers"),
    NEXT_BILL("next_bill", "Upcoming bill", "The next bill due within a week"),
    EXPERIENCE("experience", "Level and streak", "Your XP, coins and check-ins"),
    RECENT("recent", "Recent transactions", "Your latest four entries"),
    BUDGET("budget", "Budget health", "This month's budget at a glance");

    companion object {
        fun byId(id: String): HomeSection? = entries.firstOrNull { it.id == id }
    }
}

/** Home shortcuts. [route] is an existing NavHost route; nothing new is registered for them. */
enum class LayoutShortcut(val id: String, val title: String, val route: String) {
    INSIGHTS("insights", "Insights", "insights"),
    BUDGETS("budgets", "Budgets", "budgets"),
    GOALS("goals", "Goals", "goals"),
    PLANNER("planner", "Planner", "planner"),
    GROUPS("groups", "Groups", "groups"),
    FRIENDS("friends", "Friends", "friends"),
    BILLS("bills", "Bills", "bills"),
    DEBT("debt", "EMIs", "debt"),
    UPI_REVIEW("upi_review", "UPI review", "upi_review"),
    WEALTH("wealth", "Net worth", "wealth"),
    REPORTS("reports", "Reports", "advanced_reports"),
    COACH("coach", "Coach", "coach");

    companion object {
        fun byId(id: String): LayoutShortcut? = entries.firstOrNull { it.id == id }
    }
}

/** Middle bottom tabs. Home (first) and Profile (last) are fixed and never part of a layout. */
enum class LayoutTab(val id: String, val title: String, val route: String) {
    TRANSACTIONS("transactions", "Transactions", "all_transactions"),
    GROUPS("groups", "Groups", "groups"),
    MONEY("money", "Money", "money_tools");

    companion object {
        fun byId(id: String): LayoutTab? = entries.firstOrNull { it.id == id }
    }
}

data class SectionSlot(val section: HomeSection, val visible: Boolean)

/**
 * One account's layout. Always construct through [sanitized] (or the presets) so every section
 * appears exactly once, shortcuts are unique and capped at [MAX_SHORTCUTS], and tabs are a full
 * permutation of [LayoutTab].
 */
data class HomeLayout(
    val sections: List<SectionSlot>,
    val shortcuts: List<LayoutShortcut>,
    val tabs: List<LayoutTab>
) {
    val visibleSections: List<HomeSection> get() = sections.filter { it.visible }.map { it.section }
    fun isVisible(section: HomeSection) = sections.any { it.section == section && it.visible }

    /** Repairs a layout: removes duplicates, appends missing sections/tabs in default order, caps shortcuts. */
    fun sanitized(): HomeLayout {
        val seen = mutableSetOf<HomeSection>()
        val slots = sections.filter { seen.add(it.section) }.toMutableList()
        DEFAULT_SECTIONS.filter { it.section !in seen }.forEach { slots += it }
        val tabsClean = tabs.distinct().let { t -> t + LayoutTab.entries.filter { it !in t } }
        return HomeLayout(slots, shortcuts.distinct().take(MAX_SHORTCUTS), tabsClean)
    }

    companion object {
        const val MAX_SHORTCUTS = 6

        private val DEFAULT_SECTIONS = listOf(
            SectionSlot(HomeSection.SHORTCUTS, false),
            SectionSlot(HomeSection.COACH, true),
            SectionSlot(HomeSection.NEXT_BILL, true),
            SectionSlot(HomeSection.EXPERIENCE, true),
            SectionSlot(HomeSection.RECENT, true),
            SectionSlot(HomeSection.BUDGET, true)
        )

        /** Today's Home, unchanged: what every account has until it saves something else. */
        val DEFAULT = HomeLayout(
            DEFAULT_SECTIONS,
            listOf(LayoutShortcut.INSIGHTS, LayoutShortcut.BUDGETS, LayoutShortcut.GOALS, LayoutShortcut.GROUPS),
            LayoutTab.entries.toList()
        )
    }
}

/** Starting layouts offered in the editor. Choosing one only edits the draft. */
enum class LayoutPreset(val id: String, val title: String, val subtitle: String, val layout: HomeLayout) {
    BALANCED(
        "balanced", "Balanced", "A bit of everything",
        layout(
            listOf(HomeSection.SHORTCUTS, HomeSection.COACH, HomeSection.NEXT_BILL, HomeSection.EXPERIENCE, HomeSection.RECENT, HomeSection.BUDGET),
            hidden = emptySet(),
            shortcuts = listOf(LayoutShortcut.INSIGHTS, LayoutShortcut.BUDGETS, LayoutShortcut.GROUPS, LayoutShortcut.GOALS),
            tabs = listOf(LayoutTab.TRANSACTIONS, LayoutTab.GROUPS, LayoutTab.MONEY)
        )
    ),
    TRACK_SPENDING(
        "track_spending", "Track Spending", "Every rupee, in view",
        layout(
            listOf(HomeSection.RECENT, HomeSection.BUDGET, HomeSection.SHORTCUTS, HomeSection.COACH, HomeSection.NEXT_BILL, HomeSection.EXPERIENCE),
            hidden = setOf(HomeSection.NEXT_BILL, HomeSection.EXPERIENCE),
            shortcuts = listOf(LayoutShortcut.INSIGHTS, LayoutShortcut.BUDGETS, LayoutShortcut.UPI_REVIEW, LayoutShortcut.REPORTS),
            tabs = listOf(LayoutTab.TRANSACTIONS, LayoutTab.MONEY, LayoutTab.GROUPS)
        )
    ),
    SPLIT_WITH_FRIENDS(
        "split_with_friends", "Split with Friends", "Trips, flatmates and udhaar",
        layout(
            listOf(HomeSection.SHORTCUTS, HomeSection.RECENT, HomeSection.COACH, HomeSection.EXPERIENCE, HomeSection.NEXT_BILL, HomeSection.BUDGET),
            hidden = setOf(HomeSection.NEXT_BILL, HomeSection.BUDGET),
            shortcuts = listOf(LayoutShortcut.GROUPS, LayoutShortcut.FRIENDS, LayoutShortcut.INSIGHTS, LayoutShortcut.UPI_REVIEW),
            tabs = listOf(LayoutTab.GROUPS, LayoutTab.TRANSACTIONS, LayoutTab.MONEY)
        )
    ),
    BILLS_AND_SAVINGS(
        "bills_and_savings", "Bills & Savings", "Due dates, EMIs and goals",
        layout(
            listOf(HomeSection.NEXT_BILL, HomeSection.SHORTCUTS, HomeSection.BUDGET, HomeSection.COACH, HomeSection.RECENT, HomeSection.EXPERIENCE),
            hidden = setOf(HomeSection.EXPERIENCE),
            shortcuts = listOf(LayoutShortcut.BILLS, LayoutShortcut.DEBT, LayoutShortcut.GOALS, LayoutShortcut.PLANNER, LayoutShortcut.WEALTH),
            tabs = listOf(LayoutTab.MONEY, LayoutTab.TRANSACTIONS, LayoutTab.GROUPS)
        )
    );

    companion object {
        /** The preset a layout equals exactly, or null for a custom layout. */
        fun matching(layout: HomeLayout): LayoutPreset? = entries.firstOrNull { it.layout == layout }
    }
}

private fun layout(order: List<HomeSection>, hidden: Set<HomeSection>, shortcuts: List<LayoutShortcut>, tabs: List<LayoutTab>) =
    HomeLayout(order.map { SectionSlot(it, it !in hidden) }, shortcuts, tabs).sanitized()

/**
 * Versioned text form stored in SharedPreferences, for example
 * `v1|s=coach:1,recent:0|k=insights,goals|t=money,groups,transactions`.
 * [decode] never throws: unreadable input returns null so callers fall back to the default.
 */
object LayoutCodec {
    private const val VERSION = "v1"

    fun encode(layout: HomeLayout): String = buildString {
        append(VERSION)
        append("|s=").append(layout.sections.joinToString(",") { "${it.section.id}:${if (it.visible) 1 else 0}" })
        append("|k=").append(layout.shortcuts.joinToString(",") { it.id })
        append("|t=").append(layout.tabs.joinToString(",") { it.id })
    }

    fun decode(raw: String?): HomeLayout? {
        if (raw.isNullOrBlank()) return null
        val parts = raw.split('|')
        if (parts.firstOrNull() != VERSION) return null
        val fields = parts.drop(1).mapNotNull { part ->
            val eq = part.indexOf('=')
            if (eq <= 0) null else part.substring(0, eq) to part.substring(eq + 1)
        }.toMap()
        val sectionsField = fields["s"] ?: return null
        val sections = ids(sectionsField).mapNotNull { token ->
            val section = HomeSection.byId(token.substringBefore(':')) ?: return@mapNotNull null
            SectionSlot(section, token.substringAfter(':', "1") != "0")
        }
        if (sections.isEmpty()) return null
        val shortcuts = ids(fields["k"].orEmpty()).mapNotNull(LayoutShortcut::byId)
        val tabs = ids(fields["t"].orEmpty()).mapNotNull(LayoutTab::byId)
        return HomeLayout(sections, shortcuts, tabs).sanitized()
    }

    private fun ids(field: String) = field.split(',').map { it.trim() }.filter { it.isNotEmpty() }
}

/**
 * When to offer the one-time "Make Pockit yours" setup: a signed-in account that has neither saved
 * nor skipped it, after Momo's intro, on Home, and never when the app was opened by a deep link.
 */
object LayoutSetupPolicy {
    fun shouldOffer(
        signedIn: Boolean,
        alreadyAnswered: Boolean,
        introShowing: Boolean,
        openedExternally: Boolean,
        onHome: Boolean
    ): Boolean = signedIn && !alreadyAnswered && !introShowing && !openedExternally && onHome
}
