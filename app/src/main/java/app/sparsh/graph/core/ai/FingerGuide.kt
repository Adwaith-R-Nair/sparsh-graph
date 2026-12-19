package app.sparsh.graph.core.ai

import kotlin.math.abs
import kotlin.math.hypot
import kotlin.math.max

/**
 * "Guide me there": leads one finger to one button on any screen, with vibration that grows stronger as the
 * finger gets closer and one spoken direction word when the finger rests or wanders. The same idea as the
 * graph's guide, for a rectangle instead of a line. Pure arithmetic, so it is unit tested.
 */
class FingerGuide(
    private val pxPerMm: Float,
    private val wordAfterMs: Long = 1200,
    private val wordGapMs: Long = 2500,
) {
    enum class Dir { UP, DOWN, LEFT, RIGHT }

    /** What the guide wants the phone to do after one finger sample. */
    data class Out(val band: Int, val word: Dir? = null, val arrived: Boolean = false, val left: Boolean = false)

    private var l = 0f; private var t = 0f; private var r = 0f; private var b = 0f
    private var inside = false
    private var lastWordMs = -100_000L
    private var stillSinceMs = 0L
    private var lastX = Float.NaN; private var lastY = Float.NaN

    fun target(left: Float, top: Float, right: Float, bottom: Float) {
        l = left; t = top; r = right; b = bottom
        inside = false; lastWordMs = -100_000L; lastX = Float.NaN; lastY = Float.NaN
    }

    fun contains(x: Float, y: Float) = x in l..r && y in t..b

    /** Distance from the finger to the nearest edge of the target, in millimetres; 0 inside it. */
    fun distanceMm(x: Float, y: Float): Float {
        val dx = max(max(l - x, 0f), x - r)
        val dy = max(max(t - y, 0f), y - b)
        return hypot(dx, dy) / pxPerMm
    }

    /** Band 4 is on the target; 3, 2 and 1 are closer than 12, 25 and 50 mm; 0 is farther. */
    fun band(x: Float, y: Float): Int {
        val d = distanceMm(x, y)
        return when { d <= 0f -> 4; d < 12f -> 3; d < 25f -> 2; d < 50f -> 1; else -> 0 }
    }

    /** The way to the target's centre, by the larger of the two gaps. Screen y grows downwards. */
    fun direction(x: Float, y: Float): Dir {
        val dx = (l + r) / 2f - x
        val dy = (t + b) / 2f - y
        return if (abs(dx) >= abs(dy)) (if (dx > 0) Dir.RIGHT else Dir.LEFT) else (if (dy > 0) Dir.DOWN else Dir.UP)
    }

    /** One finger sample. [tMs] is any steady clock. */
    fun onFinger(x: Float, y: Float, tMs: Long): Out {
        val moved = lastX.isNaN() || hypot(x - lastX, y - lastY) / pxPerMm > 3f
        if (moved) { stillSinceMs = tMs; lastX = x; lastY = y }
        val band = band(x, y)
        val nowInside = band == 4
        val arrived = nowInside && !inside
        val left = !nowInside && inside
        inside = nowInside
        var word: Dir? = null
        if (!nowInside && tMs - stillSinceMs >= wordAfterMs && tMs - lastWordMs >= wordGapMs) {
            word = direction(x, y)
            lastWordMs = tMs
        }
        if (arrived) lastWordMs = tMs   // no direction word right after arriving
        return Out(band, word, arrived, left)
    }

    /** How often to pulse at each band, in milliseconds; 0 means no pulse. */
    fun pulseEveryMs(band: Int): Long = when (band) { 4 -> 70; 3 -> 140; 2 -> 260; 1 -> 450; else -> 0 }
}
