package app.fencemaker.sdk.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

/**
 * Fencemaker design tokens, one set per theme, with the same roles in both. Light values are DRAFT;
 * every text/accent/warn/err pairing on bg, raised and sunken is >= 4.5:1 (checked), accent buttons use [onAccent].
 */
data class FmColors(
    val bg: Color,
    val raised: Color,
    val sunken: Color,
    val line: Color,
    val lineStrong: Color,
    val text: Color,
    val textDim: Color,
    val textFaint: Color,
    val accent: Color,
    val accentDim: Color,
    val accentWash: Color,
    val accentWashStrong: Color,
    val onAccent: Color,
    val warn: Color,
    val warnWash: Color,
    val err: Color,
    val errWash: Color,
    val isDark: Boolean,
)

val FmDarkColors = FmColors(
    bg = Color(0xFF0A0D0C), raised = Color(0xFF101513), sunken = Color(0xFF070908),
    line = Color(0xFF1D2622), lineStrong = Color(0xFF2A3630),
    text = Color(0xFFE9EFEC), textDim = Color(0xFF8B978F), textFaint = Color(0xFF76827B),
    accent = Color(0xFF34D399), accentDim = Color(0xFF1F8F6C),
    accentWash = Color(0x1A34D399), accentWashStrong = Color(0x2E34D399),
    onAccent = Color(0xFF06120D),
    warn = Color(0xFFE8B949), warnWash = Color(0x1FE8B949),
    err = Color(0xFFE8695A), errWash = Color(0x1FE8695A),
    isDark = true,
)

val FmLightColors = FmColors(
    bg = Color(0xFFF6F8F7), raised = Color(0xFFFFFFFF), sunken = Color(0xFFEBF0EE),
    line = Color(0xFFDFE6E2), lineStrong = Color(0xFFC3CEC8),
    text = Color(0xFF0C1512), textDim = Color(0xFF46544D), textFaint = Color(0xFF5F6D66),
    accent = Color(0xFF0B7A57), accentDim = Color(0xFF7CC9AC),
    accentWash = Color(0x140B7A57), accentWashStrong = Color(0x290B7A57),
    onAccent = Color(0xFFFFFFFF),
    warn = Color(0xFF8A5A00), warnWash = Color(0x1F8A5A00),
    err = Color(0xFFB3372A), errWash = Color(0x1AB3372A),
    isDark = false,
)

val LocalFmColors = staticCompositionLocalOf { FmDarkColors }

object Fm {
    val colors: FmColors @Composable @ReadOnlyComposable get() = LocalFmColors.current
    val sans: FontFamily = FontFamily.SansSerif // Inter bundling deferred; system sans is the sanctioned fallback.
    val mono: FontFamily = FontFamily.Monospace // JetBrains Mono likewise.
}

/**
 * Host apps re-skin the components by passing [accent] once. Washes derive from it; [onAccent] stays readable.
 */
@Composable
fun FencemakerTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    accent: Color? = null,
    content: @Composable () -> Unit,
) {
    val base = if (darkTheme) FmDarkColors else FmLightColors
    val colors = if (accent == null) base else base.copy(
        accent = accent,
        accentDim = accent.copy(alpha = 0.6f),
        accentWash = accent.copy(alpha = 0.10f),
        accentWashStrong = accent.copy(alpha = 0.18f),
        onAccent = if (accent.luminanceApprox() > 0.4f) Color(0xFF06120D) else Color.White,
    )
    val scheme = if (darkTheme) {
        darkColorScheme(
            primary = colors.accent, onPrimary = colors.onAccent, background = colors.bg, onBackground = colors.text,
            surface = colors.raised, onSurface = colors.text, surfaceVariant = colors.sunken, onSurfaceVariant = colors.textDim,
            outline = colors.line, outlineVariant = colors.lineStrong, error = colors.err,
        )
    } else {
        lightColorScheme(
            primary = colors.accent, onPrimary = colors.onAccent, background = colors.bg, onBackground = colors.text,
            surface = colors.raised, onSurface = colors.text, surfaceVariant = colors.sunken, onSurfaceVariant = colors.textDim,
            outline = colors.line, outlineVariant = colors.lineStrong, error = colors.err,
        )
    }
    CompositionLocalProvider(LocalFmColors provides colors) {
        MaterialTheme(colorScheme = scheme, typography = fmTypography(), content = content)
    }
}

private fun Color.luminanceApprox(): Float = 0.2126f * red + 0.7152f * green + 0.0722f * blue

private fun fmTypography(): Typography {
    val base = TextStyle(fontFamily = Fm.sans)
    return Typography(
        headlineMedium = base.copy(fontSize = 26.sp, fontWeight = FontWeight.Bold, lineHeight = 32.sp),
        titleMedium = base.copy(fontSize = 15.sp, fontWeight = FontWeight.SemiBold),
        bodyMedium = base.copy(fontSize = 14.sp, lineHeight = 21.sp),
        bodySmall = base.copy(fontSize = 12.sp, lineHeight = 17.sp),
        labelSmall = TextStyle(fontFamily = Fm.mono, fontSize = 10.5.sp, letterSpacing = 0.8.sp, fontWeight = FontWeight.Medium),
    )
}
