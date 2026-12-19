package app.sparsh.graph.core.ai

import app.sparsh.graph.core.qa.Intent

/** What a spoken question turns into: one of the app's own actions, or an explanation to read out. */
sealed interface Command {
    /** One of the fixed questions or commands, answered by the app's own rules. */
    data class Ask(val intent: Intent) : Command
    /** Lead the finger to the start of the line (the "Guide me" button). */
    data object GuideMe : Command
    /** Words from the AI, already checked by [Agent.check]. */
    data class Explain(val hi: String, val en: String) : Command
}

/** The actions an AI may choose, by name. These are the only names it is told about. */
object Actions {
    val byName: Map<String, Command> = buildMap {
        Intent.entries.forEach { put(it.name, Command.Ask(it)) }
        put("GUIDE_ME", Command.GuideMe)
    }

    /** A one-line description of each action, for the AI's instructions. */
    val help: List<Pair<String, String>> = listOf(
        "DESCRIBE" to "describe the whole shape of the graph",
        "WHERE_PEAK" to "say where the highest point is",
        "WHERE_TROUGH" to "say where the lowest point is",
        "WHERE_CROSS_X" to "say where the line crosses the x axis",
        "HOW_MANY_PEAKS" to "count the peaks",
        "SLOPE_HERE" to "say if the line rises or falls under the finger",
        "VALUE_HERE" to "say the value under the finger (only if numbers are confirmed)",
        "WHERE_AM_I" to "say where the finger is on the graph",
        "GUIDE_PEAK" to "guide the finger to the highest point",
        "GUIDE_ME" to "guide the finger to the start of the line",
        "PLAY_SWEEP" to "play the whole line as a sound from left to right",
        "DRAW_BACK" to "let the user draw the line from memory and get a score",
        "STOP" to "stop speaking and stop all sound",
    )
}
