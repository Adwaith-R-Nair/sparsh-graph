package app.sparsh.graph.core.ai

import java.util.Locale
import kotlin.math.hypot

/**
 * Diagram mode's rules, free of Android so they are unit tested: which part a finger is on, how strongly to
 * vibrate near a line, and which part a spoken question names.
 */
object DiagramRules {

    /** One labelled part. x, y: where the part itself is; lx, ly: where its label is. All 0 to 1 of the picture. */
    data class Part(
        val label: String, val labelHi: String, val x: Float, val y: Float, val lx: Float, val ly: Float,
        val en: String, val hi: String)

    /**
     * The part under the finger: the nearest part or label within [radiusPx], or null.
     * [toPx] turns a 0-to-1 position into the same pixels as the finger.
     */
    fun partAt(parts: List<Part>, fx: Float, fy: Float, radiusPx: Float, toPx: (Float, Float) -> Pair<Float, Float>): Int? {
        var best = -1
        var bestD = radiusPx
        parts.forEachIndexed { i, p ->
            for ((x, y) in listOf(p.x to p.y, p.lx to p.ly)) {
                val (px, py) = toPx(x, y)
                val d = hypot(fx - px, fy - py)
                if (d <= bestD) { bestD = d; best = i }
            }
        }
        return if (best >= 0) best else null
    }

    /** Vibration band from the distance to the nearest drawn line, in millimetres: 4 on the line, 0 far from it. */
    fun lineBand(mm: Float): Int = when {
        mm <= 1.2f -> 4
        mm <= 3f -> 3
        mm <= 6f -> 2
        mm <= 10f -> 1
        else -> 0
    }

    /** The part a question names, in English or Hindi, or null. Longer names win, so "left atrium" beats "atrium". */
    fun partNamed(parts: List<Part>, heard: String): Int? {
        val t = heard.lowercase(Locale.ROOT)
        return parts.withIndex()
            .filter { (_, p) -> t.contains(p.label.lowercase(Locale.ROOT)) || (p.labelHi.isNotBlank() && t.contains(p.labelHi)) }
            .maxByOrNull { (_, p) -> p.label.length }?.index
    }

    /** True when a question asks where something is, so the answer is to guide the finger there. */
    fun asksWhere(heard: String): Boolean {
        val t = heard.lowercase(Locale.ROOT)
        return listOf("where", "find", "take me", "guide", "show me", "कहाँ", "कहां", "ढूँढ", "ढूंढ", "ले चलो", "दिखाओ").any { t.contains(it) }
    }

    /** The prompt for a question about a diagram; the AI must answer from the picture and these parts only. */
    fun askPrompt(title: String, parts: List<Part>): String = buildString {
        appendLine("You are Sparsh, helping a blind or low-vision student explore a diagram by touch: \"$title\".")
        appendLine("The labelled parts are: " + parts.joinToString("; ") { it.label })
        appendLine("If the student wants to find a part, choose GUIDE and name the part exactly as listed. Otherwise ANSWER in at most three short sentences, like a patient biology teacher, using the picture and general school knowledge. Hindi in Devanagari, simple; English plain.")
        appendLine("Reply with ONE JSON object: {\"action\": \"GUIDE|ANSWER\", \"part\": \"<label or empty>\", \"hi\": \"...\", \"en\": \"...\"}")
    }
}
