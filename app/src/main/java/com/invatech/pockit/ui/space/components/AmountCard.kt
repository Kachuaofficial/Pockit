package com.invatech.pockit.ui.space.components

/*
 * Shared-expense amount input. Keeps editable text in the caller and reports changes through a callback.
 */

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.invatech.pockit.ui.theme.Ink
import com.invatech.pockit.ui.theme.PockitColors

@Composable
fun AmountCard(
    amountText: String,
    onAmountChange: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = PockitColors.surface,
        border = androidx.compose.foundation.BorderStroke(1.dp, PockitColors.border),
        shape = RoundedCornerShape(30.dp),
        modifier = modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(22.dp)) {
            Text(
                text = "Amount",
                style = MaterialTheme.typography.labelMedium,
                color = PockitColors.textMuted
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "₹",
                    style = MaterialTheme.typography.displayLarge,
                    color = PockitColors.brandText
                )
                Spacer(modifier = Modifier.width(8.dp))
                BasicTextField(
                    value = amountText,
                    onValueChange = onAmountChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.displayLarge.copy(color = PockitColors.text),
                    cursorBrush = SolidColor(PockitColors.brandText),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.weight(1f),
                    decorationBox = { inner ->
                        Box {
                            if (amountText.isEmpty()) {
                                Text(
                                    text = "0",
                                    style = MaterialTheme.typography.displayLarge,
                                    color = PockitColors.textSubtle
                                )
                            }
                            inner()
                        }
                    }
                )
            }
        }
    }
}
