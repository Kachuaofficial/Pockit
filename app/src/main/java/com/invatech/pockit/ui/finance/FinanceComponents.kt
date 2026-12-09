package com.invatech.pockit.ui.finance

/*
 * Reusable headings, cards, monetary input and error notices for finance screens.
 * Amount fields keep text editable; Money and the repository perform the authoritative financial checks.
 */

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.BorderStroke
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.snap
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.invatech.pockit.ui.theme.PockitColors

@Composable
fun PageHeading(title: String, subtitle: String = "", onBack: (() -> Unit)? = null) {
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = androidx.compose.ui.Alignment.CenterVertically
    ) {
        if (onBack != null) IconButton(
            onClick = onBack,
            modifier = Modifier.padding(end = 8.dp),
            colors = androidx.compose.material3.IconButtonDefaults.iconButtonColors(containerColor = PockitColors.surface)
        ) {
            Icon(
                Icons.AutoMirrored.Outlined.ArrowBack,
                "Back",
                tint = PockitColors.text
            )
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.headlineMedium)
            if (subtitle.isNotBlank()) Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        com.invatech.pockit.ui.common.mascot.ScreenMascotBadge()
    }
}

@Composable
fun FinanceCard(
    modifier: Modifier = Modifier,
    color: Color = PockitColors.surface,
    content: @Composable ColumnScope.() -> Unit
) {
    val motion by com.invatech.pockit.ui.common.motion.MotionSettings.enabled.collectAsState()
    val reveal = remember { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(motion) {
        if (motion) reveal.animateTo(
            1f,
            spring(dampingRatio = .76f, stiffness = 240f)
        ) else reveal.snapTo(1f)
    }
    Box(modifier.fillMaxWidth()) {
      Card(
        Modifier
            .fillMaxWidth()
            .animateContentSize(animationSpec = if (motion) spring(dampingRatio = 1f, stiffness = 500f) else snap())
            .graphicsLayer {
                alpha = reveal.value.coerceIn(0f, 1f)
                translationY = (1f - reveal.value) * 16.dp.toPx()
                scaleX = .98f + .02f * reveal.value
                scaleY = .98f + .02f * reveal.value
            },
        shape = com.invatech.pockit.ui.theme.PockitRadius.cardShape,
        colors = CardDefaults.cardColors(containerColor = color, contentColor = PockitColors.text)
      ) {
        Column(
            Modifier.padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content
        )
      }
    }
}

@Composable
fun AmountField(value: String, onChange: (String) -> Unit, label: String = "Amount (₹)") {
    OutlinedTextField(
        value,
        onChange,
        label = { Text(label) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        modifier = Modifier.fillMaxWidth(), colors = com.invatech.pockit.ui.theme.pockitTextFieldColors()
    )
}

@Composable
fun ErrorNotice(message: String?) {
    val visible = com.invatech.pockit.ui.common.visibleError(message, com.invatech.pockit.ui.common.rememberOnline())
    if (visible != null) Text(
        visible,
        color = PockitColors.danger,
        style = MaterialTheme.typography.bodyMedium
    )
}
