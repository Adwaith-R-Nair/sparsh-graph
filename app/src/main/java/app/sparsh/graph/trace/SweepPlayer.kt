package app.sparsh.graph.trace

import android.os.SystemClock
import kotlinx.coroutines.delay

/** Plays the curve left to right as sound. Run it in the screen's (main thread) scope and cancel it on any touch. */
class SweepPlayer(private val engine: TraceEngine) {
    suspend fun play(durationMs: Long = 3000L) {
        val total = if (durationMs < 1L) 1L else durationMs
        val start = SystemClock.elapsedRealtime()
        try {
            while (true) {
                // Position comes from the clock, not from a count of delays, so a late frame cannot stretch the sweep.
                val t = (SystemClock.elapsedRealtime() - start).toFloat() / total
                if (t >= 1f) {
                    engine.sweepTo(1f)
                    break
                }
                engine.sweepTo(t)
                delay(16)
            }
        } finally {
            engine.endSweep()
        }
    }
}
