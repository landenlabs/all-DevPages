package com.landenlabs.all_devpages.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp
import androidx.core.view.WindowCompat

enum class ThemeMode(val label: String) { SYSTEM("System"), LIGHT("Light"), DARK("Dark") }

enum class Palette(val label: String, val description: String) {
    DYNAMIC("Dynamic", "Colors from your wallpaper (Android 12+), adjusted to WCAG AA"),
    BRAND("DevPages teal", "Fixed brand colors, WCAG AA"),
    HIGH_CONTRAST("High contrast", "Black / white with strong accents, WCAG AAA (7:1)"),
}

// ---- Brand palettes --------------------------------------------------------------------------

internal val LightBrand = lightColorScheme(
    primary = Color(0xFF0E6B60), onPrimary = Color.White,
    primaryContainer = Color(0xFFB9E5DD), onPrimaryContainer = Color(0xFF00201C),
    secondary = Color(0xFF4A635F), secondaryContainer = Color(0xFFCDE8E2), onSecondaryContainer = Color(0xFF06201C),
    tertiary = Color(0xFF46617A), tertiaryContainer = Color(0xFFCDE5FF), onTertiaryContainer = Color(0xFF001D32),
    background = Color(0xFFF6FAF9), onBackground = Color(0xFF172322),
    surface = Color(0xFFF6FAF9), onSurface = Color(0xFF172322),
    surfaceVariant = Color(0xFFDAE5E2), onSurfaceVariant = Color(0xFF3F4947),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF0F5F4),
    surfaceContainer = Color(0xFFEAF0EE), surfaceContainerHigh = Color(0xFFE4EAE9), surfaceContainerHighest = Color(0xFFDEE4E3),
    outline = Color(0xFF6F7977), outlineVariant = Color(0xFFBEC9C6),
)
internal val DarkBrand = darkColorScheme(
    primary = Color(0xFF84D5C7), onPrimary = Color(0xFF003731),
    primaryContainer = Color(0xFF005047), onPrimaryContainer = Color(0xFFA0F2E3),
    secondary = Color(0xFFB1CCC6), secondaryContainer = Color(0xFF334B47), onSecondaryContainer = Color(0xFFCDE8E2),
    tertiary = Color(0xFFADCAE6), tertiaryContainer = Color(0xFF2E4961), onTertiaryContainer = Color(0xFFCDE5FF),
    background = Color(0xFF0F1514), onBackground = Color(0xFFDDE4E2),
    surface = Color(0xFF0F1514), onSurface = Color(0xFFDDE4E2),
    surfaceVariant = Color(0xFF3F4947), onSurfaceVariant = Color(0xFFBEC9C6),
    surfaceContainerLowest = Color(0xFF0A0F0E), surfaceContainerLow = Color(0xFF171D1C),
    surfaceContainer = Color(0xFF1B2120), surfaceContainerHigh = Color(0xFF252B2A), surfaceContainerHighest = Color(0xFF303635),
    outline = Color(0xFF889391), outlineVariant = Color(0xFF3F4947),
)

// ---- High contrast palettes (targets 7:1 for text) --------------------------------------------

internal val LightHighContrast = lightColorScheme(
    primary = Color(0xFF00307F), onPrimary = Color.White,
    primaryContainer = Color(0xFF00307F), onPrimaryContainer = Color.White,
    secondary = Color(0xFF1A1A1A), onSecondary = Color.White,
    secondaryContainer = Color(0xFFD0DCFF), onSecondaryContainer = Color.Black,
    tertiary = Color(0xFF5A1A00), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE0B2), onTertiaryContainer = Color.Black,
    error = Color(0xFF8C0009), onError = Color.White, errorContainer = Color(0xFF8C0009), onErrorContainer = Color.White,
    // Light grey page so white cards have visible edges.
    background = Color(0xFFE6E6E6), onBackground = Color.Black,
    surface = Color(0xFFE6E6E6), onSurface = Color.Black,
    surfaceVariant = Color(0xFFDADADA), onSurfaceVariant = Color(0xFF1A1A1A),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF5F5F5),
    surfaceContainer = Color(0xFFF0F0F0), surfaceContainerHigh = Color(0xFFDCDCDC), surfaceContainerHighest = Color(0xFFD0D0D0),
    outline = Color(0xFF000000), outlineVariant = Color(0xFF4D4D4D),
    inverseSurface = Color.Black, inverseOnSurface = Color.White, inversePrimary = Color(0xFFFFE24D),
)
internal val DarkHighContrast = darkColorScheme(
    primary = Color(0xFFFFE24D), onPrimary = Color.Black,
    primaryContainer = Color(0xFFFFE24D), onPrimaryContainer = Color.Black,
    secondary = Color(0xFFF2F2F2), onSecondary = Color.Black,
    secondaryContainer = Color(0xFF3D3D3D), onSecondaryContainer = Color.White,
    tertiary = Color(0xFF8CE9FF), onTertiary = Color.Black,
    tertiaryContainer = Color(0xFF003747), onTertiaryContainer = Color.White,
    error = Color(0xFFFFB4AB), onError = Color.Black, errorContainer = Color(0xFFFFB4AB), onErrorContainer = Color.Black,
    background = Color.Black, onBackground = Color.White,
    surface = Color.Black, onSurface = Color.White,
    surfaceVariant = Color(0xFF262626), onSurfaceVariant = Color(0xFFF0F0F0),
    surfaceContainerLowest = Color.Black, surfaceContainerLow = Color(0xFF121212),
    surfaceContainer = Color(0xFF202020), surfaceContainerHigh = Color(0xFF2C2C2C), surfaceContainerHighest = Color(0xFF383838),
    outline = Color.White, outlineVariant = Color(0xFFB3B3B3),
    inverseSurface = Color.White, inverseOnSurface = Color.Black, inversePrimary = Color(0xFF00307F),
)

