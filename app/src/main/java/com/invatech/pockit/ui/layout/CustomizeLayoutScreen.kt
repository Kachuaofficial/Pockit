package com.invatech.pockit.ui.layout

/*
 * Customize Layout editor, shared by Profile > Customize layout (route) and the one-time
 * "Make Pockit yours" setup after login (full-screen overlay, [firstRun]). The user picks a preset,
 * shows/hides and reorders Home sections, pins and orders shortcuts and orders the middle tabs,
 * watching a live mini Home with sample data. All edits live in a [LayoutEditor] draft (saved across
 * rotation); only Save persists. Drag handles and Move up/down buttons both reorder, so it works
 * without gestures or animations; motion is short and off when MotionSettings is off.
 */

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Check
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.DragIndicator
import androidx.compose.material.icons.outlined.KeyboardArrowDown
import androidx.compose.material.icons.outlined.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.material.icons.outlined.RestartAlt
import androidx.compose.material.icons.outlined.TipsAndUpdates
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import com.invatech.pockit.domain.Money
import com.invatech.pockit.domain.layout.HomeLayout
import com.invatech.pockit.domain.layout.HomeSection
import com.invatech.pockit.domain.layout.LayoutCodec
import com.invatech.pockit.domain.layout.LayoutEditor
import com.invatech.pockit.domain.layout.LayoutPreset
import com.invatech.pockit.domain.layout.LayoutShortcut
import com.invatech.pockit.domain.layout.LayoutTab
import com.invatech.pockit.ui.common.design.PockitAppBar
import com.invatech.pockit.ui.common.design.PockitChip
import com.invatech.pockit.ui.common.design.PockitGroupLabel
import com.invatech.pockit.ui.common.design.PockitIconTile
import com.invatech.pockit.ui.common.mascot.Momo
import com.invatech.pockit.ui.common.mascot.MomoMood
import com.invatech.pockit.ui.common.motion.MotionSettings
import com.invatech.pockit.ui.navigation.Screen
import com.invatech.pockit.ui.space.components.PockitPrimaryButton
import com.invatech.pockit.ui.theme.PockitColors
import com.invatech.pockit.ui.theme.PockitRadius
import com.invatech.pockit.ui.theme.PockitSpacing
import com.invatech.pockit.ui.theme.pockitOutlinedButtonColors
import com.invatech.pockit.ui.theme.pockitTextButtonColors

private val LayoutEditorSaver = listSaver<LayoutEditor, String>(
    save = { listOf(LayoutCodec.encode(it.saved), LayoutCodec.encode(it.draft)) },
    restore = { stored ->
        val saved = LayoutCodec.decode(stored.getOrNull(0)) ?: HomeLayout.DEFAULT
        LayoutEditor(saved, LayoutCodec.decode(stored.getOrNull(1)) ?: saved)
    }
)

/**
 * @param saved the account's current layout; the draft starts from it.
 * @param firstRun true for the post-login setup ("Save layout" / "Skip for now"), false for Settings.
 * @param onSave persists the draft; the caller closes the editor.
 * @param onClose Cancel, Back or Skip without saving (after a discard warning when the draft changed).
 */
