package com.invatech.pockit.ui.friends

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material.icons.outlined.QrCode2
import androidx.compose.material.icons.outlined.QrCodeScanner
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.material.icons.automirrored.outlined.ReceiptLong
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.invatech.pockit.data.local.database.FinanceRecord
import com.invatech.pockit.domain.Money
import com.invatech.pockit.ui.theme.PockitColors
import java.text.DateFormat
import java.util.Date

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun FriendAddOptionsSheet(
    onDismiss: () -> Unit,
    onAddPersonal: () -> Unit,
    onScanFriend: () -> Unit,
    onShareCode: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss, containerColor = PockitColors.surface) {
        Column(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 30.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Add a friend", fontSize = 24.sp, fontWeight = FontWeight.Black, color = PockitColors.text)
            Text("Choose how you want to track money together.", color = PockitColors.textMuted, fontSize = 14.sp)
            FriendActionRow(
                title = "Add without connection",
                subtitle = "Create a private khata using only their name",
                icon = Icons.Outlined.PersonAdd,
                tint = PockitColors.brandText,
                background = PockitColors.primarySoft,
                onClick = onAddPersonal
            )
            FriendActionRow(
                title = "Scan friend's code",
                subtitle = "Connect both Pockit accounts instantly",
                icon = Icons.Outlined.QrCodeScanner,
                tint = PockitColors.brandText,
                background = PockitColors.elevated,
                onClick = onScanFriend
            )
            FriendActionRow(
                title = "Show my code",
                subtitle = "Let your friend scan and connect with you",
                icon = Icons.Outlined.QrCode2,
                tint = PockitColors.success,
                background = PockitColors.successSoft,
                onClick = onShareCode
            )
        }
    }
}

@Composable
private fun FriendActionRow(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    background: Color,
    onClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = PockitColors.surface,
        shadowElevation = 2.dp,
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick)
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Surface(shape = RoundedCornerShape(16.dp), color = background, modifier = Modifier.size(50.dp)) {
                Icon(icon, null, tint = tint, modifier = Modifier.padding(13.dp))
            }
            Spacer(Modifier.width(13.dp))
            Column(Modifier.weight(1f)) {
                Text(title, fontSize = 16.sp, fontWeight = FontWeight.Bold, color = PockitColors.text)
                Text(subtitle, fontSize = 12.sp, color = PockitColors.textMuted, maxLines = 2)
            }
        }
    }
}

/**
 * Full-page detail for a private (unconnected) udhar contact: balance, add-entry action and the
 * entry history. Shown above the friends list with its own back button and system back handling.
 */
@Composable
internal fun PersonalFriendDetailScreen(
    name: String,
    records: List<FinanceRecord>,
    balance: Long,
    busy: Boolean,
    onDismiss: () -> Unit,
    onAddEntry: () -> Unit,
    onDelete: (FinanceRecord) -> Unit
) {
    var deleting by remember { mutableStateOf<FinanceRecord?>(null) }
    androidx.activity.compose.BackHandler(onBack = onDismiss)
    val palette = com.invatech.pockit.ui.theme.PockitColors
    val sorted = remember(records) { records.sortedByDescending { it.occurredAt } }
    Column(
        Modifier
            .fillMaxSize()
            .background(palette.background)
            .statusBarsPadding()
    ) {
        com.invatech.pockit.ui.common.design.PockitAppBar(title = name, subtitle = "Private khata", onBack = onDismiss)
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 8.dp, bottom = 32.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Surface(
                    shape = com.invatech.pockit.ui.theme.PockitRadius.heroShape,
                    color = if (balance >= 0) palette.successSoft else palette.dangerSoft,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            when {
                                balance > 0 -> "$name owes you"
                                balance < 0 -> "You owe $name"
                                else -> "All settled"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.textMuted
                        )
                        Text(
                            Money.format(kotlin.math.abs(balance)),
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (balance >= 0) palette.success else palette.danger
                        )
                        Text("Only you can see this record.", style = MaterialTheme.typography.bodySmall, color = palette.textMuted)
                    }
                }
            }
            item {
                Button(
                    onClick = onAddEntry,
                    enabled = !busy,
                    shape = com.invatech.pockit.ui.theme.PockitRadius.pillShape,
                    colors = ButtonDefaults.buttonColors(containerColor = palette.primary),
                    modifier = Modifier.fillMaxWidth().height(52.dp)
                ) { Text("Add entry or repayment", fontWeight = FontWeight.Bold) }
            }
            item { com.invatech.pockit.ui.common.design.SectionHeader("History") }
            if (sorted.isEmpty()) item {
                com.invatech.pockit.ui.common.design.EmptyState(
                    icon = Icons.AutoMirrored.Outlined.ReceiptLong,
                    mascot = com.invatech.pockit.ui.common.mascot.MomoMood.NEUTRAL,
                    title = "No entries yet",
                    message = "Record who paid and keep track of what each person owes."
                )
            } else items(sorted, key = { it.id }) { row ->
                Surface(
                    shape = com.invatech.pockit.ui.theme.PockitRadius.cardShape,
                    color = palette.surface,
                    border = androidx.compose.foundation.BorderStroke(1.dp, palette.border),
                    modifier = Modifier.animateItem()
                ) {
                    Row(Modifier.fillMaxWidth().padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(directionLabel(row.direction), style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = palette.brandText)
                            Text(Money.format(row.amountPaise), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            if (row.note.isNotBlank()) Text(row.note, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(row.occurredAt)), style = MaterialTheme.typography.labelSmall, color = palette.textMuted)
                        }
                        androidx.compose.material3.IconButton(onClick = { deleting = row }) {
                            Icon(Icons.Outlined.DeleteOutline, "Delete entry", tint = palette.danger)
                        }
                    }
                }
            }
        }
    }
    deleting?.let { row ->
        AlertDialog(
            onDismissRequest = { deleting = null },
            title = { Text("Delete entry?") },
            text = { Text("This entry will be removed and the balance recalculated.") },
            confirmButton = { TextButton(enabled = !busy, onClick = { onDelete(row); deleting = null }, colors = com.invatech.pockit.ui.theme.pockitTextButtonColors()) { Text("Delete") } },
            dismissButton = { TextButton(onClick = { deleting = null }, colors = com.invatech.pockit.ui.theme.pockitTextButtonColors()) { Text("Cancel") } }
        )
    }
}

