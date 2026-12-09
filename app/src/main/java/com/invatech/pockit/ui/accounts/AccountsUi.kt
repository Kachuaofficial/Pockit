package com.invatech.pockit.ui.accounts

/*
 * Shared money-account pieces: the account chips on the add/edit form and the small dialogs used
 * by the full-screen money view (add account, edit balance, rename, transfer, archive).
 */

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Payments
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.invatech.pockit.data.accounts.AmountPrivacy
import com.invatech.pockit.data.wealth.WealthAccount
import com.invatech.pockit.data.wealth.WealthAccountType
import com.invatech.pockit.domain.Money
import com.invatech.pockit.domain.accounts.AccountLedger
import com.invatech.pockit.ui.theme.PockitColors
import com.invatech.pockit.ui.theme.PockitRadius
import com.invatech.pockit.ui.theme.PockitSpacing
import com.invatech.pockit.ui.theme.pockitTextButtonColors
import com.invatech.pockit.ui.theme.pockitTextFieldColors

val SPENDING_TYPES = listOf(WealthAccountType.CASH, WealthAccountType.BANK, WealthAccountType.WALLET)

fun accountIcon(type: WealthAccountType?): ImageVector = when (type) {
    WealthAccountType.CASH -> Icons.Outlined.Payments
    WealthAccountType.BANK -> Icons.Outlined.AccountBalance
    WealthAccountType.WALLET -> Icons.Outlined.AccountBalanceWallet
    else -> Icons.Outlined.HelpOutline
}

/**
 * "Paid from" / "Received in" chips. Shows each account with its live balance; null is Not
 * assigned, offered only when it is already selected or no account exists, so new entries land in
 * a real account by default.
 */
@Composable
fun AccountChipsRow(
    label: String,
    accounts: List<WealthAccount>,
    selectedId: String?,
    hidden: Boolean,
    onSelect: (String?) -> Unit,
    modifier: Modifier = Modifier,
    allowNotAssigned: Boolean = false,
    nullLabel: String = "Not assigned",
    nullSubtitle: String = "No account"
) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(PockitSpacing.sm)) {
        Text(label, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = PockitColors.text)
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(PockitSpacing.sm)
        ) {
            accounts.forEach { account ->
                AccountChip(
                    title = account.name,
                    subtitle = AmountPrivacy.format(account.balancePaise, hidden),
                    icon = accountIcon(account.type),
                    selected = account.id == selectedId,
                    negative = account.balancePaise < 0,
                    onClick = { onSelect(account.id) }
                )
            }
            if (allowNotAssigned || selectedId == null || accounts.isEmpty()) AccountChip(
                title = nullLabel, subtitle = nullSubtitle, icon = Icons.Outlined.HelpOutline,
                selected = selectedId == null, negative = false, onClick = { onSelect(null) }
            )
        }
    }
}

@Composable
private fun AccountChip(title: String, subtitle: String, icon: ImageVector, selected: Boolean, negative: Boolean, onClick: () -> Unit) {
    Surface(
        onClick = onClick,
        shape = PockitRadius.tileShape,
        color = if (selected) PockitColors.primarySoft else PockitColors.surface,
        border = BorderStroke(if (selected) 2.dp else 1.dp, if (selected) PockitColors.primary else PockitColors.border),
        modifier = Modifier.semantics { role = Role.RadioButton; this.selected = selected; contentDescription = "$title, $subtitle" }
    ) {
        Row(Modifier.padding(horizontal = PockitSpacing.md, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(PockitSpacing.sm)) {
            Icon(icon, null, Modifier.size(20.dp), tint = PockitColors.text)
            Column {
                Text(title, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, color = PockitColors.text)
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = if (negative) PockitColors.danger else PockitColors.textMuted, maxLines = 1)
            }
        }
    }
}

/**
 * Picks the account whose name appears in a payment alert (e.g. "debited from ICICI"), matching
 * whole words, longest name first. Null when none or ambiguous.
 */
private val GENERIC_ACCOUNT_WORDS = setOf("bank", "account", "acct", "wallet", "card", "cash", "upi", "savings", "salary", "current", "main", "the", "and")

fun suggestAccountFor(text: String, accounts: List<WealthAccount>): String? {
    val words = text.lowercase().split(Regex("[^a-z0-9]+")).filter { it.isNotEmpty() }.toSet()
    val hits = accounts.filter { account ->
        account.name.lowercase().split(Regex("[^a-z0-9]+")).filter { it.length >= 3 && it !in GENERIC_ACCOUNT_WORDS }.let { parts -> parts.isNotEmpty() && parts.any { it in words } }
    }
    return hits.singleOrNull()?.id
}

/** Default account for a new entry: last used on this device if still active, else the first. */
fun defaultAccountId(accounts: List<WealthAccount>, lastUsed: String?): String? =
    accounts.firstOrNull { it.id == lastUsed }?.id ?: accounts.firstOrNull()?.id

