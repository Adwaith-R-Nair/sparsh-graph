package app.sparsh.graph.vision

import android.graphics.Bitmap
import android.graphics.Rect
import android.util.Log
import app.sparsh.graph.core.gate.ScaleGate
import app.sparsh.graph.core.gate.Tick
import app.sparsh.graph.core.gate.TickText
import app.sparsh.graph.core.scene.Frame
import app.sparsh.graph.core.scene.FrameMath
import com.google.android.gms.tasks.Task
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.TextRecognizer
import com.google.mlkit.vision.text.devanagari.DevanagariTextRecognizerOptions
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlin.coroutines.cancellation.CancellationException
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlinx.coroutines.suspendCancellableCoroutine

/**
 * Reads the numbers written along the two axes and proposes a scale for each.
 * It only proposes: nothing here is spoken until a teacher confirms it.
 * Accuracy of ML Kit on handwritten digits is not documented, so treat every result as a guess.
 */
class TickReader : TickProposer {

    override suspend fun propose(displayPhoto: Bitmap, frame: Frame): AxisProposal {
        val workH = frame.imageH * frame.workScale
        val near = NEAR_PX
        val far = FAR_FRAC * workH
        val pad = PAD_FRAC * workH                       // room so a digit is not cut by the strip edge
        val p = frame.plotPx
        val xRow = frame.xAxisYN?.let { FrameMath.row(frame, it) }
        val yCol = frame.yAxisXN?.let { FrameMath.col(frame, it) }

        // strips in working pixels: left, top, right, bottom
        val xStrip = xRow?.let { floatArrayOf(p.left - far, it + near - pad, p.right + far, it + far + pad) }
        val yStrip = yCol?.let { floatArrayOf(it - far - pad, p.top - far, it - near + pad, p.bottom + far) }

        val xTicks = if (xStrip != null) read(displayPhoto, frame, xStrip).filter { it.cy - xRow in near..far } else emptyList()
        val yTicks = if (yStrip != null) read(displayPhoto, frame, yStrip).filter { yCol - it.cx in near..far } else emptyList()
        val reach = ScaleGate.ZERO_REACH_FRAC * workH
        return AxisProposal(
            ScaleGate.fitAxis(ScaleGate.cornerZero(xTicks, yCol, reach, isX = true), isX = true),
            ScaleGate.fitAxis(ScaleGate.cornerZero(yTicks, xRow, reach, isX = false), isX = false))
    }

    /** Crops one strip from the display photo, enlarges it, and reads it with both recognisers. */
    private suspend fun read(photo: Bitmap, frame: Frame, stripWork: FloatArray): List<Tick> {
        val s = frame.workScale
        val box = Rect(
            max(0, (stripWork[0] / s).roundToInt()), max(0, (stripWork[1] / s).roundToInt()),
            min(photo.width, (stripWork[2] / s).roundToInt()), min(photo.height, (stripWork[3] / s).roundToInt()))
        if (box.width() < 8 || box.height() < 8) return emptyList()

        // digits should be at least 24 px tall; hand-written tick numbers are taken to be about 1.5 percent of the photo height
        val zoom = (MIN_DIGIT_PX / (DIGIT_FRAC * photo.height)).coerceIn(1f, MAX_ZOOM)
        val crop = Bitmap.createBitmap(photo, box.left, box.top, box.width(), box.height())
        val soft = if (crop.config == Bitmap.Config.ARGB_8888) crop else crop.copy(Bitmap.Config.ARGB_8888, false)
        val strip = if (zoom > 1.01f) {
            Bitmap.createScaledBitmap(soft, (soft.width * zoom).roundToInt(), (soft.height * zoom).roundToInt(), true)
        } else soft

        val found = ArrayList<Tick>()
        val heights = ArrayList<Float>()
        val recognisers: List<() -> TextRecognizer> = listOf(
            { TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS) },
            { TextRecognition.getClient(DevanagariTextRecognizerOptions.Builder().build()) })
        for (make in recognisers) {
            val recogniser = make()
            try {
                val text = recogniser.process(InputImage.fromBitmap(strip, 0)).await()
                for (block in text.textBlocks) for (line in block.lines) for (el in line.elements) {
                    val value = TickText.parse(el.text) ?: continue
                    val b = el.boundingBox ?: continue
                    // strip pixels -> display-photo pixels -> working pixels
                    val cx = (box.left + b.exactCenterX() / zoom) * s
                    val cy = (box.top + b.exactCenterY() / zoom) * s
                    val hWork = b.height() / zoom * s
                    // the second recogniser often reads the same number again: keep the first reading
                    val dup = found.indices.any { abs(found[it].cx - cx) < heights[it] && abs(found[it].cy - cy) < heights[it] }
                    if (!dup) { found += Tick(value, cx, cy); heights += max(hWork, 4f) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "text recognition failed", e)     // one script failing must not lose the other
            } finally {
                recogniser.close()
            }
        }
        return found
    }

    private suspend fun <T> Task<T>.await(): T = suspendCancellableCoroutine { cont ->
        addOnSuccessListener { if (cont.isActive) cont.resume(it) }
        addOnFailureListener { if (cont.isActive) cont.resumeWithException(it) }
        addOnCanceledListener { cont.cancel() }
    }

    private companion object {
        const val TAG = "TickReader"
        const val NEAR_PX = 5f            // a tick number sits at least this far from its axis, working px
        const val FAR_FRAC = 0.12f        // and at most this fraction of the working height away
        const val PAD_FRAC = 0.03f
        const val MIN_DIGIT_PX = 24f
        const val DIGIT_FRAC = 0.015f
        const val MAX_ZOOM = 3f
    }
}