@Composable
fun CustomizeLayoutScreen(
    saved: HomeLayout,
    firstRun: Boolean,
    onSave: (HomeLayout) -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier
) {
    var editor by rememberSaveable(stateSaver = LayoutEditorSaver) { mutableStateOf(LayoutEditor(saved)) }
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    val motion by MotionSettings.enabled.collectAsState()
    val haptics = LocalHapticFeedback.current
    val requestClose = { if (editor.isDirty) confirmDiscard = true else onClose() }
    val edit: (LayoutEditor.() -> LayoutEditor) -> Unit = { change -> editor = editor.change() }
    BackHandler(onBack = requestClose)

    Column(
        modifier
            .fillMaxSize()
            .background(PockitColors.background)
            .then(if (firstRun) Modifier.windowInsetsPadding(WindowInsets.safeDrawing) else Modifier)
    ) {
        if (!firstRun) PockitAppBar(
            title = "Customize layout",
            subtitle = "Home, shortcuts and tabs",
            onBack = requestClose
        )
        LazyColumn(
            Modifier.weight(1f),
            contentPadding = PaddingValues(horizontal = PockitSpacing.screen, vertical = PockitSpacing.md),
            verticalArrangement = Arrangement.spacedBy(PockitSpacing.lg)
        ) {
            if (firstRun) item(key = "header") {
                Reveal(0, firstRun && motion) { SetupHeader(celebrateKey = editor.activePreset) }
            }
            item(key = "presets") {
                Reveal(1, firstRun && motion) {
                    PresetPicker(editor.activePreset, isCustom = editor.activePreset == null && !editor.isDefault, motion) {
                        haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        edit { applyPreset(it) }
                    }
                }
            }
            item(key = "preview") {
                Reveal(2, firstRun && motion) { LayoutPreview(editor.draft, motion) }
            }
            item(key = "reset") {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        if (editor.isDirty) "Unsaved changes" else "Matches your saved layout",
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        color = if (editor.isDirty) PockitColors.brandText else PockitColors.textMuted
                    )
                    TextButton(onClick = { edit { resetToDefault() } }, enabled = !editor.isDefault, colors = pockitTextButtonColors()) {
                        Icon(Icons.Outlined.RestartAlt, null, Modifier.size(18.dp))
                        Spacer(Modifier.width(PockitSpacing.xs))
                        Text("Reset to default")
                    }
                }
            }
            item(key = "sections") {
                SectionsEditor(editor.draft, motion,
                    onMove = { from, to -> edit { moveSection(from, to) } },
                    onToggle = { section, visible -> edit { setSectionVisible(section, visible) } })
            }
            item(key = "shortcuts") {
                ShortcutsEditor(editor, motion,
                    onMove = { from, to -> edit { moveShortcut(from, to) } },
                    onAdd = { edit { addShortcut(it) } },
                    onRemove = { edit { removeShortcut(it) } },
                    onShowSection = { edit { setSectionVisible(HomeSection.SHORTCUTS, true) } })
            }
            item(key = "tabs") {
                TabsEditor(editor.draft.tabs, motion, onMove = { from, to -> edit { moveTab(from, to) } })
            }
            item(key = "note") {
                Text(
                    "Hiding something only removes it from Home. Every feature stays in All tools (Profile) and your data is never deleted.",
                    style = MaterialTheme.typography.bodySmall,
                    color = PockitColors.textMuted,
                    modifier = Modifier.padding(bottom = PockitSpacing.sm)
                )
            }
        }
        ActionBar(
            firstRun = firstRun,
            dirty = editor.isDirty,
            onSave = { onSave(editor.draft); editor = editor.markSaved() },
            onSecondary = if (firstRun) onClose else requestClose
        )
    }

    if (confirmDiscard) AlertDialog(
        onDismissRequest = { confirmDiscard = false },
        title = { Text("Discard changes?") },
        text = { Text("Your layout edits haven't been saved. Your current Home stays as it is.") },
        confirmButton = {
            TextButton(onClick = { confirmDiscard = false; onClose() }, colors = pockitTextButtonColors()) { Text("Discard") }
        },
        dismissButton = {
            TextButton(onClick = { confirmDiscard = false }, colors = pockitTextButtonColors()) { Text("Keep editing") }
        },
        containerColor = PockitColors.surface
    )
}

/** Staggered entrance for the first-run screen; renders immediately when [animate] is false. */
@Composable
private fun Reveal(index: Int, animate: Boolean, content: @Composable () -> Unit) {
    val state = remember { MutableTransitionState(!animate).apply { targetState = true } }
    AnimatedVisibility(
        visibleState = state,
        enter = fadeIn(tween(280, delayMillis = 80 * index)) +
            slideInVertically(tween(360, delayMillis = 80 * index, easing = FastOutSlowInEasing)) { it / 8 }
    ) { content() }
}

