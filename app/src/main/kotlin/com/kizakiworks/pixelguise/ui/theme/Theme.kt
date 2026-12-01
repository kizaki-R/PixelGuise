package com.kizakiworks.pixelguise.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Crisp Arctic Neutral palette: pure cool white / slate graphite + refined cobalt accent.
 * Zero warm-beige tint, zero purple-blue gradients.
 */
@Immutable
data class PixelGuiseExtendedColors(
    val inkPrimary: Color,
    val inkSecondary: Color,
    val inkMuted: Color,
    val accent: Color,
    val onAccent: Color,
    val accentSoft: Color,
    val statusOk: Color,
    val statusOkSoft: Color,
    val statusWarn: Color,
    val statusWarnSoft: Color,
    val statusError: Color,
    val statusErrorSoft: Color,
    val cardSurface: Color,
    val subtleSurface: Color,
    val hairline: Color,
    val dockSurface: Color,
    val dockActiveBg: Color,
    val dockActiveFg: Color,
    val dockInactiveFg: Color,
    val dockHairline: Color,
)

private val LightExtendedColors = PixelGuiseExtendedColors(
    inkPrimary = Color(0xFF0F172A),
    inkSecondary = Color(0xFF334155),
    inkMuted = Color(0xFF64748B),
    accent = Color(0xFF2563EB),
    onAccent = Color(0xFFFFFFFF),
    accentSoft = Color(0xFFEFF6FF),
    statusOk = Color(0xFF16A34A),
    statusOkSoft = Color(0xFFDCFCE7),
    statusWarn = Color(0xFFD97706),
    statusWarnSoft = Color(0xFFFEF3C7),
    statusError = Color(0xFFDC2626),
    statusErrorSoft = Color(0xFFFEE2E2),
    cardSurface = Color(0xFFFFFFFF),
    subtleSurface = Color(0xFFF1F5F9),
    hairline = Color(0xFFE2E8F0),
    dockSurface = Color(0xFFFFFFFF),
    dockActiveBg = Color(0xFF0F172A),
    dockActiveFg = Color(0xFFFFFFFF),
    dockInactiveFg = Color(0xFF64748B),
    dockHairline = Color(0xFFE2E8F0),
)

private val DarkExtendedColors = PixelGuiseExtendedColors(
    inkPrimary = Color(0xFFF8FAFC),
    inkSecondary = Color(0xFFCBD5E1),
    inkMuted = Color(0xFF94A3B8),
    accent = Color(0xFF3B82F6),
    onAccent = Color(0xFFFFFFFF),
    accentSoft = Color(0xFF172554),
    statusOk = Color(0xFF22C55E),
    statusOkSoft = Color(0xFF052E16),
    statusWarn = Color(0xFFF59E0B),
    statusWarnSoft = Color(0xFF451A03),
    statusError = Color(0xFFF87171),
    statusErrorSoft = Color(0xFF450A0A),
    cardSurface = Color(0xFF141820),
    subtleSurface = Color(0xFF1E2430),
    hairline = Color(0xFF273041),
    dockSurface = Color(0xFF141820),
    dockActiveBg = Color(0xFFF8FAFC),
    dockActiveFg = Color(0xFF0F172A),
    dockInactiveFg = Color(0xFF94A3B8),
    dockHairline = Color(0xFF273041),
)

val LocalExtendedColors = staticCompositionLocalOf { LightExtendedColors }

private val LightPalette: ColorScheme = lightColorScheme(
    primary = Color(0xFF2563EB),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDBEAFE),
    onPrimaryContainer = Color(0xFF1E3A8A),
    secondary = Color(0xFF0F172A),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFF1F5F9),
    onSecondaryContainer = Color(0xFF0F172A),
    tertiary = Color(0xFF16A34A),
    onTertiary = Color(0xFFFFFFFF),
    background = Color(0xFFF6F8FA),
    onBackground = Color(0xFF0F172A),
    surface = Color(0xFFF6F8FA),
    onSurface = Color(0xFF0F172A),
    surfaceVariant = Color(0xFFF1F5F9),
    onSurfaceVariant = Color(0xFF64748B),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFFFFFFF),
    surfaceContainer = Color(0xFFF8FAFC),
    surfaceContainerHigh = Color(0xFFF1F5F9),
    surfaceContainerHighest = Color(0xFFE2E8F0),
    outline = Color(0xFF94A3B8),
    outlineVariant = Color(0xFFE2E8F0),
    error = Color(0xFFDC2626),
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D),
)

private val DarkPalette: ColorScheme = darkColorScheme(
    primary = Color(0xFF3B82F6),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFF1E3A8A),
    onPrimaryContainer = Color(0xFFDBEAFE),
    secondary = Color(0xFFE2E8F0),
    onSecondary = Color(0xFF0F172A),
    secondaryContainer = Color(0xFF1E2430),
    onSecondaryContainer = Color(0xFFF8FAFC),
    tertiary = Color(0xFF22C55E),
    onTertiary = Color(0xFF052E16),
    background = Color(0xFF0B0E14),
    onBackground = Color(0xFFF8FAFC),
    surface = Color(0xFF0B0E14),
    onSurface = Color(0xFFF8FAFC),
    surfaceVariant = Color(0xFF1E2430),
    onSurfaceVariant = Color(0xFF94A3B8),
    surfaceContainerLowest = Color(0xFF080A0F),
    surfaceContainerLow = Color(0xFF141820),
    surfaceContainer = Color(0xFF1A202B),
    surfaceContainerHigh = Color(0xFF212936),
    surfaceContainerHighest = Color(0xFF2B3547),
    outline = Color(0xFF475569),
    outlineVariant = Color(0xFF273041),
    error = Color(0xFFF87171),
    errorContainer = Color(0xFF450A0A),
    onErrorContainer = Color(0xFFFECACA),
)

private val CleanTypography = Typography(
    headlineMedium = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        letterSpacing = (-0.4).sp,
    ),
    titleLarge = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 19.sp,
        lineHeight = 24.sp,
        letterSpacing = (-0.3).sp,
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 21.sp,
        letterSpacing = (-0.1).sp,
    ),
    titleSmall = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp,
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.3.sp,
    ),
)

private val CrispShapes = Shapes(
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(18.dp),
    extraLarge = RoundedCornerShape(22.dp),
)

object PixelGuiseThemeTokens {
    val extended: PixelGuiseExtendedColors
        @Composable get() = LocalExtendedColors.current

    val monoStyle: TextStyle = TextStyle(
        fontFamily = FontFamily.Monospace,
        fontSize = 12.sp,
        lineHeight = 17.sp,
    )
}

@Composable
fun PixelGuiseTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colorScheme = if (darkTheme) DarkPalette else LightPalette
    val extended = if (darkTheme) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalExtendedColors provides extended) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = CleanTypography,
            shapes = CrispShapes,
            content = content,
        )
    }
}
