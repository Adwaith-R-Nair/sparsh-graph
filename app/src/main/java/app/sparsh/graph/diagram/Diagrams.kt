package app.sparsh.graph.diagram

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import app.sparsh.graph.AppGraph
import app.sparsh.graph.SparshApp
import app.sparsh.graph.capture.PhotoLoader
import app.sparsh.graph.core.ai.Agent
import app.sparsh.graph.core.ai.DiagramRules
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.text.TextRecognition
import com.google.mlkit.vision.text.latin.TextRecognizerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONObject
import org.opencv.android.Utils
import org.opencv.core.Core
import org.opencv.core.CvType
import org.opencv.core.Mat
import org.opencv.core.Size
import org.opencv.imgproc.Imgproc
import java.io.ByteArrayOutputStream
import kotlin.coroutines.resume

/**
 * A diagram to explore by touch: the picture, how far every point is from a drawn line (so a finger can feel the
 * outlines), and the labelled parts with what each one is for.
 */
class Diagram(
    val title: String, val titleHi: String, val overviewEn: String, val overviewHi: String,
    val bitmap: Bitmap,
    /** Distance from each point of a small copy of the picture to the nearest line, in that copy's pixels; null without OpenCV. */
    val dist: FloatArray?, val distW: Int, val distH: Int,
    val parts: List<DiagramRules.Part>,
    val fromPhoto: Boolean,
) {
    /** Distance to the nearest line at a 0-to-1 position, in the small copy's pixels, or a large number. */
    fun distAt(xN: Float, yN: Float): Float {
        val d = dist ?: return 999f
        val x = (xN * (distW - 1)).toInt().coerceIn(0, distW - 1)
        val y = (yN * (distH - 1)).toInt().coerceIn(0, distH - 1)
        return d[y * distW + x]
    }
}

object Diagrams {
    private const val MAP_SIDE = 600

    /** Names of the built-in diagrams (files under assets/diagrams). */
    fun samples(context: Context): List<String> =
        (context.assets.list("diagrams") ?: emptyArray()).filter { it.endsWith(".json") }.map { it.removeSuffix(".json") }.sorted()

    /** Title of a built-in diagram, for the list. */
    fun sampleTitle(context: Context, name: String): String =
        runCatching { JSONObject(context.assets.open("diagrams/$name.json").bufferedReader().readText()).getString("title") }.getOrDefault(name)

    suspend fun loadSample(context: Context, name: String): Diagram = withContext(Dispatchers.Default) {
        val meta = JSONObject(context.assets.open("diagrams/$name.json").bufferedReader().readText())
        val bmp = context.assets.open("diagrams/$name.png").use { BitmapFactory.decodeStream(it) }
        val arr = meta.getJSONArray("parts")
        val parts = (0 until arr.length()).map { i ->
            val p = arr.getJSONObject(i)
            DiagramRules.Part(p.getString("label"), p.optString("label_hi"), p.getDouble("x").toFloat(), p.getDouble("y").toFloat(),
                p.getDouble("lx").toFloat(), p.getDouble("ly").toFloat(), p.optString("en"), p.optString("hi"))
        }
        val (dist, w, h) = lineDistance(bmp)
        Diagram(meta.getString("title"), meta.optString("title_hi"), meta.optString("overview_en"), meta.optString("overview_hi"),
            bmp, dist, w, h, parts, fromPhoto = false)
    }

    /**
     * A diagram from a photo. Labels are read on the phone; online, the AI names the diagram and says what each
     * part is for. Null when nothing readable was found.
     */
    suspend fun fromPhoto(context: Context, uri: Uri, log: (String, String) -> Unit): Diagram? {
        val bmp = withContext(Dispatchers.IO) { runCatching { PhotoLoader.load(context, uri) }.getOrNull() } ?: return null
        return fromBitmap(context, bmp, log)
    }

    suspend fun fromBitmap(context: Context, bmp: Bitmap, log: (String, String) -> Unit): Diagram? = withContext(Dispatchers.Default) {
        val (dist, w, h) = lineDistance(bmp)
        val labels = readLabels(bmp)
        log("diagram", "labels read on the phone: ${labels.size}")
        var title = "Diagram from a photo"; var titleHi = "फ़ोटो से चित्र"
        var overEn = "A diagram from your photo. Move a finger to feel its lines; labels are spoken when you reach them."
        var overHi = "आपकी फ़ोटो से बना चित्र। रेखाएँ महसूस करने के लिए उँगली चलाइए; लेबल पर पहुँचने पर नाम बोला जाएगा।"
        var parts = labels.map { (text, x, y) -> DiagramRules.Part(text, "", x, y, x, y, "", "") }
        if (app.sparsh.graph.ai.Brains.any) {
            val got = withTimeoutOrNull(35_000) {
                app.sparsh.graph.ai.Brains.vision(enrichPrompt(labels.map { it.first }), "Describe this diagram and its labelled parts.", bmp, { jpeg(bmp) })
            }
            val reply = got?.text
            val obj = reply?.let { Agent.jsonObject(it) }?.let { runCatching { JSONObject(it) }.getOrNull() }
            if (obj != null) {
                title = obj.optString("title").ifBlank { title }; titleHi = obj.optString("title_hi").ifBlank { titleHi }
                overEn = obj.optString("overview_en").ifBlank { overEn }; overHi = obj.optString("overview_hi").ifBlank { overHi }
                val arr = obj.optJSONArray("parts")
                if (arr != null && arr.length() > 0) {
                    val merged = ArrayList<DiagramRules.Part>()
                    for (i in 0 until arr.length()) {
                        val p = arr.getJSONObject(i)
                        val label = p.optString("label").trim().ifBlank { continue }
                        // Where the label really is comes from the text reader; where the part is, from the AI.
                        val ocr = labels.firstOrNull { it.first.equals(label, true) || it.first.contains(label, true) || label.contains(it.first, true) }
                        val x = p.optDouble("x", Double.NaN).toFloat(); val y = p.optDouble("y", Double.NaN).toFloat()
                        val lx = ocr?.second ?: x; val ly = ocr?.third ?: y
                        if (lx.isNaN() || ly.isNaN()) continue
                        merged += DiagramRules.Part(label, p.optString("label_hi"), if (x.isNaN()) lx else x.coerceIn(0f, 1f), if (y.isNaN()) ly else y.coerceIn(0f, 1f),
                            lx, ly, p.optString("en"), p.optString("hi"))
                    }
                    labels.filter { l -> merged.none { it.label.contains(l.first, true) || l.first.contains(it.label, true) } }
                        .forEach { (t, x, y) -> merged += DiagramRules.Part(t, "", x, y, x, y, "", "") }
                    parts = merged
                }
                log("agent:${got?.who}: diagram read: $title", "${parts.size} parts")
            } else log("diagram", "online reading failed; labels only")
        }
        if (parts.isEmpty() && dist == null) return@withContext null
        Diagram(title, titleHi, overEn, overHi, bmp, dist, w, h, parts, fromPhoto = true)
    }

