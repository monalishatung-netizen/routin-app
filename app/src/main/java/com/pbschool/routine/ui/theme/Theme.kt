package com.pbschool.routine.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val NavyPrimary = Color(0xFF0D2447)
val NavySecondary = Color(0xFF1D437A)
val NavyLightContainer = Color(0xFFDCE6F5)
val SurfaceWhite = Color(0xFFFFFFFF)
val NeutralBackground = Color(0xFFF3F6FA)
val BorderGray = Color(0xFFD5DCE6)
val TextDark = Color(0xFF111827)
val TextMuted = Color(0xFF526071)

val ErrorRed = Color(0xFFC62828)
val ErrorRedBg = Color(0xFFFFEBEE)
val SuccessGreen = Color(0xFF2E7D32)
val SuccessGreenBg = Color(0xFFE8F5E9)
val WarningAmber = Color(0xFFE65100)
val WarningAmberBg = Color(0xFFFFF3E0)

/**
 * Distinct, accessible pastel-to-rich colourful card accents for Teacher Cards.
 */
data class TeacherCardPalette(
    val container: Color,
    val accent: Color
)

val TeacherCardPalettes = listOf(
    TeacherCardPalette(Color(0xFFE3F2FD), Color(0xFF1565C0)),
    TeacherCardPalette(Color(0xFFE8F5E9), Color(0xFF2E7D32)),
    TeacherCardPalette(Color(0xFFFFF3E0), Color(0xFFEF6C00)),
    TeacherCardPalette(Color(0xFFF3E5F5), Color(0xFF7B1FA2)),
    TeacherCardPalette(Color(0xFFE0F7FA), Color(0xFF00838F)),
    TeacherCardPalette(Color(0xFFFCE4EC), Color(0xFFC2185B)),
    TeacherCardPalette(Color(0xFFEDE7F6), Color(0xFF4527A0)),
    TeacherCardPalette(Color(0xFFFFF8E1), Color(0xFFF9A825))
)

fun teacherCardPaletteFor(index: Int): TeacherCardPalette {
    val safe = ((index % TeacherCardPalettes.size) + TeacherCardPalettes.size) % TeacherCardPalettes.size
    return TeacherCardPalettes[safe]
}

private val LightColorScheme = lightColorScheme(
    primary = NavyPrimary,
    onPrimary = Color.White,
    primaryContainer = NavyLightContainer,
    onPrimaryContainer = NavyPrimary,
    secondary = NavySecondary,
    onSecondary = Color.White,
    background = NeutralBackground,
    onBackground = TextDark,
    surface = SurfaceWhite,
    onSurface = TextDark,
    surfaceVariant = Color(0xFFE9EEF5),
    onSurfaceVariant = TextMuted,
    error = ErrorRed,
    onError = Color.White,
    errorContainer = ErrorRedBg,
    onErrorContainer = ErrorRed,
    outline = BorderGray
)

private val AppTypography = Typography(
    headlineLarge = TextStyle(fontSize = 26.sp, fontWeight = FontWeight.Bold, color = TextDark),
    headlineMedium = TextStyle(fontSize = 21.sp, fontWeight = FontWeight.Bold, color = TextDark),
    titleLarge = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.SemiBold, color = TextDark),
    titleMedium = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = TextDark),
    bodyLarge = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Normal, color = TextDark),
    bodyMedium = TextStyle(fontSize = 13.5.sp, fontWeight = FontWeight.Normal, color = TextDark),
    labelLarge = TextStyle(fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
)

@Composable
fun PBSchoolRoutineTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColorScheme,
        typography = AppTypography,
        content = content
    )
}
