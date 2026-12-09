package com.invatech.pockit.ui.accounts

/*
 * Home "total money" card with the eye button and a pull-down handle. Pulling the arrow stretches
 * the card's bottom edge like a drop of liquid and tilts it; past the threshold (or on a fling or
 * a tap) the card turns and grows into the full-screen "Your money" view. Only graphicsLayer and
 * the drawn shape change per frame, so content is not recomposed during the drag. With animations
 * off the view simply fades in.
 */

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.SwapHoriz
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.outlined.VisibilityOff
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.animation.togetherWith
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.invatech.pockit.data.accounts.AmountPrivacy
import com.invatech.pockit.data.wealth.WealthAccount
import com.invatech.pockit.domain.Money
import com.invatech.pockit.ui.common.motion.MotionSettings
import com.invatech.pockit.ui.home.HomeTransactionUi
import com.invatech.pockit.ui.home.model.WalletTransactionType
import com.invatech.pockit.ui.theme.PockitColors
import com.invatech.pockit.ui.theme.PockitRadius
import com.invatech.pockit.ui.theme.PockitSpacing
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.sin

private const val OPEN_FRACTION = 0.35f

/** Card outline whose bottom edge sags in the middle by [bulge] pixels, like a hanging drop. */
private fun liquidPath(width: Float, height: Float, corner: Float, bulge: Float): Path = Path().apply {
    val bottom = height - bulge
    moveTo(0f, corner)
    quadraticTo(0f, 0f, corner, 0f)
    lineTo(width - corner, 0f)
    quadraticTo(width, 0f, width, corner)
    lineTo(width, bottom - corner)
    quadraticTo(width, bottom, width - corner, bottom)
    // Two cubic halves give a soft drop instead of a V.
    cubicTo(width * 0.72f, bottom, width * 0.62f, height, width / 2f, height)
    cubicTo(width * 0.38f, height, width * 0.28f, bottom, corner, bottom)
    quadraticTo(0f, bottom, 0f, bottom - corner)
    close()
}

