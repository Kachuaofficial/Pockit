package com.invatech.pockit.glance

/*
 * Glance home-screen widget in the mockup design system: cream canvas, charcoal hero card, yellow
 * primary action and plum accents, with day/night colours built from PockitPalette. Three
 * responsive layouts: compact (2x2), wide (4x2) and tall (4x3+, adds recent activity). Until the
 * account unlocks the widget with a rewarded ad (Store), it shows a locked card that opens the
 * unlock flow. It runs outside the activity UI and talks to MainActivity only through intents.
 */

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.ColorFilter
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.appWidgetBackground
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxHeight
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider as GlanceColor
import com.invatech.pockit.MainActivity
import com.invatech.pockit.R
import com.invatech.pockit.domain.Money
import com.invatech.pockit.ui.theme.DarkPockitPalette
import com.invatech.pockit.ui.theme.LightPockitPalette
import com.invatech.pockit.ui.theme.PockitPalette
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

class PockitHomeWidget : GlanceAppWidget() {

    override val sizeMode: SizeMode = SizeMode.Responsive(setOf(COMPACT, WIDE, TALL))

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = loadWidgetSnapshot(context)
        // Locale-dependent labels are formatted here, outside composition.
        val dateLabel = SimpleDateFormat("EEE, d MMM", Locale.getDefault()).format(Date())
        val dayLabels = (snapshot as? WidgetSnapshot.Ready)?.recent?.map { relativeDay(it.createdAtMillis) }.orEmpty()
        provideContent { WidgetRoot(snapshot, dateLabel, dayLabels) }
    }

    companion object {
        private val COMPACT = DpSize(110.dp, 110.dp)
        private val WIDE = DpSize(250.dp, 110.dp)
        private val TALL = DpSize(250.dp, 230.dp)
    }
}

/** Day/night colour from the app palettes; the widget always uses the default (Sunshine) palette. */
private fun role(pick: (PockitPalette) -> Color): GlanceColor =
    ColorProvider(day = pick(LightPockitPalette), night = pick(DarkPockitPalette))

private fun appIntent(context: Context, key: String, configure: Intent.() -> Unit = {}): Action =
    actionStartActivity(
        Intent(context, MainActivity::class.java).apply {
            // Distinct data keeps each action's PendingIntent (and its extras) separate.
            data = Uri.parse("pockit://widget/$key")
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            configure()
        }
    )

private fun openApp(context: Context) = appIntent(context, "open")
private fun addExpense(context: Context) = appIntent(context, "expense") {
    putExtra("action", "quick_add"); putExtra("open_add_transaction", true)
}
private fun addIncome(context: Context) = appIntent(context, "income") { putExtra("navigate_to", "transaction/new/income") }
private fun unlockFlow(context: Context) = appIntent(context, "unlock") { putExtra("navigate_to", WIDGET_UNLOCK_ROUTE) }

/** Store route that highlights the widget unlock card. Mirrors the composable in PockitApp. */
const val WIDGET_UNLOCK_ROUTE = "perks/widget"

/** Large amounts switch to ₹1.2L-style compact text so they never clip. */
private fun amount(paise: Long, limit: Int, hidden: Boolean = false): String = if (hidden) com.invatech.pockit.data.accounts.AmountPrivacy.MASK else Money.format(paise).let { if (it.length > limit) Money.compact(paise) else it }

@Composable
private fun WidgetRoot(snapshot: WidgetSnapshot, dateLabel: String, dayLabels: List<String>) {
    val context = LocalContext.current
    val size = LocalSize.current
    when (snapshot) {
        WidgetSnapshot.SignedOut -> LockedCard(
            title = "Sign in to Pockit",
            body = "Your balance and quick add appear here once you're signed in.",
            cta = "Open Pockit",
            action = openApp(context),
            wide = size.width >= 250.dp
        )
        WidgetSnapshot.Locked -> LockedCard(
            title = "Unlock the Pockit widget",
            body = "Watch one short ad in the Store to unlock it for good.",
            cta = "Unlock",
            action = unlockFlow(context),
            wide = size.width >= 250.dp
        )
        is WidgetSnapshot.Ready -> when {
            size.width < 250.dp -> CompactWidget(snapshot)
            size.height < 230.dp -> WideWidget(snapshot)
            else -> TallWidget(snapshot, dateLabel, dayLabels)
        }
    }
}

