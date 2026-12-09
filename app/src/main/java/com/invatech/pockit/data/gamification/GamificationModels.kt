package com.invatech.pockit.data.gamification

data class GamificationProgress(
    val xp: Long = 0,
    val coins: Long = 0,
    val currentStreak: Int = 0,
    val completedMissionIds: Set<String> = emptySet(),
    val unlockedAchievements: Set<String> = emptySet(),
    /** Theme ids bought with coins or unlocked by ads (server-written). */
    val unlockedThemes: Set<String> = emptySet(),
    /** Home-screen widget unlocked once by a rewarded ad (server-written, or full-access accounts). */
    val widgetUnlocked: Boolean = false,
    /** Server time of the next free spin; 0 means a spin is available. */
    val spinNextAtMillis: Long = 0,
    /** True once read from the server profile (not a local placeholder). */
    val synced: Boolean = false
)

data class CoinRewardResult(
    val reward: Int,
    val balance: Long,
    val remainingToday: Int? = null,
    /** Wheel segment chosen by the server, for spin rewards. */
    val segmentIndex: Int? = null,
    val nextSpinAtMillis: Long? = null,
    /** Theme unlocked by a rewarded ad, for THEME placements. */
    val themeId: String? = null,
    /** True when a WIDGET_UNLOCK placement was claimed. */
    val widgetUnlocked: Boolean = false
)

/** Rewarded-ad placements understood by the begin/claim reward callables. */
enum class RewardPlacement { POCKIT_COINS_200, BONUS_SPIN, THEME_UNLOCK, WIDGET_UNLOCK }

/**
 * Coins-only daily wheel. Segment order mirrors SPIN_SEGMENTS in functions/gamification-policy.js;
 * the server picks the index, the app only animates to it.
 */
object SpinWheel {
    val segments: List<Int> = listOf(20, 100, 10, 50, 250, 30, 75, 150)
    const val COOLDOWN_MS = 24L * 60L * 60L * 1000L
    const val MAX_BONUS_SPINS_PER_DAY = 3

    /**
     * Segment the wheel must stop on for a server result. The awarded [reward] is the truth: the
     * server's index is used only when it shows that same prize, otherwise the first segment with the
     * awarded value wins (older backends send no index or one from another table). Null when the
     * prize is not on this wheel at all, so the UI never stops on a different number.
     */
    fun landingIndex(segmentIndex: Int?, reward: Int): Int? {
        if (segmentIndex != null && segments.getOrNull(segmentIndex) == reward) return segmentIndex
        return segments.indexOf(reward).takeIf { it >= 0 }
    }
}

/**
 * Theme economy, mirroring THEMES in functions/gamification-policy.js. Colours live in
 * ui/theme/PockitPalette.kt under the same ids.
 */
enum class StoreTheme(val title: String, val tagline: String, val coins: Int, val minLevel: Int, val adUnlock: Boolean) {
    SUNSHINE("Sunshine", "The classic Pockit yellow", 0, 1, false),
    MINT("Mint Fresh", "Cool, calm and minty", 250, 1, true),
    OCEAN("Ocean Breeze", "Clear-sky blues", 400, 1, true),
    AURORA("Aurora Glow", "Teal skies with a violet spark", 700, 2, true),
    CORAL("Coral Pop", "Warm and punchy", 500, 2, false),
    LAVENDER("Lavender Dream", "Soft violet tones", 650, 2, true),
    FOREST("Forest", "Fresh leafy greens", 800, 3, false),
    ROSE("Rose Quartz", "Gentle pink glow", 900, 3, true),
    GRAPHITE("Midnight Graphite", "Sleek monochrome", 1200, 4, false);

    companion object {
        fun fromId(id: String?): StoreTheme = entries.firstOrNull { it.name == id } ?: SUNSHINE
    }
}

/** Store state of a theme for the current user. */
enum class ThemeAvailability { ACTIVE, OWNED, UNLOCKABLE, LEVEL_LOCKED }

fun StoreTheme.availability(active: StoreTheme, owned: Set<String>, xp: Long): ThemeAvailability = when {
    this == active -> ThemeAvailability.ACTIVE
    this == StoreTheme.SUNSHINE || name in owned -> ThemeAvailability.OWNED
    levelForXp(xp).number < minLevel -> ThemeAvailability.LEVEL_LOCKED
    else -> ThemeAvailability.UNLOCKABLE
}

enum class ReminderTone(val title: String, val preview: (String, String) -> String) {
    POLITE("Polite", { name, amount -> "Hi $name, a friendly reminder: ₹$amount is still pending. Settle whenever convenient." }),
    NUDGE("Playful nudge", { name, amount -> "$name, your ₹$amount has been missing its way home 😅 Time to settle?" }),
    GUILT_TRIP("Guilt trip", { name, amount -> "$name, Pockit remembers the ₹$amount even if you conveniently forgot 👀" }),
    DRAMATIC("Full drama", { name, amount -> "$name, this ₹$amount pending balance has had a longer journey than expected 🎭" })
}

data class GamificationLevel(
    val number: Int,
    val title: String,
    val currentXp: Long,
    val levelStartXp: Long,
    val nextLevelXp: Long?
) {
    val progress: Float
        get() = nextLevelXp?.let {
            ((currentXp - levelStartXp).toFloat() / (it - levelStartXp).coerceAtLeast(1)).coerceIn(0f, 1f)
        } ?: 1f
}

fun levelForXp(xp: Long): GamificationLevel = when {
    xp < 300 -> GamificationLevel(1, "Money Starter", xp, 0, 300)
    xp < 800 -> GamificationLevel(2, "Budget Buddy", xp, 300, 800)
    xp < 1500 -> GamificationLevel(3, "Smart Saver", xp, 800, 1500)
    xp < 2500 -> GamificationLevel(4, "Money Master", xp, 1500, 2500)
    else -> GamificationLevel(5, "Wealth Wizard", xp, 2500, null)
}

enum class DailyMission(val id: String, val title: String, val rewardXp: Int) {
    LOG_EXPENSE("LOG_EXPENSE", "Log today's expenses", 50),
    MONEY_CHECK_IN("MONEY_CHECK_IN", "Review today's money", 25),
    SAVE_TOWARD_GOAL("SAVE_TOWARD_GOAL", "Add savings to a goal", 100)
}

enum class GamificationAchievement(val id: String, val title: String, val subtitle: String) {
    FIRST_STEP("FIRST_STEP", "First Step", "Logged your first expense"),
    CONSISTENT_TRACKER("CONSISTENT_TRACKER", "Consistent Tracker", "Stayed active for 7 days"),
    GOAL_BUILDER("GOAL_BUILDER", "Goal Builder", "Added savings 3 times"),
    MONEY_MASTER("MONEY_MASTER", "Money Master", "Earned 1,500 XP")
}
