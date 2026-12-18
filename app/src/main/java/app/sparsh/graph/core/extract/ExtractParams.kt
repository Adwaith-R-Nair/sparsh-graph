package app.sparsh.graph.core.extract

/**
 * Every tunable number in curve extraction lives here. All are starting values;
 * change one at a time and rerun the benchmark, never tune on one photo.
 */
data class ExtractParams(
    val workLongSide: Int = 1200,
    val polarityMedianBelow: Int = 110,            // median of the central 50 percent crop
    val tooDarkBelow: Int = 50,                    // TOO_DARK when even the brightest 0.5 percent is below this
    val bgKernel: Int = 41,
    val blur: Int = 5, val threshBlock: Int = 31, val threshC: Double = 12.0, val openSize: Int = 2,
    val useMinRgb: Boolean = false,
    val deskewMinDeg: Double = 0.5, val deskewMaxDeg: Double = 15.0,
    val houghThetaDeg: Double = 0.25, val houghThreshold: Int = 80,
    val houghMinLenFrac: Double = 0.333, val houghMaxGap: Double = 10.0,
    val deskewNearDeg: Double = 20.0,              // segments within this of horizontal vote for the angle
    val axisKernelFrac: Double = 0.25,             // kernel length w/4
    val axisKernelFracFallback: Double = 0.10,     // tried when no axis is found with the long kernel
    val axisWobble: Int = 2,                       // px a hand-drawn axis may drift inside one kernel length
    val axisMinLenFrac: Double = 0.30,             // an axis covers at least this much of the width (or height)
    val lineSlack: Int = 1,                        // a line is erased where the ink is at most this much thicker than it
    val axisDilate: Int = 5, val bridgeClose: Int = 7,
    val hintLineThickness: Int = 11,
    val minPieceAreaFrac: Double = 0.0005,
    val axesBoxMarginFrac: Double = 0.03,
    val chainGapFrac: Double = 0.03, val chainDyFrac: Double = 0.05,
    val minChainWidthFrac: Double = 0.40, val twoCurveRatio: Double = 0.80, val twoCurveOverlap: Double = 0.50,
    val gapFillFrac: Double = 0.03, val resampleN: Int = 512, val sgWindow: Int = 21,
    val peakProminence: Float = 0.05f, val crossDeadband: Float = 0.01f)
