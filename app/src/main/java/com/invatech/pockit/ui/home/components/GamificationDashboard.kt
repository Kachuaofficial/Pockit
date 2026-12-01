package com.invatech.pockit.ui.home.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.invatech.pockit.R
import com.invatech.pockit.data.gamification.DailyMission
import com.invatech.pockit.data.gamification.GamificationAchievement
import com.invatech.pockit.data.gamification.levelForXp
import com.invatech.pockit.ui.home.GamificationUiState
import com.invatech.pockit.ui.theme.LocalFestivalTheme

@Composable
fun GamificationDashboard(
    state: GamificationUiState,
    onLogExpense: () -> Unit,
    onMoneyCheckIn: () -> Unit,
    onSaveToGoal: () -> Unit
) {
    val palette = LocalFestivalTheme.current.palette
    val level = levelForXp(state.progress.xp)
    CinematicCard {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("LEVEL ${level.number} · ${level.title.uppercase()}", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.ExtraBold, color = palette.primary)
                Text("${state.progress.xp} XP", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                LinearProgressIndicator(
                    progress = { level.progress },
                    modifier = Modifier.fillMaxWidth().height(8.dp).padding(top = 2.dp),
                    color = palette.primary,
                    trackColor = palette.primarySoft
                )
            }
            Image(
                painter = painterResource(R.drawable.pockit_achievement_panda),
                contentDescription = "Pockit achievement panda",
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(92.dp)
            )
        }

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            RewardStat("🔥", "${state.progress.currentStreak}-day", "Streak", Modifier.weight(1f))
            RewardStat("🪙", state.progress.coins.toString(), "Pockit Coins", Modifier.weight(1f))
        }

        Text("Today's Money Missions", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
        Text("Build better habits. Earn XP as you go.", style = MaterialTheme.typography.bodySmall, color = palette.textMuted)

        MissionRow(DailyMission.LOG_EXPENSE, Icons.Rounded.TaskAlt, state, onLogExpense)
        MissionRow(DailyMission.MONEY_CHECK_IN, Icons.Rounded.CheckCircle, state, onMoneyCheckIn)
        MissionRow(DailyMission.SAVE_TOWARD_GOAL, Icons.Rounded.Savings, state, onSaveToGoal)

        val achievements = GamificationAchievement.entries.filter { it.id in state.progress.unlockedAchievements }
        if (achievements.isNotEmpty()) {
            Text("Achievements", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            achievements.take(2).forEach { achievement ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("🏅", style = MaterialTheme.typography.titleLarge)
                    Column {
                        Text(achievement.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(achievement.subtitle, style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
                    }
                }
            }
        }
        if (state.loading) LinearProgressIndicator(Modifier.fillMaxWidth())
        state.errorMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }
    }
}

@Composable
private fun RewardStat(emoji: String, value: String, label: String, modifier: Modifier = Modifier) {
    val palette = LocalFestivalTheme.current.palette
    Surface(modifier, shape = RoundedCornerShape(18.dp), color = palette.elevated) {
        Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(emoji, style = MaterialTheme.typography.titleLarge)
            Column {
                Text(value, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                Text(label, style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
            }
        }
    }
}

@Composable
private fun MissionRow(
    mission: DailyMission,
    icon: ImageVector,
    state: GamificationUiState,
    onClick: () -> Unit
) {
    val palette = LocalFestivalTheme.current.palette
    val complete = mission.id in state.progress.completedMissionIds
    Surface(
        modifier = Modifier.fillMaxWidth().clickable(enabled = !complete && !state.actionInProgress, onClick = onClick),
        shape = RoundedCornerShape(17.dp),
        color = if (complete) palette.primarySoft.copy(alpha = .72f) else palette.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, if (complete) palette.primary.copy(alpha = .35f) else palette.border)
    ) {
        Row(Modifier.padding(13.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp)) {
            Box(Modifier.size(38.dp).background(if (complete) palette.primary else palette.elevated, RoundedCornerShape(12.dp)), contentAlignment = Alignment.Center) {
                Icon(icon, null, tint = if (complete) Color.White else palette.primary)
            }
            Text(mission.title, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
            Text("+${mission.rewardXp} XP", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = palette.secondary)
            Icon(if (complete) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked, null, tint = if (complete) palette.primary else palette.textMuted)
        }
    }
}
