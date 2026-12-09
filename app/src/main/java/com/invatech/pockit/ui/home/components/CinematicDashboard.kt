package com.invatech.pockit.ui.home.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Storefront
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.DirectionsCar
import androidx.compose.material.icons.outlined.DonutLarge
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.NotificationsNone
import androidx.compose.material.icons.outlined.PlayCircle
import androidx.compose.material.icons.outlined.PieChart
import androidx.compose.material.icons.outlined.Restaurant
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material.icons.outlined.ShoppingBag
import androidx.compose.material.icons.outlined.South
import androidx.compose.material.icons.outlined.Spa
import androidx.compose.material.icons.outlined.TrackChanges
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.invatech.pockit.domain.Money
import com.invatech.pockit.R
import com.invatech.pockit.ui.home.HomeTransactionUi
import com.invatech.pockit.ui.home.model.WalletTransactionType
import com.invatech.pockit.ui.theme.ExpenseRed
import com.invatech.pockit.ui.theme.PastelLilac
import com.invatech.pockit.ui.theme.PastelPeach
import com.invatech.pockit.ui.theme.PastelPink
import com.invatech.pockit.ui.theme.PastelSky
import com.invatech.pockit.ui.theme.PockitBackground
import com.invatech.pockit.ui.theme.PockitBlue
import com.invatech.pockit.ui.theme.PockitBorder
import com.invatech.pockit.ui.theme.PockitElevated
import com.invatech.pockit.ui.theme.PockitGreen
import com.invatech.pockit.ui.theme.PockitMutedText
import com.invatech.pockit.ui.theme.PockitOrange
import com.invatech.pockit.ui.theme.PockitOrangeDeep
import com.invatech.pockit.ui.theme.PockitOrangeLight
import com.invatech.pockit.ui.theme.PockitPurple
import com.invatech.pockit.ui.theme.PockitSecondaryText
import com.invatech.pockit.ui.theme.PockitSurface
import com.invatech.pockit.ui.theme.PockitText
import com.invatech.pockit.ui.theme.PockitColors
import java.util.Calendar
import kotlinx.coroutines.delay

private fun dashboardMoney(paise: Long): String = Money.format(paise)

/** Official supplied Pockit artwork, shared across app surfaces. */
@Composable
fun PockitMark(modifier: Modifier = Modifier) {
    androidx.compose.foundation.Image(
        painter = androidx.compose.ui.res.painterResource(com.invatech.pockit.R.drawable.pockit_brand),
        contentDescription = "Pockit official logo",
        modifier = modifier.clip(RoundedCornerShape(20)),
        contentScale = androidx.compose.ui.layout.ContentScale.Fit
    )
}

@Composable
fun CinematicCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Box(modifier.fillMaxWidth()) {
      Surface(
        Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp),
        color = PockitColors.surface, contentColor = PockitColors.text,
        border = BorderStroke(1.dp, PockitColors.border)
      ) {
        Column(
            Modifier
                .background(
                    Brush.linearGradient(
                        listOf(
                            PockitColors.primarySoft.copy(alpha = .42f),
                            PockitColors.surface,
                            PastelPink.copy(alpha = .30f)
                        )
                    )
                )
                .padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            content = content
        )
      }
    }
}

private enum class DashboardDayPhase { MORNING, AFTERNOON, EVENING, NIGHT }

private fun dashboardDayPhase(hour: Int): DashboardDayPhase = when (hour) {
    in 5..10 -> DashboardDayPhase.MORNING
    in 11..16 -> DashboardDayPhase.AFTERNOON
    in 17..20 -> DashboardDayPhase.EVENING
    else -> DashboardDayPhase.NIGHT
}

private fun dashboardGreeting(hour: Int): String = when (dashboardDayPhase(hour)) {
    DashboardDayPhase.MORNING -> "Good morning,"
    DashboardDayPhase.AFTERNOON -> "Good afternoon,"
    DashboardDayPhase.EVENING -> "Good evening,"
    DashboardDayPhase.NIGHT -> "Good evening,"
}

