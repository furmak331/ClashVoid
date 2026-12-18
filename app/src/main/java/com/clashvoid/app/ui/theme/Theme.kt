package com.clashvoid.app.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/**
 * ClashVoid's tactical palette, as design tokens.
 *
 * Contrast ratios (WCAG 2.1 needs 4.5:1 for normal text to pass AA, 7:1 for AAA):
 *   TextPrimary on Background 17.5:1 · TextSecondary on Surface 9.7:1 · Charge on Surface 15.7:1
 *   Blue on Background 7.3:1 · Red on Background 6.9:1 · dark text on the Charge badge 17.3:1
 * Team colors are never the only signal: the arena (Milestone 2) also uses shapes and labels.
 */
object VoidColors {
    val Background = Color(0xFF0B0F14)
    val Surface = Color(0xFF141A22)
    val SurfaceRaised = Color(0xFF1C2430)
    val TextPrimary = Color(0xFFF2F4F8)
    val TextSecondary = Color(0xFFB8C2D0)
    val Blue = Color(0xFF4DA3FF) // your team
    val Red = Color(0xFFFF6B6B) // the enemy
    val Charge = Color(0xFFE8FF5A) // the tactical highlight: charge, costs, alerts
}

private val VoidColorScheme = darkColorScheme(
    primary = VoidColors.Blue,
    onPrimary = Color(0xFF00121F),
    secondary = VoidColors.Charge,
    onSecondary = Color(0xFF15170A),
    background = VoidColors.Background,
    onBackground = VoidColors.TextPrimary,
    surface = VoidColors.Surface,
    onSurface = VoidColors.TextPrimary,
    surfaceVariant = VoidColors.SurfaceRaised,
    onSurfaceVariant = VoidColors.TextSecondary,
    error = VoidColors.Red,
)

/**
 * Wraps a screen in ClashVoid's colors. The game is always dark — it's a tactical HUD.
 *
 * Compose note: `content: @Composable () -> Unit` means "pass me some UI"; it's how
 * themes and layouts wrap other composables.
 */
@Composable
fun ClashVoidTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = VoidColorScheme, content = content)
}
