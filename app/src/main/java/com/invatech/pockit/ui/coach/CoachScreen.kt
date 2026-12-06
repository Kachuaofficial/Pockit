package com.invatech.pockit.ui.coach

/*
 * Coach screen (route "coach"): Momo with today's tips (dismiss per tip), a short history
 * of what Momo has said, and the coach notification setting (Off / Daily / Weekly).
 */

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import com.invatech.pockit.data.coach.CoachNotifyMode
import com.invatech.pockit.domain.coach.CoachAction
import com.invatech.pockit.ui.common.design.PockitFilterPill
import com.invatech.pockit.ui.common.design.PockitGroupLabel
import com.invatech.pockit.ui.common.design.PockitListDivider
import com.invatech.pockit.ui.common.design.PockitListGroup
import com.invatech.pockit.ui.common.design.PockitPushedScreen
import com.invatech.pockit.ui.common.mascot.Momo
import com.invatech.pockit.ui.common.mascot.MomoMood
import com.invatech.pockit.ui.theme.PockitColors
import com.invatech.pockit.ui.theme.PockitRadius
import com.invatech.pockit.ui.theme.PockitSpacing
import java.text.SimpleDateFormat
import java.util.Date

@Composable
fun CoachScreen(
    onBack: () -> Unit,
    onAction: (CoachAction) -> Unit,
    coach: CoachViewModel = viewModel()
) {
    val state by coach.state.collectAsState()
    val owner = LocalLifecycleOwner.current
    DisposableEffect(owner) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) coach.refresh() }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    val locale = LocalConfiguration.current.locales[0]
    val timeFormat = SimpleDateFormat("d MMM, h:mm a", locale)

    PockitPushedScreen(title = "Momo's coach", subtitle = "Tips from your own numbers", onBack = onBack) {
        LazyColumn(
            Modifier.fillMaxSize(),
            contentPadding = PaddingValues(horizontal = PockitSpacing.screen, vertical = PockitSpacing.md),
            verticalArrangement = Arrangement.spacedBy(PockitSpacing.md)
        ) {
            item {
                Surface(Modifier.fillMaxWidth(), shape = PockitRadius.cardShape, color = PockitColors.primarySoft) {
                    Column(Modifier.padding(PockitSpacing.xl), horizontalAlignment = Alignment.CenterHorizontally) {
                        val top = state.top
                        Momo(
                            modifier = Modifier.size(150.dp),
                            mood = top?.tone?.momoMood() ?: if (state.loading) MomoMood.NEUTRAL else MomoMood.HAPPY,
                            celebrateKey = top?.id?.takeIf { top.tone == com.invatech.pockit.domain.coach.CoachTone.CELEBRATE }
                        )
                        Text(
                            when {
                                state.loading -> "Checking your numbers…"
                                top == null -> "All caught up!"
                                else -> "${state.tips.size} tip${if (state.tips.size == 1) "" else "s"} for today"
                            },
                            Modifier.padding(top = PockitSpacing.sm),
                            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, color = PockitColors.onPrimarySoft
                        )
                        Text(
                            if (top == null && !state.loading) "Nothing needs your attention. Tap me for a headpat!"
                            else "Everything here is worked out on your phone from your own entries.",
                            style = MaterialTheme.typography.bodyMedium, color = PockitColors.onPrimarySoft, textAlign = TextAlign.Center
                        )
                    }
                }
            }
            items(state.tips, key = { it.id }) { tip ->
                CoachTipCard(
                    tip = tip,
                    onAction = onAction,
                    onDismiss = { coach.dismiss(tip) },
                    modifier = Modifier.animateItem()
                )
            }
            item { PockitGroupLabel("Coach notifications") }
            item {
                PockitListGroup {
                    Column(Modifier.padding(horizontal = PockitSpacing.lg, vertical = PockitSpacing.md), verticalArrangement = Arrangement.spacedBy(PockitSpacing.sm)) {
                        Text("One short nudge from Momo, between 9 am and 9 pm.", style = MaterialTheme.typography.bodyMedium, color = PockitColors.textMuted)
                        Row(horizontalArrangement = Arrangement.spacedBy(PockitSpacing.sm)) {
                            listOf(CoachNotifyMode.OFF to "Off", CoachNotifyMode.DAILY to "Daily", CoachNotifyMode.WEEKLY to "Weekly").forEach { (mode, label) ->
                                PockitFilterPill(label, state.notifyMode == mode, onClick = { coach.setNotifyMode(mode) })
                            }
                        }
                    }
                }
            }
            if (state.history.isNotEmpty()) {
                item { PockitGroupLabel("Recently from Momo") }
                item {
                    PockitListGroup {
                        state.history.forEachIndexed { index, item ->
                            Row(
                                Modifier.fillMaxWidth().padding(horizontal = PockitSpacing.lg, vertical = PockitSpacing.md),
                                horizontalArrangement = Arrangement.spacedBy(PockitSpacing.md),
                                verticalAlignment = Alignment.Top
                            ) {
                                ToneDot(item.tone, Modifier.padding(top = 7.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(item.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, color = PockitColors.text)
                                    Text(item.message, style = MaterialTheme.typography.bodySmall, color = PockitColors.textMuted)
                                    Text(timeFormat.format(Date(item.atMillis)), style = MaterialTheme.typography.labelSmall, color = PockitColors.textSubtle)
                                }
                            }
                            if (index < state.history.lastIndex) PockitListDivider()
                        }
                    }
                }
            }
        }
    }
}