@Composable
private fun SetupHeader(celebrateKey: Any?) {
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier.size(112.dp).clip(CircleShape).background(PockitColors.primarySoft),
            contentAlignment = Alignment.Center
        ) {
            Momo(Modifier.size(84.dp), mood = MomoMood.HAPPY, celebrateKey = celebrateKey)
        }
        Spacer(Modifier.height(PockitSpacing.md))
        Text(
            "Make Pockit yours",
            Modifier.semantics { heading() },
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold,
            color = PockitColors.text
        )
        Spacer(Modifier.height(PockitSpacing.xs))
        Text(
            "Pick a starting layout, then fine-tune it. You can change it anytime in Profile.",
            style = MaterialTheme.typography.bodyMedium,
            color = PockitColors.textMuted,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}

@Composable
private fun PresetPicker(active: LayoutPreset?, isCustom: Boolean, motion: Boolean, onPick: (LayoutPreset) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(PockitSpacing.xs)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            PockitGroupLabel("Start from", Modifier.weight(1f))
            AnimatedVisibility(isCustom, enter = fadeIn() + scaleIn(initialScale = .8f), exit = fadeOut() + scaleOut(targetScale = .8f)) {
                PockitChip("Custom", container = PockitColors.secondarySoft, content = PockitColors.text)
            }
        }
        LazyRow(horizontalArrangement = Arrangement.spacedBy(PockitSpacing.sm)) {
            items(LayoutPreset.entries, key = { it.id }) { preset ->
                PresetCard(preset, selected = preset == active, motion = motion, onClick = { onPick(preset) })
            }
        }
    }
}

