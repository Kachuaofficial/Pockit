package com.invatech.pockit.ui.common.explainer

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.outlined.HelpOutline
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.TouchApp
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalAccessibilityManager
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.invatech.pockit.domain.Money
import com.invatech.pockit.ui.common.design.PockitIconTile
import com.invatech.pockit.ui.common.design.pockitCategoryIcon
import com.invatech.pockit.ui.common.mascot.Momo
import com.invatech.pockit.ui.common.mascot.drawConfetti
import com.invatech.pockit.ui.common.motion.MotionSettings
import com.invatech.pockit.ui.intro.CoinColors
import com.invatech.pockit.ui.intro.drawCoin
import com.invatech.pockit.ui.theme.MomoColors
import com.invatech.pockit.ui.theme.PockitColors
import com.invatech.pockit.ui.theme.PockitRadius
import com.invatech.pockit.ui.theme.PockitSpacing
import com.invatech.pockit.ui.theme.pockitTextButtonColors
import kotlin.math.sin

/** Small "What is this?" link shown under a feature's first-run empty state. */
@Composable
fun FeatureExplainerLink(topic: ExplainerTopic, modifier: Modifier = Modifier) {
    var open by rememberSaveable { mutableStateOf(false) }
    TextButton(
        onClick = { open = true },
        modifier = modifier.semantics { contentDescription = "What is this? Watch a one minute guide to ${topic.title}" },
        colors = pockitTextButtonColors()
    ) {
        Icon(Icons.AutoMirrored.Outlined.HelpOutline, null, Modifier.size(18.dp))
        Spacer(Modifier.width(PockitSpacing.xs))
        Text("What is this?", fontWeight = FontWeight.SemiBold)
    }
    if (open) FeatureExplainerDialog(topic) { open = false }
}

/** Full-screen ~60 s animated explainer starring Momo. Silent; captions only. */
@Composable
fun FeatureExplainerDialog(topic: ExplainerTopic, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss, properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)) {
        Surface(Modifier.fillMaxSize(), color = PockitColors.background) {
            Box(Modifier.safeDrawingPadding()) { FeatureExplainerContent(topic, onDismiss) }
        }
    }
}

