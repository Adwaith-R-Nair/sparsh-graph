package app.sparsh.graph.ui

import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.sparsh.graph.AppGraph
import app.sparsh.graph.Screen
import app.sparsh.graph.SessionViewModel
import app.sparsh.graph.ai.OnDeviceAI
import app.sparsh.graph.assistant.SparshAssistantService
import kotlinx.coroutines.launch

/** Everything that changes how the app behaves, in one place, so the home screen only holds things to do. */
@Composable
fun SettingsScreen(vm: SessionViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val tapToHear by vm.tapToHear.collectAsStateWithLifecycle()
    val englishSpeech by AppGraph.speech.english.collectAsStateWithLifecycle()
    val hindiFound by AppGraph.speech.hindiFound.collectAsStateWithLifecycle()
    val rate by AppGraph.speech.rate.collectAsStateWithLifecycle()
    val nano by OnDeviceAI.nano.collectAsStateWithLifecycle()
    var cloudOn by remember { mutableStateOf(AppGraph.brain.allowed) }
    val prefs = remember { context.getSharedPreferences("ai", Context.MODE_PRIVATE) }
    var shieldOn by remember { mutableStateOf(prefs.getBoolean(SparshAssistantService.KEY_SHIELD, true)) }
    var guideOn by remember { mutableStateOf(prefs.getBoolean(SparshAssistantService.KEY_GUIDE, true)) }
    var assistantCloud by remember { mutableStateOf(prefs.getBoolean(SparshAssistantService.KEY_CLOUD_OK, false)) }
    var assistantOn by remember { mutableStateOf(SparshAssistantService.instance != null) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { assistantOn = SparshAssistantService.instance != null }

    @Composable
    fun choice(options: List<Pair<String, Boolean>>, tagPrefix: String, onPick: (Int) -> Unit) {
        // Two to a row, so words like "Normal" never break across lines on a narrow phone or with large text.
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            options.chunked(if (options.size > 3) 2 else options.size).forEachIndexed { r, chunk ->
                Row(Modifier.fillMaxWidth().height(64.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    chunk.forEachIndexed { j, (label, selected) ->
                        val i = r * (if (options.size > 3) 2 else options.size) + j
                        TwoLineButton(label, "", Modifier.weight(1f).fillMaxHeight(), strong = selected, tag = "${tagPrefix}_$i") { onPick(i) }
                    }
                }
            }
        }
    }
    @Composable
    fun row(title: String, tag: String, onClick: () -> Unit) {
        val shape = RoundedCornerShape(14.dp)
        Row(
            Modifier.fillMaxWidth().heightIn(min = 64.dp).clip(shape).border(1.dp, LineQuiet, shape)
                .then(if (VoiceGuide.armed == tag) Modifier.border(4.dp, Sun, shape) else Modifier)
                .clickable(role = Role.Button) { VoiceGuide.tap(tag, title, onClick) }.semantics { contentDescription = title }.testTag(tag).padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically) {
            Text(title, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = Chalk, modifier = Modifier.weight(1f).clearAndSetSemantics { })
            Glyph(GlyphKind.CHEVRON, Dust, 22.dp)
        }
    }

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            IconTile(GlyphKind.BACK, L("Back", "वापस"), tag = "settings_back") { vm.go(Screen.HOME) }
            Text(L("Settings", "सेटिंग्स"), fontSize = 28.sp, fontWeight = FontWeight.Bold, color = Chalk, modifier = Modifier.semantics { heading() })
        }
        Column(Modifier.widthIn(max = 640.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Section(L("Language", "भाषा"), L("Screen, speech and answers all use this one language.", "स्क्रीन, आवाज़ और जवाब, सब इसी एक भाषा में।"))
            choice(listOf("हिन्दी" to !englishSpeech, "English" to englishSpeech), "lang") { i ->
                AppGraph.speech.preferEnglish = i == 1
                AppGraph.speech.speak("अब सब कुछ हिन्दी में।", "Everything is now in English.")
            }
            if (!hindiFound) Text(L("No Hindi voice is installed, so speech is in English. Add one in the phone's text-to-speech settings.", "हिन्दी आवाज़ इंस्टॉल नहीं है।"),
                fontSize = 15.sp, lineHeight = 21.sp, color = Dust)

            Section(L("Speech speed", "बोलने की गति"), "")
            val speeds = listOf(0.8f, 1.0f, 1.4f, 1.8f)
            choice(listOf(L("Slow", "धीमी"), L("Normal", "सामान्य"), L("Fast", "तेज़"), L("Very fast", "बहुत तेज़")).mapIndexed { i, l -> l to (kotlin.math.abs(rate - speeds[i]) < 0.05f) }, "speed") { i ->
                AppGraph.speech.setRate(speeds[i]); AppGraph.speech.speak("यह नई गति है।", "This is the new speed.")
            }
            Section(L("Voice", "आवाज़"), L("Tap one to hear it.", "सुनने के लिए छूइए।"))
            val voice by AppGraph.speech.voice.collectAsStateWithLifecycle()
            val studio by AppGraph.speech.studio.collectAsStateWithLifecycle()
            choice((1..4).map { n -> L("Voice $n", "आवाज़ $n") to (voice == n - 1) }, "voice") { i ->
                AppGraph.speech.setVoice(i); AppGraph.speech.speak("नमस्ते, मैं आपकी स्पर्श आवाज़ हूँ।", "Hello, I'm your Sparsh voice. This is how I sound.")
            }
            SettingRow(
                title = L("Natural AI voice", "प्राकृतिक AI आवाज़"),
                detail = if (studio) L("On: a human-sounding voice when online. Short cues and offline use the phone's voice.", "चालू: इंटरनेट पर इंसान जैसी आवाज़। बिना इंटरनेट फ़ोन की आवाज़।")
                         else L("Off: the phone's own voice, always instant and offline", "बंद: फ़ोन की अपनी आवाज़, तुरंत और बिना इंटरनेट"),
                on = studio, tag = "toggle_natural_voice") {
                AppGraph.speech.setStudio(!studio); AppGraph.speech.speak("नमस्ते, मैं आपकी स्पर्श आवाज़ हूँ।", "Hello, I'm your Sparsh voice. This is how I sound.")
            }
            SettingRow(
                title = L("Voice guide: tap once to hear, again to use", "आवाज़ गाइड: एक बार छूकर सुनिए, दोबारा छूकर चलाइए"),
                detail = if (tapToHear) L("On: Sparsh reads every button aloud, for a person who cannot see. It steps aside while TalkBack runs.", "चालू: स्पर्श हर बटन पढ़कर सुनाता है। टॉकबैक चलने पर यह रुक जाता है।")
                         else L("Off: one tap acts, for someone who can see the screen", "बंद: एक बार छूने पर काम, देखने वालों के लिए"),
                on = tapToHear, tag = "toggle_tap_to_hear") { vm.setTapToHear(!tapToHear) }
            row(L("Open TalkBack settings", "टॉकबैक की सेटिंग खोलिए"), "settings_talkback") {
                runCatching { context.startActivity(android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
            }

            Section(L("AI on this phone", "इस फ़ोन पर AI"), OnDeviceAI.plainSummary(rememberHindi()))
            if (nano == OnDeviceAI.Nano.DOWNLOADABLE) row(L("Download Gemini Nano (runs offline on this phone)", "Gemini Nano डाउनलोड कीजिए"), "nano_download") {
                scope.launch { OnDeviceAI.download() }
            }
            if (AppGraph.brain.configured) SettingRow(
                title = L("Online AI when needed", "ज़रूरत पर ऑनलाइन AI"),
                detail = if (cloudOn) L("On: if this phone has no on-device model, questions go to the AI service. Graph photos stay on the phone; Lens and diagram photos are sent to be read.", "चालू")
                         else L("Off: answers come from this phone alone", "बंद: जवाब सिर्फ़ इसी फ़ोन से"),
                on = cloudOn, tag = "toggle_cloud_ai") { cloudOn = !cloudOn; AppGraph.brain.allowed = cloudOn }

            Section(L("Help in every app", "हर ऐप में मदद"), L("The phone assistant reads any screen and guides your finger.", "फ़ोन सहायक कोई भी स्क्रीन पढ़ता है और उँगली को रास्ता दिखाता है।"))
            if (!assistantOn) row(L("Turn on the phone assistant", "फ़ोन सहायक चालू कीजिए"), "home_assistant") {
                AppGraph.speech.speak(
                    "अगली स्क्रीन पर, इंस्टॉल किए गए ऐप्स खोलिए, फिर स्पर्श सहायक चुनिए, और चालू कीजिए। वापस आने पर मैं बताऊँगा।",
                    "On the next screen, open Installed apps, then choose Sparsh Assistant and switch it on. I will tell you when it is on.")
                try { context.startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) } catch (e: Exception) { }
            } else Text(L("The phone assistant is on. Press the accessibility button in any app.", "फ़ोन सहायक चालू है।"), fontSize = 16.sp, color = Sky)
            SettingRow(
                title = L("Guide my finger", "मेरी उँगली को रास्ता दिखाइए"),
                detail = if (guideOn) L("On: the assistant leads your finger to each button and you press it yourself", "चालू") else L("Off: the assistant presses buttons for you", "बंद"),
                on = guideOn, tag = "toggle_guide") { guideOn = !guideOn; prefs.edit().putBoolean(SparshAssistantService.KEY_GUIDE, guideOn).apply() }
            SettingRow(
                title = L("Let the assistant use the online AI", "सहायक को ऑनलाइन AI इस्तेमाल करने दें"),
                detail = if (assistantCloud) L("On: when you ask, the text on your screen is sent to the AI service to be understood. It may include messages.", "चालू: पूछने पर स्क्रीन का लिखा AI सेवा को भेजा जाता है।")
                         else L("Off: the assistant uses only this phone. For a student under 18, a parent or guardian should decide.", "बंद: सहायक सिर्फ़ इसी फ़ोन का इस्तेमाल करता है। 18 से कम उम्र के विद्यार्थी के लिए माता-पिता तय करें।"),
                on = assistantCloud, tag = "toggle_assistant_cloud") { assistantCloud = !assistantCloud; prefs.edit().putBoolean(SparshAssistantService.KEY_CLOUD_OK, assistantCloud).apply() }
            SettingRow(
                title = L("Scam warnings", "धोखाधड़ी की चेतावनी"),
                detail = if (shieldOn) L("On: messages that look like fraud are warned about aloud", "चालू") else L("Off", "बंद"),
                on = shieldOn, tag = "toggle_shield") { shieldOn = !shieldOn; prefs.edit().putBoolean(SparshAssistantService.KEY_SHIELD, shieldOn).apply() }

            Section(L("For teachers", "शिक्षकों के लिए"), "")
            row(L("Progress report", "प्रगति रिपोर्ट"), "settings_progress") { vm.go(Screen.PROGRESS) }
            row(L("How the AI decided", "AI ने कैसे तय किया"), "settings_ailog") { vm.go(Screen.AI_LOG) }
            row(L("Phone check", "फ़ोन की जाँच"), "settings_phonecheck") { vm.go(Screen.PHONE_CHECK) }
            row(L("Diagnostics", "जाँच"), "home_diagnostics") { vm.go(Screen.DIAGNOSTICS) }
        }
    }
}
