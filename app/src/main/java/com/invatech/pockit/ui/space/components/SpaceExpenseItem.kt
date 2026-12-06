package com.invatech.pockit.ui.space.components

/*
 * Shared-bill/settlement row with payer, share and pending-state presentation.
 */

import com.invatech.pockit.ui.theme.PockitColors
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Schedule
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.invatech.pockit.ui.space.model.CurrentUserId
import com.invatech.pockit.ui.space.model.Member
import com.invatech.pockit.ui.space.model.OwedColor
import com.invatech.pockit.ui.space.model.SpaceExpense
import com.invatech.pockit.ui.space.util.formatMoney
import com.invatech.pockit.ui.theme.CocoaEspresso
import com.invatech.pockit.ui.theme.CocoaMuted
import com.invatech.pockit.ui.theme.ErrorRed

/**
 * Shared expense card using the active brand surface and semantic payment states.
 */
@Composable
fun SpaceExpenseItem(
    expense: SpaceExpense,
    members: Map<String, Member>,
    modifier: Modifier = Modifier
) {
    val payer = members[expense.paidById]
    val payerName = payer?.displayName ?: "Someone"
    val myShare = expense.shares[CurrentUserId]
    val isPendingSettlement = expense.isSettlement && !expense.isConfirmed

    val (statusText, statusColor) = when {
        isPendingSettlement -> "Pending confirmation" to ErrorRed
        expense.isSettlement -> "Settled up ✓" to PockitColors.success
        expense.paidById == CurrentUserId -> {
            val lent = expense.amount - (myShare ?: 0.0)
            if (lent > 0.005) "you lent ${formatMoney(lent)}" to PockitColors.success
            else "just you" to PockitColors.textMuted
        }
        myShare != null -> "you owe ${formatMoney(myShare)}" to PockitColors.warning
        else -> "not involved" to PockitColors.textMuted
    }

    val subtitle = if (expense.isSettlement) {
        val receiver = expense.shares.keys.firstOrNull()?.let { members[it] }
        if (isPendingSettlement) {
            "$payerName sent payment to ${receiver?.sentenceName ?: "someone"} • ${expense.dateLabel}"
        } else {
            "$payerName paid ${receiver?.sentenceName ?: "someone"} • ${expense.dateLabel}"
        }
    } else {
        "Paid by $payerName • ${expense.dateLabel}"
    }

    // Keep the card neutral; payment state belongs in its icon and amount.
    val (cardBg, avatarBg, iconTint) = run {
        when {
            isPendingSettlement -> Triple(
                PockitColors.surface, PockitColors.tintWarm, PockitColors.warning
            )
            expense.isSettlement -> Triple(
                PockitColors.surface, PockitColors.successSoft, PockitColors.success
            )
            expense.paidById == CurrentUserId -> Triple(
                PockitColors.surface, PockitColors.successSoft, PockitColors.success
            )
            myShare != null -> Triple(
                PockitColors.surface, PockitColors.tintWarm, PockitColors.warning
            )
            else -> Triple(
                PockitColors.surface, PockitColors.tintCool, PockitColors.info
            )
        }
    }

    val iconVector = when {
        isPendingSettlement -> Icons.Outlined.Schedule
        expense.isSettlement -> Icons.Outlined.CheckCircle
        else -> Icons.AutoMirrored.Outlined.ReceiptLong
    }

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(cardBg)
            .border(1.dp, PockitColors.border, RoundedCornerShape(24.dp))
    ) {
        Canvas(Modifier.matchParentSize()) {
            val back = Path().apply {
                moveTo(size.width * .46f, size.height)
                cubicTo(size.width * .62f, size.height * .62f, size.width * .78f, size.height * .94f, size.width, size.height * .48f)
                lineTo(size.width, size.height)
                close()
            }
            val front = Path().apply {
                moveTo(size.width * .67f, size.height)
                cubicTo(size.width * .80f, size.height * .74f, size.width * .91f, size.height * .98f, size.width, size.height * .68f)
                lineTo(size.width, size.height)
                close()
            }
            drawPath(back, iconTint.copy(alpha = .08f))
            drawPath(front, iconTint.copy(alpha = .14f))
            drawCircle(iconTint.copy(alpha = .06f), size.minDimension * .30f, Offset(size.width * .93f, size.height * .14f))
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 13.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(15.dp))
                .background(avatarBg),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = iconVector,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(23.dp)
            )
        }

        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = expense.title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = PockitColors.text,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 11.sp),
                color = PockitColors.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        Column(horizontalAlignment = Alignment.End) {
            Text(
                text = formatMoney(expense.amount),
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Black
                ),
                color = iconTint,
                modifier = Modifier
                    .clip(RoundedCornerShape(12.dp))
                    .background(iconTint.copy(alpha = .10f))
                    .padding(horizontal = 9.dp, vertical = 5.dp)
            )
            Spacer(modifier = Modifier.height(1.dp))
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelSmall.copy(
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Bold
                ),
                color = statusColor,
                maxLines = 1
            )
        }
    }
}
}
