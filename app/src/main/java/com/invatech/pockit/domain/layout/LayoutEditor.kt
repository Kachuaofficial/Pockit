package com.invatech.pockit.domain.layout

/*
 * Draft-versus-saved state for the Customize Layout editor. Presets, reset and every move edit
 * only [draft]; [saved] changes only when the caller persists the draft. Pure, immutable and
 * bounds-safe (out-of-range moves are ignored) so the editor's rules are unit tested.
 */

data class LayoutEditor(val saved: HomeLayout, val draft: HomeLayout = saved) {
    val isDirty: Boolean get() = draft != saved
    val activePreset: LayoutPreset? get() = LayoutPreset.matching(draft)
    val isDefault: Boolean get() = draft == HomeLayout.DEFAULT
    val canAddShortcut: Boolean get() = draft.shortcuts.size < HomeLayout.MAX_SHORTCUTS

    fun applyPreset(preset: LayoutPreset) = copy(draft = preset.layout)
    fun resetToDefault() = copy(draft = HomeLayout.DEFAULT)
    fun cancel() = copy(draft = saved)
    fun markSaved() = copy(saved = draft)

    fun moveSection(from: Int, to: Int) = copy(draft = draft.copy(sections = draft.sections.move(from, to)))
    fun setSectionVisible(section: HomeSection, visible: Boolean) = copy(
        draft = draft.copy(sections = draft.sections.map { if (it.section == section) it.copy(visible = visible) else it })
    )

    fun moveShortcut(from: Int, to: Int) = copy(draft = draft.copy(shortcuts = draft.shortcuts.move(from, to)))
    fun addShortcut(shortcut: LayoutShortcut) =
        if (shortcut in draft.shortcuts || !canAddShortcut) this
        else copy(draft = draft.copy(shortcuts = draft.shortcuts + shortcut))
    fun removeShortcut(shortcut: LayoutShortcut) = copy(draft = draft.copy(shortcuts = draft.shortcuts - shortcut))

    fun moveTab(from: Int, to: Int) = copy(draft = draft.copy(tabs = draft.tabs.move(from, to)))
}

/** Moves one element; returns the same list when either index is out of range or equal. */
internal fun <T> List<T>.move(from: Int, to: Int): List<T> {
    if (from == to || from !in indices || to !in indices) return this
    return toMutableList().apply { add(to, removeAt(from)) }
}
