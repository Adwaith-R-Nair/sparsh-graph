package app.sparsh.graph.core.aim

import org.junit.Assert.assertEquals
import org.junit.Test

class AimRulesTest {
    private val w = 160; private val h = 120

    /** A light page with a sharp dark box drawn from (x0,y0) to (x1,y1), as fractions of the frame. */
    private fun frame(x0: Float, y0: Float, x1: Float, y1: Float, light: Int = 200, blurry: Boolean = false): IntArray {
        val g = IntArray(w * h) { light }
        for (y in (y0 * h).toInt() until (y1 * h).toInt()) for (x in (x0 * w).toInt() until (x1 * w).toInt()) {
            val border = x == (x0 * w).toInt() || x == (x1 * w).toInt() - 1 || y == (y0 * h).toInt() || y == (y1 * h).toInt() - 1
            val diag = (x - (x0 * w).toInt()) == (y - (y0 * h).toInt())
            if (border || diag || (x + y) % 6 == 0) g[y * w + x] = if (blurry) light - 40 else 20
        }
        return g
    }

    @Test fun centredAndBigIsReady() = assertEquals(AimRules.Cue.READY, AimRules.look(frame(0.15f, 0.15f, 0.85f, 0.85f), w, h).cue)
    @Test fun cutOffOnTheLeftSaysMoveLeft() = assertEquals(AimRules.Cue.MOVE_LEFT, AimRules.look(frame(0f, 0.2f, 0.6f, 0.8f), w, h).cue)
    @Test fun cutOffOnTheRightSaysMoveRight() = assertEquals(AimRules.Cue.MOVE_RIGHT, AimRules.look(frame(0.4f, 0.2f, 1f, 0.8f), w, h).cue)
    @Test fun cutOffAtTheBottomSaysMoveDown() = assertEquals(AimRules.Cue.MOVE_DOWN, AimRules.look(frame(0.2f, 0.4f, 0.8f, 1f), w, h).cue)
    @Test fun smallSaysCloser() = assertEquals(AimRules.Cue.CLOSER, AimRules.look(frame(0.4f, 0.4f, 0.6f, 0.6f), w, h).cue)
    @Test fun fillingEverythingSaysFurther() = assertEquals(AimRules.Cue.FURTHER, AimRules.look(frame(0f, 0f, 1f, 1f), w, h).cue)
    @Test fun aDarkFrameSaysTooDark() = assertEquals(AimRules.Cue.TOO_DARK, AimRules.look(IntArray(w * h) { 20 }, w, h).cue)
    @Test fun anEmptyPageSaysPointAtIt() = assertEquals(AimRules.Cue.NOTHING, AimRules.look(IntArray(w * h) { 200 }, w, h).cue)
}
