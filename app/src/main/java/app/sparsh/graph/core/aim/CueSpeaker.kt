package app.sparsh.graph.core.aim

/**
 * When to say an aiming word, so the voice sounds calm and human instead of chattering:
 *  - a cue must hold steady for [settleMs] before it is spoken, so a frame-by-frame flicker is never heard;
 *  - "ready" and "hold still" are the same word to the user, so they never interrupt each other;
 *  - a word is said once, repeated at most once after [repeatMs] if nothing changed, then left to the vibration;
 *  - words are at least [gapMs] apart.
 * Pure Kotlin, unit tested.
 */
class CueSpeaker(private val settleMs: Long = 700, private val repeatMs: Long = 7000, private val gapMs: Long = 1500) {
    private var seen: AimRules.Cue? = null
    private var seenSince = 0L
    private var spoken: AimRules.Cue? = null
    private var spokenAt = -1_000_000L
    private var repeats = 0

    private fun group(c: AimRules.Cue) = if (c == AimRules.Cue.READY) AimRules.Cue.HOLD_STILL else c

    /** The cue to say now, or null to stay quiet. Call with every look at the camera. */
    fun next(cue: AimRules.Cue, nowMs: Long): AimRules.Cue? {
        val g = group(cue)
        if (g != seen) { seen = g; seenSince = nowMs; return null }
        if (nowMs - seenSince < settleMs || nowMs - spokenAt < gapMs) return null
        if (g != spoken) { spoken = g; spokenAt = nowMs; repeats = 0; return g }
        if (repeats < 1 && nowMs - spokenAt >= repeatMs) { repeats++; spokenAt = nowMs; return g }
        return null
    }
}
