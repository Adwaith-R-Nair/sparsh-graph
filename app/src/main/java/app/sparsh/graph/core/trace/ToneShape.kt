package app.sparsh.graph.core.trace

import kotlin.math.sin

/**
 * The shape of one cycle of the tone. The pitch range starts at 220 Hz, and a pure sine that low is
 * close to silent on a small phone speaker, while silence already means "gap" in this app. So low
 * notes get a quiet second and third harmonic (for a 220 Hz note: 440 and 660 Hz, which a phone
 * speaker can play), and the ear still hears the 220 Hz pitch. The harmonics fade out between 330 and
 * 660 Hz, so the upper half of the range stays the pure sine it was and cannot be mistaken for the
 * 1760 Hz peak blip.
 *
 * NOT VERIFIED BY EAR. Nothing here could be listened to where it was written. On the phone, with its
 * own speaker at arm's length, check that a line near the bottom of the plot is as easy to hear as one
 * near the top. If it is not, raise TraceConfig.lowNoteHarmonics (up to MAX_LEVEL) or fMinHz.
 */
object ToneShape {
    const val FULL_BELOW_HZ = 330f
    const val NONE_ABOVE_HZ = 660f
    /** With the second harmonic at 0.4 and the third at 0.2 the peak is 1.26, which still leaves room for a blip. */
    const val MAX_LEVEL = 0.4f

    /** How much of the harmonics a note at freqHz gets: 1 at and below 330 Hz, 0 at and above 660 Hz. */
    fun harmonicWeight(freqHz: Float): Float =
        ((NONE_ABOVE_HZ - freqHz) / (NONE_ABOVE_HZ - FULL_BELOW_HZ)).coerceIn(0f, 1f)

    /** One sample. phase is in radians; level is the second harmonic's share (the third gets half of it). */
    fun sample(phase: Double, level: Float): Float {
        val s = sin(phase)
        if (level <= 0f) return s.toFloat()
        return (s + level * sin(2.0 * phase) + 0.5 * level * sin(3.0 * phase)).toFloat()
    }
}
