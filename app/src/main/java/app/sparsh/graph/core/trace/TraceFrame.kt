package app.sparsh.graph.core.trace

/** Reused for every event. Never allocate one per event. */
class TraceFrame {
    var band = 0; var freqHz = 440f; var gain = 0f; var pan = 0f
    var landmarkIndex = -1; var regionIndex = -1; var inGap = false
    var xN = 0f; var yN = 0f
}