@Composable
private fun AmountInput(value: String, onChange: (String) -> Unit, label: String, allowNegative: Boolean = false) {
    OutlinedTextField(
        value, { input -> if (input.isEmpty() || input.matches(Regex(if (allowNegative) """^-?\d{0,11}(\.\d{0,2})?$""" else """^\d{0,11}(\.\d{0,2})?$"""))) onChange(input) },
        label = { Text(label) }, singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth(), colors = pockitTextFieldColors()
    )
}

@Composable
fun AddAccountDialog(notAssignedPaise: Long, busy: Boolean, onDismiss: () -> Unit, onSave: (String, WealthAccountType, Long) -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var type by rememberSaveable { mutableStateOf(WealthAccountType.BANK) }
    var amount by rememberSaveable { mutableStateOf("") }
    val opening = if (amount.isBlank()) 0L else Money.parseBalance(amount)?.takeIf { it >= 0 }
    val split = opening?.let { AccountLedger.openingSplit(it, notAssignedPaise) }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Add account") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(PockitSpacing.md)) {
                Row(horizontalArrangement = Arrangement.spacedBy(PockitSpacing.sm)) {
                    SPENDING_TYPES.forEach { option ->
                        FilterChip(selected = type == option, onClick = { type = option }, label = { Text(option.label.substringBefore(" ")) },
                            leadingIcon = { Icon(accountIcon(option), null, Modifier.size(18.dp)) })
                    }
                }
                OutlinedTextField(name, { if (it.length <= AccountLedger.MAX_NAME_LENGTH) name = it }, singleLine = true,
                    label = { Text(if (type == WealthAccountType.CASH) "Name (e.g. Cash in hand)" else "Name (e.g. ICICI, SBI, Paytm)") },
                    modifier = Modifier.fillMaxWidth(), colors = pockitTextFieldColors())
                AmountInput(amount, { amount = it }, "Money in it right now (₹)")
                if (split != null && split.fromUnassignedPaise > 0) Text(
                    "${Money.format(split.fromUnassignedPaise)} comes from your Not assigned money" +
                        if (split.newMoneyPaise > 0) " and ${Money.format(split.newMoneyPaise)} is added to your total." else ", so your total stays the same.",
                    style = MaterialTheme.typography.bodySmall, color = PockitColors.textMuted
                ) else if (split != null && split.newMoneyPaise > 0) Text(
                    "This adds ${Money.format(split.newMoneyPaise)} to your total.", style = MaterialTheme.typography.bodySmall, color = PockitColors.textMuted
                )
            }
        },
        confirmButton = {
            Button(onClick = { onSave(name.trim(), type, opening ?: 0L) }, enabled = !busy && name.isNotBlank() && opening != null) {
                Text(if (busy) "Saving…" else "Add")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !busy, colors = pockitTextButtonColors()) { Text("Cancel") } }
    )
}

@Composable
fun EditAccountDialog(
    account: WealthAccount,
    busy: Boolean,
    onDismiss: () -> Unit,
    /** New name and/or new balance; null means unchanged. */
    onSave: (String?, Long?) -> Unit,
    onArchive: () -> Unit
) {
    var name by rememberSaveable(account.id) { mutableStateOf(account.name) }
    var amount by rememberSaveable(account.id) { mutableStateOf(Money.decimal(account.balancePaise)) }
    var confirmArchive by remember { mutableStateOf(false) }
    val value = Money.parseBalance(amount)
    if (confirmArchive) {
        AlertDialog(
            onDismissRequest = { confirmArchive = false },
            title = { Text("Archive ${account.name}?") },
            text = { Text(if (account.balancePaise != 0L) "Its ${Money.format(account.balancePaise)} moves to Not assigned. Your total doesn't change and old entries keep the account name." else "Old entries keep the account name. You can't pick it for new entries.") },
            confirmButton = { Button(onClick = { confirmArchive = false; onArchive() }, enabled = !busy) { Text("Archive") } },
            dismissButton = { TextButton(onClick = { confirmArchive = false }, colors = pockitTextButtonColors()) { Text("Keep") } }
        )
        return
    }
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Edit account") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(PockitSpacing.md)) {
                OutlinedTextField(name, { if (it.length <= AccountLedger.MAX_NAME_LENGTH) name = it }, singleLine = true, label = { Text("Name") },
                    modifier = Modifier.fillMaxWidth(), colors = pockitTextFieldColors())
                AmountInput(amount, { amount = it }, "Correct balance (₹)", allowNegative = true)
                Text("Correcting the balance also changes your total by the difference. It isn't counted as income or spending.",
                    style = MaterialTheme.typography.bodySmall, color = PockitColors.textMuted)
                TextButton(onClick = { confirmArchive = true }, enabled = !busy, colors = pockitTextButtonColors()) { Text("Archive account", color = PockitColors.danger) }
            }
        },
        confirmButton = {
            Button(enabled = !busy && name.isNotBlank() && value != null, onClick = {
                val newName = name.trim().takeIf { it != account.name }
                val newBalance = value?.takeIf { it != account.balancePaise }
                if (newName == null && newBalance == null) onDismiss() else onSave(newName, newBalance)
            }) { Text(if (busy) "Saving…" else "Save") }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !busy, colors = pockitTextButtonColors()) { Text("Cancel") } }
    )
}

