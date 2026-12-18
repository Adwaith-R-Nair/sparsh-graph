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
 * two runnables below and from stop(), never once per touch event.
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

    private val bandEffects: Array<VibrationEffect?> = Array(bandCount + 1) { band ->
        when {
            band == 0 || vib == null -> null
            caps.hasAmplitude -> VibrationEffect.createWaveform(
                longArrayOf(30L, 30L), intArrayOf(amplitudeFor(band), 0), 0)
            else -> VibrationEffect.createWaveform(
                longArrayOf(20L, offMsFor(band)), intArrayOf(VibrationEffect.DEFAULT_AMPLITUDE, 0), 0)
        }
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

    override fun landmark() = cue(landmarkEffect)

    override fun edge() = cue(edgeEffect)

    override fun stop() {
        handler.removeCallbacks(holdRunnable)
        handler.removeCallbacks(reissueRunnable)
        cueRunning = false
        pending = 0
        issued = 0
        vib?.cancel()
    }

    private fun cue(effect: VibrationEffect?) {
        if (vib == null || effect == null) return
        handler.removeCallbacks(holdRunnable)
        handler.removeCallbacks(reissueRunnable)
        vibrate(effect)
        issued = UNKNOWN
        cueRunning = true
        handler.postDelayed(reissueRunnable, REISSUE_MS)
    }

    private fun play(band: Int) {
        issued = band
        val v = vib ?: return
        val effect = bandEffects[band]
        if (effect == null) v.cancel() else vibrate(effect)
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
        const val REISSUE_MS = 90L
        val AMPLITUDES = intArrayOf(60, 110, 170, 255)
        val OFF_MS = longArrayOf(240L, 140L, 80L, 40L)
    }
}
