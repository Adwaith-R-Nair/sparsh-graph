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
    val peakProminence: Float = 0.05f, val crossDeadband: Float = 0.01f,
    // ---- added after the synthetic robustness benchmark; each can be switched off to compare ----
    val polarityByDetail: Boolean = true,          // a dark photo is a board only if its thin detail is brighter than its surroundings
    val skewClusterGapDeg: Double = 1.5,           // level segments further apart in angle than this are separate candidates for the page tilt
    val skewMinShare: Double = 0.25,               // a candidate needs this share of the heaviest one's length; 0 = old rule, one median over all
    val lineKeepFrac: Double = 0.6,                // a long level run is a ruling if it is this long compared to the axis; 0 = every run is
    val lineThinFrac: Double = 0.75,               // ... or if it is thinner than this share of the axis thickness
    val strayWidthFrac: Double = 0.12,             // ink this wide beside the curve's own x range means a broken curve; 0 = off
    val strayOverlap: Double = 0.2,                // ... when at most this share of it lies inside the curve's x range
    val hintMinFrac: Double = 0.1,                 // tapped axes must be this long and this straight, as a share of the photo; 0 = off
    val axesMeetFrac: Double = 0.02,               // the two axes must cross or come this close (share of the width); 0 = not checked
    val dropBorderPieces: Boolean = true,          // ink that touches the edge of the photo is never part of the curve
    val strayAlignedWidthFrac: Double = 0.04,      // a smaller stray piece still counts when it lies where the curve was heading
    val strayAlignedDyFrac: Double = 0.10,         // ... within this share of the height
    val sheetMinFrac: Double = 0.20,               // a sheet on a table covers between this share of the photo ... ; 0 = never look for one
    val sheetMaxFrac: Double = 0.92,               // ... and this share
    val sheetMaxBorderFrac: Double = 0.30,         // and touches at most this share of the photo's outline
    val sheetMinContrast: Double = 1.3,            // and is this many times brighter than what surrounds it
    val sheetMinSolidity: Double = 0.90,           // and fills this share of its convex outline
    val sheetMarginFrac: Double = 0.015,           // ink this close to the sheet's edge (share of the width) is dropped
    val axisJoinGapFrac: Double = 0.25,            // two pieces that both end on the x axis are one curve across a gap this wide; 0 = off
    val axisJoinTolFrac: Double = 0.02,            // "on the x axis" = within this share of the height of its row
    val requireAnAxis: Boolean = true,             // without taps and without any axis found there is no plot to describe: retake
    val shearMinDeg: Double = 0.5,                 // upright lines leaning by at least this after levelling are stood up before the y axis is looked for
    val shearMaxDeg: Double = 12.0,                // ... and by at most this; 0 = never
    val axisLeaveFrac: Double = 0.06,              // a piece that never gets this far from the x axis (share of the height) is an arrowhead or a label, not curve
    val doubleGapFrac: Double = 0.03,              // two strokes in one column this far apart (share of the height) are two lines
    val doubleShareMax: Double = 0.12,             // more than this share of the curve's columns holding two lines: not one curve; 0 = not checked
    val hintAxisTolFrac: Double = 0.04,            // a line found in the photo is the tapped axis only if it lies this close to it
    val writingSplit: Double = 0.25,               // a small piece with two or more strokes in this share of its columns is writing, not curve; 0 = not checked
    val writingSwings: Double = 70.0,              // ... or whose height goes up and down at this rate, counted over the whole photo width
    val writingWidthFrac: Double = 0.2,            // ... small = narrower than this share of the width
    val tallRunFrac: Double = 0.03)                // a stroke this tall in one column (share of the height) is a steep line; 0 = side lines are kept
