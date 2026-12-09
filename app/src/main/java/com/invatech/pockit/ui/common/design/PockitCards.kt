package com.invatech.pockit.ui.common.design

/*
 * Building blocks of the 2026-12 mockup design system: tab-page headers with an eyebrow, white
 * circular action buttons, beige icon tiles with outlined icons, flat transaction rows, filter
 * pills, grouped settings lists, the charcoal/plum hero cards and tonal status banners.
 * Every colour comes from PockitColors; shapes and spacing from PockitTokens.
 */

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Checkroom
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LocalCafe
import androidx.compose.material.icons.outlined.LocalHospital
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material.icons.outlined.Train
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.invatech.pockit.domain.Money
import com.invatech.pockit.ui.common.motion.pockitIconMotion
import com.invatech.pockit.ui.theme.PockitColors
import com.invatech.pockit.ui.theme.PockitIconSize
import com.invatech.pockit.ui.theme.PockitRadius
import com.invatech.pockit.ui.theme.PockitSpacing

/**
 * Top of a bottom-tab page: small uppercase eyebrow, large title, optional subtitle and trailing
 * circular actions (see [PockitCircleButton]).
 */
@Composable
fun PockitTabHeader(
    title: String,
    modifier: Modifier = Modifier,
    eyebrow: String? = null,
    subtitle: String? = null,
    actions: @Composable RowScope.() -> Unit = {}
) {
    Row(modifier.fillMaxWidth().padding(top = PockitSpacing.sm), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            if (!eyebrow.isNullOrBlank()) Text(
                eyebrow.uppercase(),
                style = MaterialTheme.typography.labelMedium,
                letterSpacing = .6.sp,
                color = PockitColors.textMuted
            )
            Text(
                title,
                style = MaterialTheme.typography.headlineLarge,
                fontWeight = FontWeight.SemiBold,
                color = PockitColors.text,
                modifier = Modifier.semantics { heading() }
            )
            if (!subtitle.isNullOrBlank()) Text(subtitle, style = MaterialTheme.typography.bodyMedium, color = PockitColors.textMuted)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(PockitSpacing.sm), verticalAlignment = Alignment.CenterVertically) {
            com.invatech.pockit.ui.common.mascot.ScreenMascotBadge(size = 52.dp)
            actions()
        }
    }
}

/** White circular icon button (search, bell, add, filter) with an optional unread badge. */
@Composable
fun PockitCircleButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badgeCount: Int = 0,
    size: Dp = 52.dp
) {
    val source = remember { MutableInteractionSource() }
    Surface(onClick = onClick, modifier = modifier.size(size), shape = CircleShape, color = PockitColors.surface, contentColor = PockitColors.text, interactionSource = source) {
        Box(contentAlignment = Alignment.Center) {
            if (badgeCount > 0) BadgedBox(badge = {
                Badge(containerColor = PockitColors.danger, contentColor = PockitColors.onDanger) {
                    Text(if (badgeCount > 99) "99+" else "$badgeCount")
                }
            }) { Icon(icon, contentDescription, Modifier.size(PockitIconSize.lg).pockitIconMotion(source)) }
            else Icon(icon, contentDescription, Modifier.size(PockitIconSize.lg).pockitIconMotion(source))
        }
    }
}

/** Rounded-square tonal tile holding an outlined line icon (transaction and list leading icon). */
@Composable
fun PockitIconTile(
    icon: ImageVector,
    modifier: Modifier = Modifier,
    container: Color = PockitColors.elevated,
    tint: Color = PockitColors.text,
    size: Dp = 48.dp,
    interactionSource: InteractionSource? = null
) {
    Surface(modifier = modifier.size(size), shape = RoundedCornerShape(size * .3f), color = container) {
        Box(contentAlignment = Alignment.Center) {
            Icon(icon, null, Modifier.size(size * .5f).then(if (interactionSource != null) Modifier.pockitIconMotion(interactionSource) else Modifier), tint = tint)
        }
    }
}

