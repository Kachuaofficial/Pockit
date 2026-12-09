package com.invatech.pockit.ui.layout

/*
 * Visual side of the layout model: icons for sections, shortcuts, presets and tabs, the tab-bar
 * order for a layout, and the Home "Shortcuts" row (whose last tile, All tools, is always there).
 * Colours come from PockitColors roles only.
 */

import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.EventNote
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.Event
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.MarkEmailUnread
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material.icons.outlined.ShowChart
import androidx.compose.material.icons.outlined.TipsAndUpdates
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.invatech.pockit.domain.layout.HomeSection
import com.invatech.pockit.domain.layout.LayoutPreset
import com.invatech.pockit.domain.layout.LayoutShortcut
import com.invatech.pockit.domain.layout.LayoutTab
import com.invatech.pockit.ui.common.design.PockitIconTile
import com.invatech.pockit.ui.common.design.SectionHeader
import com.invatech.pockit.ui.navigation.Screen
import com.invatech.pockit.ui.theme.PockitColors
import com.invatech.pockit.ui.theme.PockitRadius
import com.invatech.pockit.ui.theme.PockitSpacing

val HomeSection.icon: ImageVector
    get() = when (this) {
        HomeSection.SHORTCUTS -> Icons.Outlined.Apps
        HomeSection.COACH -> Icons.Outlined.TipsAndUpdates
        HomeSection.NEXT_BILL -> Icons.Outlined.Event
        HomeSection.EXPERIENCE -> Icons.Outlined.EmojiEvents
        HomeSection.RECENT -> Icons.AutoMirrored.Outlined.ReceiptLong
        HomeSection.BUDGET -> Icons.Outlined.PieChart
    }

val LayoutShortcut.icon: ImageVector
    get() = when (this) {
        LayoutShortcut.INSIGHTS -> Icons.Outlined.Insights
        LayoutShortcut.BUDGETS -> Icons.Outlined.PieChart
        LayoutShortcut.GOALS -> Icons.Outlined.TrackChanges
        LayoutShortcut.PLANNER -> Icons.AutoMirrored.Outlined.EventNote
        LayoutShortcut.GROUPS -> Icons.Outlined.Group
        LayoutShortcut.FRIENDS -> Icons.Outlined.People
        LayoutShortcut.BILLS -> Icons.AutoMirrored.Outlined.ReceiptLong
        LayoutShortcut.DEBT -> Icons.Outlined.AccountBalance
        LayoutShortcut.UPI_REVIEW -> Icons.Outlined.MarkEmailUnread
        LayoutShortcut.WEALTH -> Icons.Outlined.ShowChart
        LayoutShortcut.REPORTS -> Icons.Outlined.FileDownload
        LayoutShortcut.COACH -> Icons.Outlined.TipsAndUpdates
    }

val LayoutPreset.icon: ImageVector
    get() = when (this) {
        LayoutPreset.BALANCED -> Icons.Outlined.Dashboard
        LayoutPreset.TRACK_SPENDING -> Icons.AutoMirrored.Outlined.ReceiptLong
        LayoutPreset.SPLIT_WITH_FRIENDS -> Icons.Outlined.Group
        LayoutPreset.BILLS_AND_SAVINGS -> Icons.Outlined.Savings
    }

val LayoutTab.screen: Screen
    get() = when (this) {
        LayoutTab.TRANSACTIONS -> Screen.Transactions
        LayoutTab.GROUPS -> Screen.Groups
        LayoutTab.MONEY -> Screen.MoneyTools
    }

/** Bottom-bar order for a layout: Home first and Profile last are fixed. */
fun tabBarScreens(tabs: List<LayoutTab>): List<Screen> = listOf(Screen.Home) + tabs.map { it.screen } + Screen.Profile

/** Route of the fixed "All tools" page. */
const val ALL_TOOLS_ROUTE = "all_tools"

/** Route of the Customize Layout editor opened from Profile. */
const val CUSTOMIZE_LAYOUT_ROUTE = "customize_layout"

/** Home's Shortcuts row: the chosen shortcuts in order, then the fixed All tools tile. */
@Composable
fun HomeShortcutsSection(
    shortcuts: List<LayoutShortcut>,
    onOpen: (LayoutShortcut) -> Unit,
    onAllTools: () -> Unit,
    onEdit: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(PockitSpacing.sm)) {
        SectionHeader(title = "Shortcuts", actionLabel = "Edit", onAction = onEdit)
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(PockitSpacing.sm),
            contentPadding = PaddingValues(end = PockitSpacing.sm)
        ) {
            items(shortcuts, key = { it.id }) { shortcut ->
                ShortcutTile(shortcut.title, shortcut.icon, onClick = { onOpen(shortcut) }, Modifier.animateItem())
            }
            item(key = "all_tools") {
                ShortcutTile("All tools", Icons.Outlined.Apps, onClick = onAllTools, highlighted = true)
            }
        }
    }
}

@Composable
private fun ShortcutTile(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    highlighted: Boolean = false
) {
    val source = remember { MutableInteractionSource() }
    Surface(
        onClick = onClick,
        modifier = modifier.width(76.dp).semantics { role = Role.Button },
        shape = PockitRadius.tileShape,
        color = PockitColors.surface,
        interactionSource = source
    ) {
        Column(
            Modifier.padding(vertical = PockitSpacing.md, horizontal = PockitSpacing.xs),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(PockitSpacing.sm)
        ) {
            PockitIconTile(
                icon = icon,
                size = 40.dp,
                container = if (highlighted) PockitColors.primary else PockitColors.elevated,
                tint = if (highlighted) PockitColors.onPrimary else PockitColors.text,
                interactionSource = source
            )
            Text(
                label,
                style = MaterialTheme.typography.labelMedium,
                color = PockitColors.text,
                textAlign = TextAlign.Center,
                maxLines = 2
            )
        }
    }
}