@Composable
private fun PresetCard(preset: LayoutPreset, selected: Boolean, motion: Boolean, onClick: () -> Unit) {
    val container by animateColorAsState(if (selected) PockitColors.primary else PockitColors.surface, tween(if (motion) 220 else 0), label = "preset_bg")
    val scale by animateFloatAsState(
        if (selected || !motion) 1f else .97f,
        spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMedium), label = "preset_scale"
    )
    val textColor = if (selected) PockitColors.onPrimary else PockitColors.text
    val mutedColor = if (selected) PockitColors.onPrimary else PockitColors.textMuted
    Surface(
        onClick = onClick,
        modifier = Modifier
            .width(152.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .semantics { stateDescription = if (selected) "Selected" else "Not selected" },
        shape = PockitRadius.cardShape,
        color = container,
        border = if (selected) null else BorderStroke(1.dp, PockitColors.border)
    ) {
        Box {
            Column(Modifier.padding(PockitSpacing.lg), verticalArrangement = Arrangement.spacedBy(PockitSpacing.sm)) {
                PockitIconTile(
                    preset.icon,
                    size = 40.dp,
                    container = if (selected) PockitColors.hero else PockitColors.elevated,
                    tint = if (selected) PockitColors.onHero else PockitColors.text
                )
                Text(preset.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = textColor)
                Text(preset.subtitle, style = MaterialTheme.typography.bodySmall, color = mutedColor, minLines = 2)
            }
            androidx.compose.animation.AnimatedVisibility(
                selected,
                modifier = Modifier.align(Alignment.TopEnd).padding(PockitSpacing.md),
                enter = scaleIn(spring(dampingRatio = Spring.DampingRatioMediumBouncy)) + fadeIn(),
                exit = scaleOut() + fadeOut()
            ) {
                Box(Modifier.size(24.dp).clip(CircleShape).background(PockitColors.hero), contentAlignment = Alignment.Center) {
                    Icon(Icons.Outlined.Check, null, Modifier.size(16.dp), tint = PockitColors.onHero)
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Live preview: a miniature Home drawn with sample data only.
// ---------------------------------------------------------------------------------------------

private fun Modifier.previewMotion(scope: LazyItemScope, motion: Boolean): Modifier = with(scope) {
    if (motion) animateItem(
        fadeInSpec = tween(220),
        placementSpec = spring(dampingRatio = .82f, stiffness = Spring.StiffnessMediumLow),
        fadeOutSpec = tween(160)
    ) else animateItem(null, null, null)
}

@Composable
private fun LayoutPreview(layout: HomeLayout, motion: Boolean) {
    Surface(shape = PockitRadius.heroShape, color = PockitColors.elevated, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(PockitSpacing.md), verticalArrangement = Arrangement.spacedBy(PockitSpacing.sm)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text("Live preview", Modifier.weight(1f), style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = PockitColors.text)
                PockitChip("Sample data", container = PockitColors.surface, content = PockitColors.textMuted)
            }
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = PockitColors.background,
                border = BorderStroke(1.dp, PockitColors.border),
                modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
                    stateDescription = "Preview of Home: " + layout.visibleSections.joinToString { it.title }
                }
            ) {
                Column {
                    LazyColumn(
                        Modifier.fillMaxWidth().height(318.dp),
                        userScrollEnabled = false,
                        contentPadding = PaddingValues(10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        item(key = "hero") { MiniHero() }
                        item(key = "add") { MiniAddRow() }
                        items(layout.visibleSections, key = { it.id }) { section ->
                            MiniSection(section, layout.shortcuts, Modifier.previewMotion(this, motion))
                        }
                    }
                    MiniTabBar(layout.tabs, motion)
                }
            }
        }
    }
}

@Composable
private fun MiniText(text: String, modifier: Modifier = Modifier, bold: Boolean = false, color: androidx.compose.ui.graphics.Color = PockitColors.text) =
    Text(text, modifier, fontSize = 10.sp, lineHeight = 12.sp, fontWeight = if (bold) FontWeight.Bold else FontWeight.Medium, color = color, maxLines = 1)

@Composable
private fun MiniCard(modifier: Modifier = Modifier, content: @Composable () -> Unit) =
    Surface(modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp), color = PockitColors.surface) {
        Box(Modifier.padding(horizontal = 10.dp, vertical = 8.dp)) { content() }
    }

@Composable
private fun MiniHero() {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp), color = PockitColors.hero) {
        Column(Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            MiniText("Balance", color = PockitColors.onHeroMuted)
            Text(Money.format(24_580_00), fontSize = 16.sp, fontWeight = FontWeight.Bold, color = PockitColors.onHero)
        }
    }
}

@Composable
private fun MiniAddRow() {
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Surface(Modifier.weight(1f), shape = PockitRadius.pillShape, color = PockitColors.primary) {
            Box(Modifier.fillMaxWidth().padding(vertical = 5.dp), contentAlignment = Alignment.Center) {
                MiniText("−  Expense", bold = true, color = PockitColors.onPrimary)
            }
        }
        Surface(Modifier.weight(1f), shape = PockitRadius.pillShape, color = PockitColors.surface) {
            Box(Modifier.fillMaxWidth().padding(vertical = 5.dp), contentAlignment = Alignment.Center) {
                MiniText("+  Income", bold = true)
            }
        }
    }
}

