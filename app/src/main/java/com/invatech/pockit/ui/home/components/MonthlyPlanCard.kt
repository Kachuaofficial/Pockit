package com.invatech.pockit.ui.home.components

import com.invatech.pockit.ui.theme.PockitColors
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowForward
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.EditCalendar
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.invatech.pockit.ui.common.motion.MotionSettings
import java.text.SimpleDateFormat
import java.util.Date

@Suppress("UNUSED_PARAMETER")
@Composable
fun MonthlyPlanCard(
    color: Color,
    hasBudget: Boolean,
    spentText: String,
    limitText: String,
    usedFraction: Float,
    percentUsed: Int,
    amountLeftText: String,
    isOver: Boolean,
    onNavigateToBudgets: () -> Unit,
    onPlanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    val month = SimpleDateFormat("MMMM yyyy", LocalConfiguration.current.locales[0]).format(Date())
    val motion by MotionSettings.enabled.collectAsState()
    val progress by animateFloatAsState(
        usedFraction.coerceIn(0f, 1f),
        animationSpec = if (motion) tween(450) else snap(),
        label = "monthly_budget_progress"
    )
    val coral = PockitColors.primary
    val ink = PockitColors.text
    val muted = PockitColors.textMuted
    val stateColor = when {
        isOver -> PockitColors.danger
        usedFraction >= .8f -> PockitColors.warning
        else -> PockitColors.success
    }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .shadow(1.dp, RoundedCornerShape(26.dp))
            .clip(RoundedCornerShape(26.dp))
            .background(PockitColors.surface)
            .padding(17.dp),
        verticalArrangement = Arrangement.spacedBy(13.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = RoundedCornerShape(14.dp), color = PockitColors.primarySoft, modifier = Modifier.size(43.dp)) {
                Icon(Icons.Outlined.CalendarMonth, null, tint = PockitColors.brandText, modifier = Modifier.padding(10.dp))
            }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f)) {
                Text("Monthly budget", fontSize = 19.sp, fontWeight = FontWeight.Black, color = ink)
                Text(month, fontSize = 12.sp, color = muted)
            }
            if (hasBudget) {
                Text(
                    when {
                        isOver -> "Over budget"
                        usedFraction >= .8f -> "Close to limit"
                        else -> "On track"
                    },
                    color = stateColor,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold
                )
            }
        }

        if (hasBudget) {
            Box(Modifier.fillMaxWidth().height(102.dp)) {
                Row(Modifier.fillMaxWidth(.70f).align(Alignment.CenterStart)) {
                    BudgetValue("Spent", spentText, PockitColors.brandText, Modifier.weight(1f))
                    BudgetValue("Budget", limitText, ink, Modifier.weight(1f))
                }
                BudgetIllustration(isOver, Modifier.align(Alignment.BottomEnd).size(width = 118.dp, height = 106.dp))
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.weight(1f).height(10.dp).clip(CircleShape),
                    color = if (isOver) stateColor else coral,
                    trackColor = PockitColors.border,
                    strokeCap = StrokeCap.Round
                )
                Spacer(Modifier.width(9.dp))
                Text("${percentUsed.coerceAtLeast(0)}%", fontSize = 12.sp, fontWeight = FontWeight.Black, color = ink)
            }
            Row(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                    .background(stateColor.copy(alpha = .09f)).padding(horizontal = 11.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Outlined.Info, null, tint = stateColor, modifier = Modifier.size(17.dp))
                Spacer(Modifier.width(7.dp))
                Text(
                    if (isOver) "$amountLeftText over budget" else "$amountLeftText left this month",
                    fontSize = 12.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = ink,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        } else {
            Box(Modifier.fillMaxWidth().height(112.dp)) {
                Column(Modifier.fillMaxWidth(.64f).align(Alignment.CenterStart), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("Set a monthly spending limit", fontSize = 18.sp, lineHeight = 21.sp, fontWeight = FontWeight.Black, color = ink)
                    Text("See what is safe to spend throughout the month.", fontSize = 12.sp, lineHeight = 16.sp, color = muted)
                }
                BudgetIllustration(false, Modifier.align(Alignment.BottomEnd).size(width = 118.dp, height = 106.dp))
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
            Button(
                onClick = onNavigateToBudgets,
                modifier = Modifier.weight(1f).height(50.dp),
                shape = RoundedCornerShape(16.dp),
                colors = ButtonDefaults.buttonColors(containerColor = coral, contentColor = PockitColors.onPrimary),
                contentPadding = PaddingValues(horizontal = 15.dp)
            ) {
                Text(if (hasBudget) "View budget" else "Set budget", modifier = Modifier.weight(1f), fontWeight = FontWeight.Bold)
                Icon(Icons.AutoMirrored.Outlined.ArrowForward, null, Modifier.size(19.dp))
            }
            Surface(shape = RoundedCornerShape(16.dp), color = PockitColors.primarySoft, shadowElevation = 0.dp) {
                IconButton(onClick = onPlanner, modifier = Modifier.size(50.dp)) {
                    Icon(Icons.Outlined.EditCalendar, "Open pocket planner", tint = PockitColors.brandText)
                }
            }
        }
    }
}

@Composable
private fun BudgetIllustration(over: Boolean, modifier: Modifier = Modifier) {
    Box(modifier, contentAlignment = Alignment.BottomCenter) {
        val soft = PockitColors.primarySoft
        val cream = PockitColors.elevated
        Canvas(Modifier.matchParentSize()) {
            val back = Path().apply {
                moveTo(size.width * .08f, size.height * .88f)
                cubicTo(size.width * .03f, size.height * .48f, size.width * .28f, size.height * .15f, size.width * .67f, size.height * .20f)
                cubicTo(size.width * .98f, size.height * .24f, size.width * 1.03f, size.height * .60f, size.width * .90f, size.height * .88f)
                close()
            }
            val middle = Path().apply {
                moveTo(size.width * .20f, size.height * .96f)
                cubicTo(size.width * .05f, size.height * .67f, size.width * .30f, size.height * .37f, size.width * .60f, size.height * .40f)
                cubicTo(size.width * .91f, size.height * .43f, size.width * .97f, size.height * .72f, size.width * .82f, size.height * .96f)
                close()
            }
            drawPath(back, soft.copy(alpha = .72f))
            drawPath(middle, cream.copy(alpha = .62f))
            drawCircle(soft.copy(alpha = .34f), size.minDimension * .22f, Offset(size.width * .80f, size.height * .28f))
        }
        Icon(
            if (over) Icons.Outlined.Info else Icons.Outlined.CalendarMonth,
            contentDescription = null,
            modifier = Modifier.align(Alignment.Center).size(50.dp),
            tint = PockitColors.brandText
        )
    }
}

@Composable
private fun BudgetValue(label: String, value: String, color: Color, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(label, fontSize = 11.sp, color = PockitColors.textMuted)
        Text(value, fontSize = 20.sp, lineHeight = 24.sp, fontWeight = FontWeight.Black, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}
