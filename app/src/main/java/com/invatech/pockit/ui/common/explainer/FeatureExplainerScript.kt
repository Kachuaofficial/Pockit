package com.invatech.pockit.ui.common.explainer

import com.invatech.pockit.ui.common.mascot.MomoMood

/** Features that have a "What is this?" explainer. Tracking = the Transactions tab (`all_transactions`). */
enum class ExplainerTopic(val title: String) {
    BUDGET("Budgets"),
    TRACKING("Tracking")
}

/** The four chapters every explainer walks through, in order. */
enum class ExplainerPart(val label: String) {
    WHAT("What is it?"),
    WHY("What is it for?"),
    HOW("How to use it"),
    BENEFITS("What you get")
}

/** Small animated illustration drawn above the caption. */
enum class ExplainerVisual { JAR, METER, TAP, AMOUNT, LEDGER, DONUT, SPOTLIGHT, GROWTH }

/**
 * One beat of the explainer. [labels], [amountPaise] and [fraction] feed the [visual]
 * (button/row labels, the amount counted up, how full a meter gets).
 */
data class ExplainerScene(
    val part: ExplainerPart,
    val caption: String,
    val visual: ExplainerVisual,
    val mood: MomoMood = MomoMood.HAPPY,
    val labels: List<String> = emptyList(),
    val amountPaise: Long = 0L,
    val fraction: Float = 0f,
    val durationMs: Long = FeatureExplainerScript.SCENE_MS
)

/** Copy and timing for the explainers. Pure data so it is unit-testable. */
object FeatureExplainerScript {
    const val SCENE_MS = 7_500L
    /** Each scene fades (and, with motion on, rises) in over this long. */
    const val FADE_IN_MS = 320L
    const val MAX_CAPTION_CHARS = 90

    fun scenes(topic: ExplainerTopic): List<ExplainerScene> = when (topic) {
        ExplainerTopic.BUDGET -> budget
        ExplainerTopic.TRACKING -> tracking
    }

    fun totalDurationMs(topic: ExplainerTopic): Long = scenes(topic).sumOf { it.durationMs }

    /** Index after [index], or null when [index] is the last scene (the explainer then closes). */
    fun next(index: Int, count: Int): Int? = if (index + 1 < count) index + 1 else null

    fun previous(index: Int): Int = (index - 1).coerceAtLeast(0)

    private val budget = listOf(
        ExplainerScene(ExplainerPart.WHAT, "A budget is a monthly limit you set for your spending.", ExplainerVisual.JAR),
        ExplainerScene(ExplainerPart.WHY, "It keeps your money lasting till the end of the month.", ExplainerVisual.METER, fraction = 0.62f),
        ExplainerScene(ExplainerPart.WHY, "Pockit warns you at 80%, so there are no surprises.", ExplainerVisual.METER, MomoMood.WORRIED, fraction = 0.86f),
        ExplainerScene(ExplainerPart.HOW, "Step 1: Tap \"Set your first budget\". Pick Overall or one category.", ExplainerVisual.TAP, labels = listOf("Set your first budget")),
        ExplainerScene(ExplainerPart.HOW, "Step 2: Type your monthly limit and save.", ExplainerVisual.AMOUNT, labels = listOf("Overall limit"), amountPaise = 10_000_00L),
        ExplainerScene(ExplainerPart.HOW, "Step 3: Add expenses as usual. The budget fills up by itself.", ExplainerVisual.JAR, MomoMood.EXCITED),
        ExplainerScene(ExplainerPart.BENEFITS, "You always know what is safe to spend today.", ExplainerVisual.AMOUNT, labels = listOf("Safe to spend today"), amountPaise = 420_00L),
        ExplainerScene(ExplainerPart.BENEFITS, "Month after month, you save more. Momo is proud!", ExplainerVisual.GROWTH, MomoMood.EXCITED)
    )

    private val tracking = listOf(
        ExplainerScene(ExplainerPart.WHAT, "Tracking means noting every rupee that comes in or goes out.", ExplainerVisual.LEDGER, labels = listOf("Salary", "Groceries", "Chai")),
        ExplainerScene(ExplainerPart.WHY, "See exactly where your money goes each month.", ExplainerVisual.DONUT),
        ExplainerScene(ExplainerPart.WHY, "Your balance stays right. No more guessing.", ExplainerVisual.AMOUNT, labels = listOf("Balance"), amountPaise = 18_250_00L),
        ExplainerScene(ExplainerPart.HOW, "Step 1: On Home, tap Add expense or Add income.", ExplainerVisual.TAP, labels = listOf("Add expense", "Add income")),
        ExplainerScene(ExplainerPart.HOW, "Step 2: Enter the amount, pick a category, then save.", ExplainerVisual.AMOUNT, labels = listOf("Food"), amountPaise = 250_00L),
        ExplainerScene(ExplainerPart.HOW, "Step 3: It shows up here. Search, filter or tap to edit.", ExplainerVisual.LEDGER, MomoMood.EXCITED, labels = listOf("Food", "Travel", "Rent")),
        ExplainerScene(ExplainerPart.BENEFITS, "Spot small leaks, like daily snacks or delivery.", ExplainerVisual.SPOTLIGHT, MomoMood.NEUTRAL, labels = listOf("Rent", "Delivery", "Travel")),
        ExplainerScene(ExplainerPart.BENEFITS, "Better habits, bigger savings, budgets that work.", ExplainerVisual.GROWTH, MomoMood.EXCITED)
    )
}
