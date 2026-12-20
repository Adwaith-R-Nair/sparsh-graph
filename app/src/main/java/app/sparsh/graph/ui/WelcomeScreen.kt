package app.sparsh.graph.ui

import android.os.Vibrator
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.sparsh.graph.AppGraph
import app.sparsh.graph.SessionViewModel
import app.sparsh.graph.trace.HapticWords
import kotlinx.coroutines.delay

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.semantics.heading
/**
 * The first launch. One question decides the rest: who is holding the phone.
 *  1. Language: top half Hindi, bottom half English (the only moment both languages are spoken).
 *  2. Who is using it: a blind or low-vision person, or someone who can see the screen (a teacher, a parent, a judge
 *     trying the app). This sets how buttons work: tap to hear then tap to use, or one tap.
 *  3a. Blind: each vibration is felt once with its meaning, then the two touch rules, then TalkBack or Sparsh's own
 *      voice guide (an app cannot switch TalkBack on; Sparsh opens the setting and steps aside while it runs).
 *  3b. Sighted: one clear page saying what Sparsh is and what it does, with "Try it now" to feel a graph at once.
 */
@Composable
fun WelcomeScreen(vm: SessionViewModel) {
    val context = LocalContext.current
    val vib = remember { context.getSystemService(Vibrator::class.java) }
    val speech = AppGraph.speech
    var step by remember { mutableStateOf(vm.welcomeStep) }

    LaunchedEffect(step) {
        when (step) {
            0 -> { delay(600); speech.speak("स्पर्श में आपका स्वागत है। हिन्दी के लिए स्क्रीन का ऊपरी आधा भाग छूइए। For English, touch the bottom half of the screen.",
                "Welcome to Sparsh. For English, touch the bottom half of the screen. हिन्दी के लिए ऊपरी आधा भाग छूइए।") }
            1 -> speech.speak("यह फ़ोन कौन इस्तेमाल करेगा? अगर आप देख नहीं सकते या कम देखते हैं, तो ऊपरी आधा भाग छूइए। अगर आप स्क्रीन देख सकते हैं, तो निचला आधा भाग।",
                "Who will use this phone? If you are blind or have low vision, touch the top half. If you can see the screen, touch the bottom half.")
            2 -> {
                speech.speak("अब फ़ोन के कंपन सीखिए। यह है: रेखा के पास।", "Now learn the vibrations. This means: near the line.")
                delay(2600); repeat(5) { HapticWords.near(vib, 2); delay(240) }
                speech.speak("यह है: रेखा पर।", "This means: on the line."); delay(1600); repeat(10) { HapticWords.near(vib, 4); delay(60) }
                delay(400); speech.speak("यह है: मिल गया।", "This means: you found it."); delay(1500); HapticWords.arrived(vib)
                delay(900); speech.speak("और यह है: सावधान।", "And this means: careful."); delay(1500); HapticWords.warning(vib)
                delay(1600); speech.speak("आगे बढ़ने के लिए स्क्रीन पर कहीं भी छूइए।", "Touch anywhere on the screen to go on.")
            }
            3 -> speech.speak(
                "दो नियम याद रखिए। बटन: एक बार छूकर नाम सुनिए, दोबारा छूकर चलाइए। चित्र और ग्राफ़: उँगली धीरे चलाकर महसूस कीजिए, किसी भाग के बारे में जानने के लिए दो बार छूइए। हर स्क्रीन पर ऊपर बाएँ कोने में वापस है। शुरू करने के लिए कहीं भी छूइए।",
                "Two rules. Buttons: tap once to hear the name, tap again to use it. Pictures and graphs: slide one finger slowly to feel them, and double-tap to learn about a part. On every screen, Back is in the top left corner. Touch anywhere to start.")
            5 -> speech.speak("क्या आप टॉकबैक इस्तेमाल करते हैं? अगर हाँ, तो ऊपरी आधा भाग छूइए, मैं उसकी सेटिंग खोल दूँगा। अगर नहीं, तो निचला आधा भाग छूइए: स्पर्श खुद हर बटन पढ़कर सुनाएगा।",
                "Do you use TalkBack? If yes, touch the top half and I will open its setting. If not, touch the bottom half: Sparsh will read every button to you itself.")
            4 -> speech.speak(
                "स्पर्श नेत्रहीन और कम देखने वाले विद्यार्थियों को ग्राफ़ और चित्र कंपन और आवाज़ से महसूस करने देता है, और आसपास की दुनिया सुनाता है। शुरू करने के लिए, अभी आज़माइए दबाइए।",
                "Sparsh lets blind and low-vision students feel graphs and diagrams through vibration and sound, and hear the world around them. To begin, press Try it now.")
        }
    }

    @Composable
    fun big(text: String, tag: String, modifier: Modifier, small: String? = null, onClick: () -> Unit) {
        val shape = RoundedCornerShape(24.dp)
        Box(
            modifier.clip(shape).border(3.dp, Line, shape).background(Ink)
                .clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = listOfNotNull(text, small).joinToString(". ") }.testTag(tag),
            contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.padding(24.dp).clearAndSetSemantics { }) {
                Text(text, fontSize = 30.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold, color = Chalk, textAlign = TextAlign.Center)
                if (small != null) Text(small, fontSize = 17.sp, lineHeight = 23.sp, color = Dust, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 10.dp))
            }
        }
    }

    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        when (step) {
            0 -> {
                Text("Sparsh · स्पर्श", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Chalk, modifier = Modifier.clearAndSetSemantics { })
                Text("Feel graphs and diagrams by touch · ग्राफ़ और चित्र छूकर समझिए", fontSize = 15.sp, color = Dust, modifier = Modifier.clearAndSetSemantics { })
                big("हिन्दी", "welcome_hindi", Modifier.fillMaxWidth().weight(1f)) { speech.preferEnglish = false; step = 1 }
                big("English", "welcome_english", Modifier.fillMaxWidth().weight(1f)) { speech.preferEnglish = true; step = 1 }
            }
            1 -> {
                Text(L("Who will use this phone?", "यह फ़ोन कौन इस्तेमाल करेगा?"), fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Chalk, modifier = Modifier.clearAndSetSemantics { })
                big(L("I am blind or have low vision", "मैं देख नहीं सकता या कम देखता हूँ"), "welcome_blind", Modifier.fillMaxWidth().weight(1f),
                    L("Buttons speak their name first. Tap again to use.", "बटन पहले नाम बताते हैं, दोबारा छूकर चलाइए।")) {
                    speech.stop(); vm.setTapToHear(true); step = 2
                }
                big(L("I can see the screen", "मैं स्क्रीन देख सकता हूँ"), "welcome_sighted", Modifier.fillMaxWidth().weight(1f),
                    L("A teacher, a parent, or trying the app. One tap acts.", "शिक्षक, अभिभावक या ऐप आज़माने वाले। एक बार छूने पर काम होता है।")) {
                    speech.stop(); vm.setTapToHear(false); step = 4
                }
            }
            2 -> big(L("Learn the vibrations.\nTouch anywhere to go on.", "कंपन सीखिए।\nआगे बढ़ने के लिए कहीं भी छूइए।"), "welcome_next", Modifier.fillMaxWidth().weight(1f)) { speech.stop(); step = 3 }
            3 -> big(L("Buttons: tap to hear, tap again to use.\nPictures: slide to feel, double-tap to learn.\nTouch anywhere to start.",
                "बटन: छूकर सुनिए, दोबारा छूकर चलाइए।\nचित्र: उँगली चलाकर महसूस कीजिए।\nशुरू करने के लिए छूइए।"), "welcome_start", Modifier.fillMaxWidth().weight(1f)) {
                speech.stop()
                // Already running TalkBack: nothing to ask.
                if (speech.screenReaderOn) vm.finishWelcome() else step = 5
            }
            5 -> {
                big(L("Yes, I use TalkBack", "हाँ, मैं टॉकबैक इस्तेमाल करता हूँ"), "welcome_talkback", Modifier.fillMaxWidth().weight(1f),
                    L("Opens the TalkBack setting. Sparsh works with it.", "टॉकबैक की सेटिंग खुलेगी। स्पर्श उसके साथ काम करता है।")) {
                    speech.speak("टॉकबैक ढूँढिए और चालू कीजिए, फिर स्पर्श पर वापस आइए।", "Find TalkBack, switch it on, then come back to Sparsh.")
                    vm.finishWelcome()
                    runCatching { context.startActivity(android.content.Intent(android.provider.Settings.ACTION_ACCESSIBILITY_SETTINGS).addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)) }
                }
                big(L("No, Sparsh will talk to me", "नहीं, स्पर्श मुझसे बात करेगा"), "welcome_voice_guide", Modifier.fillMaxWidth().weight(1f),
                    L("Tap any button once to hear it, again to use it.", "किसी बटन को एक बार छूकर सुनिए, दोबारा छूकर चलाइए।")) {
                    speech.stop(); vm.finishWelcome()
                }
            }
            else -> Intro(
                onTry = { speech.stop(); vm.finishWelcome(); vm.learnToTrace() },
                onHome = { speech.stop(); vm.finishWelcome() })
        }
    }
}