@Composable
private fun FeatureExplainerContent(topic: ExplainerTopic, onClose: () -> Unit) {
    val scenes = remember(topic) { FeatureExplainerScript.scenes(topic) }
    val motion by MotionSettings.enabled.collectAsState()
    var index by rememberSaveable { mutableIntStateOf(0) }
    var paused by rememberSaveable { mutableStateOf(false) }
    val elapsed = remember { mutableLongStateOf(0L) }
    val shownMs = remember { mutableLongStateOf(0L) } // keeps running while paused so the fade-in always finishes
    val scene = scenes[index]
    val a11y = LocalAccessibilityManager.current
    // Screen-reader users may ask for longer timeouts; honour that for the auto-advance.
    val duration = remember(scene, a11y) {
        a11y?.calculateRecommendedTimeoutMillis(scene.durationMs, containsIcons = false, containsText = true, containsControls = true)
            ?: scene.durationMs
    }
    val isLast = index == scenes.lastIndex
    val goNext = { FeatureExplainerScript.next(index, scenes.size)?.let { index = it } ?: onClose() }
    val goBack = { index = FeatureExplainerScript.previous(index) }

    // Own frame clock (not an Animatable) so timing still runs when the app's animation scale is 0.
    LaunchedEffect(index, duration) {
        elapsed.longValue = 0L
        shownMs.longValue = 0L
        var last = withFrameMillis { it }
        while (true) {
            val now = withFrameMillis { it }
            val delta = (now - last).coerceAtMost(100L)
            if (shownMs.longValue < FeatureExplainerScript.FADE_IN_MS) shownMs.longValue += delta
            if (!paused) elapsed.longValue = (elapsed.longValue + delta).coerceAtMost(duration)
            last = now
            if (elapsed.longValue >= duration) {
                FeatureExplainerScript.next(index, scenes.size)?.let { index = it }
                break // last scene holds until the person taps Got it / Skip
            }
        }
    }

    Column(Modifier.fillMaxSize().padding(horizontal = PockitSpacing.screen, vertical = PockitSpacing.md)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${topic.title}, explained",
                Modifier.weight(1f).semantics { heading() },
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = PockitColors.text
            )
            TextButton(onClick = onClose, colors = pockitTextButtonColors()) { Text(if (isLast) "Close" else "Skip", fontWeight = FontWeight.SemiBold) }
        }
        ProgressDots(scenes.size, index) { elapsed.longValue.toFloat() / duration }

        // Stage: tap left = back, right = next, middle = pause. Buttons below cover TalkBack.
        Box(
            Modifier
                .weight(1f)
                .fillMaxWidth()
                .clearAndSetSemantics { }
                .pointerInput(scenes.size) {
                    detectTapGestures { pos ->
                        when {
                            pos.x < size.width * 0.3f -> goBack()
                            pos.x > size.width * 0.7f -> goNext()
                            else -> paused = !paused
                        }
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            val fade = (shownMs.longValue.toFloat() / FeatureExplainerScript.FADE_IN_MS).coerceIn(0f, 1f)
            Column(
                Modifier.fillMaxWidth().graphicsLayer {
                    alpha = fade
                    if (motion) translationY = (1f - fade) * 24.dp.toPx()
                },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(Modifier.fillMaxWidth().height(220.dp), contentAlignment = Alignment.Center) {
                    // Animations off: every visual shows its finished frame.
                    val p = if (motion) elapsed.longValue.toFloat() / scene.durationMs else 1f
                    SceneVisual(scene, p.coerceIn(0f, 1f), if (motion) elapsed.longValue.toFloat() else Float.MAX_VALUE)
                }
                Spacer(Modifier.height(PockitSpacing.md))
                // Suzu joins Momo for the benefits part.
                if (scene.part == ExplainerPart.BENEFITS) androidx.compose.foundation.layout.Row(verticalAlignment = Alignment.Bottom) {
                    Momo(Modifier.size(110.dp), mood = scene.mood, celebrateKey = index)
                    com.invatech.pockit.ui.common.mascot.Suzu(
                        Modifier.size(122.dp),
                        mood = com.invatech.pockit.ui.common.mascot.MascotMood.of(scene.mood).suzu,
                        celebrateKey = index
                    )
                } else Momo(Modifier.size(120.dp), mood = scene.mood, celebrateKey = index)
            }
            if (paused) Surface(Modifier.align(Alignment.TopCenter), shape = CircleShape, color = PockitColors.hero) {
                Text("Paused", Modifier.padding(horizontal = PockitSpacing.md, vertical = PockitSpacing.xs), color = PockitColors.onHero, style = MaterialTheme.typography.labelLarge)
            }
        }

        val partIndex = scene.part.ordinal + 1
        Text(
            "PART $partIndex OF ${ExplainerPart.entries.size} · ${scene.part.label.uppercase()}",
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = PockitColors.brandText
        )
        Spacer(Modifier.height(PockitSpacing.xs))
        Text(
            scene.caption,
            Modifier.fillMaxWidth().heightIn(min = 64.dp).semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            color = PockitColors.text
        )
        Spacer(Modifier.height(PockitSpacing.md))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
            IconButton(onClick = goBack, enabled = index > 0) {
                Icon(Icons.AutoMirrored.Outlined.KeyboardArrowLeft, "Previous")
            }
            FilledIconButton(
                onClick = { paused = !paused },
                modifier = Modifier.size(56.dp),
                colors = IconButtonDefaults.filledIconButtonColors(containerColor = PockitColors.primary, contentColor = PockitColors.onPrimary)
            ) {
                Icon(if (paused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause, if (paused) "Play" else "Pause")
            }
            if (isLast) Button(
                onClick = onClose,
                colors = ButtonDefaults.buttonColors(containerColor = PockitColors.hero, contentColor = PockitColors.onHero)
            ) { Text("Got it", fontWeight = FontWeight.SemiBold) }
            else IconButton(onClick = goNext) { Icon(Icons.AutoMirrored.Outlined.KeyboardArrowRight, "Next") }
        }
    }
}

@Composable
private fun ProgressDots(count: Int, current: Int, progress: () -> Float) {
    val done = PockitColors.primary
    val track = PockitColors.elevated
    Row(
        Modifier
            .fillMaxWidth()
            .padding(vertical = PockitSpacing.sm)
            .clearAndSetSemantics { contentDescription = "Step ${current + 1} of $count" },
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        repeat(count) { i ->
            val active = i == current
            Box(
                Modifier
                    .size(width = if (active) 28.dp else 8.dp, height = 8.dp)
                    .clip(CircleShape)
                    .background(if (i < current) done else track)
                    .then(if (active) Modifier.drawBehind {
                        drawRect(done, size = Size(size.width * progress().coerceIn(0f, 1f), size.height))
                    } else Modifier)
            )
        }
    }
}