/** Outlined line icon for a wallet category; income without a specific category shows a download arrow. */
fun pockitCategoryIcon(category: String, isIncome: Boolean = false): ImageVector {
    val c = category.lowercase().trim()
    return when {
        c.contains("coffee") || c.contains("cafe") || c.contains("chai") || c.contains("drink") -> Icons.Outlined.LocalCafe
        c.contains("food") || c.contains("eat") || c.contains("rest") || c.contains("dinner") || c.contains("lunch") -> Icons.Outlined.Restaurant
        c.contains("grocer") || c.contains("kirana") || c.contains("market") -> Icons.Outlined.ShoppingBag
        c.contains("bill") || c.contains("util") || c.contains("elect") || c.contains("rent") && !c.contains("parent") -> Icons.AutoMirrored.Outlined.ReceiptLong
        c.contains("recharge") || c.contains("mobile") || c.contains("phone") -> Icons.Outlined.PhoneAndroid
        c.contains("metro") || c.contains("train") || c.contains("transport") || c.contains("bus") -> Icons.Outlined.Train
        c.contains("cab") || c.contains("auto") || c.contains("car") || c.contains("fuel") || c.contains("petrol") -> Icons.Outlined.DirectionsCar
        c.contains("travel") || c.contains("trip") || c.contains("flight") -> Icons.Outlined.Flight
        c.contains("educ") || c.contains("school") || c.contains("college") || c.contains("exam") || c.contains("fee") || c.contains("book") -> Icons.Outlined.School
        c.contains("health") || c.contains("med") || c.contains("pharm") || c.contains("doctor") -> Icons.Outlined.LocalHospital
        c.contains("movie") || c.contains("ent") || c.contains("fun") -> Icons.Outlined.Movie
        c.contains("game") -> Icons.Outlined.SportsEsports
        c.contains("cloth") || c.contains("fashion") -> Icons.Outlined.Checkroom
        c.contains("shop") || c.contains("store") -> Icons.Outlined.ShoppingBag
        c.contains("home") || c.contains("house") -> Icons.Outlined.Home
        isIncome || c.contains("income") || c.contains("salary") || c.contains("allowance") -> Icons.Outlined.Download
        else -> Icons.Outlined.Payments
    }
}

/** Signed amount text: "−₹1,240" for money out, "+₹65,000" for money in. */
fun pockitSignedAmount(amountPaise: Long, isIncome: Boolean): String =
    (if (isIncome) "+" else "−") + Money.format(amountPaise)

/**
 * Flat transaction row from the mockups: icon tile, title, "Category · time" meta and a signed
 * amount (income green, expense in body text). Long-press calls [onLongClick] (edit/delete menu).
 * [showDivider] draws a hairline under the row, inset to the text start; lists pass false for the last row.
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun PockitTransactionRow(
    title: String,
    meta: String,
    amountPaise: Long,
    isIncome: Boolean,
    icon: ImageVector,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    titleModifier: Modifier = Modifier,
    amountModifier: Modifier = Modifier,
    showDivider: Boolean = false,
    trailing: @Composable (() -> Unit)? = null
) {
    val source = remember { MutableInteractionSource() }
    Column(modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 64.dp)
                .clip(PockitRadius.tileShape)
                .then(
                    if (onClick != null || onLongClick != null) Modifier.combinedClickable(
                        interactionSource = source,
                        indication = ripple(),
                        onClick = { onClick?.invoke() },
                        onLongClick = onLongClick
                    ) else Modifier
                )
                .padding(vertical = PockitSpacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(PockitSpacing.lg)
        ) {
            PockitIconTile(icon, interactionSource = source)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    title, modifier = titleModifier, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Medium,
                    color = PockitColors.text, maxLines = 1, overflow = TextOverflow.Ellipsis
                )
                Text(meta, style = MaterialTheme.typography.bodySmall, color = PockitColors.textMuted, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Text(
                pockitSignedAmount(amountPaise, isIncome),
                modifier = amountModifier,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (isIncome) PockitColors.success else PockitColors.text,
                maxLines = 1
            )
            trailing?.invoke()
        }
        if (showDivider) {
            // Icon tile (48dp) + row gap keeps the line aligned with the title text.
            HorizontalDivider(Modifier.padding(start = 48.dp + PockitSpacing.lg), thickness = 1.5.dp, color = PockitColors.textMuted.copy(alpha = .12f))
        }
    }
}

/** Filter pill: yellow when selected, white otherwise. */
@Composable
fun PockitFilterPill(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier) {
    Surface(
        onClick = onClick,
        modifier = modifier.heightIn(min = 44.dp),
        shape = PockitRadius.pillShape,
        color = if (selected) PockitColors.primary else PockitColors.surface,
        contentColor = if (selected) PockitColors.onPrimary else PockitColors.text
    ) {
        Box(Modifier.padding(horizontal = 20.dp, vertical = 12.dp), contentAlignment = Alignment.Center) {
            Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold)
        }
    }
}

/** Small uppercase label above a settings group ("ACCOUNT"). */
@Composable
fun PockitGroupLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text.uppercase(), modifier.padding(top = PockitSpacing.sm, bottom = PockitSpacing.xs),
        style = MaterialTheme.typography.labelMedium, letterSpacing = .6.sp, color = PockitColors.textMuted
    )
}