/** Moves money between accounts. Not assigned can be the source, to place untracked money. */
@Composable
fun TransferDialog(
    accounts: List<WealthAccount>,
    notAssignedPaise: Long,
    hidden: Boolean,
    busy: Boolean,
    initialFrom: String? = accounts.firstOrNull()?.id,
    onDismiss: () -> Unit,
    onTransfer: (String?, String?, Long, String) -> Unit
) {
    var from by rememberSaveable { mutableStateOf(initialFrom) }
    var to by rememberSaveable { mutableStateOf(accounts.firstOrNull { it.id != initialFrom }?.id) }
    var amount by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    val value = Money.parse(amount)
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text("Move money") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(PockitSpacing.md)) {
                AccountChipsRow("From", accounts, from, hidden, { from = it; if (to == it) to = null }, allowNotAssigned = notAssignedPaise != 0L)
                if (from == null && notAssignedPaise != 0L) Text("Not assigned: ${AmountPrivacy.format(notAssignedPaise, hidden)}", style = MaterialTheme.typography.bodySmall, color = PockitColors.textMuted)
                AccountChipsRow("To", accounts.filter { it.id != from }, to, hidden, { to = it })
                AmountInput(amount, { amount = it }, "Amount (₹)")
                OutlinedTextField(note, { if (it.length <= 60) note = it }, singleLine = true, label = { Text("Note (optional, e.g. ATM)") },
                    modifier = Modifier.fillMaxWidth(), colors = pockitTextFieldColors())
            }
        },
        confirmButton = {
            Button(enabled = !busy && value != null && from != to && (from != null || to != null), onClick = { onTransfer(from, to, value!!, note.trim()) }) {
                Text(if (busy) "Moving…" else "Move")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss, enabled = !busy, colors = pockitTextButtonColors()) { Text("Cancel") } }
    )
}

/**
 * Asks which account a group or friend payment used, right before the action runs. With no money
 * accounts it answers null at once, so people who don't use accounts see no extra step.
 */
class AccountAsk internal constructor() {
    internal var request by mutableStateOf<AccountAskRequest?>(null)
    internal var accounts: List<WealthAccount> = emptyList()

    /** [incoming] true when money comes in (received back, took udhaar). */
    fun ask(title: String, incoming: Boolean, onCancel: () -> Unit = {}, onPick: (String?) -> Unit) {
        if (accounts.isEmpty()) onPick(null) else request = AccountAskRequest(title, incoming, onPick, onCancel)
    }
}

internal data class AccountAskRequest(val title: String, val incoming: Boolean, val onPick: (String?) -> Unit, val onCancel: () -> Unit)

@Composable
fun rememberAccountAsk(): AccountAsk {
    val vm: MoneyAccountsViewModel = androidx.lifecycle.viewmodel.compose.viewModel()
    val state by vm.state.collectAsState()
    val hidden by AmountPrivacy.hidden.collectAsState()
    val ask = remember { AccountAsk() }
    ask.accounts = state.spending
    ask.request?.let { request ->
        val title = request.title
        val incoming = request.incoming
        val onPick = request.onPick
        val type = if (incoming) com.invatech.pockit.ui.home.model.WalletTransactionType.INCOME else com.invatech.pockit.ui.home.model.WalletTransactionType.EXPENSE
        var choice by remember(title) { mutableStateOf(defaultAccountId(state.spending, com.invatech.pockit.data.repository.MoneyAccountRepository.lastUsed(type))) }
        AlertDialog(
            onDismissRequest = { ask.request = null; request.onCancel() },
            title = { Text(title) },
            text = {
                AccountChipsRow(if (incoming) "Received in" else "Paid from", state.spending, choice, hidden, { choice = it },
                    allowNotAssigned = true, nullLabel = "Don't track", nullSubtitle = "Balance unchanged")
            },
            confirmButton = {
                Button(onClick = {
                    ask.request = null
                    choice?.let { com.invatech.pockit.data.repository.MoneyAccountRepository.rememberUsed(type, it) }
                    onPick(choice)
                }) { Text("Continue") }
            },
            dismissButton = { TextButton(onClick = { ask.request = null; request.onCancel() }, colors = pockitTextButtonColors()) { Text("Cancel") } }
        )
    }
    return ask
}
