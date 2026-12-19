package app.sparsh.graph.core.qa

import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.log10

/** A phrase in Hindi and English. */
data class Said(val hi: String, val en: String)

/**
 * Every fixed phrase the app speaks or shows.
 * The Hindi was written by the team and has NOT yet been checked by a native Hindi speaker.
 */
object Phrases {
    /** A short guidance word, with an arrow glyph for the screen. */
    data class Word(val hi: String, val en: String, val arrow: String)

    /**
     * Button name for each intent. Both languages are short names of the same kind, because the name is
     * also what a blind student hears on the first tap of a button.
     */
    fun label(intent: Intent): Said = when (intent) {
        Intent.WHERE_PEAK -> Said("सबसे ऊँचा बिंदु", "Highest point")
        Intent.WHERE_TROUGH -> Said("सबसे नीचा बिंदु", "Lowest point")
        Intent.WHERE_CROSS_X -> Said("x अक्ष पर कटाव", "Crosses x axis")
        Intent.HOW_MANY_PEAKS -> Said("कितने शिखर", "How many peaks")
        Intent.DESCRIBE -> Said("ग्राफ़ का वर्णन", "Describe graph")
        Intent.SLOPE_HERE -> Said("ऊपर या नीचे", "Up or down")
        Intent.VALUE_HERE -> Said("उँगली पर मान", "Value at finger")
        Intent.WHERE_AM_I -> Said("मैं कहाँ हूँ", "Where am I")
        Intent.PLAY_SWEEP -> Said("ध्वनि सुनिए", "Play sound")
        Intent.GUIDE_PEAK -> Said("शिखर किस ओर", "Way to the peak")
        Intent.STOP -> Said("रुकिए", "Stop")
        Intent.DRAW_BACK -> Said("अब मेरी बारी", "My turn to draw")
    }

    val guideMe = Said("रास्ता बताइए", "Guide me")
    val more = Said("और प्रश्न", "More questions")
    val firstPage = Said("पहले प्रश्न", "First questions")
    val stopDrawing = Said("चित्र बनाना बंद", "Stop drawing")
    val teacher = Said("शिक्षक", "Teacher")
    val guideStart = Said("उँगली को रेखा के बाएँ सिरे तक ले चलिए।", "Move your finger to the left end of the line.")
    /** Added to the opening hint when TalkBack is off: how the buttons work without sight. */
    val buttonsHint = Said(
        "बटन दाईं ओर हैं। ऊपर: रुकिए और रास्ता बताइए। बीच में: सवाल पूछिए। नीचे: वर्णन और और प्रश्न। एक बार छूने पर नाम सुनाई देगा, दोबारा छूने पर काम होगा।",
        "Buttons are on the right. Top: Stop, and Guide me. Middle: Ask a question. Bottom: Describe, and More questions. Tap once to hear a button, tap again to use it.")
    /** The same, for the phone held upright, where the buttons are below the graph. Matches the real layout. */
    val buttonsHintBelow = Said(
        "बटन ग्राफ़ के नीचे हैं। पहली पंक्ति: बाएँ रुकिए, बीच में सवाल पूछिए, दाएँ रास्ता बताइए। दूसरी पंक्ति: बाएँ वर्णन, दाएँ और प्रश्न। एक बार छूने पर नाम सुनाई देगा, दोबारा छूने पर काम होगा।",
        "Buttons are below the graph. First row: Stop on the left, Ask a question in the middle, Guide me on the right. Second row: Describe on the left, More questions on the right. Tap once to hear a button, tap again to use it.")
    /** Added to the opening hint when TalkBack is on: a fast swipe is taken as a TalkBack gesture. */
    val slowHint = Said("धीरे चलाइए। तेज़ झटके से ग्राफ़ छूट जाता है।", "Move slowly. A fast swipe leaves the graph.")

    val refusal = Said(
        "शिक्षक ने इस ग्राफ़ की संख्याएँ अभी नहीं जाँची हैं। स्थान अंदाज़े से बताए जाएँगे।",
        "A teacher has not checked the numbers on this graph yet. Positions will be given approximately.")
    val confirmed = Said("शिक्षक ने संख्याएँ जाँच ली हैं।", "A teacher has checked the numbers.")
    val notHeard = Said("बात साफ़ नहीं सुनाई दी। कृपया दोबारा बोलें।", "That was not clear. Please say it again.")
    val placeFinger = Said("पहले ग्राफ़ पर उँगली रखिए।", "First place a finger on the graph.")
    val noLineHere = Said("आपकी उँगली के पास रेखा नहीं है।", "There is no line at your finger.")
    val noXAxis = Said("इस ग्राफ़ में x अक्ष नहीं मिला।", "No x axis was found on this graph.")
    val listen = Said("सुनिए।", "Listen.")
    val yourTurn = Said("अब आप रेखा खींचिए। एक बार में, बाएँ से दाएँ।", "Now you draw the line. One stroke, left to right.")
    val stopped = Said("", "")
    val backAgain = Said("बाहर जाने के लिए एक बार और पीछे जाइए।", "Go back once more to leave.")
    val traceHint = Said(
        "ग्राफ़ तैयार है। एक उँगली धीरे धीरे चलाइए।",
        "The graph is ready. Slide one finger slowly.")