/** What Sparsh is, for someone seeing it for the first time: one page, four things it does, and a way to try it. */
@Composable
private fun Intro(onTry: () -> Unit, onHome: () -> Unit) {
    Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 8.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Text("Sparsh", fontSize = 40.sp, fontWeight = FontWeight.Bold, color = Chalk, modifier = Modifier.semantics { heading() })
        Text(L("Sparsh lets blind and low-vision students feel graphs and diagrams through vibration and sound, and hear the world around them.",
            "स्पर्श नेत्रहीन और कम देखने वाले विद्यार्थियों को ग्राफ़ और चित्र कंपन और आवाज़ से महसूस करने देता है, और आसपास की दुनिया सुनाता है।"),
            fontSize = 20.sp, lineHeight = 28.sp, color = Chalk, modifier = Modifier.widthIn(max = 640.dp))
        TwoLineButton("Try it now: feel a graph", "अभी आज़माइए: ग्राफ़ महसूस कीजिए", Modifier.fillMaxWidth().height(84.dp), strong = true, tag = "welcome_try", glyph = GlyphKind.PLAY) { onTry() }
        listOf(
            Triple(GlyphKind.CAMERA, L("Photograph a graph", "ग्राफ़ की फ़ोटो लीजिए"), L("Slide a finger on it: the phone vibrates on the line and the tone rises with it.", "उँगली चलाइए: रेखा पर फ़ोन काँपता है, और रेखा ऊपर जाने पर आवाज़ ऊँची होती है।")),
            Triple(GlyphKind.DIAGRAM, L("Feel a diagram", "चित्र महसूस कीजिए"), L("Every part of a biology diagram is named under your finger.", "बायोलॉजी के चित्र का हर भाग उँगली के नीचे बोला जाता है।")),
            Triple(GlyphKind.DESCRIBE, L("Describe around me", "आसपास बताइए"), L("Point the camera and hear what is in front, or ask it to find your charger.", "कैमरा घुमाइए और सुनिए सामने क्या है, या चार्जर ढूँढवाइए।")),
            Triple(GlyphKind.EYE, L("Read a page", "पन्ना पढ़िए"), L("Worksheets, notices and medicine strips are read aloud. Expiry dates are checked.", "वर्कशीट, नोटिस और दवा के पत्ते पढ़कर सुनाए जाते हैं।")),
        ).forEach { (g, t, d) ->
            Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.Top, modifier = Modifier.semantics(mergeDescendants = true) { }) {
                Glyph(g, Chalk, 30.dp)
                Column {
                    Text(t, fontSize = 19.sp, fontWeight = FontWeight.Bold, color = Chalk)
                    Text(d, fontSize = 16.sp, lineHeight = 22.sp, color = Dust)
                }
            }
        }
        Text(L("Try it like a student who cannot see: close your eyes and slide one finger slowly across the graph.",
            "किसी नेत्रहीन विद्यार्थी की तरह आज़माइए: आँखें बंद कीजिए और ग्राफ़ पर धीरे से उँगली चलाइए।"),
            fontSize = 16.sp, lineHeight = 22.sp, color = Sun)
        Spacer(Modifier.height(4.dp))
        TwoLineButton("Go to the home screen", "होम स्क्रीन पर जाइए", Modifier.fillMaxWidth().height(68.dp), tag = "welcome_home") { onHome() }
    }
}
