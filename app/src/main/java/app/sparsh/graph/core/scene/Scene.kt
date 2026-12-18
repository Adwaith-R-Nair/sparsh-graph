// The one data model every part of the app shares. Pure Kotlin: no android.* imports under core/.
// Change this file only when all three roles agree.
package app.sparsh.graph.core.scene

import sparsh.curve.Pt

enum class SceneKind { GRAPH, BARS, NODELINK }
enum class SceneState { VERIFIED, SHAPE_ONLY, RETAKE }
enum class Source { OCR, TEACHER, SYNTHETIC, MODEL }
enum class PathRole { CURVE, EDGE, AXIS }
enum class RegionRole { NODE, BAR }
enum class PointRole { PEAK, TROUGH, X_CROSSING, INTERSECTION }
enum class NodeShape { BOX, DIAMOND, OVAL }

data class Label(val text: String, val lang: String = "en", val source: Source = Source.OCR)

/** Normalised plot coordinates, 0 to 1, y up. */
data class RectN(val left: Float, val bottom: Float, val right: Float, val top: Float)

/** Working-image pixels, y down. */
data class RectPx(val left: Float, val top: Float, val right: Float, val bottom: Float)

/** Axis values at the plot's 0 and 1 edges. confirmedBy == null means a proposal only. */
data class AxisCal(val valueAt0: Double, val valueAt1: Double, val confirmedBy: Source?)

data class Frame(
    val imageW: Int, val imageH: Int,            // display photo, pixels
    val workScale: Float,                        // working px per display-photo px, 0 < workScale <= 1
    val plotPx: RectPx,                          // plot rectangle in the working image
    val xAxis: AxisCal?, val yAxis: AxisCal?,    // null = no values known
    val xAxisYN: Float?, val yAxisXN: Float?)    // where the axes sit inside the plot; null = not found

sealed interface Element { val id: String; val label: Label? }

data class PathEl(
    override val id: String, val role: PathRole, val points: List<Pt>,
    val from: String? = null, val to: String? = null,
    val directed: Boolean = false, val directionVerified: Boolean = false,
    override val label: Label? = null) : Element

data class RegionEl(
    override val id: String, val role: RegionRole, val bbox: RectN,
    val nodeShape: NodeShape? = null, val value: Double? = null,
    override val label: Label? = null) : Element

data class PointEl(
    override val id: String, val role: PointRole, val at: Pt,
    override val label: Label? = null) : Element

data class Check(val rule: String, val pass: Boolean, val items: List<String> = emptyList())

data class Scene(
    val version: Int = 1, val kind: SceneKind, val title: Label? = null,
    val frame: Frame, val elements: List<Element>,
    val order: List<String> = emptyList(),
    val checks: List<Check> = emptyList(),
    val state: SceneState, val createdAtMillis: Long = 0L) {

    /** CURVE paths in the order they are stored (x order, by the invariants). */
    val curves: List<PathEl> get() = elements.filterIsInstance<PathEl>().filter { it.role == PathRole.CURVE }

    /** Every CURVE point as one list in x order. */
    val curvePoints: List<Pt> get() = curves.flatMap { it.points }

    val landmarks: List<PointEl> get() = elements.filterIsInstance<PointEl>()
}
