package app.sparsh.graph.core.ai

import java.util.Locale

/**
 * The rules of the phone assistant: an AI that reads what is on the screen and takes one small step at a time
 * towards what the user asked, telling the user each step. Kept free of Android so it is unit tested.
 *
 * Safety is enforced here, not left to the AI: it may only use the actions listed, may only press items that are
 * on the screen, and is refused any press that would pay, send money, enter a PIN or delete.
 */
object PhoneAgent {

    /** One thing on the screen, numbered so the AI can name it. */
    data class Item(val id: Int, val text: String, val role: String, val clickable: Boolean, val editable: Boolean)

    /** What the AI chose for the next step. */
    data class Step(val action: String, val target: Int?, val text: String, val sayHi: String, val sayEn: String)

    /** A step already taken, for the AI's memory within one request. */
    data class Done(val action: String, val detail: String)

    const val MAX_STEPS = 6
    private const val MAX_SCREEN_CHARS = 3500

    val actions = listOf("ANSWER", "CLICK", "TYPE", "SCROLL_DOWN", "SCROLL_UP", "BACK", "HOME", "OPEN_APP", "NOTIFICATIONS", "DONE")

    fun systemPrompt(): String = buildString {
        appendLine("You are Sparsh, a voice assistant that helps a blind, low-vision or elderly person in India use their Android phone.")
        appendLine("You see the current screen as a numbered list of items. You choose ONE next step. You will see the new screen after it.")
        appendLine("Actions:")
        appendLine("  ANSWER: tell the user something (what is on the screen, an answer, a warning). Ends the request.")
        appendLine("  CLICK: press item number <target>.")
        appendLine("  TYPE: put <text> into editable item <target>.")
        appendLine("  SCROLL_DOWN, SCROLL_UP: see more of the screen.")
        appendLine("  BACK, HOME: the phone's back or home.")
        appendLine("  OPEN_APP: open the app named <text>, for example YouTube, WhatsApp, Phone, Camera.")
        appendLine("  NOTIFICATIONS: open the notifications.")
        appendLine("  DONE: the request is complete. Say what was done.")
        appendLine("Rules:")
        appendLine("- Never press anything that pays, sends money, confirms a payment, enters or asks for a PIN, OTP or password, deletes, or buys. If that is the next step, ANSWER that the user must do it themselves.")
        appendLine("- If the screen shows a message asking for an OTP, PIN, KYC, money or threatening arrest, ANSWER with a clear scam warning.")
        appendLine("- Describe screens by what they are for and what matters, not by layout. Read amounts, names and times exactly as shown.")
        appendLine("- Keep each spoken line to one short sentence. Hindi in Devanagari, simple spoken Hindi; English in plain words.")
        appendLine("Reply with ONE JSON object and nothing else:")
        appendLine("{\"action\": \"...\", \"target\": \"<item number or empty>\", \"text\": \"<text for TYPE or OPEN_APP, else empty>\", \"say_hi\": \"...\", \"say_en\": \"...\"}")
    }

    fun userPrompt(goal: String, app: String, screen: List<Item>, done: List<Done>, now: String = ""): String = buildString {
        if (now.isNotBlank()) appendLine("NOW: $now")
        appendLine("THE USER ASKED: ${goal.trim()}")
        if (done.isNotEmpty()) {
            appendLine("STEPS ALREADY TAKEN:")
            done.forEachIndexed { i, d -> appendLine("${i + 1}. ${d.action} ${d.detail}") }
        }
        appendLine("CURRENT APP: $app")
        appendLine("CURRENT SCREEN:")
        append(describe(screen))
    }

    /** The screen as the AI sees it: one line per item, cut to a size the AI reads quickly. */
    fun describe(screen: List<Item>): String {
        val sb = StringBuilder()
        for (it in screen) {
            val flags = buildList { if (it.clickable) add("tap"); if (it.editable) add("type") }.joinToString(",")
            val line = "[${it.id}] ${it.role}${if (flags.isEmpty()) "" else " ($flags)"}: ${it.text.replace('\n', ' ').take(120)}\n"
            if (sb.length + line.length > MAX_SCREEN_CHARS) { sb.append("(more items below; SCROLL_DOWN to see them)\n"); break }
            sb.append(line)
        }
        if (sb.isEmpty()) sb.append("(nothing readable on this screen)\n")
        return sb.toString()
    }