private fun dashboardTagline(hour: Int): String = when (dashboardDayPhase(hour)) {
    DashboardDayPhase.MORNING -> "A fresh day, a fresh start! ✨"
    DashboardDayPhase.AFTERNOON -> "Keep your money goals on track ✨"
    DashboardDayPhase.EVENING -> "A quick check-in for your day ✨"
    DashboardDayPhase.NIGHT -> "Rest easy. Tomorrow is planned ✨"
}

@Composable
private fun rememberDashboardHour(): Int {
    var hour by remember { mutableStateOf(Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) }
    LaunchedEffect(Unit) {
        while (true) {
            delay(60_000L)
            hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        }
    }
    return hour
}

@Composable
fun DashboardGreeting(
    userName: String, unread: Int, onNotifications: () -> Unit, onSettings: () -> Unit,
    onRewards: () -> Unit = {}, userId: String? = null
) {
    val hour = rememberDashboardHour()
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            PockitMark(Modifier.size(30.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                "Pockit",
                fontSize = 27.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = (-.8).sp,
                modifier = Modifier.weight(1f)
            )
            Surface(
                onClick = onRewards,
                shape = CircleShape,
                color = PastelLilac,
                border = BorderStroke(1.dp, PockitPurple.copy(alpha = .22f))
            ) {
                Icon(
                    Icons.Outlined.ShoppingCart,
                    "Open feature store",
                    Modifier.padding(10.dp).size(20.dp),
                    tint = PockitPurple
                )
            }
            IconButton(onClick = onNotifications) {
                BadgedBox(badge = {
                    if (unread > 0) Badge(
                        containerColor = PockitOrange,
                        contentColor = PockitColors.onPrimary
                    ) { Text(if (unread > 99) "99+" else "$unread") }
                }) {
                    Icon(Icons.Outlined.NotificationsNone, "Notifications", tint = PockitText)
                }
            }
            Surface(
                onClick = onSettings,
                shape = CircleShape,
                border = BorderStroke(1.dp, PockitOrange.copy(alpha = .7f)),
                color = PockitElevated
            ) {
                com.invatech.pockit.ui.common.UserAvatar(
                    userId = userId,
                    name = userName,
                    modifier = Modifier.size(40.dp)
                )
            }
        }
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 105.dp)
        ) {
            Column(
                Modifier.padding(top = 10.dp, bottom = 8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    dashboardGreeting(hour),
                    fontSize = 22.sp, fontWeight = FontWeight.Medium
                )
                Text(
                    "${userName.substringBefore(' ').ifBlank { "there" }} 👋",
                    fontSize = 28.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-.7).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.fillMaxWidth(.70f)
                )
                Text(
                    "Track · Spend · Save",
                    color = PockitSecondaryText,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
    }
}

/**
 * Mockup Home header: "Good morning, Name" with a short line underneath, then the Store and
 * notification circle buttons. Kept short so the balance card stays above the fold.
 */
@Composable
fun FreshDashboardGreeting(
    userName: String,
    unread: Int,
    onNotifications: () -> Unit,
    onSettings: () -> Unit,
    onRewards: () -> Unit = {},
    userId: String? = null
) {
    val palette = PockitColors
    val hour = rememberDashboardHour()
    val first = userName.substringBefore(' ').trim()
    val greeting = dashboardGreeting(hour).removeSuffix(",").lowercase().replaceFirstChar { it.uppercase() }
    Row(
        Modifier.fillMaxWidth().padding(top = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                if (first.isBlank() || first == "there") greeting else "$greeting, $first",
                style = MaterialTheme.typography.bodyLarge,
                color = palette.textMuted,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                "A little more freedom.",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = palette.text,
                maxLines = 1
            )
        }
        // Suzu greets you on Home (sleepy late at night); tap her for a tip.
        val homeMascot = com.invatech.pockit.ui.common.mascot.ScreenMascots.forRoute("home").let {
            if (hour >= 22 || hour < 6) it.copy(mood = com.invatech.pockit.ui.common.mascot.MascotMood.SLEEPY, line = "Late night? Log today's spends, then sleep well.") else it
        }
        com.invatech.pockit.ui.common.mascot.ScreenMascotBadge(homeMascot, size = 46.dp, tipKey = "home")
        com.invatech.pockit.ui.common.design.PockitCircleButton(
            Icons.Outlined.Storefront, "Pockit store", onRewards
        )
        com.invatech.pockit.ui.common.design.PockitCircleButton(
            Icons.Outlined.Notifications,
            if (unread > 0) "Notifications, $unread unread" else "Notifications",
            onNotifications,
            badgeCount = unread
        )
    }
}