@Composable
fun LiquidMoneyCard(
    balancePaise: Long,
    incomePaise: Long,
    spentPaise: Long,
    loading: Boolean,
    transactions: List<HomeTransactionUi>,
    accountsVm: MoneyAccountsViewModel,
    /** Corrects the recorded total directly, for people who don't use accounts. */
    onCorrectTotal: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val density = LocalDensity.current
    val haptics = LocalHapticFeedback.current
    val scope = rememberCoroutineScope()
    val motion by MotionSettings.enabled.collectAsState()
    val hidden by AmountPrivacy.hidden.collectAsState()
    val accountsState by accountsVm.state.collectAsState()
    val hero = PockitColors.hero
    val onHero = PockitColors.onHero
    val muted = PockitColors.onHeroMuted
    val accent = PockitColors.primary

    val pull = remember { Animatable(0f) }
    val maxPullPx = with(density) { 160.dp.toPx() }
    val bulgeMax = with(density) { 36.dp.toPx() }
    val cornerPx = with(density) { PockitRadius.hero.toPx() }
    var bounds by remember { mutableStateOf(Rect.Zero) }
    var open by rememberSaveable { mutableStateOf(false) }

    fun openOverview() {
        if (open) return
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        open = true
        scope.launch { pull.animateTo(0f, tween(220)) }
    }

    val dragState = rememberDraggableState { delta ->
        scope.launch { pull.snapTo((pull.value + delta / maxPullPx).coerceIn(0f, 1.15f)) }
    }

    Box(
        modifier
            .fillMaxWidth()
            .onGloballyPositioned { bounds = it.boundsInWindow() }
            .graphicsLayer {
                // Tilt toward the viewer while pulled, like a page about to turn.
                val p = pull.value.coerceIn(0f, 1f)
                rotationX = -12f * sin(p * PI.toFloat() / 2f)
                cameraDistance = 12f * density.density
                transformOrigin = TransformOrigin(0.5f, 0f)
            }
            .drawBehind {
                drawPath(liquidPath(size.width, size.height, cornerPx, bulgeMax * pull.value.coerceIn(0f, 1.15f)), hero)
            }
    ) {
        Column(Modifier.padding(start = PockitSpacing.xl, end = PockitSpacing.xl, top = PockitSpacing.xl), verticalArrangement = Arrangement.spacedBy(PockitSpacing.md)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("TOTAL AVAILABLE BALANCE", color = onHero, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.SemiBold, letterSpacing = .6.sp, modifier = Modifier.weight(1f))
                EyeButton(hidden, onHero) { AmountPrivacy.setHidden(context, !hidden) }
            }
            androidx.compose.animation.AnimatedContent(
                targetState = if (loading) null else (if (hidden) Long.MIN_VALUE else balancePaise),
                transitionSpec = { androidx.compose.animation.fadeIn() togetherWith androidx.compose.animation.fadeOut() },
                label = "balance_value"
            ) { value ->
                Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.semantics {
                    contentDescription = when (value) { null -> "Balance loading"; Long.MIN_VALUE -> "Balance hidden"; else -> "Total balance ${Money.format(value)}" }
                }) {
                    when (value) {
                        null -> Text("₹—", color = onHero, fontSize = 44.sp, lineHeight = 50.sp, fontWeight = FontWeight.Bold)
                        Long.MIN_VALUE -> Text(AmountPrivacy.MASK, color = onHero, fontSize = 44.sp, lineHeight = 50.sp, fontWeight = FontWeight.Bold)
                        else -> {
                            val formatted = Money.format(value)
                            Text(formatted.substringBefore('.'), color = onHero, fontSize = 44.sp, lineHeight = 50.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            Text("." + formatted.substringAfter('.', "00").padEnd(2, '0'), color = muted, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 2.dp, bottom = 6.dp))
                        }
                    }
                }
            }
            val accounts = accountsState.spending
            Text(
                when {
                    accounts.isEmpty() -> "Pull down to add your bank and cash accounts"
                    else -> accounts.take(3).joinToString("  ·  ") { "${it.name} ${AmountPrivacy.format(it.balancePaise, hidden)}" } +
                        if (accounts.size > 3) "  ·  +${accounts.size - 3}" else ""
                },
                color = muted, style = MaterialTheme.typography.bodySmall, maxLines = 1
            )
            Row(Modifier.fillMaxWidth()) {
                HeroStat(Icons.Outlined.ArrowDownward, "Income", AmountPrivacy.format(incomePaise, hidden), accent, onHero, muted, Modifier.weight(1f))
                HeroStat(Icons.Outlined.ArrowUpward, "Spent this month", AmountPrivacy.format(spentPaise, hidden), accent, onHero, muted, Modifier.weight(1f))
            }
            // Room for the drop to grow into, so it never covers the content above.
            Spacer(Modifier.height(with(density) { (bulgeMax * pull.value.coerceIn(0f, 1.15f)).toDp() }))
            // The handle: drag down to open, or tap. A real button so TalkBack users can reach it.
            Box(
                Modifier
                    .fillMaxWidth()
                    .draggable(
                        state = dragState,
                        orientation = Orientation.Vertical,
                        onDragStopped = { velocity ->
                            if (pull.value >= OPEN_FRACTION || velocity > 1800f) openOverview()
                            else pull.animateTo(0f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow))
                        }
                    )
                    .padding(bottom = PockitSpacing.sm),
                contentAlignment = Alignment.Center
            ) {
                IconButton(onClick = { openOverview() }, modifier = Modifier.semantics { contentDescription = "Open your money accounts" }) {
                    Icon(Icons.Outlined.KeyboardArrowDown, null, tint = accent,
                        modifier = Modifier.graphicsLayer { translationY = pull.value * 10.dp.toPx() })
                }
            }
        }
    }

    if (open) MoneyOverviewOverlay(
        origin = bounds,
        motion = motion,
        transactions = transactions,
        balancePaise = balancePaise,
        vm = accountsVm,
        onCorrectTotal = onCorrectTotal,
        onClosed = { open = false }
    )
}

