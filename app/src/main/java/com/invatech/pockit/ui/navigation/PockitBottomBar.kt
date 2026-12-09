package com.invatech.pockit.ui.navigation

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.selectableGroup
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.invatech.pockit.ui.common.motion.MotionSettings
import com.invatech.pockit.ui.common.motion.pockitIconMotion
import com.invatech.pockit.ui.theme.PockitColors

/**
 * Mockup bottom navigation: five equal destinations on a flat surface bar. The active tab gets a
 * yellow pill behind its outlined icon and a bold label; colours are semantic roles only.
 * [screens] is the account's Customize Layout order (Home first and Profile last are fixed).
 */
@Composable
fun PockitBottomBar(
    currentRoute: String?,
    onNavigate: (Screen) -> Unit,
    modifier: Modifier = Modifier,
    screens: List<Screen> = bottomBarScreens,
) {
    val motion by MotionSettings.enabled.collectAsState()

    Surface(
        modifier = modifier.fillMaxWidth(),
        color = PockitColors.surface,
        contentColor = PockitColors.text,
    ) {
        Row(
            modifier = Modifier
                .navigationBarsPadding()
                .selectableGroup()
                .semantics { selectableGroup() }
                .padding(horizontal = 4.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            screens.forEach { screen ->
                val selected = currentRoute == screen.route
                val source = remember(screen.route) { MutableInteractionSource() }
                val pillColor by animateColorAsState(
                    targetValue = if (selected) PockitColors.primary else PockitColors.surface,
                    animationSpec = tween(if (motion) 220 else 0),
                    label = "navigation_pill_${screen.route}",
                )
                val iconColor by animateColorAsState(
                    targetValue = if (selected) PockitColors.onPrimary else PockitColors.textMuted,
                    animationSpec = tween(if (motion) 180 else 0),
                    label = "navigation_icon_${screen.route}",
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(16.dp))
                        .selectable(
                            selected = selected,
                            role = Role.Tab,
                            interactionSource = source,
                            indication = null,
                            onClick = { if (!selected) onNavigate(screen) },
                        )
                        .padding(vertical = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Box(
                        Modifier
                            .size(width = 56.dp, height = 32.dp)
                            .background(pillColor, RoundedCornerShape(50)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = screen.icon,
                            contentDescription = null,
                            modifier = Modifier.size(22.dp).pockitIconMotion(source, selected),
                            tint = iconColor,
                        )
                    }
                    Text(
                        text = screen.label,
                        style = MaterialTheme.typography.labelMedium,
                        fontSize = 11.sp,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                        color = if (selected) PockitColors.text else PockitColors.textMuted,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}
