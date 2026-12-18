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
 * None of this can be felt on a build machine: every number here is a starting point for a phone test.
 */
object HapticPatterns {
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
}
