package app.sparsh.graph.core.aim

import app.sparsh.graph.core.ai.Agent

/**
 * "Find my charger": the user names a thing and sweeps the phone; each look at the camera says whether the thing is
 * in view and where, and one short word guides them to it: "Left", "Right", "Up", "Down", "Ahead". Pure Kotlin,
 * unit tested; the looking itself is done by a vision model that answers [prompt].
 */
object Finder {

    /** Where the thing is in the frame: centre 0-1 from left and from top, and how much of the width it covers. */
    data class Spot(val found: Boolean, val x: Float = 0.5f, val y: Float = 0.5f, val size: Float = 0f, val what: String = "")

    enum class Cue { NOT_YET, FOUND, LEFT, RIGHT, UP, DOWN, AHEAD, CLOSE }

    /**
     * The thing to find, from what the user said: "can you find me my charger" -> "charger", "मेरा चार्जर ढूँढो" ->
     * "चार्जर". Null when no thing was named ("can you find me a"), so the app asks again.
     */
    fun thing(heard: String): String? {
        var t = " " + heard.lowercase().replace(Regex("[?.!,।]"), " ") + " "
        val filler = listOf("can you", "could you", "please", "help me", "i want to", "i need to", "i can't find", "i cannot find",
            "find", "search for", "look for", "locate", "where is", "where's", "where are", "me", "my", "the", "a", "an", "for",
            "मेरा", "मेरी", "मेरे", "ढूँढो", "ढूंढो", "ढूँढिए", "ढूंढिए", "ढूँढ", "ढूंढ", "दो", "कहाँ", "कहां", "है", "हैं", "को", "कृपया",
            "mera", "meri", "dhundo", "dhoondo", "kahan", "hai")
        repeat(3) { for (f in filler) t = t.replace(" $f ", " ") }
        return t.trim().replace(Regex("\\s+"), " ").takeIf { it.length >= 2 }
    }

    /** What the user wants, as the AI understood their words. */
    data class Want(val action: String, val thing: String?)

    /** The instruction for understanding what the user said on the live camera screen. */
    const val INTENT_PROMPT = "A blind person is pointing a phone camera and said the words below (English, Hindi or Hinglish; " +
        "speech recognition may have cut or garbled them). Decide what they want. Reply with only JSON: " +
        "{\"action\":\"find\" or \"ask\" or \"describe\" or \"stop\",\"thing\":\"the object to find, in 1 to 3 simple English words, or null\"}. " +
        "find: they want to locate an object (\"where is my charger\", \"mera chashma dhundo\", \"is there a chair\"). " +
        "ask: a question about what the camera sees (\"what is this\", \"read the label\", \"what colour is it\"). " +
        "describe: describe the surroundings. stop: stop. If they asked to find something but named no object, use find with thing null."

    /** The AI's reply, or null when it cannot be read. */
    fun want(reply: String): Want? {
        val o = Agent.jsonObject(reply) ?: return null
        val action = Agent.field(o, "action")?.lowercase()?.trim() ?: return null
        if (action !in setOf("find", "ask", "describe", "stop")) return null
        val thing = Agent.field(o, "thing")?.trim()?.takeIf { it.isNotBlank() && it.lowercase() != "null" }
        return Want(action, thing)
    }

    fun prompt(thing: String): String =
        "Find: $thing. Look at the photo. Reply with only JSON: {\"found\":true or false,\"x\":centre from left 0 to right 1," +
            "\"y\":centre from top 0 to bottom 1,\"size\":fraction of the photo width it covers,\"what\":\"two or three words\"}. " +
            "found is true only if it is clearly visible; something only similar is not it."

    /** The model's reply, or null when it cannot be read. */
    fun parse(reply: String): Spot? {
        val o = Agent.jsonObject(reply) ?: return null
        // Numbers and true/false come without quotes; a model may also quote them.
        fun raw(k: String) = Regex("\"" + k + "\"\\s*:\\s*\"?([A-Za-z0-9.+-]+)").find(o)?.groupValues?.get(1)
        val found = raw("found")?.lowercase() == "true"
        fun num(k: String) = raw(k)?.toFloatOrNull()
        if (!found) return Spot(false)
        return Spot(true, (num("x") ?: 0.5f).coerceIn(0f, 1f), (num("y") ?: 0.5f).coerceIn(0f, 1f),
            (num("size") ?: 0f).coerceIn(0f, 1f), Agent.field(o, "what").orEmpty())
    }

    /** The word to guide with; [wasFound] is whether the thing was in view at the last look. */
    fun cue(s: Spot, wasFound: Boolean): Cue = when {
        !s.found -> Cue.NOT_YET
        !wasFound -> Cue.FOUND
        s.x < 0.35f -> Cue.LEFT
        s.x > 0.65f -> Cue.RIGHT
        s.y < 0.3f -> Cue.UP
        s.y > 0.75f -> Cue.DOWN
        s.size > 0.35f -> Cue.CLOSE
        else -> Cue.AHEAD
    }

    /** How near the aim is, 0 (not in view) to 4 (centred), for the vibration that quickens as it gets closer. */
    fun nearness(s: Spot): Int {
        if (!s.found) return 0
        val off = maxOf(kotlin.math.abs(s.x - 0.5f), kotlin.math.abs(s.y - 0.5f))
        return when { off < 0.15f -> 4; off < 0.25f -> 3; off < 0.35f -> 2; else -> 1 }
    }

    /** What to say: Hindi, English. */
    fun words(c: Cue, thing: String, where: Spot): Pair<String, String> = when (c) {
        Cue.NOT_YET -> "धीरे-धीरे फ़ोन घुमाइए।" to "Turn slowly. Still looking."
        Cue.FOUND -> "$thing मिल गया, ${side(where).first}।" to "Found the $thing, ${side(where).second}."
        Cue.LEFT -> "बाएँ।" to "Left."
        Cue.RIGHT -> "दाएँ।" to "Right."
        Cue.UP -> "ऊपर।" to "Up."
        Cue.DOWN -> "नीचे।" to "Down."
        Cue.AHEAD -> "सीधे सामने। आगे बढ़िए।" to "Straight ahead. Move forward."
        Cue.CLOSE -> "बहुत पास है, हाथ बढ़ाइए।" to "It's right in front of you. Reach out."
    }

    private fun side(s: Spot): Pair<String, String> = when {
        s.x < 0.35f -> "बाईं ओर" to "on your left"
        s.x > 0.65f -> "दाईं ओर" to "on your right"
        else -> "सामने" to "straight ahead"
    }
}
