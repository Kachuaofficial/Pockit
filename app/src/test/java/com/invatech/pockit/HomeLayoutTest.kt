package com.invatech.pockit

import com.invatech.pockit.data.layout.LayoutSetupAnswer
import com.invatech.pockit.data.layout.LayoutStorage
import com.invatech.pockit.domain.layout.HomeLayout
import com.invatech.pockit.domain.layout.HomeSection
import com.invatech.pockit.domain.layout.LayoutCodec
import com.invatech.pockit.domain.layout.LayoutEditor
import com.invatech.pockit.domain.layout.LayoutPreset
import com.invatech.pockit.domain.layout.LayoutSetupPolicy
import com.invatech.pockit.domain.layout.LayoutShortcut
import com.invatech.pockit.domain.layout.LayoutTab
import com.invatech.pockit.domain.layout.SectionSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeLayoutPresetTest {
    @Test
    fun defaultMatchesTodaysHome() {
        assertEquals(
            listOf(HomeSection.COACH, HomeSection.NEXT_BILL, HomeSection.EXPERIENCE, HomeSection.RECENT, HomeSection.BUDGET),
            HomeLayout.DEFAULT.visibleSections
        )
        assertEquals(LayoutTab.entries.toList(), HomeLayout.DEFAULT.tabs)
    }

    @Test
    fun everyPresetIsCompleteAndDistinct() {
        LayoutPreset.entries.forEach { preset ->
            val layout = preset.layout
            assertEquals(preset.id, HomeSection.entries.toSet(), layout.sections.map { it.section }.toSet())
            assertEquals(HomeSection.entries.size, layout.sections.size)
            assertEquals(LayoutTab.entries.toSet(), layout.tabs.toSet())
            assertTrue(layout.shortcuts.size <= HomeLayout.MAX_SHORTCUTS)
            assertEquals(layout, layout.sanitized())
        }
        assertEquals(LayoutPreset.entries.size, LayoutPreset.entries.map { it.layout }.toSet().size)
    }

    @Test
    fun presetsChangeSectionsShortcutsAndOrder() {
        val track = LayoutPreset.TRACK_SPENDING.layout
        assertEquals(HomeSection.RECENT, track.visibleSections.first())
        assertFalse(track.isVisible(HomeSection.EXPERIENCE))
        val split = LayoutPreset.SPLIT_WITH_FRIENDS.layout
        assertEquals(listOf(LayoutShortcut.GROUPS, LayoutShortcut.FRIENDS), split.shortcuts.take(2))
        assertEquals(LayoutTab.GROUPS, split.tabs.first())
        val bills = LayoutPreset.BILLS_AND_SAVINGS.layout
        assertEquals(HomeSection.NEXT_BILL, bills.visibleSections.first())
        assertTrue(LayoutShortcut.BILLS in bills.shortcuts && LayoutShortcut.DEBT in bills.shortcuts)
    }

    @Test
    fun matchingFindsPresetOrNull() {
        assertEquals(LayoutPreset.BALANCED, LayoutPreset.matching(LayoutPreset.BALANCED.layout))
        assertNull(LayoutPreset.matching(HomeLayout.DEFAULT))
    }
}

class LayoutCodecTest {
    @Test
    fun roundTripsEveryPreset() {
        (LayoutPreset.entries.map { it.layout } + HomeLayout.DEFAULT).forEach {
            assertEquals(it, LayoutCodec.decode(LayoutCodec.encode(it)))
        }
    }

    @Test
    fun unreadableInputFallsBackToNull() {
        listOf(null, "", "garbage", "v9|s=coach:1", "v1|k=insights", "v1|s=retired:1,nope:0").forEach {
            assertNull(it, LayoutCodec.decode(it))
        }
    }

    @Test
    fun dropsUnknownAndDuplicateIdsAndRepairsMissing() {
        val layout = LayoutCodec.decode("v1|s=budget:1,retired_x:1,budget:0,coach:0|k=goals,goals,old_tool,insights|t=money,money,bogus")!!
        assertEquals(HomeSection.BUDGET, layout.sections.first().section)
        assertTrue(layout.sections.first().visible)
        assertFalse(layout.isVisible(HomeSection.COACH))
        assertEquals(HomeSection.entries.size, layout.sections.size)
        assertEquals(listOf(LayoutShortcut.GOALS, LayoutShortcut.INSIGHTS), layout.shortcuts)
        assertEquals(LayoutTab.MONEY, layout.tabs.first())
        assertEquals(LayoutTab.entries.toSet(), layout.tabs.toSet())
    }

    @Test
    fun capsShortcuts() {
        val all = LayoutShortcut.entries.joinToString(",") { it.id }
        assertEquals(HomeLayout.MAX_SHORTCUTS, LayoutCodec.decode("v1|s=coach:1|k=$all|t=")!!.shortcuts.size)
    }
}

class LayoutStorageTest {
    private fun storage(map: MutableMap<String, String>) = LayoutStorage(read = { map[it] }, write = { k, v -> map[k] = v })

