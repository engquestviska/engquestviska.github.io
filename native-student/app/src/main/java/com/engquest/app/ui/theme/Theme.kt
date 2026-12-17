package com.engquest.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.engquest.app.domain.Grade

/**
 * The Mac / iPhone look, the same as the website (student/style.css): a grey page with white groups.
 * [accent] marks what can be tapped and the current tab; [Tint] colours mark a real status only.
 */
data class EqColors(
    val accent: Color,
    val accentSoft: Color,
    val bg: Color = Color(0xFFF2F2F7),
    val card: Color = Color.White,
    val ink: Color = Color(0xFF1C1C1E),
    val muted: Color = Color(0xFF5C5C63),
    val line: Color = Color(0xFFE2E2E8),
    val fill: Color = Color(0xFFE6E6EB),
)

fun eqColors(grade: Grade): EqColors = when (grade) {
    Grade.G10 -> EqColors(accent = Color(0xFF1D4ED8), accentSoft = Color(0xFFE3EAFC))
    Grade.G11 -> EqColors(accent = Color(0xFF0F766E), accentSoft = Color(0xFFD9F2EE))
}

/** Background and text for a status (the same in both grades). */
object Tint {
    val green = Color(0xFFDCFCE7); val greenInk = Color(0xFF166534)
    val red = Color(0xFFFEE4E2); val redInk = Color(0xFFB42318)
    val amber = Color(0xFFFEF3C7); val amberInk = Color(0xFF854D0E)
    val grey = Color(0xFFE6E6EB); val greyInk = Color(0xFF3A3A40)
}

val LocalEq = staticCompositionLocalOf { eqColors(Grade.G10) }

object Corner {
    val card = RoundedCornerShape(16.dp)
    val button = RoundedCornerShape(12.dp)
}

/** The phone's own font, as every app on an iPhone does. */
private fun style(size: Int, weight: FontWeight, line: Float = 1.35f, spacing: TextUnit = 0.em) =
    TextStyle(fontFamily = FontFamily.Default, fontSize = size.sp, fontWeight = weight, lineHeight = (size * line).sp, letterSpacing = spacing)

private val AppType = Typography(
    displayLarge = style(66, FontWeight.Bold, 1f, (-0.05).em),
    headlineLarge = style(32, FontWeight.Bold, 1.15f, (-0.02).em),
    headlineMedium = style(25, FontWeight.Bold, 1.2f, (-0.015).em),
    titleLarge = style(20, FontWeight.Bold, 1.25f, (-0.01).em),
    titleMedium = style(17, FontWeight.Medium),
    bodyLarge = style(17, FontWeight.Normal),
    bodyMedium = style(16, FontWeight.Normal),
    bodySmall = style(15, FontWeight.Normal),
    labelLarge = style(17, FontWeight.Medium),
    labelMedium = style(14, FontWeight.Medium),
    labelSmall = style(12, FontWeight.Medium),
)

@Composable
fun EqTheme(grade: Grade, content: @Composable () -> Unit) {
    val c = eqColors(grade)
    val scheme = lightColorScheme(
        primary = c.accent, onPrimary = Color.White,
        primaryContainer = c.accentSoft, onPrimaryContainer = c.ink,
        background = c.bg, onBackground = c.ink,
        surface = c.card, onSurface = c.ink, onSurfaceVariant = c.muted,
        surfaceContainerHigh = c.card, outline = Color(0xFF8A8A93), outlineVariant = c.line,
        error = Tint.redInk,
    )
    CompositionLocalProvider(LocalEq provides c) {
        MaterialTheme(colorScheme = scheme, typography = AppType, content = content)
    }
}