@Composable
private fun EyeButton(hidden: Boolean, tint: Color, onToggle: () -> Unit) {
    val haptics = LocalHapticFeedback.current
    IconButton(onClick = { haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove); onToggle() }, modifier = Modifier.size(36.dp)) {
        Icon(if (hidden) Icons.Outlined.VisibilityOff else Icons.Outlined.Visibility, if (hidden) "Show amounts" else "Hide amounts", tint = tint)
    }
}

@Composable
private fun HeroStat(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, value: String, accent: Color, onHero: Color, muted: Color, modifier: Modifier) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(icon, null, Modifier.size(20.dp), tint = accent)
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, color = muted, style = MaterialTheme.typography.bodySmall)
            Text(value, color = onHero, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}

/**
 * Full-screen window that grows out of the card's bounds. Progress 0 = card rect, 1 = full screen.
 * Closing runs the same motion backwards before the window goes away.
 */
@Composable
private fun MoneyOverviewOverlay(
    origin: Rect,
    motion: Boolean,
    transactions: List<HomeTransactionUi>,
    balancePaise: Long,
    vm: MoneyAccountsViewModel,
    onCorrectTotal: () -> Unit,
    onClosed: () -> Unit
) {
    var afterClose by remember { mutableStateOf<(() -> Unit)?>(null) }
    val progress = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    val hero = PockitColors.hero
    val density = LocalDensity.current
    val cornerPx = with(density) { PockitRadius.hero.toPx() }
    var closing by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        if (motion) progress.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow))
        else progress.animateTo(1f, tween(150))
    }
    fun close() {
        if (closing) return
        closing = true
        scope.launch {
            if (motion) progress.animateTo(0f, spring(dampingRatio = 1f, stiffness = Spring.StiffnessMediumLow)) else progress.animateTo(0f, tween(120))
            onClosed()
            afterClose?.invoke()
        }
    }

    Dialog(onDismissRequest = ::close, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val fullW = constraints.maxWidth.toFloat()
            val fullH = constraints.maxHeight.toFloat()
            val start = if (origin == Rect.Zero) Rect(0f, fullH * 0.15f, fullW, fullH * 0.45f) else origin
            Box(
                Modifier
                    .fillMaxSize()
                    .graphicsLayer {
                        val t = progress.value
                        val clamped = t.coerceIn(0f, 1f)
                        // Without motion only fade; with motion morph from the card rect and turn on X.
                        alpha = if (motion) 1f else clamped
                        if (motion) {
                            rotationX = 10f * sin(clamped * PI.toFloat())
                            cameraDistance = 14f * density.density
                        }
                    }
                    .drawBehind {
                        val t = progress.value
                        val c = t.coerceIn(0f, 1f)
                        val left = if (motion) lerp(start.left, 0f, t) else 0f
                        val top = if (motion) lerp(start.top, 0f, t) else 0f
                        val right = if (motion) lerp(start.right, fullW, t) else fullW
                        val bottom = if (motion) lerp(start.bottom, fullH, t) else fullH
                        val corner = lerp(cornerPx, 0f, c)
                        // The drop keeps hanging while the card grows, then settles flat.
                        val bulge = if (motion) 36.dp.toPx() * sin(c * PI.toFloat()) else 0f
                        translate(left, top) {
                            drawPath(liquidPath(right - left, (bottom - top).coerceAtLeast(corner * 2), corner, bulge), hero)
                        }
                    }
            ) {
                val contentAlpha = ((progress.value - 0.45f) / 0.55f).coerceIn(0f, 1f)
                MoneyOverviewContent(
                    modifier = Modifier.graphicsLayer { alpha = ((progress.value - 0.45f) / 0.55f).coerceIn(0f, 1f) },
                    interactive = contentAlpha > 0.5f && !closing,
                    transactions = transactions,
                    balancePaise = balancePaise,
                    vm = vm,
                    onCorrectTotal = { afterClose = onCorrectTotal; close() },
                    onClose = ::close
                )
            }
        }
    }
}

