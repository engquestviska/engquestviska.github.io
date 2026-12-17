package com.engquest.teacher.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp

/**
 * The Mac / iPhone look, the same as the website (student/style.css): a grey page with white groups.
 * [Brand] marks what can be tapped and the current choice; green, red and amber mark a real status only.
 */
val Brand = Color(0xFF1D4ED8)
val BrandSoft = Color(0xFFE3EAFC)
val PageGrey = Color(0xFFF2F2F7)
val Ink = Color(0xFF1C1C1E)
val Muted = Color(0xFF5C5C63)
val Line = Color(0xFFE2E2E8)
val Fill = Color(0xFFE6E6EB)
val GreyInk = Color(0xFF3A3A40)
val Good = Color(0xFF166534)
val GoodSoft = Color(0xFFDCFCE7)
val Bad = Color(0xFFB42318)
val BadSoft = Color(0xFFFEE4E2)
val Warn = Color(0xFF854D0E)
val WarnSoft = Color(0xFFFEF3C7)

object Corner {
    val card = RoundedCornerShape(16.dp)
    val button = RoundedCornerShape(12.dp)
    val small = RoundedCornerShape(10.dp)
}

private fun style(size: Int, weight: FontWeight, line: Float = 1.35f, spacing: TextUnit = 0.em) =
    TextStyle(fontSize = size.sp, fontWeight = weight, lineHeight = (size * line).sp, letterSpacing = spacing)

/** The phone's own font, as every app on an iPhone does. */
private val AppType = Typography(
    headlineLarge = style(30, FontWeight.Bold, 1.15f, (-0.02).em),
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

private val Colors = lightColorScheme(
    primary = Brand, onPrimary = Color.White,
    primaryContainer = BrandSoft, onPrimaryContainer = Ink,
    secondaryContainer = BrandSoft, onSecondaryContainer = Ink,
    background = PageGrey, onBackground = Ink,
    surface = Color.White, onSurface = Ink, onSurfaceVariant = Muted,
    surfaceContainer = Color.White, surfaceContainerHigh = Color.White, surfaceContainerHighest = Fill,
    outline = Color(0xFF8A8A93), outlineVariant = Line, error = Bad,
)

private val AppShapes = Shapes(small = Corner.button, medium = Corner.card, large = Corner.card)

@Composable
fun EngQuestTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = Colors, shapes = AppShapes, typography = AppType, content = content)
}
