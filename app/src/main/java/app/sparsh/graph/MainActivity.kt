package app.sparsh.graph

import android.content.pm.ActivityInfo
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.sparsh.graph.core.qa.ScreenPhrases
import app.sparsh.graph.ui.DiagnosticsScreen
import app.sparsh.graph.ui.FixAxesScreen
import app.sparsh.graph.ui.HomeScreen
import app.sparsh.graph.ui.Ink
import app.sparsh.graph.ui.NumbersScreen
import app.sparsh.graph.ui.RetakeScreen
import app.sparsh.graph.ui.SparshTheme
import app.sparsh.graph.ui.SettingsScreen
import app.sparsh.graph.ui.LensScreen
import app.sparsh.graph.ui.DiagramScreen
import app.sparsh.graph.ui.PracticeScreen
import app.sparsh.graph.ui.ProgressScreen
import app.sparsh.graph.ui.WelcomeScreen
import app.sparsh.graph.ui.TraceScreen

class MainActivity : ComponentActivity() {
    private val vm: SessionViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        volumeControlStream = android.media.AudioManager.STREAM_MUSIC
        // Android may end the app in the background and bring it back with nothing loaded. A student who was
        // tracing is then on the teacher's home screen without knowing it, so say so once.
        if (savedInstanceState?.getBoolean(KEY_GRAPH_OPEN) == true && vm.scene.value == null) {
            AppGraph.speech.speak(ScreenPhrases.graphClosed.hi, ScreenPhrases.graphClosed.en)
        }
        // "Share to Sparsh": a homework photo shared from WhatsApp or the gallery opens as a graph or a diagram.
        if (savedInstanceState == null) handleShare(intent)
        // Sparsh's own voice guide: for a blind user, unless TalkBack is running (it then does the same job).
        app.sparsh.graph.ui.VoiceGuide.isOn = { vm.tapToHear.value && !AppGraph.speech.screenReaderOn }
        var homeToldFully = false
        // Prepare the often-heard cues in the natural voice in the background, once the screen is up.
        window.decorView.postDelayed({ AppGraph.speech.prepareCues(app.sparsh.graph.ui.CommonCues.all()) }, 4000)
        setContent {
            SparshTheme {
                val screen by vm.screen.collectAsStateWithLifecycle()
                // Home and Diagnostics turn with the phone. A graph keeps the way it was opened, so the line does not
                // move under a finger that cannot see it. The teacher's photo screens need the width of landscape.
                LaunchedEffect(screen) {
                    app.sparsh.graph.ui.VoiceGuide.clear()
                    // Each screen says where you are and what is on it. Screens with their own opening words
                    // (graph, diagram, cameras, Lens, welcome) speak for themselves.
                    if (app.sparsh.graph.ui.VoiceGuide.isOn()) {
                        val told = app.sparsh.graph.ui.ScreenGuide.opening(screen, firstHome = !homeToldFully)
                        if (screen == Screen.HOME) homeToldFully = true
                        told?.let { kotlinx.coroutines.delay(350); AppGraph.speech.speak(it.first, it.second) }
                    }
                    requestedOrientation = when (screen) {
                        Screen.TRACE -> ActivityInfo.SCREEN_ORIENTATION_LOCKED
                        Screen.NUMBERS, Screen.FIX_AXES, Screen.RETAKE -> ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
                        else -> ActivityInfo.SCREEN_ORIENTATION_FULL_USER
                    }
                }
                Box(Modifier.fillMaxSize().background(Ink).safeDrawingPadding()) {
                    when (screen) {
                        Screen.HOME -> HomeScreen(vm)
                        Screen.TRACE -> androidx.compose.runtime.CompositionLocalProvider(app.sparsh.graph.ui.LocalOwnGuide provides true) { TraceScreen(vm) }
                        Screen.FIX_AXES -> {
                            BackHandler { vm.go(if (vm.scene.value != null) Screen.TRACE else if (vm.retake.value != null) Screen.RETAKE else Screen.HOME) }
                            FixAxesScreen(vm)
                        }
                        Screen.NUMBERS -> { BackHandler { vm.go(Screen.TRACE) }; NumbersScreen(vm) }
                        Screen.RETAKE -> { BackHandler { vm.go(Screen.HOME) }; RetakeScreen(vm) }
                        Screen.DIAGNOSTICS -> { BackHandler { vm.go(Screen.HOME) }; DiagnosticsScreen(vm) }
                        Screen.SETTINGS -> { BackHandler { vm.go(Screen.HOME) }; SettingsScreen(vm) }
                        Screen.LENS -> { BackHandler { vm.go(Screen.HOME) }; LensScreen(vm) }
                        Screen.DIAGRAM -> { BackHandler { vm.go(Screen.HOME) }; DiagramScreen(vm) }
                        Screen.PRACTICE -> { BackHandler { vm.go(Screen.HOME) }; PracticeScreen(vm) }
                        Screen.PROGRESS -> { BackHandler { vm.go(Screen.SETTINGS) }; ProgressScreen(vm) }
                        Screen.WELCOME -> WelcomeScreen(vm)
                        Screen.CAMERA -> { BackHandler { vm.go(Screen.HOME) }; app.sparsh.graph.ui.CameraScreen(vm) }
                        Screen.LIVE -> { BackHandler { vm.go(Screen.HOME) }; app.sparsh.graph.ui.LiveDescribeScreen(vm) }
                        Screen.AI_LOG -> { BackHandler { vm.go(Screen.SETTINGS) }; app.sparsh.graph.ui.AiLogScreen(vm) }
                        Screen.PHONE_CHECK -> { BackHandler { vm.go(Screen.SETTINGS) }; app.sparsh.graph.ui.PhoneCheckScreen(vm) }
                    }
                }
            }
        }
    }

    // Volume-up twice: repeat; hold volume-down: stop. The phone assistant handles these itself when it is on.
    override fun onKeyDown(keyCode: Int, event: android.view.KeyEvent): Boolean {
        if (app.sparsh.graph.assistant.SparshAssistantService.instance == null && app.sparsh.graph.speech.SpeechKeys.handle(event)) return true
        return super.onKeyDown(keyCode, event)
    }

    override fun onNewIntent(intent: android.content.Intent) {
        super.onNewIntent(intent)
        handleShare(intent)
    }

    private fun handleShare(intent: android.content.Intent?) {
        if (intent?.action != android.content.Intent.ACTION_SEND || intent.type?.startsWith("image/") != true) return
        val uri = if (android.os.Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(android.content.Intent.EXTRA_STREAM, android.net.Uri::class.java)
                  else @Suppress("DEPRECATION") intent.getParcelableExtra(android.content.Intent.EXTRA_STREAM)
        if (uri == null) return
        vm.log("user", "picture shared to Sparsh")
        if (vm.screen.value == Screen.WELCOME) vm.finishWelcome()
        vm.loadUri(uri, autoDiagram = true)
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(KEY_GRAPH_OPEN, vm.scene.value != null && vm.screen.value == Screen.TRACE)
    }

    private companion object { const val KEY_GRAPH_OPEN = "graph_open" }

    override fun onDestroy() {
        if (isFinishing) AppGraph.speech.stop()
        super.onDestroy()
    }
}
