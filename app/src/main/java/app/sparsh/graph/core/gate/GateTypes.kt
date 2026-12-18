package app.sparsh.graph.core.gate

/** One number read next to an axis. Centre is in working pixels. */
data class Tick(val value: Float, val cx: Float, val cy: Float)

/**
 * A straight-line fit value = a * pixel + b through the ticks of one axis.
 * candidate = good enough to show the teacher as a proposal. It is never spoken until confirmed.
 */
data class AxisFit(
    val a: Double, val b: Double, val rms: Double, val ticks: List<Tick>,
    val candidate: Boolean, val worstTick: Int)
