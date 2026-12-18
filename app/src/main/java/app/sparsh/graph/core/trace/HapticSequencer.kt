package app.sparsh.graph.core.trace

/**
 * Decides what the motor plays and when. It knows no Android class: the renderer gives it a motor and
 * three timers through [Port], and a test gives it fakes. Every call is for one thread.
 *
 * Rules:
 * - A band change is played at once when the motor is free. After a band starts, the motor is left
 *   alone for one pulse (at least bandHoldMs); changes in that time wait for the hold timer.
 * - When the hold timer fires, the finger may already have passed through a stronger band than the
 *   one playing (a fast crossing of the line). That band is then played for one pulse before the motor
 *   follows the finger, so crossing the line is always felt, at any speed.
 * - Band trains are finite and are started again by the renew timer while the finger stays in one
 *   band. They must not repeat by themselves: Android drops a one-shot cue while a repeating effect of
 *   the same usage runs.
 * - A cue replaces the band at once. The band stays away for the exact length of the cue and then
 *   comes back for wherever the finger is by then.
 */
class HapticSequencer(private val cfg: TraceConfig, private val port: Port) {

    interface Port {
        /** Start the finite train of [band] (1 or more) from its first pulse, replacing what plays. */
        fun playBand(band: Int)
        /** Play one cue of HapticPatterns.CUE_*, with or without the silent lead-in, replacing what plays. */
        fun playCue(cue: Int, leadIn: Boolean)
        fun cancel()
        /** Run onTimer(timer) once after delayMs. A second post of the same timer replaces the first. */
        fun post(timer: Int, delayMs: Long)
        fun unpost(timer: Int)
    }

    private val bandCount = cfg.radiiMm.size
    private val holdMs = maxOf(cfg.bandHoldMs, HapticPatterns.pulseMs(cfg))

    private var pending = 0          // the band the finger is in now
    private var issued = 0           // the band the motor is playing; UNKNOWN after a cue
    private var strongest = 0        // the strongest band the finger has been in since the motor last started one
    private var holding = false      // the hold timer is posted: the motor is left alone until it fires
    private var cueRunning = false   // a cue is playing; band changes wait for it

    fun setBand(band: Int) {
        val b = if (band < 0) 0 else if (band > bandCount) bandCount else band
        if (b == pending) return
        pending = b
        if (b > strongest) strongest = b
        if (cueRunning || holding) return   // the timer that is running picks up the newest band
        settle()
    }

    fun cue(cue: Int) {
        if (cue < 0 || cue >= HapticPatterns.CUE_COUNT) return
        port.unpost(TIMER_HOLD)
        port.unpost(TIMER_RENEW)
        holding = false
        // The lead-in silence is only needed when something was playing just before. The edge cue never
        // gets it: a finger leaving the plot is often about to leave the surface too (under TalkBack
        // that ends the touch within a few millimetres), and a cue that starts late would be cut off.
        val leadIn = issued != 0 && cue != HapticPatterns.CUE_EDGE
        port.playCue(cue, leadIn)
        issued = UNKNOWN
        cueRunning = true
        port.post(TIMER_CUE_DONE, HapticPatterns.cueMs(cue, leadIn, cfg))
    }

    fun stop() {
        port.unpost(TIMER_HOLD)
        port.unpost(TIMER_RENEW)
        port.unpost(TIMER_CUE_DONE)
        holding = false
        cueRunning = false
        pending = 0
        issued = 0
        strongest = 0
        port.cancel()
    }

    /** The renderer calls this when a posted timer is due. */
    fun onTimer(timer: Int) {
        when (timer) {
            TIMER_HOLD -> {
                holding = false
                if (!cueRunning) settle()
            }
            TIMER_RENEW -> {
                // The finger stayed in one band for the whole train: start it again just before it runs out.
                if (!cueRunning && issued > 0 && issued == pending) play(issued)
            }
            TIMER_CUE_DONE -> {
                cueRunning = false
                strongest = pending
                // A cue is a one-shot and has ended by itself, so nothing needs cancelling.
                if (pending == 0) issued = 0 else play(pending)
            }
        }
    }

    private fun settle() {
        if (strongest > issued && strongest > pending) play(strongest)   // one pulse of the band that was crossed
        else if (pending != issued) play(pending)
    }

    private fun play(band: Int) {
        issued = band
        strongest = pending
        port.unpost(TIMER_RENEW)
        if (band <= 0) {
            port.cancel()
            return
        }
        port.playBand(band)
        port.post(TIMER_RENEW, (HapticPatterns.trainMs(band, cfg) - RENEW_EARLY_MS).coerceAtLeast(200L))
        holding = true
        port.post(TIMER_HOLD, holdMs)
    }

    companion object {
        const val TIMER_HOLD = 0
        const val TIMER_RENEW = 1
        const val TIMER_CUE_DONE = 2
        const val TIMER_COUNT = 3
        private const val UNKNOWN = -1
        private const val RENEW_EARLY_MS = 120L
    }
}
