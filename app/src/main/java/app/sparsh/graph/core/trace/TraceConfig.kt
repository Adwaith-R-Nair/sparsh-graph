package app.sparsh.graph.core.trace

/** Every tunable number of the trace surface in one place. Treat the arrays as read-only. */
class TraceConfig(
    val insetDp: Float = 24f,
    val radiiMm: FloatArray = floatArrayOf(2.5f, 5f, 8f, 12f),   // band 4, 3, 2, 1; outside 12 mm is band 0
    val hysteresis: Float = 1.2f,
    val landmarkRadiusMm: Float = 4f,
    val bandHoldMs: Long = 40,
    val fMinHz: Float = 220f, val octaves: Float = 2f,
    val gainBase: Float = 0.25f, val gainSpan: Float = 0.5f,
    val duckWhileSpeaking: Float = 0.15f)