@Composable
fun SpendingSparkline(values: List<Long>, modifier: Modifier = Modifier) {
    val baseline = PockitColors.border
    val area = PockitColors.primary
    val stroke = PockitColors.brandText
    Canvas(modifier) {
        if (values.size < 2 || values.maxOrNull() == 0L) {
            drawLine(
                baseline,
                Offset(0f, size.height * .85f),
                Offset(size.width, size.height * .85f),
                2.dp.toPx()
            )
            return@Canvas
        }
        val max = (values.maxOrNull() ?: 1L).coerceAtLeast(1)
        val pts = values.mapIndexed { i, v ->
            Offset(
                i * size.width / (values.size - 1),
                size.height * (.9f - .78f * (v.toDouble() / max).toFloat())
            )
        }
        val line = Path().apply {
            moveTo(pts[0].x, pts[0].y)
            for (i in 1 until pts.size) {
                val a = pts[i - 1]
                val b = pts[i]
                val mid = (a.x + b.x) / 2
                cubicTo(mid, a.y, mid, b.y, b.x, b.y)
            }
        }
        val fill = Path().apply {
            addPath(line); lineTo(size.width, size.height); lineTo(
            0f,
            size.height
        ); close()
        }
        drawPath(
            fill,
            Brush.verticalGradient(listOf(area.copy(alpha = .50f), Color.Transparent))
        )
        drawPath(line, stroke, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
    }
}

@Composable
fun SpendingSummary(
    spent: Long, budget: Long?, trend: List<Long>, period: String,
    previousMonth: Boolean, onPeriodChange: (Boolean) -> Unit, onBudget: () -> Unit,
    modifier: Modifier = Modifier
) {
    var menu by remember { mutableStateOf(false) }
    CinematicCard(modifier) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Box {
                Surface(
                    onClick = { menu = true },
                    shape = RoundedCornerShape(11.dp),
                    color = PockitElevated
                ) {
                    Row(
                        Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            if (previousMonth) "Last Month" else "This Month",
                            style = MaterialTheme.typography.labelLarge
                        )
                        Icon(
                            Icons.Outlined.KeyboardArrowDown,
                            null,
                            Modifier
                                .size(20.dp)
                                .padding(start = 4.dp),
                            tint = PockitSecondaryText
                        )
                    }
                }
                DropdownMenu(menu, { menu = false }) {
                    DropdownMenuItem(
                        text = { Text("This Month") },
                        onClick = { onPeriodChange(false); menu = false })
                    DropdownMenuItem(
                        text = { Text("Last Month") },
                        onClick = { onPeriodChange(true); menu = false })
                }
            }
            Text(period, style = MaterialTheme.typography.bodySmall, color = PockitSecondaryText)
        }
        if (androidx.compose.ui.platform.LocalDensity.current.fontScale > 1.3f || dashboardMoney(
                spent
            ).length > 11
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    dashboardMoney(spent),
                    fontSize = 30.sp,
                    lineHeight = 36.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-1).sp
                )
                Text(
                    "Total Spent",
                    color = PockitSecondaryText,
                    style = MaterialTheme.typography.bodyMedium
                )
                SpendingSparkline(
                    trend, Modifier
                        .fillMaxWidth()
                        .height(60.dp)
                )
            }
        } else Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = 66.dp)
        ) {
            SpendingSparkline(
                trend,
                Modifier
                    .align(Alignment.BottomEnd)
                    .fillMaxWidth(.47f)
                    .height(62.dp)
            )
            Column(Modifier.fillMaxWidth(.70f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                Text(
                    dashboardMoney(spent),
                    fontSize = 30.sp,
                    lineHeight = 36.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-1).sp
                )
                Text(
                    "Total Spent",
                    color = PockitSecondaryText,
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }
        val fraction = if (budget != null && budget > 0) (spent.toDouble() / budget).toFloat()
            .coerceIn(0f, 1f) else 0f
        Box(
            Modifier
                .fillMaxWidth()
                .height(9.dp)
                .clip(CircleShape)
                .background(PockitElevated)
        ) {
            if (fraction > 0) Box(
                Modifier
                    .fillMaxWidth(fraction)
                    .fillMaxHeight()
                    .background(
                        Brush.horizontalGradient(
                            listOf(
                                PockitOrangeLight,
                                PockitOrangeDeep
                            )
                        )
                    )
            )
        }
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(onClick = onBudget)
                    .padding(vertical = 3.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    Icons.Outlined.TrackChanges,
                    null,
                    Modifier.size(24.dp),
                    tint = PockitSecondaryText
                )
                Column {
                    Text(budget?.let { dashboardMoney(it) } ?: "Set budget",
                        style = MaterialTheme.typography.titleSmall)
                    Text(
                        "Budget",
                        style = MaterialTheme.typography.bodySmall,
                        color = PockitSecondaryText
                    )
                }
            }
            Row(
                Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val over = budget != null && spent > budget
                val ringTrack = PockitColors.border
                val ringFill = if (over) PockitColors.danger else PockitColors.success
                Canvas(Modifier.size(23.dp)) {
                    drawArc(ringTrack, -90f, 360f, false, style = Stroke(3.dp.toPx()))
                    if (budget != null) drawArc(
                        ringFill,
                        -90f,
                        if (over) 360f else 360f * (1f - fraction),
                        false,
                        style = Stroke(3.dp.toPx(), cap = StrokeCap.Round)
                    )
                }
                Column {
                    Text(budget?.let { dashboardMoney(kotlin.math.abs(it - spent)) } ?: "—",
                        style = MaterialTheme.typography.titleSmall,
                        color = if (over) ExpenseRed else PockitText)
                    Text(
                        if (over) "Over budget" else "Remaining",
                        style = MaterialTheme.typography.bodySmall,
                        color = PockitSecondaryText
                    )
                }
            }
        }
    }
}

