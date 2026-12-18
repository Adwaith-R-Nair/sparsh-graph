package app.sparsh.graph.trace

import android.content.Context
import android.content.pm.PackageManager
import android.hardware.display.DisplayManager
import android.media.AudioManager
import android.os.Build
import android.os.PowerManager
import android.os.VibrationEffect
import android.os.VibratorManager
import android.view.Display
import android.view.accessibility.AccessibilityManager
import app.sparsh.graph.core.trace.PreparedScene
import java.util.Locale

/** One line per probe. The first-hour log, the README capability table and the Diagnostics screen all use it. */
object DiagnosticsReport {

    /** Event rates of the last finished touch or hover trace, written by TraceView on lift. 0 = none yet. */
    @Volatile var lastTouchRateHz: Float = 0f
    @Volatile var lastHoverRateHz: Float = 0f

    private val PRIMITIVES = intArrayOf(
        VibrationEffect.Composition.PRIMITIVE_TICK,
        VibrationEffect.Composition.PRIMITIVE_LOW_TICK,
        VibrationEffect.Composition.PRIMITIVE_CLICK,
        VibrationEffect.Composition.PRIMITIVE_QUICK_RISE,
        VibrationEffect.Composition.PRIMITIVE_SLOW_RISE,
        VibrationEffect.Composition.PRIMITIVE_QUICK_FALL,
        VibrationEffect.Composition.PRIMITIVE_THUD,
        VibrationEffect.Composition.PRIMITIVE_SPIN)
    private val PRIMITIVE_NAMES = arrayOf(
        "TICK", "LOW_TICK", "CLICK", "QUICK_RISE", "SLOW_RISE", "QUICK_FALL", "THUD", "SPIN")

    /** extra: lines owned by other parts (Hindi voices, Vosk load, extraction stage times), appended as given. */
    fun collect(context: Context, extra: List<String> = emptyList()): List<String> {
        val app = context.applicationContext
        val out = ArrayList<String>()

        out += "Phone: ${Build.MANUFACTURER} ${Build.MODEL}, Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})"

        probe(out, "Vibrator") {
            val vib = app.getSystemService(VibratorManager::class.java)?.defaultVibrator
            if (vib == null || !vib.hasVibrator()) {
                out += "Vibrator: none. Audio-only cues are used."
            } else {
                val amp = vib.hasAmplitudeControl()
                out += "Vibrator: present, amplitude control " +
                    (if (amp) "yes (bands differ in strength and pulse rate)" else "no (bands differ in pulse rate only)")
                val supported = vib.arePrimitivesSupported(*PRIMITIVES)
                val durations = vib.getPrimitiveDurations(*PRIMITIVES)
                val sb = StringBuilder("Haptic primitives:")
                for (i in PRIMITIVES.indices) {
                    sb.append(' ').append(PRIMITIVE_NAMES[i]).append('=')
                    if (supported[i]) sb.append(durations[i]).append("ms") else sb.append("no")
                }
                out += sb.toString()
                out += "Cues: timed pulses on every phone (edge 1, peak 2, dip 3, x axis crossing one long buzz)"
                out += "Vibration usage: " +
                    (if (Build.VERSION.SDK_INT >= 33) "accessibility" else "accessibility, sent as audio attributes (Android 12)")
                val saver = app.getSystemService(PowerManager::class.java)?.isPowerSaveMode == true
                out += "Battery saver: " + yesNo(saver) + ". Vibration likely suppressed: " +
                    (if (HapticRenderer.vibrationLikelySuppressed(app))
                        "YES (battery saver is on and no accessibility service is running; an audible tick marks the line instead)"
                     else "no")
            }
        }

        probe(out, "Audio") {
            val am = app.getSystemService(AudioManager::class.java)
            val rate = am?.getProperty(AudioManager.PROPERTY_OUTPUT_SAMPLE_RATE) ?: "unknown"
            val burst = am?.getProperty(AudioManager.PROPERTY_OUTPUT_FRAMES_PER_BUFFER) ?: "unknown"
            val pm = app.packageManager
            out += "Audio out: $rate Hz, $burst frames per burst, low-latency feature " +
                yesNo(pm.hasSystemFeature(PackageManager.FEATURE_AUDIO_LOW_LATENCY)) +
                ", pro feature " + yesNo(pm.hasSystemFeature(PackageManager.FEATURE_AUDIO_PRO))
        }

        probe(out, "Display") {
            val dm = app.resources.displayMetrics
            val pxPerMm = PreparedScene.pxPerMm(dm.xdpi, dm.densityDpi)
            val trusted = PreparedScene.dpiInUse(dm.xdpi, dm.densityDpi) == dm.xdpi
            out += String.format(Locale.US,
                "Display: xdpi %.1f, ydpi %.1f, densityDpi %d, density %.2f, %.2f px per mm in use (%s)",
                dm.xdpi, dm.ydpi, dm.densityDpi, dm.density, pxPerMm,
                if (trusted) "from xdpi" else "xdpi looked wrong, using densityDpi")
            val display = app.getSystemService(DisplayManager::class.java)?.getDisplay(Display.DEFAULT_DISPLAY)
            if (display != null) out += String.format(Locale.US, "Display refresh: %.0f Hz", display.refreshRate)
        }

        out += "Event rate, last trace: touch " + rate(lastTouchRateHz) + ", hover " + rate(lastHoverRateHz)

        probe(out, "Accessibility") {
            val acc = app.getSystemService(AccessibilityManager::class.java)
            out += "Accessibility: enabled " + yesNo(acc?.isEnabled == true) +
                ", touch exploration " + yesNo(acc?.isTouchExplorationEnabled == true)
        }

        out.addAll(extra)
        return out
    }

    private inline fun probe(out: MutableList<String>, name: String, block: () -> Unit) {
        try {
            block()
        } catch (e: RuntimeException) {
            out += "$name: probe failed (${e.javaClass.simpleName})"
        }
    }

    private fun yesNo(b: Boolean) = if (b) "yes" else "no"

    private fun rate(hz: Float) = if (hz <= 0f) "not measured" else String.format(Locale.US, "%.0f Hz", hz)
}
