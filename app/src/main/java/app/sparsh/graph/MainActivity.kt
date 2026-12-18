package app.sparsh.graph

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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.sparsh.graph.ui.DiagnosticsScreen
import app.sparsh.graph.ui.FixAxesScreen
import app.sparsh.graph.ui.HomeScreen
import app.sparsh.graph.ui.Ink
import app.sparsh.graph.ui.NumbersScreen
import app.sparsh.graph.ui.RetakeScreen
import app.sparsh.graph.ui.SparshTheme
import app.sparsh.graph.ui.TraceScreen

class MainActivity : ComponentActivity() {
    private val vm: SessionViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        volumeControlStream = android.media.AudioManager.STREAM_MUSIC
        setContent {
            SparshTheme {
                val screen by vm.screen.collectAsStateWithLifecycle()
                Box(Modifier.fillMaxSize().background(Ink).safeDrawingPadding()) {
                    when (screen) {
                        Screen.HOME -> HomeScreen(vm)
                        Screen.TRACE -> TraceScreen(vm)
                        Screen.FIX_AXES -> { BackHandler { vm.go(if (vm.scene.value != null) Screen.TRACE else Screen.HOME) }; FixAxesScreen(vm) }
                        Screen.NUMBERS -> { BackHandler { vm.go(Screen.TRACE) }; NumbersScreen(vm) }
                        Screen.RETAKE -> { BackHandler { vm.go(Screen.HOME) }; RetakeScreen(vm) }
                        Screen.DIAGNOSTICS -> { BackHandler { vm.go(Screen.HOME) }; DiagnosticsScreen(vm) }
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        if (isFinishing) AppGraph.speech.stop()
        super.onDestroy()
    }
}
