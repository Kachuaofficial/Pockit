package com.invatech.pockit.ui.space.components

/*
 * Empty-state explanation shown before shared spaces are available.
 */

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.invatech.pockit.ui.theme.PockitColors

@Composable
fun SpacesEmptyState(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = PockitColors.surface,
        border = BorderStroke(1.dp, PockitColors.border)
    ) {
      Column(
          modifier = Modifier.padding(vertical = 32.dp, horizontal = 24.dp),
          horizontalAlignment = Alignment.CenterHorizontally
      ) {
        com.invatech.pockit.ui.common.mascot.MascotDuo(momoMood = com.invatech.pockit.ui.common.mascot.MascotMood.HAPPY, suzuMood = com.invatech.pockit.ui.common.mascot.MascotMood.WELCOME, size = 92.dp)
        Spacer(modifier = Modifier.height(12.dp))
        Text(
            text = "Start something together",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            color = PockitColors.text
        )

        Spacer(modifier = Modifier.height(8.dp))

        Text(
            text = "Create a space for your flatmates or next trip. Already invited? Tap Join space above.",
            style = MaterialTheme.typography.bodyMedium,
            color = PockitColors.textMuted,
            textAlign = TextAlign.Center,
            lineHeight = 20.sp
        )
      }
    }
}
