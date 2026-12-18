// The contract between the trace surface (role T) and the app (role A).
package app.sparsh.graph.trace

import app.sparsh.graph.core.scene.PointRole

interface ToneOut {
    var freq: Float
    var gain: Float
    var pan: Float
    /** 1 = normal. Set to TraceConfig.duckWhileSpeaking while the app speaks. Applied inside the audio loop. */
    var duck: Float
    /** True while the microphone is open. Output is forced to 0 inside the audio loop. */
    var muted: Boolean
    fun start()
    fun stop()
    fun blip(high: Boolean)
}

data class HapticCaps(val hasVibrator: Boolean, val hasAmplitude: Boolean, val hasTick: Boolean)

interface HapticOut {
    val caps: HapticCaps
    /**
     * True when the phone has a motor but the system is probably dropping the vibration right now
     * (battery saver with no accessibility service running). Cheap to read. The engine then adds the
     * audible cue it uses on phones with no motor; the screen can read it to tell the student.
     */
    val likelySuppressed: Boolean get() = false
    /** May be called on every event; talks to the system only when the band changes, and not more often than once a pulse. */
    fun setBand(band: Int, eventTimeMs: Long)
    /** Plays the general cue (two pulses), then re-issues the current band by itself. */
    fun landmark()
    /** The cue for one kind of landmark, so a peak, a dip and an x axis crossing can be told apart by touch. */
    fun landmark(role: PointRole) = landmark()
    /** Immediate cancel: finger up, onPause, before listening. */
    fun stop()
}

enum class TraceMode { TRACE, DRAW, SWEEP, SUPPRESSED }

data class PresenterState(
    val xPx: Float, val yPx: Float, val active: Boolean, val band: Int,
    val freqHz: Float, val pan: Float, val landmark: PointRole?, val mode: TraceMode)
