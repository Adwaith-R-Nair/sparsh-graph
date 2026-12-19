package app.sparsh.graph

import android.content.Context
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

    fun init(app: Context) {
        speech = TtsSpeechOut(app)
        tone = ToneEngine(app, cfg)
        haptic = HapticRenderer(app, cfg)
        engine = TraceEngine(tone, haptic, cfg)
        extractor = HandCurveReader()
        ticks = TickReader()
        params = try { ExtractParamsLoader.load(app) } catch (e: Exception) { ExtractParams() }
    }
}
