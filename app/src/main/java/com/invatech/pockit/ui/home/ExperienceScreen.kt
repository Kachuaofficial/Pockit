package com.invatech.pockit.ui.home

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.lifecycle.viewmodel.compose.viewModel
import com.invatech.pockit.ui.common.design.PockitPushedScreen
import com.invatech.pockit.ui.home.components.GamificationDashboard
import com.invatech.pockit.ui.theme.PockitColors
import com.invatech.pockit.ui.theme.PockitSpacing

@Composable
fun ExperienceScreen(
    onBack: () -> Unit,
    onLogExpense: () -> Unit,
    onSaveToGoal: () -> Unit,
    gamificationViewModel: GamificationViewModel = viewModel()
) {
    val state by gamificationViewModel.uiState.collectAsState()
    PockitPushedScreen(
        title = "Your experience",
        subtitle = "Complete money missions and grow your level",
        onBack = onBack
    ) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(PockitSpacing.screen),
            verticalArrangement = androidx.compose.foundation.layout.Arrangement.spacedBy(PockitSpacing.md)
        ) {
            item {
                Text(
                    "Small money moves add up.",
                    color = PockitColors.text,
                    fontWeight = FontWeight.SemiBold
                )
            }
            item {
                GamificationDashboard(
                    state = state,
                    onLogExpense = onLogExpense,
                    onMoneyCheckIn = gamificationViewModel::completeMoneyCheckIn,
                    onSaveToGoal = onSaveToGoal
                )
            }
        }
    }
}
