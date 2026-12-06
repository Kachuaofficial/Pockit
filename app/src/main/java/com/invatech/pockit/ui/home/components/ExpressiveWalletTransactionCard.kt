package com.invatech.pockit.ui.home.components

/*
 * Personal transaction row (mockup style) with caller-provided edit/delete actions.
 */

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.collectAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Cake
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Eco
import androidx.compose.material.icons.outlined.Fastfood
import androidx.compose.material.icons.outlined.Flight
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.LocalHospital
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Movie
import androidx.compose.material.icons.outlined.Paid
import androidx.compose.material.icons.outlined.ReceiptLong
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.School
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.SportsEsports
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.invatech.pockit.domain.Money
import com.invatech.pockit.ui.common.motion.rememberPressScale
import com.invatech.pockit.ui.home.HomeTransactionUi
import com.invatech.pockit.ui.home.model.WalletTransactionType
import com.invatech.pockit.ui.theme.PockitColors
import com.invatech.pockit.ui.theme.PockitPalette
import com.invatech.pockit.ui.theme.LocalPockitPalette
import com.invatech.pockit.ui.theme.CocoaEspresso
import com.invatech.pockit.ui.theme.CocoaMuted
import com.invatech.pockit.ui.theme.CocoaSoft
import com.invatech.pockit.ui.theme.ExpenseRed
import com.invatech.pockit.ui.theme.IncomeGreen
import com.invatech.pockit.ui.theme.PastelApricot
import com.invatech.pockit.ui.theme.PastelLilac
import com.invatech.pockit.ui.theme.PastelMint
import com.invatech.pockit.ui.theme.PastelPeach
import com.invatech.pockit.ui.theme.PastelPink
import com.invatech.pockit.ui.theme.PastelSky
import com.invatech.pockit.ui.theme.PastelYellow
import com.invatech.pockit.ui.theme.WarmBorder
import java.text.SimpleDateFormat
import java.util.Locale

/**
 * Mockup transaction row for wallet entries (Home recent list and Transactions). Tap edits;
 * long-press opens the Edit / Delete menu. [showDay] adds "Today"/"Yesterday"/date to the meta
 * line; grouped lists that already show a date header pass false. [showDivider] separates it
 * from the next row (false for the last one).
 */
@Composable
fun ExpressiveWalletTransactionCard(
    transaction: HomeTransactionUi,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    titleModifier: Modifier = Modifier,
    amountModifier: Modifier = Modifier,
    showDay: Boolean = true,
    showDivider: Boolean = false
) {
    val isIncome = transaction.type == WalletTransactionType.INCOME
    val locale = androidx.compose.ui.platform.LocalConfiguration.current.locales[0]
    val meta = remember(transaction.createdAt, transaction.category, showDay, locale) {
        val date = transaction.createdAt?.toDate()
        val time = date?.let { SimpleDateFormat("h:mm a", locale).format(it) }
        val day = date?.let { relativeDay(it, locale) }
        val whenText = when {
            date == null -> "Just now"
            !showDay -> time
            day == "Today" -> "Today, $time"
            else -> day
        }
        listOf(transaction.category.ifBlank { if (isIncome) "Income" else "Other" }, whenText).joinToString(" · ")
    }
    var menu by remember { mutableStateOf(false) }
    Box(modifier) {
        com.invatech.pockit.ui.common.design.PockitTransactionRow(
            title = transaction.title.ifBlank { transaction.category },
            meta = meta,
            amountPaise = transaction.amountPaise,
            isIncome = isIncome,
            icon = com.invatech.pockit.ui.common.design.pockitCategoryIcon(transaction.category, isIncome),
            onClick = onClick ?: onEdit,
            onLongClick = { menu = true },
            titleModifier = titleModifier,
            amountModifier = amountModifier,
            showDivider = showDivider
        )
        DropdownMenu(menu, { menu = false }, modifier = Modifier.align(Alignment.TopEnd)) {
            DropdownMenuItem(text = { Text("Edit entry") }, leadingIcon = { Icon(Icons.Outlined.Edit, null) }, onClick = { menu = false; onEdit() })
            DropdownMenuItem(
                text = { Text("Delete entry", color = PockitColors.danger) },
                leadingIcon = { Icon(Icons.Outlined.DeleteOutline, null, tint = PockitColors.danger) },
                onClick = { menu = false; onDelete() }
            )
        }
    }
}

private fun relativeDay(date: java.util.Date, locale: Locale): String {
    val day = java.util.Calendar.getInstance().apply { time = date }
    val today = java.util.Calendar.getInstance()
    fun same(a: java.util.Calendar, b: java.util.Calendar) =
        a.get(java.util.Calendar.YEAR) == b.get(java.util.Calendar.YEAR) && a.get(java.util.Calendar.DAY_OF_YEAR) == b.get(java.util.Calendar.DAY_OF_YEAR)
    if (same(day, today)) return "Today"
    today.add(java.util.Calendar.DAY_OF_YEAR, -1)
    if (same(day, today)) return "Yesterday"
    return SimpleDateFormat("d MMM", locale).format(date)
}