@Composable
internal fun RecordUdharDialog(
    initialName: String,
    busy: Boolean,
    error: String?,
    onDismiss: () -> Unit,
    onSave: (String, Long, String, String) -> Unit
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    var amount by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var direction by remember { mutableStateOf("LENT") }
    val parsedAmount = Money.parse(amount)
    AlertDialog(
        onDismissRequest = { if (!busy) onDismiss() },
        title = { Text(if (initialName.isBlank()) "Add without connection" else "Record with $initialName", fontWeight = FontWeight.Black) },
        text = {
            Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(name, { name = it }, enabled = initialName.isBlank(), singleLine = true, label = { Text("Friend's name") }, modifier = Modifier.fillMaxWidth(), colors = com.invatech.pockit.ui.theme.pockitTextFieldColors())
                OutlinedTextField(
                    amount,
                    { amount = it.filter { char -> char.isDigit() || char == '.' } },
                    singleLine = true,
                    label = { Text("Amount") },
                    prefix = { Text("₹") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(), colors = com.invatech.pockit.ui.theme.pockitTextFieldColors()
                )
                Text("What happened?", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(direction == "LENT", { direction = "LENT" }, label = { Text("They owe me") })
                    FilterChip(direction == "BORROWED", { direction = "BORROWED" }, label = { Text("I owe them") })
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(direction == "RECEIVED", { direction = "RECEIVED" }, label = { Text("They paid back") })
                    FilterChip(direction == "REPAID", { direction = "REPAID" }, label = { Text("I paid back") })
                }
                Text(
                    when (direction) {
                        "LENT" -> "You paid or gave money. They'll owe you."
                        "BORROWED" -> "They paid or gave money. You'll owe them."
                        "RECEIVED" -> "They returned money they owed you."
                        else -> "You returned money you owed them."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(note, { note = it }, label = { Text("Note (optional)") }, modifier = Modifier.fillMaxWidth(), colors = com.invatech.pockit.ui.theme.pockitTextFieldColors())
                if (!error.isNullOrBlank()) Text(error, color = MaterialTheme.colorScheme.error, fontSize = 12.sp)
            }
        },
        confirmButton = {
            TextButton(enabled = !busy && name.isNotBlank() && parsedAmount != null, onClick = { onSave(name, parsedAmount!!, direction, note) }, colors = com.invatech.pockit.ui.theme.pockitTextButtonColors()) {
                Text(if (busy) "Saving…" else "Save")
            }
        },
        dismissButton = { TextButton(enabled = !busy, onClick = onDismiss, colors = com.invatech.pockit.ui.theme.pockitTextButtonColors()) { Text("Cancel") } }
    )
}

private fun directionLabel(direction: String): String = when (direction) {
    "LENT" -> "You gave money"
    "BORROWED" -> "You received money"
    "RECEIVED" -> "They paid you back"
    else -> "You paid them back"
}