    @Test
    fun accountsAreIsolated() {
        val map = mutableMapOf<String, String>()
        val store = storage(map)
        store.save("alice", LayoutPreset.TRACK_SPENDING.layout)
        assertEquals(LayoutPreset.TRACK_SPENDING.layout, store.load("alice"))
        assertEquals(HomeLayout.DEFAULT, store.load("bob"))
        store.answerSetup("alice", LayoutSetupAnswer.SKIPPED)
        assertTrue(store.setupAnswered("alice"))
        assertFalse(store.setupAnswered("bob"))
        assertTrue(map.keys.none { it.contains("alice") })
    }

    @Test
    fun persistsAcrossInstances() {
        val map = mutableMapOf<String, String>()
        storage(map).save("u1", LayoutPreset.BILLS_AND_SAVINGS.layout)
        assertEquals(LayoutPreset.BILLS_AND_SAVINGS.layout, storage(map).load("u1"))
    }

    @Test
    fun corruptOrBlankFallsBackToDefault() {
        val map = mutableMapOf(LayoutStorage.layoutKey("u1") to "v1|nonsense")
        assertEquals(HomeLayout.DEFAULT, storage(map).load("u1"))
        storage(map).save("", LayoutPreset.BALANCED.layout)
        assertEquals(HomeLayout.DEFAULT, storage(map).load(""))
        assertFalse(storage(map).setupAnswered(""))
    }

    @Test
    fun setupOfferRules() {
        assertTrue(LayoutSetupPolicy.shouldOffer(true, false, false, false, true))
        assertFalse(LayoutSetupPolicy.shouldOffer(true, true, false, false, true))
        assertFalse(LayoutSetupPolicy.shouldOffer(true, false, true, false, true))
        assertFalse(LayoutSetupPolicy.shouldOffer(true, false, false, true, true))
        assertFalse(LayoutSetupPolicy.shouldOffer(true, false, false, false, false))
        assertFalse(LayoutSetupPolicy.shouldOffer(false, false, false, false, true))
    }
}

class LayoutEditorTest {
    private val saved = HomeLayout.DEFAULT

    @Test
    fun presetAndResetEditOnlyTheDraft() {
        val edited = LayoutEditor(saved).applyPreset(LayoutPreset.SPLIT_WITH_FRIENDS)
        assertEquals(saved, edited.saved)
        assertTrue(edited.isDirty)
        assertEquals(LayoutPreset.SPLIT_WITH_FRIENDS, edited.activePreset)
        val reset = LayoutEditor(LayoutPreset.TRACK_SPENDING.layout).resetToDefault()
        assertEquals(LayoutPreset.TRACK_SPENDING.layout, reset.saved)
        assertEquals(HomeLayout.DEFAULT, reset.draft)
        assertTrue(reset.isDirty)
    }

    @Test
    fun cancelRestoresSavedAndSaveCommits() {
        val edited = LayoutEditor(saved).moveSection(0, 3)
        assertEquals(saved, edited.cancel().draft)
        assertFalse(edited.cancel().isDirty)
        val committed = edited.markSaved()
        assertFalse(committed.isDirty)
        assertEquals(edited.draft, committed.saved)
    }

    @Test
    fun moveUpDownAndOutOfRangeIsIgnored() {
        val first = saved.sections[0].section
        val moved = LayoutEditor(saved).moveSection(0, 1)
        assertEquals(first, moved.draft.sections[1].section)
        assertEquals(saved, LayoutEditor(saved).moveSection(0, -1).draft)
        assertEquals(saved, LayoutEditor(saved).moveSection(5, 6).draft)
        assertEquals(listOf(LayoutTab.GROUPS, LayoutTab.TRANSACTIONS, LayoutTab.MONEY), LayoutEditor(saved).moveTab(1, 0).draft.tabs)
    }

    @Test
    fun hidingKeepsSectionInTheLayout() {
        val hidden = LayoutEditor(saved).setSectionVisible(HomeSection.RECENT, false).draft
        assertFalse(hidden.isVisible(HomeSection.RECENT))
        assertEquals(saved.sections.size, hidden.sections.size)
        assertTrue(hidden.sections.contains(SectionSlot(HomeSection.RECENT, false)))
    }

    @Test
    fun shortcutsAreUniqueAndCapped() {
        var editor = LayoutEditor(saved).addShortcut(LayoutShortcut.INSIGHTS)
        assertEquals(saved.shortcuts, editor.draft.shortcuts)
        LayoutShortcut.entries.forEach { editor = editor.addShortcut(it) }
        assertEquals(HomeLayout.MAX_SHORTCUTS, editor.draft.shortcuts.size)
        assertFalse(editor.canAddShortcut)
        val removed = editor.removeShortcut(LayoutShortcut.INSIGHTS)
        assertTrue(removed.canAddShortcut)
        assertNotEquals(editor.draft, removed.draft)
    }
}
