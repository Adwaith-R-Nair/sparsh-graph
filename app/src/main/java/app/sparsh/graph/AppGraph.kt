package app.sparsh.graph

import app.sparsh.graph.ai.Brains
import app.sparsh.graph.ai.OnDeviceAI
import android.content.Context
import kotlinx.coroutines.launch
import app.sparsh.graph.ai.CloudBrain
import app.sparsh.graph.core.extract.ExtractParams
import app.sparsh.graph.core.log.StepLog
import app.sparsh.graph.core.trace.TraceConfig
import app.sparsh.graph.speech.TtsSpeechOut
import app.sparsh.graph.trace.HapticOut
import app.sparsh.graph.trace.HapticRenderer
import app.sparsh.graph.trace.ToneEngine
import app.sparsh.graph.trace.ToneOut
import app.sparsh.graph.trace.TraceEngine
import app.sparsh.graph.vision.ExtractParamsLoader
import app.sparsh.graph.vision.HandCurveReader
import app.sparsh.graph.vision.SceneExtractor
import app.sparsh.graph.vision.TickProposer
import app.sparsh.graph.vision.TickReader

/** The few long-lived objects of the app, built once. No dependency injection framework. */
object AppGraph {
    val cfg = TraceConfig()
    val steps = StepLog()
    lateinit var speech: TtsSpeechOut; private set
    lateinit var tone: ToneOut; private set
    lateinit var haptic: HapticOut; private set
    lateinit var engine: TraceEngine; private set
    lateinit var extractor: SceneExtractor; private set
    lateinit var ticks: TickProposer; private set
    lateinit var params: ExtractParams; private set
    lateinit var brain: CloudBrain; private set

    /** A sentence handed in as if it had been heard, by the debug-only test receiver. Screens that listen collect it. */
    val debugHeard = kotlinx.coroutines.flow.MutableSharedFlow<String>(extraBufferCapacity = 4)

    fun init(app: Context) {
        Brains.init(app)
        steps.onAdd = { android.util.Log.i("SparshSteps", "#${it.n} ${it.source}: ${it.action}" + if (it.detail.isEmpty()) "" else " (${it.detail})") }
        speech = TtsSpeechOut(app)
        tone = ToneEngine(app, cfg)
        haptic = HapticRenderer(app, cfg)
        engine = TraceEngine(tone, haptic, cfg)
        extractor = HandCurveReader()
        ticks = TickReader()
        brain = CloudBrain(app)
        ProgressStore.init(app)
        // Whether Gemini Nano is on this phone; checked once in the background, never blocking start-up.
        kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch {
            OnDeviceAI.refresh()
            steps.add(android.os.SystemClock.uptimeMillis(), "on-device", OnDeviceAI.summary())
        }
        params = try { ExtractParamsLoader.load(app) } catch (e: Exception) { ExtractParams() }
    }
}
