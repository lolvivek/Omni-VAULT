package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.model.ThemePreference

val PlusJakartaFamily = FontFamily(
    Font(R.font.plus_jakarta_sans, FontWeight.Normal),
    Font(R.font.plus_jakarta_sans, FontWeight.Medium),
    Font(R.font.plus_jakarta_sans, FontWeight.SemiBold),
    Font(R.font.plus_jakarta_sans, FontWeight.Bold),
)

val InterFamily = FontFamily(
    Font(R.font.inter, FontWeight.Normal),
    Font(R.font.inter, FontWeight.Medium),
    Font(R.font.inter, FontWeight.SemiBold),
)

val JetBrainsMonoFamily = FontFamily(
    Font(R.font.jetbrains_mono, FontWeight.Normal),
)

@Immutable
data class OmniVaultColors(
    val isDark: Boolean,
    val bg: Color,
    val surface: Color,
    val surfaceSolid: Color,
    val surface2: Color,
    val surface3: Color,
    val surfaceInput: Color,
    val line: Color,
    val lineStrong: Color,
    val text: Color,
    val textSoft: Color,
    val muted: Color,
    val accent: Color,
    val accent2: Color,
    val accentSoft: Color,
    val accentLine: Color,
    val ok: Color,
    val warn: Color,
    val danger: Color,
    val glowA: Color,
    val glowB: Color,
)

private val DarkOmniColors = OmniVaultColors(
    isDark = true,
    bg = Color(0xFF05060A),
    surface = Color(0xB813151D),
    surfaceSolid = Color(0xFF0B0D13),
    surface2 = Color(0xB81C1F2A),
    surface3 = Color(0x9E2C303E),
    surfaceInput = Color(0xDB0E1017),
    line = Color(0x14FFFFFF),
    lineStrong = Color(0x24FFFFFF),
    text = Color(0xFFF3F5FA),
    textSoft = Color(0xFFC6CBD9),
    muted = Color(0xFF8A90A2),
    accent = Color(0xFF5B8CFF),
    accent2 = Color(0xFF8F7BFF),
    accentSoft = Color(0x295B8CFF),
    accentLine = Color(0x6B789BFF),
    ok = Color(0xFF35D19B),
    warn = Color(0xFFF5B841),
    danger = Color(0xFFF87373),
    glowA = Color(0x2E4E7AFF),
    glowB = Color(0x29A07AFF),
)

private val LightOmniColors = OmniVaultColors(
    isDark = false,
    bg = Color(0xFFF2F3F7),
    surface = Color(0xD1FFFFFF),
    surfaceSolid = Color(0xFFFFFFFF),
    surface2 = Color(0xE6F4F5F9),
    surface3 = Color(0xE6E8EAF1),
    surfaceInput = Color(0xEBFFFFFF),
    line = Color(0x17101422),
    lineStrong = Color(0x29101422),
    text = Color(0xFF0D1018),
    textSoft = Color(0xFF3B4254),
    muted = Color(0xFF646B7D),
    accent = Color(0xFF5B8CFF),
    accent2 = Color(0xFF8F7BFF),
    accentSoft = Color(0x1F5B8CFF),
    accentLine = Color(0x6B5B8CFF),
    ok = Color(0xFF1F9D70),
    warn = Color(0xFFC88A16),
    danger = Color(0xFFD94A4A),
    glowA = Color(0x245B8CFF),
    glowB = Color(0x1FA07AFF),
)

val LocalOmniColors = staticCompositionLocalOf { DarkOmniColors }

private val DarkMaterialScheme = darkColorScheme(
    primary = Color(0xFF5B8CFF),
    onPrimary = Color(0xFFFFFFFF),
    secondary = Color(0xFF8F7BFF),
    onSecondary = Color(0xFFFFFFFF),
    background = Color(0xFF05060A),
    onBackground = Color(0xFFF3F5FA),
    surface = Color(0xFF0B0D13),
    onSurface = Color(0xFFF3F5FA),
    surfaceVariant = Color(0xFF1C1F2A),
    onSurfaceVariant = Color(0xFF8A90A2),
    outline = Color(0x24FFFFFF),
    error = Color(0xFFF87373),
)

private val LightMaterialScheme = lightColorScheme(
    primary = Color(0xFF5B8CFF),
    onPrimary = Color(0xFFFFFFFF),
    secondary = Color(0xFF8F7BFF),
    onSecondary = Color(0xFFFFFFFF),
    background = Color(0xFFF2F3F7),
    onBackground = Color(0xFF0D1018),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF0D1018),
    surfaceVariant = Color(0xFFE8EAF1),
    onSurfaceVariant = Color(0xFF646B7D),
    outline = Color(0x29101422),
    error = Color(0xFFD94A4A),
)

val OmniTypography = Typography(
    displaySmall = TextStyle(
        fontFamily = PlusJakartaFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.5).sp,
    ),
    headlineMedium = TextStyle(
        fontFamily = PlusJakartaFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        letterSpacing = (-0.3).sp,
    ),
    titleLarge = TextStyle(
        fontFamily = PlusJakartaFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 25.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = PlusJakartaFamily,
        fontWeight = FontWeight.Medium,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 23.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 17.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = InterFamily,
        fontWeight = FontWeight.SemiBold,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.8.sp,
    ),
)

val OmniShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun OmniVaultTheme(
    themePreference: ThemePreference,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val useDark = when (themePreference) {
        ThemePreference.DARK -> true
        ThemePreference.LIGHT -> false
        ThemePreference.SYSTEM -> systemDark
    }
    val omniColors = if (useDark) DarkOmniColors else LightOmniColors
    val materialScheme = if (useDark) DarkMaterialScheme else LightMaterialScheme

    CompositionLocalProvider(LocalOmniColors provides omniColors) {
        MaterialTheme(
            colorScheme = materialScheme,
            typography = OmniTypography,
            shapes = OmniShapes,
            content = content,
        )
    }
}
