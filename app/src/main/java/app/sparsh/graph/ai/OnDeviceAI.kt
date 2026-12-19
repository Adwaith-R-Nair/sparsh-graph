package app.sparsh.graph.ai

import android.graphics.Bitmap
import com.google.mlkit.genai.common.FeatureStatus
import com.google.mlkit.genai.prompt.Generation
import com.google.mlkit.genai.prompt.GenerativeModel
import com.google.mlkit.genai.prompt.ImagePart
import com.google.mlkit.genai.prompt.SystemInstruction
import com.google.mlkit.genai.prompt.TextPart
import com.google.mlkit.genai.prompt.generateContentRequest
import com.google.mlkit.vision.common.InputImage
import com.google.mlkit.vision.label.ImageLabeling
import com.google.mlkit.vision.label.defaults.ImageLabelerOptions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.resume

/**
 * The AI that runs on the phone itself.
 *
 * - Gemini Nano (through ML Kit GenAI and Android's AICore): a multimodal language model on the phone's NPU. Used
 *   first wherever the phone has it (recent flagships such as the iQOO 16); nothing leaves the phone.
 * - ML Kit image labelling: a small vision model bundled in the APK. Works on every phone, offline, in tens of
 *   milliseconds; tells Lens what is in a photo when there are no words to read.
 *
 * Every call runs off the main thread with a time limit, and every failure returns null so the caller falls back
 * (to the cloud when allowed, otherwise to the app's own rules). Nothing here can hang the app.
 */
object OnDeviceAI {

    enum class Nano { CHECKING, READY, DOWNLOADABLE, DOWNLOADING, UNAVAILABLE }

    private val _nano = MutableStateFlow(Nano.CHECKING)
    val nano: StateFlow<Nano> = _nano
    @Volatile var nanoModelName: String = ""; private set
    private var model: GenerativeModel? = null

    /** Asks AICore whether Gemini Nano is on this phone. Safe to call at start-up; never throws. */
    suspend fun refresh() = withContext(Dispatchers.IO) {
        _nano.value = try {
            val m = model ?: Generation.getClient().also { model = it }
            when (withTimeoutOrNull(5000) { m.checkStatus() }) {
                FeatureStatus.AVAILABLE -> { nanoModelName = runCatching { m.getBaseModelName() }.getOrDefault("Gemini Nano"); Nano.READY }
                FeatureStatus.DOWNLOADABLE -> Nano.DOWNLOADABLE
                FeatureStatus.DOWNLOADING -> Nano.DOWNLOADING
                else -> Nano.UNAVAILABLE
            }
        } catch (e: Throwable) { Nano.UNAVAILABLE }
    }

    /** Starts the one-time download of Gemini Nano where the phone offers it. */
    suspend fun download() = withContext(Dispatchers.IO) {
        val m = model ?: return@withContext
        try { _nano.value = Nano.DOWNLOADING; m.download().collect { } ; refresh() } catch (e: Throwable) { refresh() }
    }

    val nanoReady: Boolean get() = _nano.value == Nano.READY

    /**
     * One answer from Gemini Nano, or null when it is not on this phone, fails, or takes longer than [timeoutMs].
     * [image], when given, is looked at together with the text.
     */
    suspend fun ask(system: String, user: String, image: Bitmap? = null, timeoutMs: Long = 12_000): String? {
        if (!nanoReady) return null
        val m = model ?: return null
        return withContext(Dispatchers.IO) {
            withTimeoutOrNull(timeoutMs) {
                runCatching {
                    val req = if (image != null) generateContentRequest(SystemInstruction(system), ImagePart(scaled(image)), TextPart(user)) { temperature = 0.2f; maxOutputTokens = 400 }
                              else generateContentRequest(SystemInstruction(system), TextPart(user)) { temperature = 0.2f; maxOutputTokens = 400 }
                    m.generateContent(req).candidates.firstOrNull()?.text
                }.getOrNull()
            }
        }
    }

    /** What the bundled vision model sees in a photo: labels with confidence 0 to 1, best first. Offline, fast. */
    suspend fun labels(bmp: Bitmap, minConfidence: Float = 0.6f): List<Pair<String, Float>> = withTimeoutOrNull(4000) {
        suspendCancellableCoroutine { cont ->
            val labeler = ImageLabeling.getClient(ImageLabelerOptions.Builder().setConfidenceThreshold(minConfidence).build())
            labeler.process(InputImage.fromBitmap(scaled(bmp), 0))
                .addOnSuccessListener { ls -> if (cont.isActive) cont.resume(ls.sortedByDescending { it.confidence }.map { it.text to it.confidence }) }
                .addOnFailureListener { if (cont.isActive) cont.resume(emptyList()) }
                .addOnCompleteListener { labeler.close() }
        }
    } ?: emptyList()

    /** On-device models want small pictures; this keeps memory and time low. */
    private fun scaled(b: Bitmap, side: Int = 768): Bitmap {
        val k = side.toFloat() / maxOf(b.width, b.height)
        return if (k >= 1f) b else Bitmap.createScaledBitmap(b, (b.width * k).toInt().coerceAtLeast(1), (b.height * k).toInt().coerceAtLeast(1), true)
    }

    /** One line for Diagnostics and the step log. */
    /** The same, in words for the user rather than a developer. */
    fun plainSummary(hindi: Boolean): String = when (_nano.value) {
        Nano.READY -> if (hindi) "यह फ़ोन बिना इंटरनेट के सवालों के जवाब दे सकता है। पढ़ना और चीज़ें पहचानना भी इसी फ़ोन पर होता है।"
                      else "This phone can answer questions without the internet. Reading text and recognising objects also happen on the phone."
        Nano.DOWNLOADABLE, Nano.DOWNLOADING -> if (hindi) "इस फ़ोन पर बिना इंटरनेट वाला AI डाउनलोड हो सकता है। पढ़ना और चीज़ें पहचानना पहले से इसी फ़ोन पर होता है।"
                      else "An offline AI can be downloaded for this phone. Reading text and recognising objects already happen on the phone."
        else -> if (hindi) "पढ़ना, चीज़ें पहचानना और ग्राफ़ इसी फ़ोन पर बिना इंटरनेट चलते हैं। सवालों के जवाब के लिए ऑनलाइन AI चाहिए।"
                else "Reading text, recognising objects and graphs work on this phone with no internet. Answering questions needs the online AI."
    }

    fun summary(): String = when (_nano.value) {
        Nano.READY -> "On-device LLM: $nanoModelName (ready). On-device vision: ML Kit labelling + text, OpenCV."
        Nano.DOWNLOADABLE -> "On-device LLM: Gemini Nano can be downloaded on this phone. On-device vision: ML Kit labelling + text, OpenCV."
        Nano.DOWNLOADING -> "On-device LLM: Gemini Nano downloading. On-device vision: ML Kit labelling + text, OpenCV."
        Nano.UNAVAILABLE -> "On-device LLM: not supported on this phone (no AICore). On-device vision: ML Kit labelling + text, OpenCV."
        Nano.CHECKING -> "On-device LLM: checking."
    }
}