@Composable
private fun MoneyOverviewContent(
    modifier: Modifier,
    interactive: Boolean,
    transactions: List<HomeTransactionUi>,
    balancePaise: Long,
    vm: MoneyAccountsViewModel,
    onCorrectTotal: () -> Unit,
    onClose: () -> Unit
) {
    val context = LocalContext.current
    val state by vm.state.collectAsState()
    val hidden by AmountPrivacy.hidden.collectAsState()
    val onHero = PockitColors.onHero
    val muted = PockitColors.onHeroMuted
    val accent = PockitColors.primary
    val danger = PockitColors.danger
    val snapshot = state.snapshot
    val accounts = state.spending
    val notAssigned = snapshot?.notAssignedPaise ?: 0L
    var adding by rememberSaveable { mutableStateOf(false) }
    var editing by remember { mutableStateOf<WealthAccount?>(null) }
    var transferFrom by remember { mutableStateOf<String?>(null) }
    var transferring by rememberSaveable { mutableStateOf(false) }
    val dragUp = remember { mutableFloatStateOf(0f) }
    val closeDistance = with(LocalDensity.current) { 120.dp.toPx() }

    // Month in/out per account, from history already on the phone (no extra reads).
    val monthStart = remember {
        java.util.Calendar.getInstance().apply { set(java.util.Calendar.DAY_OF_MONTH, 1); set(java.util.Calendar.HOUR_OF_DAY, 0); set(java.util.Calendar.MINUTE, 0); set(java.util.Calendar.SECOND, 0); set(java.util.Calendar.MILLISECOND, 0) }.timeInMillis
    }
    val monthByAccount = remember(transactions, monthStart) {
        transactions.filter { (it.createdAt?.toDate()?.time ?: 0L) >= monthStart }
            .groupBy { it.accountId }
            .mapValues { (_, rows) ->
                Money.sum(rows.filter { it.type == WalletTransactionType.INCOME }.map { it.amountPaise }) to
                    Money.sum(rows.filter { it.type == WalletTransactionType.EXPENSE }.map { it.amountPaise })
            }
    }

    if (adding) AddAccountDialog(notAssigned, state.busy, { adding = false }) { name, type, opening ->
        vm.create(name, type, opening) { adding = false }
    }
    editing?.let { account ->
        EditAccountDialog(account, state.busy, { editing = null },
            onSave = { name, balance -> vm.saveEdits(account, name, balance) { editing = null } },
            onArchive = { vm.archive(account.id) { editing = null } })
    }
    if (transferring) TransferDialog(accounts, notAssigned, hidden, state.busy, initialFrom = transferFrom,
        onDismiss = { transferring = false }) { from, to, amount, note -> vm.transfer(from, to, amount, note) { transferring = false } }

    LazyColumn(
        modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding(),
        contentPadding = PaddingValues(horizontal = PockitSpacing.screen, vertical = PockitSpacing.md),
        verticalArrangement = Arrangement.spacedBy(PockitSpacing.md),
        userScrollEnabled = interactive
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onClose, enabled = interactive) { Icon(Icons.Outlined.Close, "Close", tint = onHero) }
                Text("Your money", color = onHero, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                EyeButton(hidden, onHero) { AmountPrivacy.setHidden(context, !hidden) }
            }
        }
        item {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("Total", color = muted, style = MaterialTheme.typography.bodyMedium)
                Text(AmountPrivacy.format(balancePaise, hidden), color = onHero, fontSize = 40.sp, lineHeight = 46.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                Text(if (accounts.isEmpty()) "Add where your money is kept: bank accounts, cash, wallets." else "Across ${accounts.size} account${if (accounts.size == 1) "" else "s"}", color = muted, style = MaterialTheme.typography.bodySmall)
                if (accounts.isEmpty()) TextButton(onClick = onCorrectTotal, enabled = interactive, contentPadding = PaddingValues(0.dp)) {
                    Text("Correct recorded total", color = accent)
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(PockitSpacing.sm)) {
                HeroAction(Icons.Outlined.Add, "Add account", enabled = interactive && !state.busy) { vm.clearMessage(); adding = true }
                if (accounts.isNotEmpty()) HeroAction(Icons.Outlined.SwapHoriz, "Move money", enabled = interactive && !state.busy) {
                    vm.clearMessage(); transferFrom = accounts.firstOrNull()?.id; transferring = true
                }
            }
        }
        state.message?.let { message -> item { Text(message, color = danger, style = MaterialTheme.typography.bodySmall) } }
        items(accounts, key = { it.id }) { account ->
            val (monthIn, monthOut) = monthByAccount[account.id] ?: (0L to 0L)
            AccountRow(
                account = account, hidden = hidden, monthIn = monthIn, monthOut = monthOut,
                enabled = interactive && !state.busy, onClick = { vm.clearMessage(); editing = account }
            )
        }
        if (notAssigned != 0L) item {
            Surface(shape = PockitRadius.cardShape, color = onHero.copy(alpha = 0.08f)) {
                Row(Modifier.fillMaxWidth().padding(PockitSpacing.lg), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text("Not assigned", color = onHero, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        Text(
                            if (notAssigned > 0) "Money in your total that isn't in any account yet, including entries from before accounts."
                            else "Spending recorded without an account. Correct an account or move money to settle it.",
                            color = muted, style = MaterialTheme.typography.bodySmall
                        )
                    }
                    Spacer(Modifier.width(PockitSpacing.sm))
                    Column(horizontalAlignment = Alignment.End) {
                        Text(AmountPrivacy.format(notAssigned, hidden), color = if (notAssigned < 0) danger else onHero, fontWeight = FontWeight.Bold)
                        if (accounts.isNotEmpty() && notAssigned > 0) TextButton(enabled = interactive && !state.busy, onClick = {
                            vm.clearMessage(); transferFrom = null; transferring = true
                        }) { Text("Assign", color = accent) }
                    }
                }
            }
        }
        if (state.untrackedLiquid.isNotEmpty()) {
            item { Text("From Net worth", color = muted, style = MaterialTheme.typography.labelLarge) }
            items(state.untrackedLiquid, key = { "nw_" + it.id }) { account ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(accountIcon(account.type), null, tint = muted)
                    Spacer(Modifier.width(PockitSpacing.md))
                    Text("${account.name} · ${AmountPrivacy.format(account.balancePaise, hidden)}", color = onHero, modifier = Modifier.weight(1f))
                    TextButton(enabled = interactive && !state.busy, onClick = { vm.startTracking(account.id) }) { Text("Use for spending", color = accent) }
                }
            }
        }
        if (state.transfers.isNotEmpty()) {
            item { Text("Recent moves", color = muted, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = PockitSpacing.sm)) }
            items(state.transfers.take(10), key = { "tr_" + it.id }) { transfer ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Outlined.SwapHoriz, null, tint = muted)
                    Spacer(Modifier.width(PockitSpacing.md))
                    Column(Modifier.weight(1f)) {
                        Text("${state.nameOf(transfer.fromAccountId)} → ${state.nameOf(transfer.toAccountId)}", color = onHero, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                        if (transfer.note.isNotBlank()) Text(transfer.note, color = muted, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                    }
                    Text(AmountPrivacy.format(transfer.amountPaise, hidden), color = onHero, fontWeight = FontWeight.SemiBold)
                    IconButton(enabled = interactive && !state.busy, onClick = { vm.deleteTransfer(transfer.id) }) {
                        Icon(Icons.Outlined.Delete, "Undo this move", tint = muted)
                    }
                }
            }
        }
        val groupMoves = state.moves.filter { it.applied }.take(10)
        if (groupMoves.isNotEmpty()) {
            item { Text("Groups & friends", color = muted, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = PockitSpacing.sm)) }
            items(groupMoves, key = { "mv_" + it.id }) { move ->
                val net = move.cashPaise - move.spendPaise
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(move.title.ifBlank { move.kind.label }, color = onHero, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                        Text(move.kind.label + " · " + state.nameOf(move.accountId) +
                            if (move.spendPaise > 0) " · your share ${AmountPrivacy.format(move.spendPaise, hidden)}" else "",
                            color = muted, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                    }
                    Text((if (net >= 0) "+" else "−") + AmountPrivacy.format(kotlin.math.abs(net), hidden), color = if (net >= 0) accent else onHero, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        val recent = transactions.take(6)
        if (recent.isNotEmpty() && accounts.isNotEmpty()) {
            item { Text("Recent activity", color = muted, style = MaterialTheme.typography.labelLarge, modifier = Modifier.padding(top = PockitSpacing.sm)) }
            items(recent, key = { "tx_" + it.id }) { tx ->
                val income = tx.type == WalletTransactionType.INCOME
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(tx.title, color = onHero, style = MaterialTheme.typography.bodyMedium, maxLines = 1)
                        Text(state.nameOf(tx.accountId), color = muted, style = MaterialTheme.typography.bodySmall, maxLines = 1)
                    }
                    Text((if (income) "+" else "−") + AmountPrivacy.format(tx.amountPaise, hidden), color = if (income) accent else onHero, fontWeight = FontWeight.SemiBold)
                }
            }
        }
        item {
            // Drag up (or tap) to fold the view back into the card.
            Box(
                Modifier.fillMaxWidth().padding(top = PockitSpacing.lg)
                    .draggable(
                        state = rememberDraggableState { delta -> dragUp.floatValue = (dragUp.floatValue - delta).coerceAtLeast(0f) },
                        orientation = Orientation.Vertical,
                        onDragStopped = { velocity -> if (dragUp.floatValue > closeDistance || velocity < -1800f) onClose(); dragUp.floatValue = 0f }
                    ),
                contentAlignment = Alignment.Center
            ) {
                IconButton(onClick = onClose, enabled = interactive, modifier = Modifier.semantics { contentDescription = "Close your money accounts" }) {
                    Icon(Icons.Outlined.KeyboardArrowUp, null, tint = accent)
                }
            }
        }
    }
}