@Composable
private fun MiniSection(section: HomeSection, shortcuts: List<LayoutShortcut>, modifier: Modifier) {
    when (section) {
        HomeSection.SHORTCUTS -> MiniCard(modifier.animateContentSize()) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                shortcuts.take(5).forEach { MiniIcon(it.icon, PockitColors.elevated, PockitColors.text) }
                MiniIcon(Icons.Outlined.Apps, PockitColors.primary, PockitColors.onPrimary)
            }
        }
        HomeSection.COACH -> MiniCard(modifier) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                MiniIcon(Icons.Outlined.TipsAndUpdates, PockitColors.primarySoft, PockitColors.onPrimarySoft)
                MiniText("Momo: ${Money.format(420_00)} left for food this week")
            }
        }
        HomeSection.NEXT_BILL -> MiniCard(modifier) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                MiniText("Wi-Fi bill · due in 3 days", Modifier.weight(1f))
                MiniText(Money.format(799_00), bold = true)
            }
        }
        HomeSection.EXPERIENCE -> MiniCard(modifier) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                MiniText("Level 4 · 6-day streak", bold = true)
                MiniBar(.62f, PockitColors.primary)
            }
        }
        HomeSection.RECENT -> MiniCard(modifier) {
            Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                MiniText("Recent", bold = true)
                MiniRow("Chai Point", "−${Money.format(40_00)}", PockitColors.danger)
                MiniRow("Salary", "+${Money.format(52_000_00)}", PockitColors.success)
            }
        }
        HomeSection.BUDGET -> MiniCard(modifier) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                MiniText("Budget · ${Money.format(12_400_00)} of ${Money.format(20_000_00)}", bold = true)
                MiniBar(.62f, PockitColors.success)
            }
        }
    }
}

@Composable
private fun MiniRow(label: String, amount: String, color: androidx.compose.ui.graphics.Color) =
    Row { MiniText(label, Modifier.weight(1f)); MiniText(amount, bold = true, color = color) }

@Composable
private fun MiniBar(fraction: Float, color: androidx.compose.ui.graphics.Color) =
    LinearProgressIndicator(
        progress = { fraction },
        modifier = Modifier.fillMaxWidth().height(4.dp).clip(PockitRadius.pillShape),
        color = color,
        trackColor = PockitColors.elevated,
        drawStopIndicator = {}
    )

@Composable
private fun MiniIcon(icon: ImageVector, container: androidx.compose.ui.graphics.Color, tint: androidx.compose.ui.graphics.Color) =
    Box(Modifier.size(22.dp).clip(RoundedCornerShape(7.dp)).background(container), contentAlignment = Alignment.Center) {
        Icon(icon, null, Modifier.size(13.dp), tint = tint)
    }

@Composable
private fun MiniTabBar(tabs: List<LayoutTab>, motion: Boolean) {
    val screens = tabBarScreens(tabs)
    LazyRow(
        Modifier.fillMaxWidth().background(PockitColors.surface).padding(vertical = 6.dp),
        userScrollEnabled = false
    ) {
        items(screens, key = { it.route }) { screen ->
            val home = screen == Screen.Home
            Column(
                Modifier.fillParentMaxWidth(1f / screens.size).previewMotion(this, motion),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    Modifier.clip(PockitRadius.pillShape)
                        .background(if (home) PockitColors.primary else PockitColors.surface)
                        .padding(horizontal = 8.dp, vertical = 2.dp)
                ) { Icon(screen.icon, null, Modifier.size(14.dp), tint = if (home) PockitColors.onPrimary else PockitColors.text) }
                Text(screen.label, fontSize = 8.sp, lineHeight = 10.sp, color = PockitColors.textMuted, maxLines = 1)
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// Editors
// ---------------------------------------------------------------------------------------------

@Composable
private fun EditorGroup(title: String, subtitle: String, trailing: (@Composable () -> Unit)? = null, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(PockitSpacing.xs)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                PockitGroupLabel(title)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = PockitColors.textMuted)
            }
            trailing?.invoke()
        }
        Spacer(Modifier.height(PockitSpacing.xs))
        Surface(Modifier.fillMaxWidth(), shape = PockitRadius.cardShape, color = PockitColors.surface) {
            Column(Modifier.padding(vertical = PockitSpacing.xs)) { content() }
        }
    }
}

