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
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.collectAsState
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import app.sparsh.graph.R
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.util.Locale

// Night, high contrast. Pure black, white and one yellow: the combination low-vision readers find easiest,
// in a dark classroom or in sunlight. Every text colour is at least 12 to 1 against Ink (WCAG AAA is 7 to 1).
/** Background: black, so the screen glows as little as possible and the line stands out most. */
val Ink = Color(0xFF000000)
/** Raised surfaces: cards, captions, list rows. */
val Panel = Color(0xFF161616)
/** Outlines of buttons and cards: near-white, so each control is found by its edge. */
val Line = Color(0xFFE6E6E6)
/** Quiet outlines, for list rows and the graph frame. */
val LineQuiet = Color(0xFF3D3D3D)
/** Body text. */
val Chalk = Color(0xFFFFFFFF)
/** Secondary text, 13 to 1 against Ink. */
val Dust = Color(0xFFC8C8C8)
/** The one action colour. */
val Sun = Color(0xFFFFD600)
/** Confirmed numbers, safe. */
val Sky = Color(0xFF69F0AE)
/** Stop and warnings. Black text on it. */
val Warn = Color(0xFFFF5252)
/** Text on Sun or Warn. */
val OnBright = Color(0xFF000000)

/** Atkinson Hyperlegible, made by the Braille Institute for low-vision readers. Devanagari falls back to the phone's font. */
val Atkinson = FontFamily(
    Font(R.font.atkinson_regular, FontWeight.Normal),
    Font(R.font.atkinson_bold, FontWeight.Bold))

private val SparshColors = darkColorScheme(
    primary = Sun, onPrimary = OnBright,
    secondary = Sky, onSecondary = OnBright,
    background = Ink, onBackground = Chalk,
    surface = Panel, onSurface = Chalk,
    surfaceContainerHigh = Panel, surfaceContainer = Panel, surfaceContainerLow = Panel,
    outline = Line, outlineVariant = Line,
    onSurfaceVariant = Dust,
    error = Warn, onError = OnBright)

private val SparshType = Typography().let { t ->
    fun TextStyle.a() = copy(fontFamily = Atkinson)
    Typography(
        displayLarge = t.displayLarge.a(), displayMedium = t.displayMedium.a(), displaySmall = t.displaySmall.a(),
        headlineLarge = t.headlineLarge.a(), headlineMedium = t.headlineMedium.a(), headlineSmall = t.headlineSmall.a(),
        titleLarge = t.titleLarge.a(), titleMedium = t.titleMedium.a(), titleSmall = t.titleSmall.a(),
        bodyLarge = t.bodyLarge.a(), bodyMedium = t.bodyMedium.a(), bodySmall = t.bodySmall.a(),
        labelLarge = t.labelLarge.a(), labelMedium = t.labelMedium.a(), labelSmall = t.labelSmall.a())
}

/**
 * The app's theme. The Surface matters: without it plain Text takes Compose's default content colour,
 * black, and vanishes on the dark background.
 */
@Composable
fun SparshTheme(content: @Composable () -> Unit) = MaterialTheme(colorScheme = SparshColors, typography = SparshType) {
    Surface(color = Ink, contentColor = Chalk, content = content)
}

/**
 * The app's one language: Hindi when the user chose Hindi and a Hindi voice exists, otherwise English. The same
 * rule decides the words on screen, the names TalkBack reads, and the spoken answers, so they never disagree.
 */
fun phoneSpeaksHindi(): Boolean = !app.sparsh.graph.AppGraph.speech.preferEnglish && app.sparsh.graph.AppGraph.speech.hindiOffline

/** The same, for a screen that must redraw when the language changes. */
@Composable
fun rememberHindi(): Boolean {
    val english by app.sparsh.graph.AppGraph.speech.english.collectAsState()
    val found by app.sparsh.graph.AppGraph.speech.hindiFound.collectAsState()
    return !english && found
}

/** One string in the app's language. */
@Composable
fun L(en: String, hi: String): String = if (rememberHindi() && hi.isNotBlank()) hi else en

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
    strong: Boolean = false, armed: Boolean = false, tag: String? = null, danger: Boolean = false,
    glyph: GlyphKind? = null, guided: Boolean = true, onClick: () -> Unit) {
    // One language only. A second line in another language doubles the clutter for a low-vision reader and adds
    // nothing for a blind one, who hears the name instead.
    val label = if (rememberHindi() && hi.isNotEmpty()) hi else en
    var m = modifier.heightIn(min = 56.dp).semantics { contentDescription = label }
    if (tag != null) m = m.testTag(tag)
    // Calm high contrast: black and white. The main action is a white block; Stop is an outline found by its place
    // and its square, not by a red fill. Yellow marks only what is selected (an armed button).
    val ink = if (strong) OnBright else Chalk
    // Sparsh's voice guide: first tap says the name, second tap acts (unless this screen does that itself).
    val key = tag ?: label
    val own = LocalOwnGuide.current
    val ring = armed || (!own && guided && VoiceGuide.armed == key)
    Button(
        onClick = { if (own || !guided) onClick() else VoiceGuide.tap(key, label, onClick) }, enabled = enabled,
        modifier = m,
        shape = RoundedCornerShape(16.dp),
        border = when {
            ring -> BorderStroke(4.dp, Sun)
            strong && !enabled -> BorderStroke(2.dp, LineQuiet)
            strong -> null
            danger -> BorderStroke(3.dp, Line)
            else -> BorderStroke(2.dp, if (enabled) Line else LineQuiet)
        },
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = if (strong) Chalk else Ink, contentColor = ink,
            disabledContainerColor = Ink, disabledContentColor = Dust.copy(alpha = 0.6f))) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            if (glyph != null) Glyph(glyph, if (enabled) ink else Dust, 26.dp)
            Text(
                label, fontSize = 18.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold, maxLines = 2,
                textAlign = TextAlign.Center, overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clearAndSetSemantics { })
        }
    }
}