@Composable
fun DashboardActions(
    onExpense: () -> Unit,
    onIncome: () -> Unit,
    onReports: () -> Unit,
    onSettings: () -> Unit
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf(
            Triple("Add\nExpense", Icons.Outlined.Add, onExpense),
            Triple("Add\nIncome", Icons.Outlined.South, onIncome),
            Triple("Reports", Icons.Outlined.BarChart, onReports),
            Triple("Settings", Icons.Outlined.Settings, onSettings)
        ).forEachIndexed { i, (label, icon, click) ->
            Surface(
                onClick = click, modifier = Modifier.weight(1f), shape = RoundedCornerShape(23.dp),
                color = if (i == 0) PockitColors.primary else PockitColors.surface,
                border = BorderStroke(
                    1.dp,
                    if (i == 0) PockitColors.primary else PockitColors.border
                )
            ) {
                Column(
                    Modifier.padding(horizontal = 3.dp, vertical = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Box(
                        Modifier
                            .size(39.dp)
                            .then(
                                if (i == 0) Modifier.background(
                                    PockitColors.onPrimary.copy(alpha = .08f), RoundedCornerShape(12.dp)
                                ) else Modifier
                            ), contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            icon,
                            null,
                            Modifier.size(26.dp),
                            tint = if (i == 0) PockitColors.onPrimary else PockitColors.textMuted
                        )
                    }
                    Text(
                        label,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (i == 0) PockitColors.onPrimary else PockitColors.text,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        minLines = 2
                    )
                }
            }
        }
    }
}

private data class Slice(
    val label: String,
    val amount: Long,
    val color: Color,
    val icon: ImageVector
)