@Composable
private fun SectionsEditor(layout: HomeLayout, motion: Boolean, onMove: (Int, Int) -> Unit, onToggle: (HomeSection, Boolean) -> Unit) {
    EditorGroup("Home sections", "Balance, Add buttons and alerts always stay at the top.") {
        ReorderableColumn(layout.sections, keyOf = { it.section.id }, motion = motion, onMove = onMove) { slot, index, handle, _ ->
            ReorderRow(
                title = slot.section.title,
                description = slot.section.description,
                icon = slot.section.icon,
                active = slot.visible,
                index = index,
                count = layout.sections.size,
                handle = handle,
                onMove = onMove
            ) {
                Switch(
                    checked = slot.visible,
                    onCheckedChange = { onToggle(slot.section, it) },
                    colors = SwitchDefaults.colors(
                        checkedTrackColor = PockitColors.primary, checkedThumbColor = PockitColors.onPrimary,
                        checkedIconColor = PockitColors.primary,
                        uncheckedBorderColor = PockitColors.border, uncheckedTrackColor = PockitColors.elevated,
                        uncheckedThumbColor = PockitColors.textSubtle
                    ),
                    modifier = Modifier.semantics { stateDescription = if (slot.visible) "Shown on Home" else "Hidden from Home" }
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShortcutsEditor(
    editor: LayoutEditor,
    motion: Boolean,
    onMove: (Int, Int) -> Unit,
    onAdd: (LayoutShortcut) -> Unit,
    onRemove: (LayoutShortcut) -> Unit,
    onShowSection: () -> Unit
) {
    val shortcuts = editor.draft.shortcuts
    Column(verticalArrangement = Arrangement.spacedBy(PockitSpacing.sm)) {
        EditorGroup(
            "Shortcuts",
            "Up to ${HomeLayout.MAX_SHORTCUTS}. All tools is always the last tile.",
            trailing = { PockitChip("${shortcuts.size}/${HomeLayout.MAX_SHORTCUTS}") }
        ) {
            if (shortcuts.isEmpty()) Text(
                "No shortcuts pinned. Add some below.",
                Modifier.padding(PockitSpacing.lg),
                style = MaterialTheme.typography.bodyMedium,
                color = PockitColors.textMuted
            )
            ReorderableColumn(shortcuts, keyOf = { it.id }, motion = motion, onMove = onMove) { shortcut, index, handle, _ ->
                ReorderRow(
                    title = shortcut.title, description = null, icon = shortcut.icon, active = true,
                    index = index, count = shortcuts.size, handle = handle, onMove = onMove
                ) {
                    IconButton(onClick = { onRemove(shortcut) }) {
                        Icon(Icons.Outlined.Close, "Remove ${shortcut.title}", tint = PockitColors.textMuted)
                    }
                }
            }
        }
        AnimatedVisibility(!editor.draft.isVisible(HomeSection.SHORTCUTS)) {
            Surface(shape = PockitRadius.tileShape, color = PockitColors.primarySoft, modifier = Modifier.fillMaxWidth()) {
                Row(Modifier.padding(start = PockitSpacing.lg, end = PockitSpacing.xs), verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        "Shortcuts are hidden on Home.",
                        Modifier.weight(1f),
                        style = MaterialTheme.typography.bodySmall,
                        color = PockitColors.onPrimarySoft
                    )
                    TextButton(onClick = onShowSection, colors = pockitTextButtonColors()) { Text("Show on Home") }
                }
            }
        }
        val available = LayoutShortcut.entries.filter { it !in shortcuts }
        if (available.isNotEmpty()) {
            Text("Add a shortcut", style = MaterialTheme.typography.labelLarge, color = PockitColors.text)
            FlowRow(
                Modifier.fillMaxWidth().animateContentSize(),
                horizontalArrangement = Arrangement.spacedBy(PockitSpacing.sm),
                verticalArrangement = Arrangement.spacedBy(PockitSpacing.sm)
            ) {
                available.forEach { shortcut ->
                    val enabled = editor.canAddShortcut
                    Surface(
                        onClick = { onAdd(shortcut) },
                        enabled = enabled,
                        shape = PockitRadius.pillShape,
                        color = PockitColors.surface,
                        border = BorderStroke(1.dp, PockitColors.border),
                        modifier = Modifier.heightIn(min = 44.dp)
                    ) {
                        Row(
                            Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val tint = if (enabled) PockitColors.text else PockitColors.textSubtle
                            Icon(Icons.Outlined.Add, null, Modifier.size(16.dp), tint = tint)
                            Icon(shortcut.icon, null, Modifier.size(16.dp), tint = tint)
                            Text(shortcut.title, style = MaterialTheme.typography.labelLarge, color = tint)
                        }
                    }
                }
            }
            if (!editor.canAddShortcut) Text(
                "Remove one to add another.",
                style = MaterialTheme.typography.bodySmall,
                color = PockitColors.textMuted
            )
        }
    }
}

@Composable
private fun TabsEditor(tabs: List<LayoutTab>, motion: Boolean, onMove: (Int, Int) -> Unit) {
    EditorGroup("Bottom tabs", "Home and Profile stay fixed so they are always easy to reach.") {
        FixedRow(Screen.Home.label, "Always first", Screen.Home.icon)
        ReorderableColumn(tabs, keyOf = { it.id }, motion = motion, onMove = onMove) { tab, index, handle, _ ->
            ReorderRow(
                title = tab.title, description = null, icon = tab.screen.icon, active = true,
                index = index, count = tabs.size, handle = handle, onMove = onMove
            )
        }
        FixedRow(Screen.Profile.label, "Always last · Settings and All tools", Screen.Profile.icon)
    }
}

@Composable
private fun FixedRow(title: String, description: String, icon: ImageVector) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 56.dp).padding(horizontal = PockitSpacing.md),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(PockitSpacing.md)
    ) {
        Box(Modifier.size(40.dp), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.Lock, null, Modifier.size(18.dp), tint = PockitColors.textSubtle)
        }
        PockitIconTile(icon, size = 36.dp)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, color = PockitColors.text)
            Text(description, style = MaterialTheme.typography.bodySmall, color = PockitColors.textMuted)
        }
    }
}

