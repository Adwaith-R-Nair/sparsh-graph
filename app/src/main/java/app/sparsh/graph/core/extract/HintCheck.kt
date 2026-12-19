package app.sparsh.graph.core.extract

import kotlin.math.abs

/** Sanity check of the three "Fix axes" taps before anything is built on them. */
object HintCheck {

    /**
     * Taps are in display-photo pixels: the origin, the right end of the x axis, the top end of the y axis.
     * They pass when the x axis runs to the right and the y axis runs up, each for at least minFrac of the
     * photo, and neither leans by more than minFrac of the photo. Three taps on one spot, taps in the wrong
     * order and a not-a-number all fail.
     */
    fun plausible(
        originX: Float, originY: Float, xEndX: Float, xEndY: Float, yEndX: Float, yEndY: Float,
        photoW: Int, photoH: Int, minFrac: Double = 0.1): Boolean {
        val mx = minFrac * photoW
        val my = minFrac * photoH
        // written so that a NaN anywhere makes the result false
        return xEndX - originX > mx && abs(xEndY - originY) < my &&
            originY - yEndY > my && abs(yEndX - originX) < mx
    }
}
