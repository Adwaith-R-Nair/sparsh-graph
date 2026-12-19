package app.sparsh.graph.uitest

import android.graphics.Bitmap
import android.graphics.Matrix
import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import app.sparsh.graph.AppGraph
import app.sparsh.graph.capture.PhotoLoader
import app.sparsh.graph.vision.ExtractResult
import app.sparsh.graph.vision.RetakeReason
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Reads many photos in a row with the app's own reader and OpenCV build, one at a time as the app does.
 * A native memory fault would end the test process, so finishing is the main check. Each bundled drawing
 * is turned and scaled a little differently every time, so image sizes and contents keep changing.
 */
@RunWith(AndroidJUnit4::class)
class ExtractionStressTest {
    @Test
    fun readsManyPhotosInARow_withoutANativeFaultOrAnInternalError() {
        val app = InstrumentationRegistry.getInstrumentation().targetContext
        val drawings = PhotoLoader.samples(app).map { it to PhotoLoader.loadAsset(app, "samples/$it") }
        var ok = 0
        var unturned = 0
        val rounds = 40
        for (round in 0 until rounds) for ((name, photo) in drawings) {
            val m = Matrix().apply {
                postRotate((round % 9 - 4).toFloat())
                val k = 1f - 0.012f * (round % 25)
                postScale(k, k)
            }
            val shot = if (round == 0) photo else Bitmap.createBitmap(photo, 0, 0, photo.width, photo.height, m, true)
            val r = runBlocking { AppGraph.extractor.extract(shot, params = AppGraph.params) }
            if (r is ExtractResult.Ok) { ok++; if (round == 0) unturned++ }
            else assertTrue("Internal error on $name, round $round", (r as ExtractResult.Retake).reason != RetakeReason.INTERNAL_ERROR)
        }
        Log.i("SparshUiTest", "STRESS: $ok of ${rounds * drawings.size} read")
        assertEquals("Every bundled drawing must be read as it is.", drawings.size, unturned)
    }
}
