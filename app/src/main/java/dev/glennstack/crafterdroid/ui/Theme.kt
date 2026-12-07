package dev.glennstack.crafterdroid.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Bg = Color(0xFF292D3E)
val Panel = Color(0xFF232635)
val Panel2 = Color(0xFF2B2F44)
val Border = Color(0xFF3A3F58)
val TextColor = Color(0xFFEEFFFF)
val Muted = Color(0xFFA6ACCD)
val Accent = Color(0xFFC3E88D)
val Accent2 = Color(0xFF82AAFF)
val Orange = Color(0xFFF78C6C)
val Danger = Color(0xFFF07178)
val CodeBg = Color(0xFF1C1F26)

private val CrafterbinColors = darkColorScheme(
    primary = Accent,
    onPrimary = CodeBg,
    secondary = Accent2,
    onSecondary = CodeBg,
    background = Bg,
    onBackground = TextColor,
    surface = Panel,
    onSurface = TextColor,
    surfaceVariant = Panel2,
    onSurfaceVariant = Muted,
    outline = Border,
    outlineVariant = Border,
    error = Danger,
    onError = CodeBg
)

@Composable
fun CrafterdroidTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = CrafterbinColors,
        content = content
    )
}
