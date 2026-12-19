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

/**
 * The first launch, built for someone who cannot see it: the whole screen is two or one huge targets, every step is
 * spoken, and each vibration the app uses is felt once with its meaning. About forty seconds.
 *  1. Language: top half Hindi, bottom half English (the only moment both languages are spoken).
 *  2. The vibrations: near, on the line, found it, warning.
 *  3. The two touch rules and where things are.
 */
@Composable
fun WelcomeScreen(vm: SessionViewModel) {
    val context = LocalContext.current
    val vib = remember { context.getSystemService(Vibrator::class.java) }
    val speech = AppGraph.speech
    var step by remember { mutableStateOf(0) }

    LaunchedEffect(step) {
        when (step) {
            0 -> { delay(600); speech.speak("स्पर्श में आपका स्वागत है। हिन्दी के लिए स्क्रीन का ऊपरी आधा भाग छूइए। For English, touch the bottom half of the screen.",
                "Welcome to Sparsh. For English, touch the bottom half of the screen. हिन्दी के लिए ऊपरी आधा भाग छूइए।") }
            1 -> {
                speech.speak("अब फ़ोन के कंपन सीखिए। यह है: रेखा के पास।", "Now learn the vibrations. This means: near the line.")
                delay(2600); repeat(5) { HapticWords.near(vib, 2); delay(240) }
                speech.speak("यह है: रेखा पर।", "This means: on the line."); delay(1600); repeat(10) { HapticWords.near(vib, 4); delay(60) }
                delay(400); speech.speak("यह है: मिल गया।", "This means: you found it."); delay(1500); HapticWords.arrived(vib)
                delay(900); speech.speak("और यह है: सावधान।", "And this means: careful."); delay(1500); HapticWords.warning(vib)
                delay(1600); speech.speak("आगे बढ़ने के लिए स्क्रीन पर कहीं भी छूइए।", "Touch anywhere on the screen to go on.")
            }
            2 -> speech.speak(
                "दो नियम याद रखिए। बटन: एक बार छूकर नाम सुनिए, दोबारा छूकर चलाइए। चित्र और ग्राफ़: उँगली धीरे चलाकर महसूस कीजिए, किसी भाग के बारे में जानने के लिए दो बार छूइए। हर स्क्रीन पर ऊपर बाएँ कोने में वापस है। शुरू करने के लिए कहीं भी छूइए।",
                "Two rules. Buttons: tap once to hear the name, tap again to use it. Pictures and graphs: slide one finger slowly to feel them, and double-tap to learn about a part. On every screen, Back is in the top left corner. Touch anywhere to start.")
        }
    }

    @Composable
    fun big(text: String, tag: String, modifier: Modifier, onClick: () -> Unit) {
        val shape = RoundedCornerShape(24.dp)
        Box(
            modifier.clip(shape).border(3.dp, Line, shape).background(Ink)
                .clickable(role = Role.Button, onClick = onClick).semantics { contentDescription = text }.testTag(tag),
            contentAlignment = Alignment.Center) {
            Text(text, fontSize = 30.sp, lineHeight = 38.sp, fontWeight = FontWeight.Bold, color = Chalk, textAlign = TextAlign.Center,
                modifier = Modifier.padding(24.dp).clearAndSetSemantics { })
        }
    }

    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        when (step) {
            0 -> {
                big("हिन्दी", "welcome_hindi", Modifier.fillMaxWidth().weight(1f)) { speech.preferEnglish = false; step = 1 }
                big("English", "welcome_english", Modifier.fillMaxWidth().weight(1f)) { speech.preferEnglish = true; step = 1 }
            }
            1 -> big(L("Learn the vibrations.\nTouch anywhere to go on.", "कंपन सीखिए।\nआगे बढ़ने के लिए कहीं भी छूइए।"), "welcome_next", Modifier.fillMaxWidth().weight(1f)) { speech.stop(); step = 2 }
            else -> big(L("Buttons: tap to hear, tap again to use.\nPictures: slide to feel, double-tap to learn.\nTouch anywhere to start.",
                "बटन: छूकर सुनिए, दोबारा छूकर चलाइए।\nचित्र: उँगली चलाकर महसूस कीजिए।\nशुरू करने के लिए छूइए।"), "welcome_start", Modifier.fillMaxWidth().weight(1f)) {
                speech.stop(); vm.finishWelcome()
                speech.speak("स्पर्श तैयार है। सबसे ऊपर बड़ा बटन फ़ोटो लेने के लिए है।", "Sparsh is ready. The big button near the top takes a photo.")
            }
        }
    }
}
