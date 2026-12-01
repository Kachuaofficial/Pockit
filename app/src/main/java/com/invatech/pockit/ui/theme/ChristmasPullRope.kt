package com.invatech.pockit.ui.theme

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Manual-only theme switch that lives inside the Home header and scrolls away with it. */
@Composable
fun ChristmasPullRope(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val haptics = LocalHapticFeedback.current
    val density = LocalDensity.current
    val festival = LocalFestivalTheme.current
    val thresholdPx = with(density) { 54.dp.toPx() }
    val maxPullPx = with(density) { 78.dp.toPx() }
    var dragPx by remember { mutableFloatStateOf(0f) }
    val displayedDrag by animateFloatAsState(
        targetValue = dragPx,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "christmas_rope_return"
    )

    fun toggle() {
        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        FestivalThemeSettings.toggleChristmas(context)
    }

    Column(
        modifier = modifier
            .width(72.dp)
            .height(142.dp)
            .semantics {
                role = Role.Switch
                contentDescription = if (festival.isChristmas) {
                    "Christmas mode on. Pull or activate to return to classic mode."
                } else {
                    "Christmas pull rope. Pull or activate to turn Christmas mode on."
                }
                onClick {
                    toggle()
                    true
                }
            }
            .pointerInput(festival.isChristmas) {
                detectVerticalDragGestures(
                    onVerticalDrag = { change, delta ->
                        change.consume()
                        dragPx = (dragPx + delta).coerceIn(0f, maxPullPx)
                    },
                    onDragEnd = {
                        if (dragPx >= thresholdPx) toggle()
                        dragPx = 0f
                    },
                    onDragCancel = { dragPx = 0f }
                )
            },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(Modifier.width(56.dp).height(142.dp)) {
            Canvas(Modifier.fillMaxSize()) {
                val x = size.width / 2f
                val bellY = 28.dp.toPx() + displayedDrag
                drawLine(
                    brush = Brush.horizontalGradient(
                        listOf(Color(0xFF7A4B2A), Color(0xFFD0A06A), Color(0xFF6A3F25))
                    ),
                    start = Offset(x, 0f),
                    end = Offset(x, bellY),
                    strokeWidth = 5.dp.toPx(),
                    cap = StrokeCap.Round
                )
            }
            Surface(
                color = if (festival.isChristmas) Color(0xFF0D6248) else Color(0xFFB3263E),
                contentColor = Color.White,
                shape = CircleShape,
                shadowElevation = 7.dp,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .offset(y = 10.dp)
                    .graphicsLayer { translationY = displayedDrag }
                    .size(38.dp)
                    .shadow(4.dp, CircleShape)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(if (festival.isChristmas) "❄" else "🔔", fontSize = 17.sp)
                }
            }
        }
    }
}