private fun easeOut(t: Float): Float = 1f - (1f - t.coerceIn(0f, 1f)).let { it * it * it }

/** [p] = scene progress 0..1 (1 when animations are off); [ms] = time into the scene. */
@Composable
private fun SceneVisual(scene: ExplainerScene, p: Float, ms: Float) {
    when (scene.visual) {
        ExplainerVisual.JAR -> JarVisual(p)
        ExplainerVisual.METER -> MeterVisual(p, scene.fraction, ms)
        ExplainerVisual.TAP -> TapVisual(p, scene.labels)
        ExplainerVisual.AMOUNT -> AmountVisual(p, scene.labels.firstOrNull().orEmpty(), scene.amountPaise)
        ExplainerVisual.LEDGER -> LedgerVisual(p, scene.labels)
        ExplainerVisual.DONUT -> DonutVisual(p)
        ExplainerVisual.SPOTLIGHT -> SpotlightVisual(p, scene.labels, ms)
        ExplainerVisual.GROWTH -> GrowthVisual(p, ms)
    }
}

private const val JAR_COINS = 6

/** Coins drop into a jar that fills up to a dashed monthly-limit line. */
@Composable
private fun JarVisual(p: Float) {
    val glass = PockitColors.textMuted
    val fill = PockitColors.primarySoft
    val limit = PockitColors.danger
    val coin = remember { CoinColors(MomoColors.bodyDeep, MomoColors.outline, MomoColors.shine) }
    Canvas(Modifier.size(width = 170.dp, height = 210.dp)) {
        val dp = density
        val jarTop = size.height * 0.2f
        val jar = Size(size.width * 0.8f, size.height * 0.78f)
        val jarLeft = (size.width - jar.width) / 2f
        val bottom = jarTop + jar.height
        val limitY = jarTop + jar.height * 0.18f
        val landed = (0 until JAR_COINS).count { p >= 0.08f + it * 0.1f + 0.1f }
        val level = (landed / JAR_COINS.toFloat()) * (bottom - limitY) * 0.92f
        drawRoundRect(fill, Offset(jarLeft, bottom - level), Size(jar.width, level), CornerRadius(18f * dp))
        drawRoundRect(glass, Offset(jarLeft, jarTop), jar, CornerRadius(18f * dp), alpha = 0.7f, style = Stroke(3f * dp))
        drawLine(limit, Offset(jarLeft - 8f * dp, limitY), Offset(jarLeft + jar.width + 8f * dp, limitY), 2.5f * dp,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f * dp, 8f * dp)))
        for (i in 0 until JAR_COINS) {
            val start = 0.08f + i * 0.1f
            val t = ((p - start) / 0.1f).coerceIn(0f, 1f)
            if (p < start || t >= 1f) continue
            val x = jarLeft + jar.width * (0.3f + 0.4f * ((i * 37) % 5) / 4f)
            val y = -14f * dp + (bottom - level - 14f * dp) * t * t
            drawCoin(Offset(x, y), 14f * dp, t * 6f, 1f, coin)
        }
    }
}

/** Budget bar filling to [target]; turns amber past the 80% warning line and rings a bell. */
@Composable
private fun MeterVisual(p: Float, target: Float, ms: Float) {
    val fillTo = target * easeOut(p / 0.6f)
    val warn = fillTo >= 0.8f
    val tone = if (warn) PockitColors.warning else PockitColors.success
    val marker = PockitColors.text
    Surface(Modifier.fillMaxWidth(0.9f), shape = PockitRadius.cardShape, color = PockitColors.surface) {
        Column(Modifier.padding(PockitSpacing.lg), verticalArrangement = Arrangement.spacedBy(PockitSpacing.sm)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Monthly budget", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, color = PockitColors.text)
                if (warn) Icon(
                    Icons.Outlined.NotificationsActive, null,
                    Modifier.size(22.dp).graphicsLayer { rotationZ = if (ms < 1e9f) sin(ms / 60f) * 14f * (1f - p) else 0f },
                    tint = PockitColors.warning
                )
            }
            Box(
                Modifier.fillMaxWidth().height(22.dp).clip(CircleShape).background(PockitColors.elevated).drawBehind {
                    drawRoundRect(tone, size = Size(size.width * fillTo, size.height), cornerRadius = CornerRadius(size.height / 2f))
                    val x = size.width * 0.8f
                    drawLine(marker, Offset(x, 0f), Offset(x, size.height), 2f * density, alpha = 0.6f)
                }
            )
            Row {
                Text("${(fillTo * 100).toInt()}% used", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, color = PockitColors.textMuted)
                Text("80% alert", style = MaterialTheme.typography.labelLarge, color = if (warn) PockitColors.warning else PockitColors.textMuted)
            }
        }
    }
}

