package app.sparsh.graph.core.qa

import sparsh.curve.Pt

/** The fixed questions and commands. Buttons are the guaranteed way to raise each one. */
enum class Intent {
    WHERE_PEAK, WHERE_TROUGH, WHERE_CROSS_X, HOW_MANY_PEAKS, DESCRIBE, SLOPE_HERE,
    VALUE_HERE, WHERE_AM_I, PLAY_SWEEP, GUIDE_PEAK, STOP, DRAW_BACK
}

/** A spoken answer in Hindi and English. target, when set, is a point on the plot the answer refers to. */
data class Answer(val hi: String, val en: String, val target: Pt? = null)