/** Extra colors not in the Material scheme: search highlight, charts, tiles. */
@Immutable
data class DevColors(
    val match: Color,
    val onMatch: Color,
    val currentMatch: Color,
    val onCurrentMatch: Color,
    val series: List<Color>,
    val tileTints: List<Color>,
    val live: Color,
    val dark: Boolean,
    val highContrast: Boolean,
    /** Minimum text contrast this theme guarantees (4.5 AA, 7 AAA). */
    val minText: Double,
    val paletteLabel: String,
)

private val LightSeries = listOf(Color(0xFFC62828), Color(0xFF2E7D32), Color(0xFF1565C0), Color(0xFF7B1FA2), Color(0xFFE65100))
private val DarkSeries = listOf(Color(0xFFFF8A80), Color(0xFFA5D6A7), Color(0xFF90CAF9), Color(0xFFCE93D8), Color(0xFFFFCC80))

private fun devColors(scheme: ColorScheme, dark: Boolean, hc: Boolean, paletteLabel: String = ""): DevColors {
    val minText = if (hc) Wcag.AAA_TEXT else Wcag.AA_TEXT
    val card = if (dark) scheme.surfaceContainer else scheme.surfaceContainerLowest
    val tiles = if (hc) List(6) { card }
    else if (dark) listOf(Color(0xFF1F3A2B), Color(0xFF262D4D), Color(0xFF3F2D20), Color(0xFF3A2A3B), Color(0xFF1E3540), Color(0xFF39351E))
    else listOf(Color(0xFFD7F0E0), Color(0xFFDDE3FF), Color(0xFFFFE3CF), Color(0xFFF2DCF3), Color(0xFFD5EEF7), Color(0xFFF4ECC8))
    // Chart lines and icons are UI graphics: they need 3:1 against the card (WCAG 1.4.11).
    val series = (if (dark) DarkSeries else LightSeries).map { it.ensureContrast(listOf(card) + tiles, if (hc) Wcag.AA_TEXT else Wcag.UI_GRAPHIC) }
    return DevColors(
        match = Color(0xFFFFD54F), onMatch = Color.Black,               // 14.9:1
        // White on deep orange: 6.1:1 (AA); the darker high-contrast variant is 10:1 (AAA).
        currentMatch = if (hc) Color(0xFF7A2600) else Color(0xFFB3360C), onCurrentMatch = Color.White,
        series = series, tileTints = tiles,
        live = (if (dark) Color(0xFFA5D6A7) else Color(0xFF1B5E20)).ensureContrast(scheme.surfaces(), minText),
        dark = dark, highContrast = hc, minText = minText, paletteLabel = paletteLabel,
    )
}

val LocalDevColors = staticCompositionLocalOf { devColors(LightBrand, dark = false, hc = false) }

/** Monospace used for values (borrowed from the "Inspector" option). */
val MonoFamily = FontFamily.Monospace
val ValueTextStyle = TextStyle(fontFamily = MonoFamily, fontSize = 13.sp)

/** Builds the final scheme for a mode + palette, with contrast enforced. */
fun buildScheme(context: android.content.Context, dark: Boolean, palette: Palette): ColorScheme {
    val base = when (palette) {
        Palette.DYNAMIC -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        } else if (dark) DarkBrand else LightBrand
        Palette.BRAND -> if (dark) DarkBrand else LightBrand
        Palette.HIGH_CONTRAST -> if (dark) DarkHighContrast else LightHighContrast
    }
    return base.withMinContrast(if (palette == Palette.HIGH_CONTRAST) Wcag.AAA_TEXT else Wcag.AA_TEXT)
}

@Composable
fun DevPagesTheme(
    mode: ThemeMode = ThemeMode.SYSTEM,
    palette: Palette = Palette.DYNAMIC,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val dark = when (mode) { ThemeMode.SYSTEM -> isSystemInDarkTheme(); ThemeMode.LIGHT -> false; ThemeMode.DARK -> true }
    val hc = palette == Palette.HIGH_CONTRAST
    val scheme = remember(dark, palette) { buildScheme(context, dark, palette) }
    val label = if (palette == Palette.DYNAMIC && Build.VERSION.SDK_INT < 31) "DevPages teal (no dynamic color)" else palette.label
    val dev = remember(scheme, dark, hc) { devColors(scheme, dark, hc, "$label · ${if (dark) "dark" else "light"}") }

    // Status / navigation bar icons must follow the app theme, not the system theme.
    val view = LocalView.current
    if (!view.isInEditMode) SideEffect {
        (view.context as? Activity)?.window?.let { w ->
            WindowCompat.getInsetsController(w, view).apply {
                isAppearanceLightStatusBars = !dark
                isAppearanceLightNavigationBars = !dark
            }
        }
    }
    CompositionLocalProvider(LocalDevColors provides dev) {
        MaterialTheme(colorScheme = scheme, typography = Typography(), content = content)
    }
}

/** Card background: white on light surfaces, a raised container on dark ones. */
@Composable
fun cardColor(): Color = if (LocalDevColors.current.dark) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.surfaceContainerLowest

/**
 * Background for rows revealed by expanding a group, one surface step away from [cardColor]
 * per nesting level (lighter on dark themes, darker on light ones). Level 0 is the card itself.
 */
@Composable
fun nestedCardColor(level: Int): Color {
    val s = MaterialTheme.colorScheme
    return when {
        level <= 0 -> cardColor()
        LocalDevColors.current.dark -> if (level == 1) s.surfaceContainerHigh else s.surfaceContainerHighest
        else -> if (level == 1) s.surfaceContainerLow else s.surfaceContainer
    }
}
