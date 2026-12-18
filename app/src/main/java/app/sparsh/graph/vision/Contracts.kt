// The contract between vision (role V) and the app (role A).
package app.sparsh.graph.vision

import android.graphics.Bitmap
import app.sparsh.graph.core.extract.ExtractParams
import app.sparsh.graph.core.gate.AxisFit
import app.sparsh.graph.core.scene.Frame
import app.sparsh.graph.core.scene.Scene
import app.sparsh.graph.core.scene.SceneKind
import kotlinx.coroutines.delay

/** Three taps on the display photo: origin, end of the x axis, end of the y axis. Display-photo pixels. */
data class AxesHint(
    val originX: Float, val originY: Float,
    val xEndX: Float, val xEndY: Float,
    val yEndX: Float, val yEndY: Float)

enum class RetakeReason { NO_CURVE_WIDE_ENOUGH, TWO_SIMILAR_CURVES, TOO_DARK, INTERNAL_ERROR }

sealed interface ExtractResult {
    data class Ok(val scene: Scene, val displayPhoto: Bitmap, val stageMillis: Map<String, Long>) : ExtractResult
    data class Retake(val reason: RetakeReason, val displayPhoto: Bitmap?) : ExtractResult
}

interface SceneExtractor {
    suspend fun extract(
        photo: Bitmap, kind: SceneKind = SceneKind.GRAPH,
        hint: AxesHint? = null, params: ExtractParams = ExtractParams()): ExtractResult
}

/** Returns a fixed scene after a short delay. Lets the app be built before vision works. */
class FakeExtractor(private val scene: Scene) : SceneExtractor {
    override suspend fun extract(photo: Bitmap, kind: SceneKind, hint: AxesHint?, params: ExtractParams): ExtractResult {
        delay(300)
        return ExtractResult.Ok(scene, photo, mapOf("fake" to 300L))
    }
}

data class AxisProposal(val x: AxisFit?, val y: AxisFit?)

interface TickProposer {
    suspend fun propose(displayPhoto: Bitmap, frame: Frame): AxisProposal
}