/** One reorderable row: drag handle, icon, text, Move up/down buttons and an optional trailing control. */
@Composable
private fun ReorderRow(
    title: String,
    description: String?,
    icon: ImageVector,
    active: Boolean,
    index: Int,
    count: Int,
    handle: Modifier,
    onMove: (Int, Int) -> Unit,
    trailing: (@Composable () -> Unit)? = null
) {
    val moveUp = "Move $title up"
    val moveDown = "Move $title down"
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .padding(start = PockitSpacing.xs, end = PockitSpacing.sm)
            .semantics {
                customActions = buildList {
                    if (index > 0) add(CustomAccessibilityAction(moveUp) { onMove(index, index - 1); true })
                    if (index < count - 1) add(CustomAccessibilityAction(moveDown) { onMove(index, index + 1); true })
                }
            },
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(handle.size(40.dp), contentAlignment = Alignment.Center) {
            Icon(Icons.Outlined.DragIndicator, "Drag to reorder $title", Modifier.size(20.dp), tint = PockitColors.textMuted)
        }
        PockitIconTile(
            icon,
            size = 36.dp,
            container = if (active) PockitColors.primarySoft else PockitColors.elevated,
            tint = if (active) PockitColors.onPrimarySoft else PockitColors.textSubtle
        )
        Column(Modifier.weight(1f).padding(horizontal = PockitSpacing.md)) {
            Text(
                title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = if (active) PockitColors.text else PockitColors.textMuted
            )
            if (description != null) Text(description, style = MaterialTheme.typography.bodySmall, color = PockitColors.textMuted)
        }
        IconButton(onClick = { onMove(index, index - 1) }, enabled = index > 0, modifier = Modifier.size(40.dp)) {
            Icon(Icons.Outlined.KeyboardArrowUp, moveUp, tint = if (index > 0) PockitColors.text else PockitColors.textSubtle)
        }
        IconButton(onClick = { onMove(index, index + 1) }, enabled = index < count - 1, modifier = Modifier.size(40.dp)) {
            Icon(Icons.Outlined.KeyboardArrowDown, moveDown, tint = if (index < count - 1) PockitColors.text else PockitColors.textSubtle)
        }
        trailing?.invoke()
    }
}

