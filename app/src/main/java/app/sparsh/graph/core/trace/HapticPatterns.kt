package app.sparsh.graph.core.trace

/**
 * What the motor plays, as plain numbers. One design for every phone:
 *
 * BANDS (distance to the line). A band is a train of equal pulses. Nearer the line the pulses are
 * STRONGER (amplitude 100, 150, 200, 255) and come FASTER (50 ms on, then 300, 180, 100, 50 ms off:
 * about 3, 4, 7 and 10 pulses a second). Both signals are always sent. A motor that ignores or flattens
 * amplitude still gives the rhythm, and on a motor with no amplitude control the shorter gaps also mean
 * the motor is on for more of the time (14, 22, 33, 50 percent), which is felt as stronger. Every pulse
 * is 50 ms because a cheap spinning motor needs 40 to 60 ms to spin up; shorter pulses are not felt.
 * Each train is finite (about 8 s) and starts with a pulse, so starting a band is itself one pulse.
 *
 * CUES (short events). A cue is told from a band by the silence around it, and one cue from another
 * by counting: leaving the plot is ONE pulse, a peak (and the general cue) is TWO, a dip is THREE, and
 * crossing the x axis is one LONG buzz. Cue pulses are at full strength. The edge cue starts at once,
 * with the silence only after it; the others also wait one silence first when a band was playing.
 *
 * None of this can be felt on a build machine: every number here is a starting point for a phone test.
 */
object HapticPatterns {
    const val CUE_EDGE = 0       // one pulse
    const val CUE_LANDMARK = 1   // two pulses: a peak, an intersection, and the general "attention" cue
    const val CUE_DIP = 2        // three pulses
    const val CUE_AXIS = 3       // one long buzz
    const val CUE_COUNT = 4

    /** About how long one band train runs before the renderer must start it again. */
    const val TRAIN_MS = 8000L
    const val FULL = 255

    /** Silence after each pulse of [band] (1 = far, up to bandCount = on the line). */
    fun gapMs(band: Int, cfg: TraceConfig): Long {
        val n = cfg.radiiMm.size
        val t = cfg.hapticGapMs
        if (t.size == n) return t[band - 1].coerceAtLeast(1L)
        if (t.isEmpty()) return 100L
        // The table does not match the band count: spread its first and last value evenly.
        return (t[0] + (t[t.size - 1] - t[0]) * (band - 1) / maxOf(1, n - 1)).coerceAtLeast(1L)
    }

    /** Strength of each pulse of [band], 1 to 255. */
    fun amplitude(band: Int, cfg: TraceConfig): Int {
        val n = cfg.radiiMm.size
        val a = cfg.hapticAmplitude
        if (a.size == n) return a[band - 1].coerceIn(1, FULL)
        if (a.isEmpty()) return FULL
        return (a[0] + (a[a.size - 1] - a[0]) * (band - 1) / maxOf(1, n - 1)).coerceIn(1, FULL)
    }

    fun pulseMs(cfg: TraceConfig): Long = cfg.hapticPulseMs.coerceAtLeast(1L)

    private fun pulses(band: Int, cfg: TraceConfig): Int =
        (TRAIN_MS / (pulseMs(cfg) + gapMs(band, cfg))).toInt().coerceAtLeast(1)

    /** Length of the whole train of [band]. */
    fun trainMs(band: Int, cfg: TraceConfig): Long = pulses(band, cfg) * (pulseMs(cfg) + gapMs(band, cfg))

    /** On, off, on, off ... starting with a pulse. */
    fun bandTimings(band: Int, cfg: TraceConfig): LongArray {
        val on = pulseMs(cfg)
        val off = gapMs(band, cfg)
        return LongArray(pulses(band, cfg) * 2) { if (it % 2 == 0) on else off }
    }

    fun bandAmplitudes(band: Int, cfg: TraceConfig): IntArray {
        val amp = amplitude(band, cfg)
        return IntArray(pulses(band, cfg) * 2) { if (it % 2 == 0) amp else 0 }
    }

    private fun cuePulses(cue: Int): Int = when (cue) {
        CUE_LANDMARK -> 2
        CUE_DIP -> 3
        else -> 1
    }

    /**
     * Segments of a cue. With [leadIn] it starts with a silence, to set it apart from a band that was
     * playing; it always ends with one, so the band does not come back straight onto the last pulse.
     */
    fun cueTimings(cue: Int, leadIn: Boolean, cfg: TraceConfig): LongArray {
        val gap = cfg.cueGapMs.coerceAtLeast(1L)
        val on = (if (cue == CUE_AXIS) cfg.cueBuzzMs else cfg.cuePulseMs).coerceAtLeast(1L)
        val n = cuePulses(cue)
        val lead = if (leadIn) 1 else 0
        // [gap] on gap on ... gap
        return LongArray(lead + n * 2) { i -> if ((i - lead) % 2 == 0 && i >= lead) on else gap }
    }

    fun cueAmplitudes(cue: Int, leadIn: Boolean): IntArray {
        val n = cuePulses(cue)
        val lead = if (leadIn) 1 else 0
        return IntArray(lead + n * 2) { i -> if ((i - lead) % 2 == 0 && i >= lead) FULL else 0 }
    }

    /** Length of the whole cue, silences included: the band stays away this long. */
    fun cueMs(cue: Int, leadIn: Boolean, cfg: TraceConfig): Long {
        var sum = 0L
        for (t in cueTimings(cue, leadIn, cfg)) sum += t
        return sum
    }
}