/** Category icon plus its chart-series slot in [PockitColors.chart]. */
private fun categoryStyle(name: String): Pair<Int, ImageVector> = when {
    name.contains("food", true) || name.contains("dessert", true) -> 0 to Icons.Outlined.Restaurant
    name.contains("car", true) || name.contains("travel", true) || name.contains("transport", true) -> 1 to Icons.Outlined.DirectionsCar
    name.contains("shop", true) || name.contains("cosmetic", true) -> 2 to Icons.Outlined.ShoppingBag
    name.contains("bill", true) -> 3 to Icons.Outlined.Home
    name.contains("health", true) || name.contains("grocer", true) -> 4 to Icons.Outlined.Spa
    else -> 5 to Icons.Outlined.Category
}

@Composable
private fun DetailedCategorySpending(rows: List<HomeTransactionUi>, onSeeAll: () -> Unit) {
    val chart = PockitColors.chart
    val slices = remember(rows, chart) {
        rows.filter { it.type == WalletTransactionType.EXPENSE }
            .groupBy { it.category }
            .map { (name, transactions) ->
                val (series, icon) = categoryStyle(name)
                Slice(name, Money.sum(transactions.map { it.amountPaise }), chart[series % chart.size], icon)
            }
            .filter { it.amount > 0 }
            .sortedByDescending { it.amount }
    }
    val total = Money.sum(slices.map { it.amount })
    val leading = slices.firstOrNull()

    CinematicCard {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(color = PastelPink, shape = RoundedCornerShape(14.dp)) {
                Icon(
                    Icons.Outlined.DonutLarge,
                    contentDescription = null,
                    modifier = Modifier.padding(9.dp).size(21.dp),
                    tint = PockitOrangeDeep
                )
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                Text(
                    "SPENDING MIX",
                    style = MaterialTheme.typography.labelSmall,
                    color = PockitPurple,
                    letterSpacing = 1.2.sp
                )
                Text("Spending by Category", style = MaterialTheme.typography.titleLarge)
            }
            TextButton(
                onClick = onSeeAll,
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.textButtonColors(contentColor = PockitOrangeDeep),
                contentPadding = PaddingValues(horizontal = 9.dp, vertical = 6.dp)
            ) { Text("See All →", style = MaterialTheme.typography.labelMedium) }
        }

        if (leading != null) {
            Surface(
                color = PastelPeach.copy(alpha = .72f),
                shape = RoundedCornerShape(18.dp),
                border = BorderStroke(1.dp, PockitOrange.copy(alpha = .16f))
            ) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 13.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Surface(color = PockitColors.surface.copy(alpha = .82f), shape = CircleShape) {
                        Icon(
                            leading.icon,
                            contentDescription = null,
                            modifier = Modifier.padding(8.dp).size(18.dp),
                            tint = leading.color
                        )
                    }
                    Column(Modifier.weight(1f)) {
                        Text("Largest category", style = MaterialTheme.typography.bodySmall, color = PockitSecondaryText)
                        Text(leading.label, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text(dashboardMoney(leading.amount), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        Text(
                            "${kotlin.math.round(leading.amount * 100.0 / total.coerceAtLeast(1)).toInt()}% of spending",
                            style = MaterialTheme.typography.labelSmall,
                            color = PockitOrangeDeep
                        )
                    }
                }
            }
        }

        @Composable
        fun CategoryDonut(modifier: Modifier) {
            Surface(
                modifier = modifier,
                color = PastelLilac.copy(alpha = .52f),
                shape = RoundedCornerShape(28.dp),
                border = BorderStroke(1.dp, PockitPurple.copy(alpha = .12f))
            ) {
                Box(
                    Modifier.fillMaxSize().padding(13.dp).aspectRatio(1f)
                        .semantics { contentDescription = "Category spending: ${Money.format(total)}" },
                    contentAlignment = Alignment.Center
                ) {
                    val track = PockitColors.surface.copy(alpha = .82f)
                    Canvas(Modifier.fillMaxSize()) {
                        val strokeWidth = size.width * .15f
                        val inset = strokeWidth / 2
                        val diameter = Size(size.width - strokeWidth, size.height - strokeWidth)
                        drawArc(
                            track, -90f, 360f, false,
                            Offset(inset, inset), diameter,
                            style = Stroke(strokeWidth, cap = StrokeCap.Round)
                        )
                        var start = -90f
                        slices.forEach { slice ->
                            val fullSweep = 360f * (slice.amount.toDouble() / total.coerceAtLeast(1)).toFloat()
                            val gap = minOf(3f, fullSweep * .18f)
                            drawArc(
                                slice.color,
                                start + gap / 2,
                                (fullSweep - gap).coerceAtLeast(.8f),
                                false,
                                Offset(inset, inset),
                                diameter,
                                style = Stroke(strokeWidth, cap = StrokeCap.Round)
                            )
                            start += fullSweep
                        }
                    }
                    Surface(color = PockitColors.surface.copy(alpha = .94f), shape = CircleShape, shadowElevation = 2.dp) {
                        Column(
                            Modifier.padding(horizontal = 13.dp, vertical = 11.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text("TOTAL", style = MaterialTheme.typography.labelSmall, color = PockitMutedText, letterSpacing = .8.sp)
                            Text(dashboardMoney(total), style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }

        @Composable
        fun CategoryLegend(modifier: Modifier) {
            Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (slices.isEmpty()) {
                    Surface(color = PastelSky.copy(alpha = .55f), shape = RoundedCornerShape(22.dp)) {
                        Column(
                            Modifier.fillMaxWidth().padding(18.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Surface(color = PockitColors.surface.copy(alpha = .82f), shape = CircleShape) {
                                Icon(Icons.Outlined.PieChart, null, Modifier.padding(11.dp).size(25.dp), tint = PockitBlue)
                            }
                            Text("Your picture starts here", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Add an expense to see where your money goes.",
                                style = MaterialTheme.typography.bodySmall,
                                color = PockitSecondaryText,
                                textAlign = androidx.compose.ui.text.style.TextAlign.Center
                            )
                        }
                    }
                }
                slices.take(4).forEach { slice ->
                    val fraction = (slice.amount.toFloat() / total.coerceAtLeast(1)).coerceIn(0f, 1f)
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        color = slice.color.copy(alpha = .08f),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, slice.color.copy(alpha = .12f))
                    ) {
                        Column(
                            Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Surface(color = PockitColors.surface.copy(alpha = .86f), shape = RoundedCornerShape(10.dp)) {
                                    Icon(slice.icon, null, Modifier.padding(6.dp).size(16.dp), tint = slice.color)
                                }
                                Column(Modifier.weight(1f)) {
                                    Text(slice.label, style = MaterialTheme.typography.labelMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(dashboardMoney(slice.amount), style = MaterialTheme.typography.labelSmall, color = PockitSecondaryText)
                                }
                                Surface(color = PockitColors.surface.copy(alpha = .82f), shape = CircleShape) {
                                    Text(
                                        "${kotlin.math.round(slice.amount * 100.0 / total.coerceAtLeast(1)).toInt()}%",
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = slice.color,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                            Box(Modifier.fillMaxWidth().height(4.dp).clip(CircleShape).background(PockitColors.surface.copy(alpha = .82f))) {
                                Box(Modifier.fillMaxWidth(fraction).fillMaxHeight().background(slice.color, CircleShape))
                            }
                        }
                    }
                }
                if (slices.size > 4) {
                    Text(
                        "+${slices.size - 4} more categories",
                        style = MaterialTheme.typography.labelSmall,
                        color = PockitMutedText,
                        modifier = Modifier.align(Alignment.End).padding(end = 4.dp)
                    )
                }
            }
        }

        val fontScale = androidx.compose.ui.platform.LocalDensity.current.fontScale
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            if (maxWidth < 300.dp || fontScale > 1.3f) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (slices.isNotEmpty()) CategoryDonut(Modifier.width(190.dp))
                    CategoryLegend(Modifier.fillMaxWidth())
                }
            } else {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (slices.isNotEmpty()) CategoryDonut(Modifier.weight(.44f))
                    CategoryLegend(Modifier.weight(.56f))
                }
            }
        }
    }
}

@Composable
fun CategorySpending(rows: List<HomeTransactionUi>, onSeeAll: () -> Unit) {
    DetailedCategorySpending(rows, onSeeAll)
}
