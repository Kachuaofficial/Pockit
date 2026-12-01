package com.invatech.pockit.data.gamification

data class GamificationProgress(
    val xp: Long = 0,
    val coins: Long = 0,
    val currentStreak: Int = 0,
    val completedMissionIds: Set<String> = emptySet(),
    val unlockedAchievements: Set<String> = emptySet()
)

data class CoinRewardResult(
    val reward: Int,
    val balance: Long,
    val remainingToday: Int? = null
)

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
