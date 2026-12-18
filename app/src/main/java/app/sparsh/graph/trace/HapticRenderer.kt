package app.sparsh.graph.trace

import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import app.sparsh.graph.core.trace.TraceConfig

/**
 * Banded vibration. All calls are for the main thread. The system vibrator is touched only from the
 * runnables below and from stop(), never once per touch event.
 *
 * The band patterns are long but NOT repeating. Android refuses a one-shot effect while a repeating
 * one of the same usage is running (the vibrator log calls it "ignored_for_ongoing"), which silently
 * swallowed every landmark cue. A finite pattern is simply replaced by the next effect, on every
 * Android version, and is renewed by a timer while the finger stays in one band.
 */
class HapticRenderer(context: Context, cfg: TraceConfig = TraceConfig()) : HapticOut, EdgeCue {

    private val vib: Vibrator? =
        context.applicationContext.getSystemService(VibratorManager::class.java)?.defaultVibrator
            ?.takeIf { it.hasVibrator() }

    override val caps: HapticCaps = HapticCaps(
        hasVibrator = vib != null,
        hasAmplitude = vib?.hasAmplitudeControl() == true,
        hasTick = vib?.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_TICK) == true)

    private val handler = Handler(Looper.getMainLooper())
    private val holdMs = cfg.bandHoldMs
    private val bandCount = cfg.radiiMm.size

    // Accessibility usage is not switched off by the user's touch-feedback setting. The usage API is 33+.
    private val attrs: VibrationAttributes? =
        if (Build.VERSION.SDK_INT >= 33) VibrationAttributes.createForUsage(VibrationAttributes.USAGE_ACCESSIBILITY)
        else null

    /** How long one band pattern runs before it must be renewed, per band. */
    private val bandMs = LongArray(bandCount + 1)

    private val bandEffects: Array<VibrationEffect?> = Array(bandCount + 1) { band ->
        if (band == 0 || vib == null) null
        else {
            val on = if (caps.hasAmplitude) 30L else 20L
            val off = if (caps.hasAmplitude) 30L else offMsFor(band)
            val amp = if (caps.hasAmplitude) amplitudeFor(band) else VibrationEffect.DEFAULT_AMPLITUDE
            val pulses = (PATTERN_MS / (on + off)).toInt().coerceAtLeast(1)
            bandMs[band] = pulses * (on + off)
            VibrationEffect.createWaveform(
                LongArray(pulses * 2) { if (it % 2 == 0) on else off },
                IntArray(pulses * 2) { if (it % 2 == 0) amp else 0 },
                -1)
        }
    }

    /** Time to leave a cue alone before the band pattern comes back, so the pattern does not cut the cue short. */
    private val landmarkMs: Long = run {
        val tick = if (caps.hasTick) vib?.getPrimitiveDurations(VibrationEffect.Composition.PRIMITIVE_TICK)?.firstOrNull() ?: 20 else 0
        if (caps.hasTick) (2L * tick + 60L + 30L).coerceIn(120L, 320L) else 220L
    }

    private val landmarkEffect: VibrationEffect? = when {
        vib == null -> null
        caps.hasTick -> VibrationEffect.startComposition()
            .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 1f)
            .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, 1f, 60)
            .compose()
        else -> VibrationEffect.createPredefined(VibrationEffect.EFFECT_DOUBLE_CLICK)
    }

    private val edgeEffect: VibrationEffect? =
        if (vib == null) null else VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK)

    private var pending = 0          // the band the finger is in now
    private var issued = 0           // the band the vibrator is playing; UNKNOWN after a cue
    private var cueRunning = false   // a landmark or edge cue is playing; band changes wait for it

    private val holdRunnable = Runnable { if (pending != issued) play(pending) }

    /** The finger stayed in one band for the whole pattern: start it again just before it runs out. */
    private val renewRunnable = Runnable { if (!cueRunning && issued > 0 && issued == pending) play(issued) }

    private val reissueRunnable = Runnable {
        cueRunning = false
        if (pending == 0) issued = 0 else play(pending)   // a one-shot cue ends by itself, no cancel needed
    }

    override fun setBand(band: Int, eventTimeMs: Long) {
        val b = if (band < 0) 0 else if (band > bandCount) bandCount else band
        if (b == pending) return
        pending = b
        if (cueRunning) return   // the re-issue after the cue picks up the newest band
        // Trailing timer: a fast crossing restarts the pattern once, and the change still lands if the finger stops.
        handler.removeCallbacks(holdRunnable)
        handler.postDelayed(holdRunnable, holdMs)
    }

    override fun landmark() = cue(landmarkEffect, landmarkMs)

    override fun edge() = cue(edgeEffect, EDGE_MS)

    override fun stop() {
        handler.removeCallbacks(holdRunnable)
        handler.removeCallbacks(reissueRunnable)
        handler.removeCallbacks(renewRunnable)
        cueRunning = false
        pending = 0
        issued = 0
        vib?.cancel()
    }

    private fun cue(effect: VibrationEffect?, leaveAloneMs: Long) {
        if (vib == null || effect == null) return
        handler.removeCallbacks(holdRunnable)
        handler.removeCallbacks(reissueRunnable)
        handler.removeCallbacks(renewRunnable)
        vibrate(effect)
        issued = UNKNOWN
        cueRunning = true
        handler.postDelayed(reissueRunnable, leaveAloneMs)
    }

    private fun play(band: Int) {
        issued = band
        handler.removeCallbacks(renewRunnable)
        val v = vib ?: return
        val effect = bandEffects[band]
        if (effect == null) v.cancel()
        else {
            vibrate(effect)
            handler.postDelayed(renewRunnable, (bandMs[band] - RENEW_EARLY_MS).coerceAtLeast(200L))
        }
    }

    private fun vibrate(effect: VibrationEffect) {
        val v = vib ?: return
        val a = attrs
        if (Build.VERSION.SDK_INT >= 33 && a != null) v.vibrate(effect, a) else v.vibrate(effect)
    }

    private fun amplitudeFor(band: Int): Int {
        // 60, 110, 170, 255 for bands 1 to 4; spread evenly if the band count is ever changed.
        if (bandCount == 4) return AMPLITUDES[band - 1]
        return (60 + (255 - 60) * (band - 1) / maxOf(1, bandCount - 1)).coerceIn(1, 255)
    }

    private fun offMsFor(band: Int): Long {
        // 240, 140, 80, 40 ms of silence after each 20 ms pulse for bands 1 to 4.
        if (bandCount == 4) return OFF_MS[band - 1]
        return (240L - 200L * (band - 1) / maxOf(1, bandCount - 1)).coerceAtLeast(40L)
    }

    private companion object {
        const val UNKNOWN = -1
        const val PATTERN_MS = 8000L
        const val RENEW_EARLY_MS = 120L
        const val EDGE_MS = 70L
        val AMPLITUDES = intArrayOf(60, 110, 170, 255)
        val OFF_MS = longArrayOf(240L, 140L, 80L, 40L)
    }
}