@Composable
private fun HeroAction(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, enabled: Boolean, onClick: () -> Unit) {
    Surface(onClick = onClick, enabled = enabled, shape = PockitRadius.pillShape, color = PockitColors.primary, contentColor = PockitColors.onPrimary) {
        Row(Modifier.padding(horizontal = PockitSpacing.lg, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Icon(icon, null, Modifier.size(18.dp))
            Text(label, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold)
        }
    }
}

@Composable
private fun AccountRow(account: WealthAccount, hidden: Boolean, monthIn: Long, monthOut: Long, enabled: Boolean, onClick: () -> Unit) {
    val onHero = PockitColors.onHero
    val muted = PockitColors.onHeroMuted
    Surface(onClick = onClick, enabled = enabled, shape = PockitRadius.cardShape, color = onHero.copy(alpha = 0.08f),
        modifier = Modifier.semantics { contentDescription = "${account.name}, ${AmountPrivacy.format(account.balancePaise, hidden)}. Edit" }) {
        Row(Modifier.fillMaxWidth().padding(PockitSpacing.lg), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(40.dp).clip(CircleShape).background(PockitColors.primary), contentAlignment = Alignment.Center) {
                Icon(accountIcon(account.type), null, tint = PockitColors.onPrimary, modifier = Modifier.size(20.dp))
            }
            Spacer(Modifier.width(PockitSpacing.md))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(account.name, color = onHero, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Text("In ${AmountPrivacy.format(monthIn, hidden)} · Out ${AmountPrivacy.format(monthOut, hidden)} this month", color = muted, style = MaterialTheme.typography.bodySmall, maxLines = 1)
            }
            Text(AmountPrivacy.format(account.balancePaise, hidden), color = if (account.balancePaise < 0) PockitColors.danger else onHero,
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1)
        }
    }
}