    private val acrossHi = arrayOf(
        "बाएँ किनारे पर", "बाएँ किनारे के पास", "बाएँ से लगभग एक चौथाई दूरी पर",
        "बाएँ से लगभग एक तिहाई दूरी पर", "लगभग बीच में", "बाएँ से लगभग दो तिहाई दूरी पर",
        "बाएँ से लगभग तीन चौथाई दूरी पर", "दाएँ किनारे के पास", "दाएँ किनारे पर")
    private val acrossEn = arrayOf(
        "at the left edge", "near the left edge", "about a quarter of the way across",
        "about a third of the way across", "about halfway across", "about two thirds of the way across",
        "about three quarters of the way across", "near the right edge", "at the right edge")
    private val upHi = arrayOf(
        "सबसे नीचे", "निचले किनारे के पास", "नीचे से लगभग एक चौथाई ऊँचाई पर",
        "नीचे से लगभग एक तिहाई ऊँचाई पर", "ऊँचाई के लगभग बीच में", "नीचे से लगभग दो तिहाई ऊँचाई पर",
        "नीचे से लगभग तीन चौथाई ऊँचाई पर", "ऊपरी किनारे के पास", "सबसे ऊपर")
    private val upEn = arrayOf(
        "at the bottom", "near the bottom", "about a quarter of the way up",
        "about a third of the way up", "about halfway up", "about two thirds of the way up",
        "about three quarters of the way up", "near the top", "at the top")

    /** Index 0..8 of the everyday-fraction band for a normalised position. */
    fun bandIndex(v: Float): Int = when {
        v < 0.06f -> 0
        v < 0.15f -> 1
        v < 0.29f -> 2
        v < 0.42f -> 3
        v < 0.58f -> 4
        v < 0.71f -> 5
        v < 0.85f -> 6
        v < 0.94f -> 7
        else -> 8
    }

    fun across(xN: Float): Said = bandIndex(xN).let { Said(acrossHi[it], acrossEn[it]) }
    fun up(yN: Float): Said = bandIndex(yN).let { Said(upHi[it], upEn[it]) }

    private val countHi = arrayOf("शून्य", "एक", "दो", "तीन", "चार", "पाँच", "छह", "सात", "आठ", "नौ", "दस")
    private val countEn = arrayOf("zero", "one", "two", "three", "four", "five", "six", "seven", "eight", "nine", "ten")
    /** Devanagari digits and the minus sign as plain 0 to 9 and '-'. The same as the top-level [normaliseDigits]. */
    fun normaliseDigits(text: String): String = app.sparsh.graph.core.qa.normaliseDigits(text)

    /** The largest count that has its own word. */
    const val MAX_COUNT = 10

    /**
     * A count in words. Above ten it is "more than ten": a count is never spoken as digits, so a graph
     * without confirmed numbers never has a digit in any answer.
     */
    fun countHi(n: Int): String = if (n > MAX_COUNT) "दस से अधिक" else countHi[n.coerceAtLeast(0)]
    fun countEn(n: Int): String = if (n > MAX_COUNT) "more than ten" else countEn[n.coerceAtLeast(0)]

    /**
     * A number for speech, rounded to suit the size of the axis range: no decimals for a range of 20 or more,
     * one for a range of 2 or more. A smaller range gets as many decimals as it needs, see [decimalsFor].
     */
    fun number(value: Double, range: Double): String {
        var s = String.format(java.util.Locale.US, "%.${decimalsFor(range)}f", value)
        if ('.' in s) s = s.trimEnd('0').trimEnd('.')
        if (s == "-0") s = "0"
        return s
    }

    /**
     * How many decimals a spoken value needs on an axis of this range. The rule keeps between 20 and 200
     * speakable steps across the axis at every size: two decimals down to a range of 0.2, three down to
     * 0.02, four down to 0.002 and so on. Without the last branch a small range collapsed to "0".
     */
    fun decimalsFor(range: Double): Int {
        val r = abs(range)
        return when {
            r >= 20.0 -> 0
            r >= 2.0 -> 1
            r > 0.0 -> (1 + ceil(log10(2.0 / r) - 1e-9).toInt()).coerceIn(2, MAX_DECIMALS)
            else -> 2
        }
    }

    private const val MAX_DECIMALS = 12
}
