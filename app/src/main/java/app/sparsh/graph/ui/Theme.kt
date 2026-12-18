package app.sparsh.graph.ui

import android.content.Context
import android.view.accessibility.AccessibilityManager
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

val Ink = Color(0xFF0B1220)
val Panel = Color(0xFF16233D)
val Sun = Color(0xFFFFD54A)
val Sky = Color(0xFF7CC4FF)
val Warn = Color(0xFFFF8A65)

private val SparshColors = darkColorScheme(
    primary = Sun, onPrimary = Color(0xFF1A1A1A),
    secondary = Sky, onSecondary = Color(0xFF06121F),
    background = Ink, onBackground = Color.White,
    surface = Panel, onSurface = Color.White,
    error = Warn)

/**
 * The app's theme. The Surface matters: without it plain Text takes Compose's default content colour,
 * black, and vanishes on the dark background.
 */
@Composable
fun SparshTheme(content: @Composable () -> Unit) = MaterialTheme(colorScheme = SparshColors) {
    Surface(color = Ink, contentColor = Color.White, content = content)
}

/** True when the phone's own language is Hindi: then TalkBack labels are given in Hindi. */
fun phoneSpeaksHindi(): Boolean = Locale.getDefault().language == "hi"

/** True while TalkBack's touch exploration is on. Follows the setting while the screen is open. */
@Composable
fun rememberTouchExploration(): Boolean {
    val context = LocalContext.current
    val am = remember { context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? AccessibilityManager }
    var on by remember { mutableStateOf(am?.isTouchExplorationEnabled == true) }
    DisposableEffect(am) {
        val listener = AccessibilityManager.TouchExplorationStateChangeListener { on = it }
        am?.addTouchExplorationStateChangeListener(listener)
        onDispose { am?.removeTouchExplorationStateChangeListener(listener) }
    }
    return on
}

/**
 * A large button with an English line and a Hindi line. Text labels, never colour alone.
 * A screen reader hears one clean name (the phone's language), not both lines run together.
 * [armed] marks a button that has been tapped once and is waiting for the confirming tap.
 */
@Composable
fun TwoLineButton(
    en: String, hi: String, modifier: Modifier = Modifier, enabled: Boolean = true,
    strong: Boolean = false, armed: Boolean = false, tag: String? = null, onClick: () -> Unit) {
    val name = if (hi.isNotEmpty() && phoneSpeaksHindi()) hi else en
    var m = modifier.heightIn(min = 48.dp).semantics { contentDescription = name }
    if (tag != null) m = m.testTag(tag)
    Button(
        onClick = onClick, enabled = enabled,
        modifier = m,
        shape = RoundedCornerShape(10.dp),
        border = if (armed) BorderStroke(3.dp, Sun) else null,
        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 4.dp),
        colors = if (strong) ButtonDefaults.buttonColors()
                 else ButtonDefaults.buttonColors(containerColor = Panel, contentColor = Color.White)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                en, fontSize = 15.sp, lineHeight = 18.sp, fontWeight = FontWeight.SemiBold, maxLines = 2,
                textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clearAndSetSemantics { })
            if (hi.isNotEmpty()) Text(
                hi, fontSize = 12.sp, lineHeight = 15.sp, maxLines = 2,
                textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clearAndSetSemantics { })
        }
    }
}
