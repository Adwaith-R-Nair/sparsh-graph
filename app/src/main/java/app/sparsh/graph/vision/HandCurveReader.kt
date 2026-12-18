package app.sparsh.graph.vision

import android.graphics.Bitmap
import android.util.Log
import app.sparsh.graph.core.extract.ExtractParams
import app.sparsh.graph.core.scene.SceneKind
import app.sparsh.graph.vision.pipeline.CurvePipeline
import app.sparsh.graph.vision.pipeline.PipelineFailure
import app.sparsh.graph.vision.pipeline.PipelineHint
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.opencv.android.Utils

/**
 * Reads one hand-drawn curve from a photo with classical computer vision, on the phone.
 * OpenCV must already be loaded (OpenCVLoader.initLocal() in the Application class).
 */
class HandCurveReader(private val dispatcher: CoroutineDispatcher = Dispatchers.Default) : SceneExtractor {

    override suspend fun extract(photo: Bitmap, kind: SceneKind, hint: AxesHint?, params: ExtractParams): ExtractResult =
        withContext(dispatcher) {
            try {
                read(photo, kind, hint, params)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                // also covers a missing native library and running out of memory
                Log.e(TAG, "extraction failed", e)
                ExtractResult.Retake(RetakeReason.INTERNAL_ERROR, photo)
            }
        }

    private fun read(photo: Bitmap, kind: SceneKind, hint: AxesHint?, params: ExtractParams): ExtractResult {
        if (kind != SceneKind.GRAPH) {
            Log.w(TAG, "only graphs are read this round, got $kind")
            return ExtractResult.Retake(RetakeReason.INTERNAL_ERROR, photo)
        }
        // bitmapToMat crashes on a hardware bitmap and needs ARGB_8888
        val soft = if (photo.config == Bitmap.Config.ARGB_8888) photo else photo.copy(Bitmap.Config.ARGB_8888, false)
        return Mats().use { m ->
            val rgba = m.mat()
            Utils.bitmapToMat(soft, rgba)
            val tapped = hint?.let { PipelineHint(it.originX, it.originY, it.xEndX, it.xEndY, it.yEndX, it.yEndY) }
            val result = CurvePipeline.run(rgba, tapped, params)
            result.note?.let { Log.w(TAG, "pipeline note: $it") }

            // the scene describes the levelled photo, so that is the photo every screen must show
            var shown = soft
            if (result.deskewDeg != 0.0) {
                val turned = m.mat()
                CurvePipeline.rotate(rgba, turned, result.deskewDeg)
                shown = Bitmap.createBitmap(soft.width, soft.height, Bitmap.Config.ARGB_8888)
                Utils.matToBitmap(turned, shown)
            }
            val scene = result.scene
            if (scene != null) {
                ExtractResult.Ok(scene, shown, result.stageMillis)
            } else {
                ExtractResult.Retake(reason(result.failure), shown)
            }
        }
    }

    private fun reason(f: PipelineFailure?): RetakeReason = when (f) {
        PipelineFailure.NO_CURVE_WIDE_ENOUGH -> RetakeReason.NO_CURVE_WIDE_ENOUGH
        PipelineFailure.TWO_SIMILAR_CURVES -> RetakeReason.TWO_SIMILAR_CURVES
        PipelineFailure.TOO_DARK -> RetakeReason.TOO_DARK
        PipelineFailure.INTERNAL_ERROR, null -> RetakeReason.INTERNAL_ERROR
    }

    private companion object { const val TAG = "HandCurveReader" }
}
