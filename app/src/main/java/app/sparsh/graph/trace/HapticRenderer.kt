package app.sparsh.graph.trace

import android.content.Context
import android.media.AudioAttributes
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import android.view.accessibility.AccessibilityManager
import app.sparsh.graph.core.scene.PointRole
import app.sparsh.graph.core.trace.HapticPatterns
import app.sparsh.graph.core.trace.HapticSequencer
import app.sparsh.graph.core.trace.TraceConfig

/**
 * Banded vibration and cues on the phone's motor. All calls are for the main thread.
 *
 * This class only owns the motor and the timers. WHAT is played is in HapticPatterns (the pulse
 * tables, one design for every phone) and WHEN is in HapticSequencer (both plain Kotlin, unit tested).
 *
 * The band patterns are long but NOT repeating. Android refuses a one-shot effect while a repeating
 * one of the same usage is running (the vibrator log calls it "ignored_for_ongoing"), which silently
 * swallowed every landmark cue. A finite pattern is simply replaced by the next effect, on every
 * Android version, and is renewed by a timer while the finger stays in one band.
 *
 * Pass the app's one TraceConfig (AppGraph.cfg), the same object the engine gets.
 */
class HapticRenderer(context: Context, cfg: TraceConfig = TraceConfig()) : HapticOut, EdgeCue {

    private val app = context.applicationContext

    private val vib: Vibrator? =
        app.getSystemService(VibratorManager::class.java)?.defaultVibrator?.takeIf { it.hasVibrator() }

    override val caps: HapticCaps = HapticCaps(
        hasVibrator = vib != null,
        hasAmplitude = vib?.hasAmplitudeControl() == true,
        hasTick = vib?.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_TICK) == true)

    private val handler = Handler(Looper.getMainLooper())
    private val bandCount = cfg.radiiMm.size

    // Every effect is sent with an accessibility usage, so the user's "touch feedback" setting cannot
    // switch the cues off. Android 13 and later have a vibration usage for it. Android 12 (API 31, 32)
    // has no public way to set a vibration usage, so there the usage is given as audio attributes:
    // USAGE_ASSISTANCE_ACCESSIBILITY, which Android 12 does not treat as touch feedback. Without any
    // attributes Android 12 files the click effects under touch feedback.
    private val attrs: VibrationAttributes? =
        if (Build.VERSION.SDK_INT >= 33) VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ACCESSIBILITY)
        else null
    private val audioAttrs: AudioAttributes? =
        if (Build.VERSION.SDK_INT >= 33) null
        else AudioAttributes.Builder()
            .setUsage(AudioAttributes.USAGE_ASSISTANCE_ACCESSIBILITY)
            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
            .build()

    private val bandEffects: Array<VibrationEffect?> = Array(bandCount + 1) { band ->
        if (band == 0 || vib == null) null
        else waveform(HapticPatterns.bandTimings(band, cfg), HapticPatterns.bandAmplitudes(band, cfg))
    }

    /** Index: cue * 2, plus 1 for the version with the silent lead-in. */
    private val cueEffects: Array<VibrationEffect?> = Array(HapticPatterns.CUE_COUNT * 2) { i ->
        if (vib == null) null
        else {
            val leadIn = i % 2 == 1
            waveform(HapticPatterns.cueTimings(i / 2, leadIn, cfg), HapticPatterns.cueAmplitudes(i / 2, leadIn))
        }
    }

    private val seq: HapticSequencer = HapticSequencer(cfg, object : HapticSequencer.Port {
        override fun playBand(band: Int) { bandEffects[band]?.let { vibrate(it) } }
        override fun playCue(cue: Int, leadIn: Boolean) { cueEffects[cue * 2 + (if (leadIn) 1 else 0)]?.let { vibrate(it) } }
        override fun cancel() { vib?.cancel() }
        override fun post(timer: Int, delayMs: Long) {
            handler.removeCallbacks(timers[timer])
            handler.postDelayed(timers[timer], delayMs)
        }
        override fun unpost(timer: Int) { handler.removeCallbacks(timers[timer]) }
    })

    private val timers: Array<Runnable> = Array(HapticSequencer.TIMER_COUNT) { t -> Runnable { seq.onTimer(t) } }

    private var suppressedCheckedMs = Long.MIN_VALUE / 2
    private var suppressedCached = false

    /** Battery saver with no accessibility service running: checked at most once a second, so it is cheap to read. */
    override val likelySuppressed: Boolean
        get() {
            if (vib == null) return false
            val now = SystemClock.uptimeMillis()
            if (now - suppressedCheckedMs >= 1000L) {
                suppressedCheckedMs = now
                suppressedCached = vibrationLikelySuppressed(app)
            }
            return suppressedCached
        }

    override fun setBand(band: Int, eventTimeMs: Long) {
        if (vib != null) seq.setBand(band)
    }

    /** The general cue (two pulses). Also used by the screen as a second channel beside speech. */
    override fun landmark() = cue(HapticPatterns.CUE_LANDMARK)

    /** A peak is two pulses, a dip three, an x axis crossing one long buzz. */
    override fun landmark(role: PointRole) = cue(when (role) {
        PointRole.TROUGH -> HapticPatterns.CUE_DIP
        PointRole.X_CROSSING -> HapticPatterns.CUE_AXIS
        else -> HapticPatterns.CUE_LANDMARK
    })

    /** Leaving the plot: one pulse. */
    override fun edge() = cue(HapticPatterns.CUE_EDGE)

    override fun stop() {
        if (vib != null) seq.stop()
    }

    private fun cue(kind: Int) {
        if (vib != null) seq.cue(kind)
    }

    private fun waveform(timings: LongArray, amplitudes: IntArray): VibrationEffect {
        // A motor without amplitude control is simply on or off.
        if (!caps.hasAmplitude) {
            for (i in amplitudes.indices) if (amplitudes[i] > 0) amplitudes[i] = VibrationEffect.DEFAULT_AMPLITUDE
        }
        return VibrationEffect.createWaveform(timings, amplitudes, -1)
    }

    private fun vibrate(effect: VibrationEffect) {
        val v = vib ?: return
        val a = attrs
        if (Build.VERSION.SDK_INT >= 33 && a != null) v.vibrate(effect, a)
        else {
            @Suppress("DEPRECATION")   // the only overload on Android 12 that carries a usage
            v.vibrate(effect, audioAttrs)
        }
    }

    companion object {
        /**
         * True when the system is probably dropping this app's vibration without telling it: battery
         * saver is on and no accessibility service (TalkBack or any other) is running. Battery saver
         * switches vibration off and Android exempts it only while an accessibility service is enabled.
         * It is a guess from two public flags: phone makers change the battery saver rules, and a false
         * "yes" only adds an audible tick, so it leans towards yes. Check on the phone that will be used.
         */
        fun vibrationLikelySuppressed(context: Context): Boolean {
            return try {
                val app = context.applicationContext
                val saver = app.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true
                val a11y = app.getSystemService(AccessibilityManager::class.java)?.isEnabled == true
                saver && !a11y
            } catch (e: RuntimeException) {
                false
            }
        }
    }
}