/**
 * Column whose rows can be dragged by the handle modifier passed to [row]. The dragged row follows
 * the finger and swaps with a neighbour once it passes half a row; other rows keep their place.
 */
@Composable
private fun <T> ReorderableColumn(
    items: List<T>,
    keyOf: (T) -> Any,
    motion: Boolean,
    onMove: (Int, Int) -> Unit,
    row: @Composable (item: T, index: Int, handle: Modifier, dragging: Boolean) -> Unit
) {
    var draggingKey by remember { mutableStateOf<Any?>(null) }
    var offset by remember { mutableFloatStateOf(0f) }
    val heights = remember { mutableStateMapOf<Any, Int>() }
    val currentItems by rememberUpdatedState(items)
    val currentOnMove by rememberUpdatedState(onMove)
    val haptics = LocalHapticFeedback.current
    val lift = with(LocalDensity.current) { 8.dp.toPx() }
    Column {
        items.forEachIndexed { index, item ->
            val itemKey = keyOf(item)
            key(itemKey) {
                val dragging = draggingKey == itemKey
                val handle = Modifier.pointerInput(itemKey) {
                    detectDragGestures(
                        onDragStart = {
                            draggingKey = itemKey; offset = 0f
                            haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        },
                        onDragEnd = { draggingKey = null; offset = 0f },
                        onDragCancel = { draggingKey = null; offset = 0f },
                        onDrag = { change, amount ->
                            change.consume()
                            offset += amount.y
                            val list = currentItems
                            val position = list.indexOfFirst { keyOf(it) == itemKey }
                            val height = heights[itemKey]?.toFloat()
                            if (position >= 0 && height != null && height > 0f) {
                                if (offset > height / 2 && position < list.lastIndex) {
                                    currentOnMove(position, position + 1); offset -= height
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                } else if (offset < -height / 2 && position > 0) {
                                    currentOnMove(position, position - 1); offset += height
                                    haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                }
                            }
                        }
                    )
                }
                Box(
                    Modifier
                        .onSizeChanged { heights[itemKey] = it.height }
                        .zIndex(if (dragging) 1f else 0f)
                        .graphicsLayer {
                            translationY = if (dragging) offset else 0f
                            if (dragging && motion) { scaleX = 1.02f; scaleY = 1.02f; shadowElevation = lift }
                            shape = RoundedCornerShape(16.dp)
                            clip = false
                        }
                        .background(if (dragging) PockitColors.elevated else PockitColors.surface, RoundedCornerShape(16.dp))
                ) {
                    row(item, index, handle, dragging)
                }
            }
        }
    }
}

@Composable
private fun ActionBar(firstRun: Boolean, dirty: Boolean, onSave: () -> Unit, onSecondary: () -> Unit) {
    Surface(color = PockitColors.surface, shadowElevation = 8.dp, modifier = Modifier.fillMaxWidth()) {
        if (firstRun) Column(
            Modifier.padding(horizontal = PockitSpacing.screen, vertical = PockitSpacing.md),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            PockitPrimaryButton("Save layout", onSave, Modifier.fillMaxWidth())
            TextButton(onClick = onSecondary, colors = pockitTextButtonColors()) { Text("Skip for now") }
        } else Row(
            Modifier.padding(horizontal = PockitSpacing.screen, vertical = PockitSpacing.md),
            horizontalArrangement = Arrangement.spacedBy(PockitSpacing.md),
            verticalAlignment = Alignment.CenterVertically
        ) {
            OutlinedButton(
                onClick = onSecondary,
                modifier = Modifier.weight(1f).heightIn(min = 52.dp),
                colors = pockitOutlinedButtonColors(),
                border = BorderStroke(1.dp, PockitColors.border)
            ) { Text("Cancel") }
            PockitPrimaryButton("Save", onSave, Modifier.weight(1f), enabled = dirty)
        }
    }
}
