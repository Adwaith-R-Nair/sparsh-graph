package app.sparsh.graph.core.trace

/** Every tunable number of the trace surface in one place. Treat the arrays as read-only. */
class TraceConfig(
    val insetDp: Float = 24f,
    val radiiMm: FloatArray = floatArrayOf(2.5f, 5f, 8f, 12f),   // band 4, 3, 2, 1; outside 12 mm is band 0
    val hysteresis: Float = 1.2f,
    val landmarkRadiusMm: Float = 4f,
    /** Least time between two changes of the vibration pattern. A started band also always gets its first pulse. */
    val bandHoldMs: Long = 40,
    val fMinHz: Float = 220f, val octaves: Float = 2f,
    val gainBase: Float = 0.25f, val gainSpan: Float = 0.5f,
    val duckWhileSpeaking: Float = 0.15f,

    // Vibration. See HapticPatterns for the design. These three are listed for band 1 (far) up to the
    // band on the line, the opposite order to radiiMm.
    /** Length of one band pulse. A cheap spinning motor needs 40 to 60 ms to be felt at all. */
    val hapticPulseMs: Long = 50,
    /** Silence after each pulse: shorter (faster) nearer the line. */
    val hapticGapMs: LongArray = longArrayOf(300, 180, 100, 50),
    /** Strength of the pulse, 1 to 255: stronger nearer the line. Ignored by motors without amplitude control. */
    val hapticAmplitude: IntArray = intArrayOf(100, 150, 200, 255),
    /** One pulse of a cue (edge, peak, dip), the silence around and between cue pulses, and the long buzz. */
    val cuePulseMs: Long = 60,
    val cueGapMs: Long = 90,
    val cueBuzzMs: Long = 220,

    /**
     * Stereo pan at the plot edges, 0 to 1. With 0.6 the quieter channel stays at about a third of the
     * louder one, so one earbud or a weak second speaker never makes half the graph silent. 0 is mono.
     */
    val panLimit: Float = 0.6f,
    /**
     * Level of the second harmonic added to low notes (the third is half of it); 0 gives the pure sine.
     * A pure 220 Hz sine is close to silent on a phone speaker. Must be checked by ear on a phone.
     */
    val lowNoteHarmonics: Float = 0.3f,

    // The answer position: where "Where am I" and "Value at finger" answer for. See TraceEngine.answerXN.
    /** The finger counts as resting when it stays within this distance for answerDwellMs. */
    val answerDwellMm: Float = 3f,
    val answerDwellMs: Long = 250,
    /** The finger counts as following the line while it is in this band or a higher one. */
    val answerMinBand: Int = 1,
    /** A finger this far outside the plot still counts, so a finger on the very end of the line is not lost. */
    val answerEdgeSlackMm: Float = 2f)
