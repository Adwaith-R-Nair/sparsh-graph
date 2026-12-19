package app.sparsh.graph.core.ai

import app.sparsh.graph.core.qa.Intent
import java.util.Locale

/**
 * The offline way to understand a spoken question: fixed words in Hindi (Devanagari and Roman) and English.
 * Always available, needs no network, and never makes up an answer: it only picks one of the app's actions.
 * Rules are tried in order, most specific first, so "how many peaks" is not taken for "where is the peak".
 */
object PhraseRouter {

    private class Rule(val command: Command, val all: List<List<String>>)

    /** A rule matches when, for every group, the text holds at least one of the group's words. */
    private fun rule(command: Command, vararg groups: List<String>) = Rule(command, groups.toList())
    private fun ask(i: Intent, vararg groups: List<String>) = rule(Command.Ask(i), *groups)
    private fun words(vararg w: String) = w.toList()

    private val rules = listOf(
        ask(Intent.STOP, words("stop", "quiet", "shut up", "ruko", "ruk jao", "रुको", "रुकिए", "रुक जाओ", "बंद करो", "चुप")),
        ask(Intent.HOW_MANY_PEAKS,
            words("how many", "count", "kitne", "kitni", "कितने", "कितनी", "गिनो", "गिनती"),
            words("peak", "top", "bump", "hill", "shikhar", "शिखर", "चोटी", "choti", "उभार")),
        rule(Command.GuideMe,
            words("guide", "take me", "lead me", "start of", "beginning", "shuru", "शुरू", "शुरुआत", "रास्ता", "raasta", "rasta", "le chalo", "ले चलो")),
        ask(Intent.WHERE_AM_I, words("where am i", "where is my finger", "main kahan", "mai kahan", "मैं कहाँ", "मैं कहां", "मेरी उँगली कहाँ", "उंगली कहां")),
        ask(Intent.WHERE_CROSS_X, words("cross", "x axis", "x-axis", "zero", "शून्य", "काटती", "काटता", "कटाव", "अक्ष", "katti", "kaat")),
        ask(Intent.WHERE_PEAK, words("highest", "maximum", "peak", "top", "tallest", "sabse uncha", "sabse ooncha", "सबसे ऊँचा", "सबसे ऊंचा", "ऊँचा", "ऊंचा", "उच्चतम", "अधिकतम", "शिखर", "चोटी")),
        ask(Intent.WHERE_TROUGH, words("lowest", "minimum", "bottom", "deepest", "sabse neecha", "sabse nicha", "सबसे नीचा", "सबसे नीचे", "नीचा", "न्यूनतम", "निम्नतम")),
        ask(Intent.SLOPE_HERE, words("slope", "rising", "falling", "going up", "going down", "increasing", "decreasing", "badh", "ghat", "ढलान", "बढ़", "बढ", "घट", "ऊपर जा", "नीचे जा", "चढ़", "उतर")),
        ask(Intent.VALUE_HERE, words("value", "number here", "how much", "kitna", "मान", "कितना", "संख्या")),
        ask(Intent.PLAY_SWEEP, words("play", "sound", "listen", "hear the", "sunao", "suna", "सुनाओ", "सुनाइए", "सुनना", "ध्वनि", "आवाज़", "आवाज")),
        ask(Intent.DRAW_BACK, words("draw", "my turn", "meri baari", "मेरी बारी", "बनाऊँ", "बनाना", "बनाओ", "चित्र")),
        ask(Intent.DESCRIBE, words("describe", "what is this", "what does", "tell me", "explain", "shape", "graph", "batao", "samjhao", "वर्णन", "बताओ", "बताइए", "समझाओ", "समझाइए", "क्या है", "ग्राफ़", "ग्राफ")),
    )

    /** The action for a spoken question, or null when none of the fixed words is in it. */
    fun route(heard: String): Command? {
        val t = " " + heard.lowercase(Locale.ROOT).replace(Regex("[?!.,।]"), " ").replace(Regex("\\s+"), " ").trim() + " "
        if (t.isBlank()) return null
        return rules.firstOrNull { r -> r.all.all { group -> group.any { w -> t.contains(w) } } }?.command
    }
}