    fun parse(reply: String): Step? {
        val obj = Agent.jsonObject(reply) ?: return null
        val action = Agent.field(obj, "action")?.trim()?.uppercase(Locale.ROOT) ?: return null
        val target = Agent.field(obj, "target")?.trim()?.toIntOrNull()
            ?: Regex("\"target\"\\s*:\\s*(\\d+)").find(obj)?.groupValues?.get(1)?.toIntOrNull()
        return Step(action, target, Agent.field(obj, "text")?.trim().orEmpty(),
            Agent.field(obj, "say_hi")?.trim().orEmpty(), Agent.field(obj, "say_en")?.trim().orEmpty())
    }

    sealed interface Checked {
        data class Ok(val step: Step) : Checked
        data class Refused(val why: String, val sayHi: String, val sayEn: String) : Checked
    }

    private val forbidden = listOf(
        "pay", "send money", "send ₹", "transfer", "confirm payment", "proceed to pay", "upi pin", "enter pin", "pin", "otp",
        "password", "delete", "remove account", "buy", "place order", "भुगतान", "पैसे भेजें", "पिन", "हटाएं", "खरीदें")

    private fun isForbidden(label: String): Boolean {
        val l = " " + label.lowercase(Locale.ROOT) + " "
        return forbidden.any { w -> Regex("(^|[^a-z])" + Regex.escape(w) + "([^a-z]|$)").containsMatchIn(l) }
    }

    /** The app's own checks on a step, whatever the AI said. */
    fun check(step: Step, screen: List<Item>): Checked {
        if (step.action !in actions) return Checked.Refused("unknown action ${step.action}", "यह काम मैं नहीं कर सकता।", "I can't do that.")
        if (step.sayEn.length > 400) return Checked.Refused("spoken line too long", "", "")
        when (step.action) {
            "CLICK", "TYPE" -> {
                val item = screen.firstOrNull { it.id == step.target }
                    ?: return Checked.Refused("item ${step.target} is not on the screen", "वह चीज़ स्क्रीन पर नहीं मिली।", "That item is not on the screen.")
                if (isForbidden(item.text)) return Checked.Refused(
                    "refused to press a payment, PIN or delete control: ${item.text.take(40)}",
                    "पैसे, पिन या हटाने वाला बटन मैं नहीं दबाऊँगा। यह आप ख़ुद कीजिए।",
                    "I won't press buttons that pay, enter a PIN or delete. Please do that yourself.")
                if (step.action == "TYPE" && !item.editable) return Checked.Refused("item ${item.id} cannot take text", "", "")
                if (step.action == "TYPE" && (step.text.isBlank() || step.text.length > 200)) return Checked.Refused("bad text to type", "", "")
            }
            "OPEN_APP" -> if (step.text.isBlank()) return Checked.Refused("no app named", "", "")
        }
        return Checked.Ok(step)
    }

    /** The offline answer when there is no AI: what the screen says, the first few readable lines. */
    fun readAloud(screen: List<Item>, maxItems: Int = 12): String =
        screen.map { it.text.trim() }.filter { it.length > 1 }.distinct().take(maxItems).joinToString(". ")

    /** Requests the phone can do with no AI at all. Null when the request needs the AI. */
    fun offlineAction(heard: String): String? {
        val t = heard.lowercase(Locale.ROOT)
        return when {
            listOf("back", "पीछे", "वापस").any { t.contains(it) } -> "BACK"
            listOf("home", "होम").any { t.contains(it) } -> "HOME"
            listOf("notification", "सूचना").any { t.contains(it) } -> "NOTIFICATIONS"
            listOf("scam", "fraud", "धोखा", "फ्रॉड").any { t.contains(it) } -> "SCAM_CHECK"
            listOf("screen", "स्क्रीन", "read", "पढ़").any { t.contains(it) } -> "READ"
            else -> null
        }
    }
}
