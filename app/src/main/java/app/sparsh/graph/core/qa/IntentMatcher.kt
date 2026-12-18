package app.sparsh.graph.core.qa

/** Maps recognised Hindi text to an intent by keyword. Most specific keyword first. */
object IntentMatcher {
    private val rules: List<Pair<List<String>, Intent>> = listOf(
        listOf("ले चलो", "किस ओर") to Intent.GUIDE_PEAK,
        listOf("कितने") to Intent.HOW_MANY_PEAKS,
        listOf("काट", "कटाव") to Intent.WHERE_CROSS_X,
        listOf("मान") to Intent.VALUE_HERE,
        listOf("मैं") to Intent.WHERE_AM_I,
        listOf("जा रही", "ऊपर या") to Intent.SLOPE_HERE,
        listOf("दोबारा", "सुनाओ", "ध्वनि", "सुनिए") to Intent.PLAY_SWEEP,
        listOf("बताओ", "वर्णन") to Intent.DESCRIBE,
        listOf("नीचा", "निचला") to Intent.WHERE_TROUGH,
        listOf("ऊँचा", "ऊंचा") to Intent.WHERE_PEAK,
        listOf("रुको", "रुकिए") to Intent.STOP,
        listOf("बारी") to Intent.DRAW_BACK)

    /** Chandrabindu becomes anusvara and the nukta is dropped, so spelling variants match. */
    fun normalise(s: String): String = s.replace('\u0901', '\u0902').replace("\u093C", "").trim()

    fun match(recognised: String): Intent? {
        val text = normalise(recognised)
        if (text.isEmpty() || text == "[unk]") return null
        for ((keys, intent) in rules) {
            if (keys.any { normalise(it) in text }) return intent
        }
        return null
    }
}
