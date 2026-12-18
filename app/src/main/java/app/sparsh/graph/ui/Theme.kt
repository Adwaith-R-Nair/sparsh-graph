package app.sparsh.graph.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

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

@Composable
fun SparshTheme(content: @Composable () -> Unit) = MaterialTheme(colorScheme = SparshColors, content = content)

/** A large button with an English line and a Hindi line. Text labels, never colour alone. */
@Composable
fun TwoLineButton(
    en: String, hi: String, modifier: Modifier = Modifier, enabled: Boolean = true,
    strong: Boolean = false, onClick: () -> Unit) {
    Button(
        onClick = onClick, enabled = enabled,
        modifier = modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(10.dp),
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
        colors = if (strong) ButtonDefaults.buttonColors()
                 else ButtonDefaults.buttonColors(containerColor = Panel, contentColor = Color.White)) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(en, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (hi.isNotEmpty()) Text(hi, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