    private fun enrichPrompt(labels: List<String>) = buildString {
        appendLine("You are helping a blind student explore a school diagram (biology, science or geography) by touch.")
        if (labels.isNotEmpty()) appendLine("Labels read from the picture: " + labels.joinToString("; "))
        appendLine("Give the diagram's title, a two-sentence overview in movement and position words, and for every labelled part: its label exactly as written, where the PART ITSELF is (x and y from 0 to 1 of the picture width and height, not where the label text is), and one simple sentence on what it is or does. Hindi in Devanagari.")
        appendLine("Reply with ONE JSON object: {\"title\":\"\",\"title_hi\":\"\",\"overview_en\":\"\",\"overview_hi\":\"\",\"parts\":[{\"label\":\"\",\"label_hi\":\"\",\"x\":0.5,\"y\":0.5,\"en\":\"\",\"hi\":\"\"}]}")
    }

    /** Every drawn line, as a distance map: dark ink and the edges of coloured areas both count. */
    private fun lineDistance(bmp: Bitmap): Triple<FloatArray?, Int, Int> {
        if (!SparshApp.openCvLoaded) return Triple(null, 0, 0)
        val k = MAP_SIDE.toFloat() / maxOf(bmp.width, bmp.height)
        val w = (bmp.width * k).toInt().coerceAtLeast(1); val h = (bmp.height * k).toInt().coerceAtLeast(1)
        val small = Bitmap.createScaledBitmap(bmp.copy(Bitmap.Config.ARGB_8888, false), w, h, true)
        val rgba = Mat(); val gray = Mat(); val ink = Mat(); val edges = Mat(); val free = Mat(); val dist = Mat()
        try {
            Utils.bitmapToMat(small, rgba)
            Imgproc.cvtColor(rgba, gray, Imgproc.COLOR_RGBA2GRAY)
            Imgproc.GaussianBlur(gray, gray, Size(3.0, 3.0), 0.0)
            Imgproc.adaptiveThreshold(gray, ink, 255.0, Imgproc.ADAPTIVE_THRESH_GAUSSIAN_C, Imgproc.THRESH_BINARY_INV, 21, 14.0)
            Imgproc.Canny(gray, edges, 60.0, 160.0)
            Core.bitwise_or(ink, edges, ink)
            Imgproc.morphologyEx(ink, ink, Imgproc.MORPH_OPEN, Imgproc.getStructuringElement(Imgproc.MORPH_RECT, Size(2.0, 2.0)))
            Core.bitwise_not(ink, free)                      // 0 on a line, 255 elsewhere
            Imgproc.distanceTransform(free, dist, Imgproc.DIST_L2, 3)
            val out = FloatArray(w * h)
            dist.convertTo(dist, CvType.CV_32F)
            dist.get(0, 0, out)
            return Triple(out, w, h)
        } catch (e: Throwable) {
            return Triple(null, 0, 0)
        } finally { listOf(rgba, gray, ink, edges, free, dist).forEach { it.release() } }
    }

    /** Words in the picture with their centres (0 to 1), read by the bundled text reader. Short noise is dropped. */
    private suspend fun readLabels(bmp: Bitmap): List<Triple<String, Float, Float>> = suspendCancellableCoroutine { cont ->
        val client = TextRecognition.getClient(TextRecognizerOptions.DEFAULT_OPTIONS)
        client.process(InputImage.fromBitmap(bmp, 0))
            .addOnSuccessListener { r ->
                val out = r.textBlocks.flatMap { it.lines }.mapNotNull { line ->
                    val b = line.boundingBox ?: return@mapNotNull null
                    val t = line.text.trim()
                    if (t.length < 3 || t.count { it.isLetter() } < 3) null
                    else Triple(t, b.exactCenterX() / bmp.width, b.exactCenterY() / bmp.height)
                }
                if (cont.isActive) cont.resume(out)
            }
            .addOnFailureListener { if (cont.isActive) cont.resume(emptyList()) }
            .addOnCompleteListener { client.close() }
    }

    fun jpeg(bmp: Bitmap, maxSide: Int = 1280): String {
        val k = maxSide.toFloat() / maxOf(bmp.width, bmp.height)
        val b = if (k < 1f) Bitmap.createScaledBitmap(bmp, (bmp.width * k).toInt(), (bmp.height * k).toInt(), true) else bmp
        val out = ByteArrayOutputStream(); b.compress(Bitmap.CompressFormat.JPEG, 80, out)
        return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
    }
}
