package app.sparsh.graph.assistant

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.sparsh.graph.AppGraph
import app.sparsh.graph.ai.VoiceProblem
import app.sparsh.graph.ai.rememberVoiceAsker
import app.sparsh.graph.ui.BigAction
import app.sparsh.graph.ui.Chalk
import app.sparsh.graph.ui.Dust
import app.sparsh.graph.ui.GlyphKind
import app.sparsh.graph.ui.Ink
import app.sparsh.graph.ui.SparshTheme

/**
 * The listening card the accessibility button opens over any app. It hears one request, hands it to
 * [SparshAssistantService] and closes at once, so the request runs on the user's own screen.
 */
class AssistantActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            SparshTheme {
                fun send(request: String) {
                    val s = SparshAssistantService.instance
                    if (s == null) AppGraph.speech.speak("सहायक चालू नहीं है।", "The phone assistant is not switched on.")
                    else s.runRequest(request)
                    finish()
                }
                val asker = rememberVoiceAsker(
                    hindi = { AppGraph.speech.speaksHindi },
                    onHeard = { send(it) },
                    onProblem = { p ->
                        when (p) {
                            VoiceProblem.NOTHING_HEARD -> AppGraph.speech.speak("कुछ सुनाई नहीं दिया।", "I did not hear anything.")
                            VoiceProblem.MIC_REFUSED -> AppGraph.speech.speak("माइक्रोफ़ोन की अनुमति नहीं है।", "The microphone is not allowed.")
                            VoiceProblem.NO_RECOGNISER -> AppGraph.speech.speak("बोलकर पूछने की सुविधा नहीं है।", "This phone cannot recognise speech.")
                        }
                    })
                LaunchedEffect(Unit) {
                    AppGraph.speech.speak("बोलिए।", "Speak now.")
                    kotlinx.coroutines.delay(700)
                    asker.ask()
                }
                // Tapping the dim area above the card closes it.
                Box(Modifier.fillMaxSize().background(Color(0x99000000)).clickable { asker.cancel(); finish() }, contentAlignment = Alignment.BottomCenter) {
                    Column(
                        Modifier.fillMaxWidth().clip(RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)).background(Ink)
                            .clickable(enabled = false) {}.navigationBarsPadding().padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text("Sparsh is listening", fontSize = 24.sp, fontWeight = FontWeight.Bold, color = Chalk,
                            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                        Text("Ask about this screen, or say what to do, like \"send a WhatsApp message to Rahul\". I'll guide your finger to each button. बोलिए, क्या करना है।", fontSize = 15.sp, lineHeight = 21.sp, color = Dust)
                        BigAction(GlyphKind.MIC, if (asker.listening) "Listening..." else "Speak again", "फिर से बोलिए", strong = true,
                            tag = "assist_speak", modifier = Modifier.fillMaxWidth().height(96.dp)) { asker.ask() }
                        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            BigAction(GlyphKind.DESCRIBE, "What's on my screen?", "स्क्रीन पर क्या है?", tag = "assist_read",
                                modifier = Modifier.weight(1f).fillMaxHeight()) { asker.cancel(); send("What is on my screen? Tell me what matters.") }
                            BigAction(GlyphKind.STOP, "Is this a scam?", "क्या यह धोखा है?", tag = "assist_scam",
                                modifier = Modifier.weight(1f).fillMaxHeight()) { asker.cancel(); send("Is this message or screen a scam? Check for fraud signs.") }
                        }
                    }
                }
            }
        }
    }
}
