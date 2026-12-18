package app.sparsh.graph.core.qa

import kotlin.math.abs

/** A phrase in Hindi and English. */
data class Said(val hi: String, val en: String)

/**
 * Every fixed phrase the app speaks or shows.
 * The Hindi was written by the team and has NOT yet been checked by a native Hindi speaker.
 */
object Phrases {
    /** A short guidance word, with an arrow glyph for the screen. */
    data class Word(val hi: String, val en: String, val arrow: String)

    /** Button label for each intent: Hindi phrase and a short English label. */
    fun label(intent: Intent): Said = when (intent) {
        Intent.WHERE_PEAK -> Said("सबसे ऊँचा बिंदु कहाँ है", "Highest point")
        Intent.WHERE_TROUGH -> Said("सबसे नीचा बिंदु कहाँ है", "Lowest point")
        Intent.WHERE_CROSS_X -> Said("ग्राफ़ कहाँ काटता है", "Where it crosses")
        Intent.HOW_MANY_PEAKS -> Said("कितने शिखर हैं", "How many peaks")
        Intent.DESCRIBE -> Said("ग्राफ़ बताओ", "Describe graph")
        Intent.SLOPE_HERE -> Said("रेखा ऊपर जा रही है या नीचे", "Up or down here")
        Intent.VALUE_HERE -> Said("यहाँ मान क्या है", "Value here")
        Intent.WHERE_AM_I -> Said("मैं कहाँ हूँ", "Where am I")
        Intent.PLAY_SWEEP -> Said("दोबारा सुनाओ", "Play sound")
        Intent.GUIDE_PEAK -> Said("सबसे ऊँचे बिंदु तक ले चलो", "Guide to peak")
        Intent.STOP -> Said("रुको", "Stop")
        Intent.DRAW_BACK -> Said("अब मेरी बारी", "My turn to draw")
    }

    val refusal = Said(
        "इस ग्राफ़ की संख्याएँ पढ़ी नहीं जा सकीं। स्थान अंदाज़े से बताए जाएँगे।",
        "The numbers on this graph could not be read. Positions will be given approximately.")
    val confirmed = Said("संख्याएँ जाँच ली गई हैं।", "The numbers have been checked.")
    val notHeard = Said("बात साफ़ नहीं सुनाई दी। कृपया दोबारा बोलें।", "That was not clear. Please say it again.")
    val placeFinger = Said("पहले ग्राफ़ पर उँगली रखिए।", "First place a finger on the graph.")
    val noLineHere = Said("यहाँ रेखा नहीं है।", "There is no line here.")
    val noXAxis = Said("इस ग्राफ़ में x अक्ष नहीं मिला।", "No x axis was found on this graph.")
    val listen = Said("सुनिए।", "Listen.")
    val yourTurn = Said("अब आप रेखा खींचिए। एक बार में, बाएँ से दाएँ।", "Now you draw the line. One stroke, left to right.")
    val stopped = Said("", "")
    val backAgain = Said("बाहर जाने के लिए दोबारा पीछे दबाएँ।", "Press back again to leave.")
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
        "सबसे नीचे", "नीचे के पास", "नीचे से लगभग एक चौथाई ऊँचाई पर",
        "नीचे से लगभग एक तिहाई ऊँचाई पर", "ऊँचाई के लगभग बीच में", "नीचे से लगभग दो तिहाई ऊँचाई पर",
        "नीचे से लगभग तीन चौथाई ऊँचाई पर", "ऊपर के पास", "सबसे ऊपर")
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
    fun countHi(n: Int): String = if (n in countHi.indices) countHi[n] else n.toString()
    fun countEn(n: Int): String = if (n in countEn.indices) countEn[n] else n.toString()

    /** A number for speech, rounded to suit the size of the axis range. Never more than 2 decimals. */
    fun number(value: Double, range: Double): String {
        val r = abs(range)
        val decimals = when {
            r >= 20.0 -> 0
            r >= 2.0 -> 1
            else -> 2
        }
        var s = String.format(java.util.Locale.US, "%.${decimals}f", value)
        if ('.' in s) s = s.trimEnd('0').trimEnd('.')
        if (s == "-0") s = "0"
        return s
    }
}
