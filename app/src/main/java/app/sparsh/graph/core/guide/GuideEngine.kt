package app.sparsh.graph.core.guide

import kotlin.math.abs
import kotlin.math.hypot

enum class Dir4 { UP, DOWN, LEFT, RIGHT }
enum class GuideCue { DIRECTION, AT_START, ON_LINE, LINE_END }
enum class GuidePhase { OFF, FIND_START, FOLLOW }

class GuideConfig(
    val lostAfterMs: Long = 800,        // off the line this long before a rescue word
    val repeatMs: Long = 2000,          // at most one word in this time
    val targetRadiusMm: Float = 6f,     // "at the start" means within this distance
    val targetDwellMs: Long = 300,      // and staying there this long
    val onLineBand: Int = 3,            // band that counts as "back on the line"
    val endMarginMm: Float = 4f)

fun interface GuideOut { fun cue(cue: GuideCue, dir: Dir4?) }

/**
 * Spoken finger guidance, as a small rule engine. Positions are in millimetres on the screen,
 * x to the right and y up. It never speaks itself: it tells the caller what to say, at most one
 * short word at a time, and stays silent while the finger is on or near the line.
 *
 * FIND_START: direction words until the finger rests on the left end of the line.
 * FOLLOW: one rescue word when the finger has been off the line (band 0) for a while.
 * Called on every finger event, and from a timer while a finger rests, so it must not allocate.
 */
class GuideEngine(private val cfg: GuideConfig = GuideConfig()) {
    var phase: GuidePhase = GuidePhase.OFF
        private set
    private var startX = 0f
    private var startY = 0f
    private var endX = 0f
    private var lastCueAt = Long.MIN_VALUE / 2
    private var lostSince = -1L
    private var dwellSince = -1L
    private var wasLost = false
    private var endSaid = false

    /** Guide the finger to the left end of the line first, then follow. */
    fun findStart(startXMm: Float, startYMm: Float, endXMm: Float) {
        set(startXMm, startYMm, endXMm)
        phase = GuidePhase.FIND_START
    }

    /** Rescue only: no start finding. */
    fun follow(startXMm: Float, startYMm: Float, endXMm: Float) {
        set(startXMm, startYMm, endXMm)
        phase = GuidePhase.FOLLOW
    }

    fun stop() { phase = GuidePhase.OFF }

    private fun set(sx: Float, sy: Float, ex: Float) {
        startX = sx; startY = sy; endX = ex
        lastCueAt = Long.MIN_VALUE / 2
        lostSince = -1L; dwellSince = -1L
        wasLost = false; endSaid = false
    }

    /**
     * curveYMm is the height of the line at the finger's x, or NaN where there is no line
     * (a gap, or left or right of the line). band is 0 when the finger is far from the line.
     */
    fun onFinger(xMm: Float, yMm: Float, curveYMm: Float, band: Int, tMs: Long, active: Boolean, out: GuideOut) {
        if (phase == GuidePhase.OFF) return
        if (!active || xMm.isNaN() || yMm.isNaN()) {
            lostSince = -1L; dwellSince = -1L
            return
        }
        if (phase == GuidePhase.FIND_START) {
            val dx = startX - xMm
            val dy = startY - yMm
            if (hypot(dx, dy) <= cfg.targetRadiusMm) {
                if (dwellSince < 0) dwellSince = tMs
                if (tMs - dwellSince >= cfg.targetDwellMs) {
                    phase = GuidePhase.FOLLOW
                    lastCueAt = tMs; lostSince = -1L; wasLost = false
                    out.cue(GuideCue.AT_START, Dir4.RIGHT)
                }
            } else {
                dwellSince = -1L
                if (tMs - lastCueAt >= cfg.repeatMs) {
                    lastCueAt = tMs
                    val dir = if (abs(dx) >= abs(dy)) (if (dx > 0) Dir4.RIGHT else Dir4.LEFT)
                              else (if (dy > 0) Dir4.UP else Dir4.DOWN)
                    out.cue(GuideCue.DIRECTION, dir)
                }
            }
            return
        }
        // FOLLOW
        if (band >= 1) {
            lostSince = -1L
            if (wasLost && band >= cfg.onLineBand) {
                wasLost = false
                out.cue(GuideCue.ON_LINE, null)
            }
            if (!endSaid && band >= 2 && xMm >= endX - cfg.endMarginMm) {
                endSaid = true
                out.cue(GuideCue.LINE_END, null)
            }
            return
        }
        if (lostSince < 0) lostSince = tMs
        if (tMs - lostSince >= cfg.lostAfterMs && tMs - lastCueAt >= cfg.repeatMs) {
            lastCueAt = tMs
            wasLost = true
            val dir = when {
                xMm < startX - cfg.targetRadiusMm -> Dir4.RIGHT
                xMm > endX + cfg.targetRadiusMm -> Dir4.LEFT
                // just past the end there is no line either, and it lies behind the finger
                curveYMm.isNaN() && xMm > endX -> Dir4.LEFT
                curveYMm.isNaN() -> Dir4.RIGHT
                yMm > curveYMm -> Dir4.DOWN
                else -> Dir4.UP
            }
            out.cue(GuideCue.DIRECTION, dir)
        }
    }
}
