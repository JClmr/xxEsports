package jclm.sjz.xx.core.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme as materialDarkScheme
import androidx.compose.material3.lightColorScheme as materialLightScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import top.yukonga.miuix.kmp.theme.ColorSchemeMode
import top.yukonga.miuix.kmp.theme.Colors as MiuixColors
import top.yukonga.miuix.kmp.theme.MiuixTheme
import top.yukonga.miuix.kmp.theme.ThemeController
import top.yukonga.miuix.kmp.theme.darkColorScheme as miuixDarkScheme
import top.yukonga.miuix.kmp.theme.lightColorScheme as miuixLightScheme

@Immutable
data class XxPalette(
    val workbench: Boolean,
    val primary: Color,
    val onPrimary: Color,
    val secondary: Color,
    val background: Color,
    val surface: Color,
    val surfaceAlt: Color,
    val text: Color,
    val muted: Color,
    val line: Color,
    val success: Color,
    val warning: Color,
    val danger: Color,
    val heroStart: Color,
    val heroEnd: Color,
    val lime: Color,
    val ink: Color,
)

val ClientPalette = XxPalette(
    workbench = false,
    primary = Color(0xFFFF5B35),
    onPrimary = Color(0xFFFFFFFF),
    secondary = Color(0xFFF2B544),
    background = Color(0xFFFAF5EE),
    surface = Color(0xFFFFFCF8),
    surfaceAlt = Color(0xFFF2E9DF),
    text = Color(0xFF1D1815),
    muted = Color(0xFF7B6C62),
    line = Color(0xFFE8DCD1),
    success = Color(0xFF1F9D6A),
    warning = Color(0xFFD98422),
    danger = Color(0xFFD6453D),
    heroStart = Color(0xFF211A17),
    heroEnd = Color(0xFF4B2C1F),
    lime = Color(0xFFE7F7A9),
    ink = Color(0xFF201B18),
)

val WorkbenchPalette = XxPalette(
    workbench = true,
    primary = Color(0xFFC8F36A),
    onPrimary = Color(0xFF101A15),
    secondary = Color(0xFF65DCC8),
    background = Color(0xFF0B1220),
    surface = Color(0xFF121C2C),
    surfaceAlt = Color(0xFF1A2840),
    text = Color(0xFFF2F6FC),
    muted = Color(0xFF94A6BF),
    line = Color(0xFF253550),
    success = Color(0xFF5CE0A0),
    warning = Color(0xFFF7B955),
    danger = Color(0xFFFF7B72),
    heroStart = Color(0xFF172A3F),
    heroEnd = Color(0xFF253D2B),
    lime = Color(0xFFC8F36A),
    ink = Color(0xFF09101B),
)

val LocalXxPalette = staticCompositionLocalOf { ClientPalette }

private val XxTypography = Typography(
    displayLarge = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 36.sp, lineHeight = 42.sp, letterSpacing = (-0.8).sp),
    displaySmall = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 30.sp, lineHeight = 36.sp),
    headlineLarge = TextStyle(fontFamily = FontFamily.Serif, fontWeight = FontWeight.Bold, fontSize = 26.sp, lineHeight = 33.sp),
    headlineMedium = TextStyle(fontWeight = FontWeight.Bold, fontSize = 22.sp, lineHeight = 29.sp),
    titleLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 19.sp, lineHeight = 26.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 23.sp),
    titleSmall = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 22.sp),
    bodySmall = TextStyle(fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.SemiBold, fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 17.sp),
    labelSmall = TextStyle(fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 15.sp),
)

private fun brandedMiuixColors(p: XxPalette, dark: Boolean): MiuixColors {
    val base = if (dark) miuixDarkScheme() else miuixLightScheme()
    return base.copy(
        primary = p.primary,
        onPrimary = p.onPrimary,
        primaryVariant = p.primary,
        onPrimaryVariant = p.onPrimary,
        primaryContainer = p.primary.copy(alpha = if (dark) 0.22f else 0.12f),
        onPrimaryContainer = p.text,
        secondary = p.secondary,
        onSecondary = if (dark) p.ink else Color.White,
        secondaryVariant = p.secondary,
        onSecondaryVariant = p.text,
        secondaryContainer = p.surfaceAlt,
        onSecondaryContainer = p.text,
        background = p.background,
        onBackground = p.text,
        onBackgroundVariant = p.muted,
        surface = p.surface,
        onSurface = p.text,
        surfaceVariant = p.surfaceAlt,
        onSurfaceSecondary = p.muted,
        surfaceContainer = p.surface,
        onSurfaceContainer = p.text,
        surfaceContainerHigh = p.surfaceAlt,
        onSurfaceContainerHigh = p.text,
        surfaceContainerHighest = p.surfaceAlt,
        onSurfaceContainerHighest = p.text,
        outline = p.line,
        dividerLine = p.line,
        error = p.danger,
        onError = Color.White,
        errorContainer = p.danger.copy(alpha = 0.14f),
        onErrorContainer = p.danger,
    )
}

@Composable
fun XxTheme(workbench: Boolean = false, content: @Composable () -> Unit) {
    val palette = if (workbench) WorkbenchPalette else ClientPalette
    val controller = remember(workbench) {
        ThemeController(
            if (workbench) ColorSchemeMode.Dark else ColorSchemeMode.Light,
            lightColors = brandedMiuixColors(ClientPalette, dark = false),
            darkColors = brandedMiuixColors(WorkbenchPalette, dark = true),
        )
    }
    val colorScheme = if (workbench) {
        materialDarkScheme(
            primary = palette.primary, onPrimary = palette.onPrimary, secondary = palette.secondary,
            background = palette.background, onBackground = palette.text, surface = palette.surface,
            onSurface = palette.text, surfaceVariant = palette.surfaceAlt, onSurfaceVariant = palette.muted,
            outline = palette.line, error = palette.danger,
        )
    } else {
        materialLightScheme(
            primary = palette.primary, onPrimary = palette.onPrimary, secondary = palette.secondary,
            background = palette.background, onBackground = palette.text, surface = palette.surface,
            onSurface = palette.text, surfaceVariant = palette.surfaceAlt, onSurfaceVariant = palette.muted,
            outline = palette.line, error = palette.danger,
        )
    }
    CompositionLocalProvider(LocalXxPalette provides palette) {
        MiuixTheme(controller = controller) {
            MaterialTheme(colorScheme = colorScheme, typography = XxTypography, content = content)
        }
    }
}