/** 2x2: everything inside one charcoal hero card. */
@Composable
private fun CompactWidget(data: WidgetSnapshot.Ready) {
    val context = LocalContext.current
    Column(
        GlanceModifier.fillMaxSize().appWidgetBackground().cornerRadius(24.dp)
            .background(role { it.hero }).clickable(openApp(context)).padding(14.dp)
    ) {
        BrandRow(onDark = true)
        Spacer(GlanceModifier.defaultWeight())
        Label("SAFE TODAY", role { it.onHeroMuted })
        Text(
            amount(data.safeTodayPaise, 9, data.hideAmounts),
            style = TextStyle(color = role { it.onHero }, fontSize = 24.sp, fontWeight = FontWeight.Bold),
            maxLines = 1
        )
        Text(
            "Balance ${amount(data.balancePaise, 10, data.hideAmounts)}",
            style = TextStyle(color = role { it.onHeroMuted }, fontSize = 11.sp),
            maxLines = 1
        )
        Spacer(GlanceModifier.height(10.dp))
        Row(GlanceModifier.fillMaxWidth()) {
            RoundAction(R.drawable.ic_widget_remove, "Add expense", role { it.primary }, role { it.onPrimary }, addExpense(context), GlanceModifier.defaultWeight())
            Spacer(GlanceModifier.width(8.dp))
            RoundAction(R.drawable.ic_widget_add, "Add income", role { it.onHero }, role { it.hero }, addIncome(context), GlanceModifier.defaultWeight())
        }
    }
}

