package app.sparsh.graph.trace

import android.os.VibrationEffect
import android.os.Vibrator

/**
 * The app's one vocabulary of vibrations. Graph, diagram, the finger guide and the phone assistant all use these,
 * so "you arrived" or "warning" feels the same everywhere, and the first-launch tour can teach each one once.
 */
object HapticWords {
    /** Near something: a short pulse, stronger and closer together as the band rises (1 far, 4 on it). */
    fun near(v: Vibrator?, band: Int) {
        if (v == null || band <= 0) return
        val amp = when (band) { 4 -> 255; 3 -> 190; 2 -> 130; else -> 80 }
        v.vibrate(VibrationEffect.createOneShot(if (band >= 4) 35 else 22, amp))
    }
    /** How often [near] repeats at each band, in milliseconds. */
    fun nearEveryMs(band: Int): Long = when (band) { 4 -> 60; 3 -> 130; 2 -> 240; 1 -> 420; else -> 0 }

    /** Reached a part, a label or a landmark: two quick taps. */
    fun part(v: Vibrator?) = v?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 30, 50, 30), -1))
    /** Arrived where the guide was leading: short, then long. */
    fun arrived(v: Vibrator?) = v?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 60, 60, 140), -1))
    /** A press was made: one firm pulse. */
    fun pressed(v: Vibrator?) = v?.vibrate(VibrationEffect.createOneShot(80, 255))
    /** Something is wrong or dangerous: three long pulses. */
    fun warning(v: Vibrator?) = v?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 300, 120, 300, 120, 300), -1))
    /** A right answer in practice: three quick rising taps. */
    fun correct(v: Vibrator?) = v?.vibrate(VibrationEffect.createWaveform(longArrayOf(0, 25, 40, 35, 40, 60), intArrayOf(0, 120, 0, 190, 0, 255), -1))
}