/** Mock buttons; a finger slides in and taps the first one. */
@Composable
private fun TapVisual(p: Float, labels: List<String>) {
    val pressed = p in 0.38f..0.5f
    val ripple = ((p - 0.38f) / 0.25f).coerceIn(0f, 1f)
    val rippleColor = PockitColors.onPrimary
    Box(contentAlignment = Alignment.Center) {
        Row(horizontalArrangement = Arrangement.spacedBy(PockitSpacing.sm)) {
            labels.forEachIndexed { i, label ->
                val target = i == 0
                Surface(
                    Modifier.graphicsLayer { if (target && pressed) { scaleX = 0.94f; scaleY = 0.94f } },
                    shape = CircleShape,
                    color = if (target) PockitColors.primary else PockitColors.surface
                ) {
                    Text(
                        label,
                        Modifier
                            .drawBehind { if (target && ripple in 0.01f..0.99f) drawCircle(rippleColor, size.maxDimension * ripple, alpha = 0.25f * (1f - ripple)) }
                            .padding(horizontal = PockitSpacing.lg, vertical = PockitSpacing.md),
                        color = if (target) PockitColors.onPrimary else PockitColors.text,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
        val approach = easeOut(p / 0.38f)
        Icon(
            Icons.Outlined.TouchApp, null,
            Modifier
                .size(44.dp)
                .graphicsLayer {
                    val shiftX = if (labels.size > 1) -60.dp.toPx() else 0f
                    translationX = shiftX + (1f - approach) * 90.dp.toPx()
                    translationY = 34.dp.toPx() + (1f - approach) * 70.dp.toPx()
                    alpha = approach
                },
            tint = PockitColors.text
        )
    }
}

/** A card whose amount counts up. */
@Composable
private fun AmountVisual(p: Float, label: String, amountPaise: Long) {
    val shown = (amountPaise * easeOut(p / 0.5f)).toLong()
    Surface(Modifier.fillMaxWidth(0.85f), shape = PockitRadius.heroShape, color = PockitColors.hero) {
        Column(Modifier.padding(PockitSpacing.xxl), horizontalAlignment = Alignment.CenterHorizontally) {
            if (label.isNotEmpty()) Text(label, style = MaterialTheme.typography.labelLarge, color = PockitColors.onHeroMuted)
            Text(Money.format(shown), style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold, color = PockitColors.onHero)
        }
    }
}

private val LEDGER_AMOUNTS = listOf(30_000_00L, 1_850_00L, 60_00L)

/** Transaction rows slide in one after another. "Salary" is income, the rest are expenses. */
@Composable
private fun LedgerVisual(p: Float, labels: List<String>) {
    Surface(Modifier.fillMaxWidth(0.9f), shape = PockitRadius.cardShape, color = PockitColors.surface) {
        Column(Modifier.padding(vertical = PockitSpacing.sm)) {
            labels.forEachIndexed { i, label ->
                val t = easeOut((p - 0.06f - i * 0.12f) / 0.15f)
                val income = label == "Salary"
                Row(
                    Modifier
                        .fillMaxWidth()
                        .graphicsLayer { alpha = t; translationX = (1f - t) * 80.dp.toPx() }
                        .padding(horizontal = PockitSpacing.lg, vertical = PockitSpacing.sm),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    PockitIconTile(pockitCategoryIcon(label, income), size = 40.dp)
                    Spacer(Modifier.width(PockitSpacing.md))
                    Text(label, Modifier.weight(1f), color = PockitColors.text, fontWeight = FontWeight.Medium)
                    val amount = LEDGER_AMOUNTS[i % LEDGER_AMOUNTS.size]
                    Text(
                        (if (income) "+" else "−") + Money.format(amount),
                        color = if (income) PockitColors.success else PockitColors.danger,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

private val DONUT_SHARES = floatArrayOf(0.38f, 0.24f, 0.22f, 0.16f)

/** Category donut whose slices sweep in. */
@Composable
private fun DonutVisual(p: Float) {
    val colors = PockitColors.chart
    Canvas(Modifier.size(190.dp)) {
        val stroke = 30f * density
        val inset = stroke / 2f
        val sweepTotal = 360f * easeOut(p / 0.6f)
        var start = -90f
        DONUT_SHARES.forEachIndexed { i, share ->
            val sweep = (share * 360f).coerceAtMost((sweepTotal - (start + 90f)).coerceAtLeast(0f))
            if (sweep > 0f) drawArc(
                colors[i % colors.size], start, (sweep - 2f).coerceAtLeast(0f), false,
                Offset(inset, inset), Size(size.width - stroke, size.height - stroke), style = Stroke(stroke, cap = StrokeCap.Butt)
            )
            start += share * 360f
        }
    }
}

private val SPOTLIGHT_SHARES = floatArrayOf(0.9f, 0.6f, 0.35f)

/** Spending bars by category; the second one (a small, frequent leak) gets a pulsing highlight. */
@Composable
private fun SpotlightVisual(p: Float, labels: List<String>, ms: Float) {
    val grow = easeOut(p / 0.4f)
    val highlight = p > 0.45f
    val pulse = if (ms < 1e9f) 0.5f + 0.5f * sin(ms / 180f) else 1f
    Surface(Modifier.fillMaxWidth(0.9f), shape = PockitRadius.cardShape, color = PockitColors.surface) {
        Column(Modifier.padding(PockitSpacing.lg), verticalArrangement = Arrangement.spacedBy(PockitSpacing.md)) {
            labels.forEachIndexed { i, label ->
                val leak = i == 1
                val tone = if (leak && highlight) PockitColors.danger else PockitColors.primary
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(label, Modifier.width(76.dp), style = MaterialTheme.typography.labelLarge, color = PockitColors.text)
                    Box(
                        Modifier
                            .weight(1f)
                            .height(16.dp)
                            .then(if (leak && highlight) Modifier.border(2.dp, PockitColors.danger.copy(alpha = pulse), RoundedCornerShape(8.dp)) else Modifier)
                            .padding(2.dp)
                            .drawBehind {
                                drawRoundRect(tone, size = Size(size.width * SPOTLIGHT_SHARES[i % 3] * grow, size.height), cornerRadius = CornerRadius(size.height / 2f))
                            }
                    )
                    Box(Modifier.size(28.dp), contentAlignment = Alignment.Center) {
                        if (leak && highlight) Icon(Icons.Outlined.Search, null, Modifier.size(20.dp), tint = PockitColors.danger)
                    }
                }
            }
        }
    }
}

private val GROWTH_BARS = floatArrayOf(0.3f, 0.45f, 0.6f, 0.78f, 1f)
private const val GROWTH_CONFETTI_AT = 0.55f

/** Savings bars rise month by month, then confetti pops from the tallest one. */
@Composable
private fun GrowthVisual(p: Float, ms: Float) {
    val bar = PockitColors.primary
    val base = PockitColors.textMuted
    val confetti = arrayOf(PockitColors.primary, PockitColors.secondary, PockitColors.success, MomoColors.blush)
    val sceneMs = FeatureExplainerScript.SCENE_MS.toFloat()
    Canvas(Modifier.size(width = 220.dp, height = 200.dp)) {
        val dp = density
        val gap = 12f * dp
        val w = (size.width - gap * (GROWTH_BARS.size - 1)) / GROWTH_BARS.size
        val floor = size.height - 4f * dp
        GROWTH_BARS.forEachIndexed { i, h ->
            val t = easeOut((p - i * 0.08f) / 0.25f)
            val bh = (size.height * 0.75f) * h * t
            drawRoundRect(bar, Offset(i * (w + gap), floor - bh), Size(w, bh), CornerRadius(10f * dp))
        }
        drawLine(base, Offset(0f, floor), Offset(size.width, floor), 2f * dp, alpha = 0.5f)
        if (ms < 1e9f) {
            val tallestTop = Offset(size.width - w / 2f, floor - size.height * 0.75f)
            drawConfetti(ms - GROWTH_CONFETTI_AT * sceneMs, tallestTop, dp, confetti)
        }
    }
}
