package com.invatech.pockit.ui.friends

/*
 * Full-page form for recording money lent to, borrowed from, or settled with one connected friend.
 * The friend is fixed by the screen that opened it, so no other friends are listed here.
 */

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ArrowDownward
import androidx.compose.material.icons.outlined.ArrowUpward
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.invatech.pockit.domain.Money
import com.invatech.pockit.ui.common.design.PockitAppBar
import com.invatech.pockit.ui.friends.model.ExpenseDirection
import com.invatech.pockit.ui.friends.model.Friend
import com.invatech.pockit.ui.space.components.PockitPrimaryButton
import com.invatech.pockit.ui.theme.PockitColors
import com.invatech.pockit.ui.theme.PockitRadius
import com.invatech.pockit.ui.theme.PockitSpacing

@Composable
internal fun FriendEntryScreen(
    friend: Friend,
    initialDirection: ExpenseDirection,
    onBack: () -> Unit,
    onSave: (direction: ExpenseDirection, amount: Double, description: String, note: String?) -> Unit
) {
    BackHandler(onBack = onBack)
    var direction by rememberSaveable { mutableStateOf(initialDirection) }
    var amountText by rememberSaveable { mutableStateOf("") }
    var description by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var attempted by rememberSaveable { mutableStateOf(false) }

    val amountPaise = Money.parse(amountText)
    val amountError = if (attempted && amountPaise == null) "Enter an amount greater than ₹0" else null
    val title = when (direction) {
        ExpenseDirection.GAVE_UDHAR -> "${friend.name} owes you"
        ExpenseDirection.TOOK_UDHAR -> "You owe ${friend.name}"
        ExpenseDirection.SETTLE_UP -> "Record a repayment"
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(PockitColors.background)
            .statusBarsPadding()
            .imePadding()
    ) {
        PockitAppBar(title = title, subtitle = "${friend.avatarEmoji} ${friend.name}", onBack = onBack)
        Column(
            Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = PockitSpacing.screen),
            verticalArrangement = Arrangement.spacedBy(PockitSpacing.section)
        ) {
            Text("What happened?", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = PockitColors.text)
            Row(
                Modifier.fillMaxWidth().selectableGroup(),
                horizontalArrangement = Arrangement.spacedBy(PockitSpacing.sm)
            ) {
                DirectionOption("They owe me", Icons.Outlined.ArrowUpward, direction == ExpenseDirection.GAVE_UDHAR, Modifier.weight(1f)) {
                    direction = ExpenseDirection.GAVE_UDHAR
                }
                DirectionOption("I owe them", Icons.Outlined.ArrowDownward, direction == ExpenseDirection.TOOK_UDHAR, Modifier.weight(1f)) {
                    direction = ExpenseDirection.TOOK_UDHAR
                }
            }
            Text(
                when (direction) {
                    ExpenseDirection.GAVE_UDHAR -> "You paid or gave money. ${friend.name} will owe you."
                    ExpenseDirection.TOOK_UDHAR -> "${friend.name} paid or gave money. You'll owe them."
                    ExpenseDirection.SETTLE_UP -> "Use this when either of you pays back an existing balance."
                },
                style = MaterialTheme.typography.bodySmall,
                color = PockitColors.textMuted
            )

            Column(verticalArrangement = Arrangement.spacedBy(PockitSpacing.xs)) {
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { input ->
                        if (input.isEmpty() || input.matches(Regex("""^\d{0,9}(\.\d{0,2})?$"""))) amountText = input
                    },
                    label = { Text("Amount") },
                    prefix = { Text("₹") },
                    singleLine = true,
                    isError = amountError != null,
                    supportingText = amountError?.let { { Text(it) } },
                    textStyle = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    shape = PockitRadius.cardShape,
                    colors = fieldColors(),
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(PockitSpacing.sm)
                ) {
                    listOf(100L, 200L, 500L, 1000L, 2000L).forEach { add ->
                        AssistChip(
                            onClick = {
                                val current = Money.parse(amountText) ?: 0L
                                val next = current + add * 100
                                amountText = if (next % 100 == 0L) (next / 100).toString()
                                else "%d.%02d".format(next / 100, next % 100)
                            },
                            label = { Text("+${Money.format(add * 100)}") }
                        )
                    }
                }
            }

            OutlinedTextField(
                value = description,
                onValueChange = { if (it.length <= 60) description = it },
                label = { Text("What was it for?") },
                placeholder = { Text("e.g. Dinner share, cab, rent") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                shape = PockitRadius.cardShape,
                colors = fieldColors(),
                modifier = Modifier.fillMaxWidth()
            )

            OutlinedTextField(
                value = note,
                onValueChange = { if (it.length <= 200) note = it },
                label = { Text("Note (optional)") },
                minLines = 2,
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
                shape = PockitRadius.cardShape,
                colors = fieldColors(),
                modifier = Modifier.fillMaxWidth()
            )
        }

        Box(
            Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = PockitSpacing.screen, vertical = PockitSpacing.md)
        ) {
            PockitPrimaryButton(
                text = when (direction) {
                    ExpenseDirection.GAVE_UDHAR -> "Save amount they owe"
                    ExpenseDirection.TOOK_UDHAR -> "Save amount I owe"
                    ExpenseDirection.SETTLE_UP -> "Save repayment"
                },
                onClick = {
                    attempted = true
                    val paise = amountPaise ?: return@PockitPrimaryButton
                    onSave(direction, paise / 100.0, description.trim(), note.trim().ifBlank { null })
                    onBack()
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}

@Composable
private fun DirectionOption(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        shape = PockitRadius.tileShape,
        color = if (selected) PockitColors.primarySoft else PockitColors.surface,
        border = BorderStroke(1.dp, if (selected) PockitColors.primary else PockitColors.border),
        modifier = modifier
            .heightIn(min = 56.dp)
            .selectable(selected = selected, onClick = onClick, role = Role.RadioButton)
    ) {
        Row(
            Modifier.padding(vertical = PockitSpacing.md, horizontal = PockitSpacing.sm),
            horizontalArrangement = Arrangement.spacedBy(PockitSpacing.xs, Alignment.CenterHorizontally),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                icon,
                contentDescription = null,
                tint = if (selected) PockitColors.primary else PockitColors.textMuted,
                modifier = Modifier.size(18.dp)
            )
            Text(
                label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = if (selected) PockitColors.onPrimarySoft else PockitColors.text
            )
        }
    }
}

@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = PockitColors.surface,
    unfocusedContainerColor = PockitColors.surface,
    focusedBorderColor = PockitColors.primary,
    unfocusedBorderColor = PockitColors.border
)