/** 4x2: hero card with balance and safe-to-spend beside the two quick actions. */
@Composable
private fun WideWidget(data: WidgetSnapshot.Ready) {
    val context = LocalContext.current
    Row(
        GlanceModifier.fillMaxSize().appWidgetBackground().cornerRadius(24.dp)
            .background(role { it.background }).padding(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        HeroCard(data, GlanceModifier.defaultWeight().fillMaxHeight())
        Spacer(GlanceModifier.width(8.dp))
        Column(GlanceModifier.width(104.dp).fillMaxHeight()) {
            PillAction("Expense", R.drawable.ic_widget_remove, role { it.primary }, role { it.onPrimary }, addExpense(context), GlanceModifier.fillMaxWidth().defaultWeight())
            Spacer(GlanceModifier.height(8.dp))
            PillAction("Income", R.drawable.ic_widget_add, role { it.surface }, role { it.text }, addIncome(context), GlanceModifier.fillMaxWidth().defaultWeight())
        }
    }
}

/** 4x3 and larger: header, hero card, quick actions and recent activity. */
@Composable
private fun TallWidget(data: WidgetSnapshot.Ready, dateLabel: String, dayLabels: List<String>) {
    val context = LocalContext.current
    val size = LocalSize.current
    val rows = ((size.height.value - 230f) / 40f).toInt().coerceIn(1, data.recent.size.coerceAtLeast(1))
    Column(
        GlanceModifier.fillMaxSize().appWidgetBackground().cornerRadius(24.dp)
            .background(role { it.background }).padding(10.dp)
    ) {
        Row(GlanceModifier.fillMaxWidth().padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
            BrandRow(onDark = false)
            Spacer(GlanceModifier.defaultWeight())
            Text(
                dateLabel,
                style = TextStyle(color = role { it.textMuted }, fontSize = 11.sp, fontWeight = FontWeight.Medium)
            )
        }
        Spacer(GlanceModifier.height(8.dp))
        HeroCard(data, GlanceModifier.fillMaxWidth().height(112.dp))
        Spacer(GlanceModifier.height(8.dp))
        Row(GlanceModifier.fillMaxWidth().height(40.dp)) {
            PillAction("Add expense", R.drawable.ic_widget_remove, role { it.primary }, role { it.onPrimary }, addExpense(context), GlanceModifier.defaultWeight().fillMaxHeight())
            Spacer(GlanceModifier.width(8.dp))
            PillAction("Add income", R.drawable.ic_widget_add, role { it.surface }, role { it.text }, addIncome(context), GlanceModifier.defaultWeight().fillMaxHeight())
        }
        Spacer(GlanceModifier.height(8.dp))
        Column(
            GlanceModifier.fillMaxWidth().defaultWeight().cornerRadius(18.dp)
                .background(role { it.surface }).clickable(openApp(context)).padding(horizontal = 12.dp, vertical = 8.dp)
        ) {
            Label("RECENT", role { it.textMuted })
            if (data.recent.isEmpty()) {
                Spacer(GlanceModifier.height(6.dp))
                Text("No entries yet. Tap Add expense to start.", style = TextStyle(color = role { it.textMuted }, fontSize = 12.sp))
            } else data.recent.take(rows).forEachIndexed { index, tx -> RecentRow(tx, dayLabels.getOrElse(index) { "" }, data.hideAmounts) }
        }
    }
}

@Composable
private fun HeroCard(data: WidgetSnapshot.Ready, modifier: GlanceModifier) {
    val context = LocalContext.current
    Column(
        modifier.cornerRadius(20.dp).background(role { it.hero }).clickable(openApp(context)).padding(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Label("BALANCE", role { it.onHeroMuted })
        Text(
            amount(data.balancePaise, 12, data.hideAmounts),
            style = TextStyle(color = role { it.onHero }, fontSize = 26.sp, fontWeight = FontWeight.Bold),
            maxLines = 1
        )
        Spacer(GlanceModifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                GlanceModifier.cornerRadius(10.dp).background(role { it.plum }).padding(horizontal = 8.dp, vertical = 4.dp)
            ) {
                Text(
                    "Safe today ${amount(data.safeTodayPaise, 10, data.hideAmounts)}",
                    style = TextStyle(color = role { it.onPlum }, fontSize = 11.sp, fontWeight = FontWeight.Bold),
                    maxLines = 1
                )
            }
            Spacer(GlanceModifier.width(8.dp))
            Text(
                "Spent ${amount(data.spentTodayPaise, 9, data.hideAmounts)}",
                style = TextStyle(color = role { it.onHeroMuted }, fontSize = 11.sp),
                maxLines = 1
            )
        }
    }
}

@Composable
private fun RecentRow(tx: WidgetTransaction, dayLabel: String, hidden: Boolean) {
    Row(GlanceModifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Column(GlanceModifier.defaultWeight()) {
            Text(
                tx.title.ifBlank { tx.category },
                style = TextStyle(color = role { it.text }, fontSize = 13.sp, fontWeight = FontWeight.Medium),
                maxLines = 1
            )
            Text(
                listOf(tx.category, dayLabel).filter { it.isNotBlank() }.joinToString(" · "),
                style = TextStyle(color = role { it.textMuted }, fontSize = 11.sp),
                maxLines = 1
            )
        }
        Spacer(GlanceModifier.width(8.dp))
        Text(
            if (hidden) com.invatech.pockit.data.accounts.AmountPrivacy.MASK else (if (tx.income) "+" else "−") + Money.format(tx.amountPaise),
            style = TextStyle(
                color = if (tx.income) role { it.success } else role { it.danger },
                fontSize = 13.sp,
                fontWeight = FontWeight.Bold
            ),
            maxLines = 1
        )
    }
}

@Composable
private fun LockedCard(title: String, body: String, cta: String, action: Action, wide: Boolean) {
    Column(
        GlanceModifier.fillMaxSize().appWidgetBackground().cornerRadius(24.dp)
            .background(role { it.hero }).clickable(action).padding(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                GlanceModifier.size(36.dp).cornerRadius(18.dp).background(role { it.primary }),
                contentAlignment = Alignment.Center
            ) {
                Image(ImageProvider(R.drawable.ic_widget_lock), null, GlanceModifier.size(18.dp), colorFilter = ColorFilter.tint(role { it.onPrimary }))
            }
            if (wide) {
                Spacer(GlanceModifier.width(12.dp))
                Text(title, style = TextStyle(color = role { it.onHero }, fontSize = 15.sp, fontWeight = FontWeight.Bold), maxLines = 2)
            }
        }
        if (!wide) {
            Spacer(GlanceModifier.height(8.dp))
            Text(title, style = TextStyle(color = role { it.onHero }, fontSize = 13.sp, fontWeight = FontWeight.Bold), maxLines = 2)
        }
        Spacer(GlanceModifier.height(6.dp))
        Text(body, style = TextStyle(color = role { it.onHeroMuted }, fontSize = 11.sp), maxLines = if (wide) 2 else 3)
        Spacer(GlanceModifier.height(10.dp))
        Box(
            GlanceModifier.cornerRadius(16.dp).background(role { it.primary }).padding(horizontal = 14.dp, vertical = 7.dp)
        ) {
            Text(cta, style = TextStyle(color = role { it.onPrimary }, fontSize = 12.sp, fontWeight = FontWeight.Bold))
        }
    }
}