/** White rounded group of rows; rows are separated by hairline dividers. */
@Composable
fun PockitListGroup(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(modifier.fillMaxWidth(), shape = PockitRadius.cardShape, color = PockitColors.surface) {
        Column(Modifier.padding(vertical = PockitSpacing.xs), content = content)
    }
}

/** One row of a [PockitListGroup]: optional leading icon, label/description, value and chevron or trailing slot. */
@Composable
fun PockitListRow(
    label: String,
    modifier: Modifier = Modifier,
    description: String? = null,
    value: String? = null,
    icon: ImageVector? = null,
    labelColor: Color = PockitColors.text,
    onClick: (() -> Unit)? = null,
    trailing: @Composable (() -> Unit)? = null
) {
    val source = remember { MutableInteractionSource() }
    val rowModifier = if (onClick != null) modifier.fillMaxWidth().clip(PockitRadius.tileShape).clickable(
        interactionSource = source,
        indication = ripple(),
        onClick = onClick
    ) else modifier.fillMaxWidth()
    Row(
        rowModifier.heightIn(min = 56.dp).padding(horizontal = PockitSpacing.lg, vertical = PockitSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(PockitSpacing.md)
    ) {
        if (icon != null) PockitIconTile(icon, size = 40.dp, interactionSource = source)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Normal, color = labelColor)
            if (!description.isNullOrBlank()) Text(description, style = MaterialTheme.typography.bodySmall, color = PockitColors.textMuted)
        }
        if (!value.isNullOrBlank()) Text(value, style = MaterialTheme.typography.bodySmall, color = PockitColors.textMuted)
        when {
            trailing != null -> trailing()
            onClick != null -> Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, null, tint = PockitColors.textMuted)
        }
    }
}

/** Divider between [PockitListRow]s. */
@Composable
fun PockitListDivider() = HorizontalDivider(Modifier.padding(horizontal = PockitSpacing.lg), color = PockitColors.divider)

/** Dark charcoal hero card (balance, profile identity). Content should use PockitColors.onHero roles. */
@Composable
fun PockitHeroCard(
    modifier: Modifier = Modifier,
    color: Color = PockitColors.hero,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val inner: @Composable () -> Unit = {
        Column(Modifier.padding(PockitSpacing.xl), verticalArrangement = Arrangement.spacedBy(PockitSpacing.md), content = content)
    }
    if (onClick != null) Surface(onClick = onClick, modifier = modifier.fillMaxWidth(), shape = PockitRadius.heroShape, color = color) { inner() }
    else Surface(modifier = modifier.fillMaxWidth(), shape = PockitRadius.heroShape, color = color) { inner() }
}

/** Tone of a [PockitStatusBanner]. */
enum class PockitTone { Success, Warning, Danger, Neutral }

/** Tonal banner such as "Looking good this month" with an outlined icon, title and message. */
@Composable
fun PockitStatusBanner(
    icon: ImageVector,
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    tone: PockitTone = PockitTone.Neutral,
    onClick: (() -> Unit)? = null,
    mascot: com.invatech.pockit.ui.common.mascot.MomoMood? = null,
    suzu: com.invatech.pockit.ui.common.mascot.SuzuMood? = null
) {
    val source = remember { MutableInteractionSource() }
    val (container, accent) = when (tone) {
        PockitTone.Success -> PockitColors.successSoft to PockitColors.success
        PockitTone.Warning -> PockitColors.warningSoft to PockitColors.warning
        PockitTone.Danger -> PockitColors.dangerSoft to PockitColors.danger
        PockitTone.Neutral -> PockitColors.elevated to PockitColors.text
    }
    val body: @Composable () -> Unit = {
        Row(
            Modifier.padding(horizontal = PockitSpacing.lg, vertical = PockitSpacing.md),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(PockitSpacing.md)
        ) {
            if (mascot != null || suzu != null) com.invatech.pockit.ui.common.mascot.MascotSlot(
                mascot, suzu, 48.dp,
                shiver = mascot == com.invatech.pockit.ui.common.mascot.MomoMood.WORRIED || suzu == com.invatech.pockit.ui.common.mascot.SuzuMood.SAD,
                interactive = false,
                contentDescription = ""
            )
            else Icon(icon, null, tint = accent, modifier = Modifier.size(PockitIconSize.lg).pockitIconMotion(source))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = if (tone == PockitTone.Neutral) PockitColors.text else accent)
                Text(message, style = MaterialTheme.typography.bodySmall, color = PockitColors.textMuted)
            }
        }
    }
    if (onClick != null) Surface(onClick = onClick, modifier = modifier.fillMaxWidth(), shape = PockitRadius.cardShape, color = container, interactionSource = source) { body() }
    else Surface(modifier = modifier.fillMaxWidth(), shape = PockitRadius.cardShape, color = container) { body() }
}
