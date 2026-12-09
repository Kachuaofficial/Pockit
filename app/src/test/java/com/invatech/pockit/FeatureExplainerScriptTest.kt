package com.invatech.pockit

import com.invatech.pockit.ui.common.explainer.ExplainerPart
import com.invatech.pockit.ui.common.explainer.ExplainerTopic
import com.invatech.pockit.ui.common.explainer.ExplainerVisual
import com.invatech.pockit.ui.common.explainer.FeatureExplainerScript
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FeatureExplainerScriptTest {
    @Test
    fun everyTopicRunsAboutOneMinute() = ExplainerTopic.entries.forEach {
        val ms = FeatureExplainerScript.totalDurationMs(it)
        assertTrue("$it lasts $ms ms", ms in 55_000L..65_000L)
    }

    @Test
    fun everyTopicCoversAllFourPartsInOrder() = ExplainerTopic.entries.forEach { topic ->
        val parts = FeatureExplainerScript.scenes(topic).map { it.part }
        assertEquals(ExplainerPart.entries, parts.distinct())
        assertEquals(parts.sortedBy { it.ordinal }, parts)
    }

    @Test
    fun captionsStayShort() = ExplainerTopic.entries.forEach { topic ->
        FeatureExplainerScript.scenes(topic).forEach {
            assertTrue(it.caption, it.caption.isNotBlank() && it.caption.length <= FeatureExplainerScript.MAX_CAPTION_CHARS)
        }
    }

    @Test
    fun visualsHaveTheDataTheyDraw() = ExplainerTopic.entries.forEach { topic ->
        FeatureExplainerScript.scenes(topic).forEach {
            when (it.visual) {
                ExplainerVisual.TAP, ExplainerVisual.LEDGER, ExplainerVisual.SPOTLIGHT -> assertTrue(it.caption, it.labels.isNotEmpty())
                ExplainerVisual.AMOUNT -> assertTrue(it.caption, it.amountPaise > 0)
                ExplainerVisual.METER -> assertTrue(it.caption, it.fraction in 0f..1f)
                else -> Unit
            }
        }
    }

    @Test
    fun navigationClampsAtBothEnds() {
        assertEquals(1, FeatureExplainerScript.next(0, 8))
        assertNull(FeatureExplainerScript.next(7, 8))
        assertEquals(0, FeatureExplainerScript.previous(0))
        assertEquals(2, FeatureExplainerScript.previous(3))
    }
}
