package com.invatech.pockit.ui.space.components

/*
 * Displays members and reports member actions; authorization and persistence remain with the parent/repository.
 */

import androidx.compose.foundation.background
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.foundation.layout.defaultMinSize
import com.invatech.pockit.ui.common.motion.pockitSharedElement
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.invatech.pockit.ui.space.model.Member
import com.invatech.pockit.ui.theme.OwedColor
import com.invatech.pockit.ui.space.util.formatMoney
import com.invatech.pockit.ui.theme.ErrorRed
import com.invatech.pockit.ui.theme.ErrorSoft
import com.invatech.pockit.ui.theme.Ink
import com.invatech.pockit.ui.theme.Mint
import com.invatech.pockit.ui.theme.PockitColors

@Composable
fun MembersCard(
    members: List<Member>,
    balances: Map<String, Double>,
    isCreator: Boolean = false,
    creatorId: String = "",
    isHousehold: Boolean = false,
    onRemoveMember: (Member) -> Unit = {},
    modifier: Modifier = Modifier,
    onMemberClick: ((Member) -> Unit)? = null,
    sharedKeyPrefix: String? = null
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(28.dp),
        border = BorderStroke(1.dp, PockitColors.border),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = if (isHousehold) "Household Members (${members.size})" else "Members (${members.size})",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )

            members.forEach { member ->
                val balance = balances[member.id] ?: 0.0
                val (statusText, statusColor) = if (isHousehold) {
                    "Household Partner" to MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    when {
                        balance > 0.5 -> "gets back ${formatMoney(balance)}" to OwedColor
                        balance < -0.5 -> "owes ${formatMoney(-balance)}" to ErrorRed
                        else -> "settled up" to MaterialTheme.colorScheme.onSurfaceVariant
                    }
                }

                val isThisMemberCreator = member.id == creatorId || (creatorId.isEmpty() && member == members.firstOrNull())

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .then(
                            if (onMemberClick != null) Modifier.clickable(
                                onClickLabel = "Open ${member.displayName}'s details"
                            ) { onMemberClick(member) } else Modifier
                        )
                        .defaultMinSize(minHeight = 48.dp)
                        .padding(vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    MemberAvatar(
                        member = member,
                        size = 42.dp,
                        modifier = if (sharedKeyPrefix != null) Modifier.pockitSharedElement(
                            com.invatech.pockit.ui.common.motion.SharedKeys.memberAvatar(sharedKeyPrefix, member.id)
                        ) else Modifier
                    )

                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = member.displayName,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )

                            if (isThisMemberCreator) {
                                Surface(
                                    color = PockitColors.primarySoft,
                                    shape = CircleShape
                                ) {
                                    Text(
                                        text = "Creator",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = PockitColors.onPrimarySoft,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        Text(
                            text = statusText,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                            color = statusColor
                        )
                    }

                    // Only the creator can remove other members (cannot remove self / creator)
                    if (isCreator && !member.isYou && !isThisMemberCreator) {
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(ErrorSoft)
                                .clickable { onRemoveMember(member) },
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Close,
                                contentDescription = "Remove ${member.displayName}",
                                tint = ErrorRed,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    if (onMemberClick != null) Icon(
                        imageVector = Icons.Outlined.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
