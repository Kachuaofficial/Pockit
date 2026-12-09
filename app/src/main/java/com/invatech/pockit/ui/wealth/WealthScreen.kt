package com.invatech.pockit.ui.wealth

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.AccountBalance
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Savings
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import com.invatech.pockit.data.repository.WealthRepository
import com.invatech.pockit.data.wealth.*
import com.invatech.pockit.domain.Money
import com.invatech.pockit.ui.finance.PageHeading
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

data class WealthUiState(
    val accounts: List<WealthAccount> = emptyList(),
    val loading: Boolean = true,
    val busy: Boolean = false,
    val message: String? = null
)

class WealthViewModel(private val repository: WealthRepository = WealthRepository()) : ViewModel() {
    private val mutable = MutableStateFlow(WealthUiState())
    val state = mutable.asStateFlow()

    init {
        viewModelScope.launch {
            repository.observeAccounts().catch { mutable.value = mutable.value.copy(loading = false, message = it.message) }
                .collect { mutable.value = mutable.value.copy(accounts = it, loading = false, message = null) }
        }
    }

    fun save(name: String, type: WealthAccountType, balance: Long, reserved: Long, onDone: () -> Unit) {
        if (mutable.value.busy) return
        viewModelScope.launch {
            mutable.value = mutable.value.copy(busy = true, message = null)
            runCatching { repository.save(WealthAccount("", name, type, balance, reserved)) }
                .onSuccess { onDone() }
                .onFailure { mutable.value = mutable.value.copy(message = it.message ?: "Account could not be saved.") }
            mutable.value = mutable.value.copy(busy = false)
        }
    }

    fun delete(id: String) = viewModelScope.launch {
        runCatching { repository.delete(id) }
            .onFailure { mutable.value = mutable.value.copy(message = it.message ?: "Account could not be removed.") }
    }
}

@Composable
fun WealthScreen(
    socialNetPaise: Long,
    socialPayablesPaise: Long,
    onBack: () -> Unit,
    vm: WealthViewModel = viewModel()
) {
    val state by vm.state.collectAsState()
    var showAdd by remember { mutableStateOf(false) }
    val summary = remember(state.accounts, socialNetPaise, socialPayablesPaise) {
        wealthSummary(state.accounts, socialNetPaise, socialPayablesPaise)
    }

    if (showAdd) AddAccountDialog(
        busy = state.busy,
        onDismiss = { showAdd = false },
        onSave = { name, type, balance, reserved -> vm.save(name, type, balance, reserved) { showAdd = false } }
    )

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(20.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item { PageHeading("Accounts & Net Worth", "Know what you own, what you owe, and what is actually safe to spend. Spending accounts are managed by pulling down the Home balance card.", onBack) }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                SummaryCard("Real net worth", Money.format(summary.netWorthPaise), "Includes Udhaar & Spaces", MaterialTheme.colorScheme.primaryContainer, Modifier.weight(1f))
                SummaryCard("Safe to spend", Money.format(summary.safeToSpendPaise), "After reserves & dues", MaterialTheme.colorScheme.tertiaryContainer, Modifier.weight(1f))
            }
        }
        item {
            Surface(shape = RoundedCornerShape(22.dp), color = MaterialTheme.colorScheme.surfaceVariant) {
                Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("How Safe-to-Spend is calculated", fontWeight = FontWeight.Bold)
                    Text("Liquid ${Money.format(summary.liquidPaise)} − reserved ${Money.format(summary.reservedPaise)} − money you owe ${Money.format(summary.socialPayablesPaise)}", style = MaterialTheme.typography.bodySmall)
                    Text("Assets ${Money.format(summary.assetsPaise)} · liabilities ${Money.format(summary.liabilitiesPaise)} · social net ${Money.format(summary.socialNetPaise)}", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
        item {
            Button(onClick = { showAdd = true }, modifier = Modifier.fillMaxWidth()) {
                Icon(Icons.Outlined.Add, null); Spacer(Modifier.width(8.dp)); Text("Add account")
            }
        }
        if (state.loading) item { LinearProgressIndicator(Modifier.fillMaxWidth()) }
        if (!state.loading && state.accounts.isEmpty()) item {
            Text("Add cash, bank, wallet, credit-card or loan balances to unlock your complete money picture.", style = MaterialTheme.typography.bodyMedium)
        }
        items(state.accounts.filterNot { it.archived }, key = { it.id }) { account ->
            Surface(shape = RoundedCornerShape(20.dp), tonalElevation = 1.dp) {
                Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(if (account.type.isAsset) Icons.Outlined.AccountBalance else Icons.Outlined.CreditCard, null)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Text(account.name, fontWeight = FontWeight.Bold)
                        Text(account.type.label + (if (account.tracked) " · Used for spending" else "") + if (account.reservedPaise > 0) " · ${Money.format(account.reservedPaise)} reserved" else "", style = MaterialTheme.typography.bodySmall)
                    }
                    Text((if (account.type.isAsset) "" else "−") + Money.format(account.balancePaise), fontWeight = FontWeight.Bold)
                    // Spending accounts are archived from Home > Your money so the total stays correct.
                    if (!account.tracked) IconButton(onClick = { vm.delete(account.id) }) { Icon(Icons.Outlined.Delete, "Delete account") }
                }
            }
        }
        state.message?.let { item { Text(it, color = MaterialTheme.colorScheme.error) } }
    }
}

@Composable
private fun SummaryCard(title: String, value: String, subtitle: String, color: Color, modifier: Modifier = Modifier) {
    Surface(modifier, color = color, shape = RoundedCornerShape(22.dp)) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.labelLarge)
            Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Text(subtitle, style = MaterialTheme.typography.labelSmall)
        }
    }
}

@Composable
private fun AddAccountDialog(
    busy: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, WealthAccountType, Long, Long) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var balanceText by remember { mutableStateOf("") }
    var reserveText by remember { mutableStateOf("") }
    var type by remember { mutableStateOf(WealthAccountType.BANK) }
    var menu by remember { mutableStateOf(false) }
    val balance = Money.parseBalance(balanceText)?.takeIf { it >= 0 }
    val reserve = if (reserveText.isBlank()) 0L else Money.parseBalance(reserveText)?.takeIf { it >= 0 }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add money account") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(name, { name = it }, label = { Text("Account name") }, singleLine = true, colors = com.invatech.pockit.ui.theme.pockitTextFieldColors())
                Box {
                    OutlinedButton(onClick = { menu = true }, modifier = Modifier.fillMaxWidth(), colors = com.invatech.pockit.ui.theme.pockitOutlinedButtonColors()) { Text(type.label) }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        WealthAccountType.entries.forEach { option -> DropdownMenuItem(text = { Text(option.label) }, onClick = { type = option; menu = false }) }
                    }
                }
                OutlinedTextField(balanceText, { balanceText = it }, label = { Text(if (type.isAsset) "Current balance (₹)" else "Outstanding amount (₹)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, colors = com.invatech.pockit.ui.theme.pockitTextFieldColors())
                if (type.isLiquid) OutlinedTextField(reserveText, { reserveText = it }, label = { Text("Protected reserve (₹, optional)") }, keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal), singleLine = true, colors = com.invatech.pockit.ui.theme.pockitTextFieldColors())
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(name.trim(), type, balance!!, reserve ?: 0L) },
                enabled = !busy && name.isNotBlank() && balance != null && reserve != null && reserve <= balance
            ) { Text(if (busy) "Saving…" else "Add") }
        },
        dismissButton = { TextButton(onClick = onDismiss, colors = com.invatech.pockit.ui.theme.pockitTextButtonColors()) { Text("Cancel") } }
    )
}
