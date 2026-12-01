package com.invatech.pockit

import com.invatech.pockit.ui.theme.AppFestival
import com.invatech.pockit.ui.theme.FestivalThemeSelection
import com.invatech.pockit.ui.theme.resolveFestival
import org.junit.Assert.assertEquals
import org.junit.Test

class FestivalThemeTest {
    @Test
    fun festivalSelectionIsAlwaysManual() {
        assertEquals(AppFestival.CHRISTMAS, resolveFestival(FestivalThemeSelection.CHRISTMAS))
        assertEquals(AppFestival.CLASSIC, resolveFestival(FestivalThemeSelection.CLASSIC))
    }
}