@Composable
private fun BrandRow(onDark: Boolean) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(GlanceModifier.size(8.dp).cornerRadius(4.dp).background(role { it.primary })) {}
        Spacer(GlanceModifier.width(6.dp))
        Text(
            "Pockit",
            style = TextStyle(color = if (onDark) role { it.onHero } else role { it.text }, fontSize = 13.sp, fontWeight = FontWeight.Bold)
        )
    }
}

@Composable
private fun Label(text: String, color: GlanceColor) {
    Text(text, style = TextStyle(color = color, fontSize = 10.sp, fontWeight = FontWeight.Bold))
}

@Composable
private fun RoundAction(icon: Int, label: String, container: GlanceColor, content: GlanceColor, action: Action, modifier: GlanceModifier) {
    Box(
        modifier.height(36.dp).cornerRadius(18.dp).background(container).clickable(action),
        contentAlignment = Alignment.Center
    ) {
        Image(ImageProvider(icon), label, GlanceModifier.size(18.dp), colorFilter = ColorFilter.tint(content))
    }
}

@Composable
private fun PillAction(label: String, icon: Int, container: GlanceColor, content: GlanceColor, action: Action, modifier: GlanceModifier) {
    Row(
        modifier.cornerRadius(16.dp).background(container).clickable(action).padding(horizontal = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Image(ImageProvider(icon), null, GlanceModifier.size(16.dp), colorFilter = ColorFilter.tint(content))
        Spacer(GlanceModifier.width(6.dp))
        Text(label, style = TextStyle(color = content, fontSize = 12.sp, fontWeight = FontWeight.Bold), maxLines = 1)
    }
}

private fun relativeDay(millis: Long): String {
    val day = Calendar.getInstance().apply { timeInMillis = millis }
    val today = Calendar.getInstance()
    val sameYear = day.get(Calendar.YEAR) == today.get(Calendar.YEAR)
    val diff = today.get(Calendar.DAY_OF_YEAR) - day.get(Calendar.DAY_OF_YEAR)
    return when {
        sameYear && diff == 0 -> "Today"
        sameYear && diff == 1 -> "Yesterday"
        else -> SimpleDateFormat("d MMM", Locale.getDefault()).format(Date(millis))
    }
}
