package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R

val InterFontFamily = FontFamily(
    Font(R.font.inter, FontWeight.Normal),
    Font(R.font.inter, FontWeight.Medium),
    Font(R.font.inter, FontWeight.SemiBold),
    Font(R.font.inter, FontWeight.Bold)
)

val JetBrainsMonoFontFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
    Font(R.font.jetbrains_mono, FontWeight.Medium)
)

enum class StudioThemeMode(val label: String) {
    DarkPro("Dark Pro"),
    StudioLight("Studio Light")
}

data class StudioTokens(
    val canvasBackdrop: Color,
    val panelSurface: Color,
    val panelElevated: Color,
    val toolbarSurface: Color,
    val hairlineBorder: Color,
    val accentBlue: Color,
    val accentCyan: Color,
    val checkerLight: Color,
    val checkerDark: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val dangerRed: Color,
    val successGreen: Color,
    val warningAmber: Color
)

val DarkProTokens = StudioTokens(
    canvasBackdrop = Color(0xFF1A1A1D),
    panelSurface = Color(0xFF252529),
    panelElevated = Color(0xFF303036),
    toolbarSurface = Color(0xFF202024),
    hairlineBorder = Color(0xFF3B3B42),
    accentBlue = Color(0xFF2F7BF5),
    accentCyan = Color(0xFF38BDF8),
    checkerLight = Color(0xFF36363A),
    checkerDark = Color(0xFF2A2A2E),
    textPrimary = Color(0xFFF2F2F5),
    textSecondary = Color(0xFFA0A0AB),
    dangerRed = Color(0xFFEF4444),
    successGreen = Color(0xFF22C55E),
    warningAmber = Color(0xFFF59E0B)
)

val StudioLightTokens = StudioTokens(
    canvasBackdrop = Color(0xFFE4E5E9),
    panelSurface = Color(0xFFF5F6F8),
    panelElevated = Color(0xFFFFFFFF),
    toolbarSurface = Color(0xFFECEEF2),
    hairlineBorder = Color(0xFFD0D3DC),
    accentBlue = Color(0xFF2563EB),
    accentCyan = Color(0xFF0284C7),
    checkerLight = Color(0xFFFFFFFF),
    checkerDark = Color(0xFFDCDDE2),
    textPrimary = Color(0xFF18181B),
    textSecondary = Color(0xFF52525B),
    dangerRed = Color(0xFFDC2626),
    successGreen = Color(0xFF16A34A),
    warningAmber = Color(0xFFD97706)
)

val LocalStudioTokens = staticCompositionLocalOf { DarkProTokens }

private val DarkColorScheme = darkColorScheme(
    primary = Color(0xFF2F7BF5),
    onPrimary = Color.White,
    primaryContainer = Color(0xFF1D3B6F),
    onPrimaryContainer = Color(0xFFD6E4FF),
    secondary = Color(0xFF38BDF8),
    onSecondary = Color(0xFF082F49),
    secondaryContainer = Color(0xFF303036),
    onSecondaryContainer = Color(0xFFE2E8F0),
    background = Color(0xFF1A1A1D),
    onBackground = Color(0xFFF2F2F5),
    surface = Color(0xFF252529),
    onSurface = Color(0xFFF2F2F5),
    surfaceVariant = Color(0xFF303036),
    onSurfaceVariant = Color(0xFFA0A0AB),
    outline = Color(0xFF3B3B42),
    error = Color(0xFFEF4444),
    onError = Color.White
)

private val LightColorScheme = lightColorScheme(
    primary = Color(0xFF2563EB),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = Color(0xFF0284C7),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE4E5E9),
    onSecondaryContainer = Color(0xFF18181B),
    background = Color(0xFFE4E5E9),
    onBackground = Color(0xFF18181B),
    surface = Color(0xFFF5F6F8),
    onSurface = Color(0xFF18181B),
    surfaceVariant = Color(0xFFFFFFFF),
    onSurfaceVariant = Color(0xFF52525B),
    outline = Color(0xFFD0D3DC),
    error = Color(0xFFDC2626),
    onError = Color.White
)

val PhotoCraftTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 26.sp,
        lineHeight = 32.sp,
        letterSpacing = (-0.5).sp
    ),
    headlineSmall = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 20.sp,
        lineHeight = 26.sp
    ),
    titleMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp
    ),
    titleSmall = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    bodyMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp
    ),
    bodySmall = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 15.sp
    ),
    labelMedium = TextStyle(
        fontFamily = InterFontFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp
    ),
    labelSmall = TextStyle(
        fontFamily = JetBrainsMonoFontFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 11.sp,
        lineHeight = 14.sp
    )
)

val PhotoCraftShapes = Shapes(
    small = RoundedCornerShape(6.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(14.dp)
)

@Composable
fun PhotoCraftTheme(
    themeMode: StudioThemeMode = StudioThemeMode.DarkPro,
    content: @Composable () -> Unit
) {
    val isDark = themeMode == StudioThemeMode.DarkPro
    val tokens = if (isDark) DarkProTokens else StudioLightTokens
    val colorScheme = if (isDark) DarkColorScheme else LightColorScheme

    CompositionLocalProvider(LocalStudioTokens provides tokens) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = PhotoCraftTypography,
            shapes = PhotoCraftShapes,
            content = content
        )
    }
}
