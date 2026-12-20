package app.sparsh.graph.ui

import android.os.SystemClock
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.sparsh.graph.AppGraph

/**
 * Sparsh's own screen reader, on every screen, for a blind user who does not run TalkBack: the first tap on any
 * button says its name, a second tap on the same button within [ARM_MS] uses it. The button being named gets a
 * yellow ring, so a sighted helper can follow. It steps aside when TalkBack is running (TalkBack then reads and
 * activates everything itself), and when the user chose "I can see the screen".
 */
object VoiceGuide {
    const val ARM_MS = 5_000L

    /** Set by the activity: true for a blind user with no screen reader running. */
    var isOn: () -> Boolean = { false }

    /** The button that was named and is waiting for its second tap. */
    var armed by mutableStateOf<String?>(null)
        private set
    private var armedAt = 0L

    /** A tap on the button [key] named [name]: name it, or use it if it was just named. */
    fun tap(key: String, name: String, act: () -> Unit) {
        if (!isOn()) { act(); return }
        val now = SystemClock.elapsedRealtime()
        if (armed == key && now - armedAt < ARM_MS) { armed = null; act(); return }
        armed = key; armedAt = now
        AppGraph.speech.speak(name, name)
    }

    /** Forget a waiting button (a new screen opened). */
    fun clear() { armed = null }
}

/** True inside a screen that runs its own tap-to-hear (the graph screen), so buttons there do not do it twice. */
val LocalOwnGuide = compositionLocalOf { false }

/** What each screen says as it opens, for the voice guide: Hindi, English. */
object ScreenGuide {
    private const val HOW_HI = "किसी बटन को एक बार छूकर नाम सुनिए, दोबारा छूकर चलाइए।"
    private const val HOW_EN = "Tap a button once to hear it, and again to use it."

    fun opening(screen: app.sparsh.graph.Screen, firstHome: Boolean): Pair<String, String>? = when (screen) {
        app.sparsh.graph.Screen.HOME -> if (firstHome)
            "होम। ऊपर से नीचे: ग्राफ़ या चित्र की फ़ोटो, तस्वीर खोलिए और पन्ना पढ़िए, अभ्यास और छूकर सीखिए, आसपास बताइए और कुछ ढूँढिए, फिर स्पर्श कैसे काम करता है। ऊपर दाएँ कोने में सेटिंग्स। $HOW_HI" to
            "Home. From the top: Photograph a graph or diagram. Then Open a picture, and Read a page. Then Practice, and Learn to trace. Then Describe around me, and Find something. Last, How Sparsh works. Settings is in the top right corner. $HOW_EN"
            else "होम।" to "Home."
        app.sparsh.graph.Screen.PRACTICE -> "अभ्यास। ऊपर समीकरण लिखने या बोलने की जगह है, नीचे ग्राफ़ और चित्रों की सूची। $HOW_HI" to
            "Practice. At the top, type or say an equation. Below it, a list of graphs and biology diagrams to feel. Back is in the top left corner."
        app.sparsh.graph.Screen.SETTINGS -> "सेटिंग्स। भाषा, बोलने की गति, आवाज़, और सहायक।" to "Settings. Language, speech speed, voice, voice guide, and the phone assistant. Back is in the top left corner."
        app.sparsh.graph.Screen.PROGRESS -> "प्रगति रिपोर्ट।" to "Progress report."
        app.sparsh.graph.Screen.AI_LOG -> "AI ने कैसे तय किया।" to "How the AI decided."
        app.sparsh.graph.Screen.PHONE_CHECK -> "फ़ोन जाँच।" to "Phone check."
        else -> null
    }
}

/** Sentences heard again and again, prepared in the natural voice so the voice never switches mid-use. */
object CommonCues {
    fun all(): List<Pair<String, String>> = buildList {
        app.sparsh.graph.core.aim.AimRules.Cue.entries.forEach { add(app.sparsh.graph.core.aim.AimRules.words(it)) }
        listOf(
            "बाएँ।" to "Left.", "दाएँ।" to "Right.", "ऊपर।" to "Up.", "नीचे।" to "Down.",
            "सीधे सामने। आगे बढ़िए।" to "Straight ahead. Move forward.", "बहुत पास है, हाथ बढ़ाइए।" to "It's right in front of you. Reach out.",
            "खो गया। धीरे वापस घुमाइए।" to "Lost it. Turn back slowly.", "धीरे-धीरे फ़ोन घुमाइए।" to "Turn slowly. Still looking.",
            "ग्राफ़ बंद हो गया।" to "Graph closed.", "बाहर जाने के लिए एक बार और पीछे जाइए।" to "Go back once more to leave.",
            "आवाज़ गाइड बंद।" to "Voice guide off.", "होम।" to "Home.", "रोका।" to "Paused.", "फ़ोटो ली गई।" to "Got it.",
            "वापस" to "Back", "सेटिंग्स" to "Settings",
            "ग्राफ़ या चित्र की फ़ोटो लीजिए. फिर एक उँगली से महसूस कीजिए" to "Photograph a graph or diagram. Then feel it with one finger",
            "तस्वीर खोलिए. फ़ोन में रखी फ़ोटो" to "Open a picture. A photo on this phone",
            "पन्ना पढ़िए. लिखा हुआ, लेबल, दवाएँ" to "Read a page. Text, labels, medicines",
            "अभ्यास. समीकरण, ग्राफ़, चित्र" to "Practice. Equations, graphs, diagrams",
            "छूकर सीखिए. दो मिनट का पाठ" to "Learn to trace. A two-minute lesson",
            "आसपास बताइए. सामने क्या है, सुनिए" to "Describe around me. Hear what is in front",
            "कुछ ढूँढिए. चार्जर, चाबी, चश्मा" to "Find something. Your charger, keys, glasses",
            "स्पर्श कैसे काम करता है" to "How Sparsh works",
        ).forEach { add(it) }
    }
}
