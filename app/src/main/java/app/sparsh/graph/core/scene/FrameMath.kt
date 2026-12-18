package app.sparsh.graph.core.scene

/** The ONLY place that converts between pixel rows or columns and normalised plot coordinates. */
object FrameMath {
    fun xN(f: Frame, col: Float): Float = (col - f.plotPx.left) / (f.plotPx.right - f.plotPx.left)
    fun yN(f: Frame, row: Float): Float = (f.plotPx.bottom - row) / (f.plotPx.bottom - f.plotPx.top)
    fun col(f: Frame, xN: Float): Float = f.plotPx.left + xN * (f.plotPx.right - f.plotPx.left)
    fun row(f: Frame, yN: Float): Float = f.plotPx.bottom - yN * (f.plotPx.bottom - f.plotPx.top)

    /** Working pixels to display-photo pixels. */
    fun photoX(f: Frame, col: Float): Float = col / f.workScale
    fun photoY(f: Frame, row: Float): Float = row / f.workScale

    /** Axis value at a normalised position, or null when that axis has no calibration. */
    fun valueX(f: Frame, xN: Float): Double? = f.xAxis?.let { it.valueAt0 + xN * (it.valueAt1 - it.valueAt0) }
    fun valueY(f: Frame, yN: Float): Double? = f.yAxis?.let { it.valueAt0 + yN * (it.valueAt1 - it.valueAt0) }
}
