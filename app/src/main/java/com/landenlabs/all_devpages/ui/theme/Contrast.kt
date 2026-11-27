package com.landenlabs.all_devpages.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import kotlin.math.pow

/**
 * WCAG 2.2 contrast helpers.
 *  - AA:  4.5:1 normal text, 3:1 large text and UI graphics (icons, chart lines, borders)
 *  - AAA: 7:1 normal text, 4.5:1 large text
 */
object Wcag {
    const val AA_TEXT = 4.5
    const val AA_LARGE = 3.0
    const val AAA_TEXT = 7.0
    const val UI_GRAPHIC = 3.0

    fun grade(ratio: Double) = when {
        ratio >= AAA_TEXT -> "AAA"
        ratio >= AA_TEXT -> "AA"
        ratio >= AA_LARGE -> "AA large"
        else -> "FAIL"
    }
}

/** WCAG relative luminance of an sRGB color (alpha ignored). */
fun Color.relativeLuminance(): Double {
    fun ch(v: Float): Double = if (v <= 0.03928f) v / 12.92 else ((v + 0.055) / 1.055).pow(2.4)
    return 0.2126 * ch(red) + 0.7152 * ch(green) + 0.0722 * ch(blue)
}

fun contrastRatio(a: Color, b: Color): Double {
    val la = a.relativeLuminance(); val lb = b.relativeLuminance()
    return (maxOf(la, lb) + 0.05) / (minOf(la, lb) + 0.05)
}

/**
 * Returns this color, moved toward black or white just enough to reach [minRatio] against every
 * color in [backgrounds]. Keeps the hue as much as possible; falls back to pure black/white.
 */
fun Color.ensureContrast(backgrounds: List<Color>, minRatio: Double): Color {
    fun worst(c: Color) = backgrounds.minOf { contrastRatio(c, it) }
    if (worst(this) >= minRatio) return this
    val avgLum = backgrounds.map { it.relativeLuminance() }.average()
    // Light backgrounds -> darken text; dark backgrounds -> lighten text. Try both, keep the better.
    val targets = if (avgLum > 0.18) listOf(Color.Black, Color.White) else listOf(Color.White, Color.Black)
    for (t in targets) {
        for (i in 1..40) {
            val c = lerp(this, t, i / 40f)
            if (worst(c) >= minRatio) return c.copy(alpha = alpha)
        }
    }
    return if (worst(Color.Black) > worst(Color.White)) Color.Black else Color.White
}

fun Color.ensureContrast(background: Color, minRatio: Double) = ensureContrast(listOf(background), minRatio)

/** Every surface a text role may be drawn on. */
fun ColorScheme.surfaces(): List<Color> = listOf(
    surface, background, surfaceContainerLowest, surfaceContainerLow, surfaceContainer,
    surfaceContainerHigh, surfaceContainerHighest,
)

/**
 * Adjusts text / icon roles so they reach [textRatio] on all surfaces, "on" colors reach
 * [textRatio] on their containers, and outlines reach the 3:1 UI-graphic minimum.
 * Works for any scheme, including wallpaper-derived dynamic color.
 */
fun ColorScheme.withMinContrast(textRatio: Double): ColorScheme {
    val bgs = surfaces()
    val p = primary.ensureContrast(bgs, textRatio)
    val s = secondary.ensureContrast(bgs, textRatio)
    val t = tertiary.ensureContrast(bgs, textRatio)
    val e = error.ensureContrast(bgs, textRatio)
    return copy(
        primary = p, secondary = s, tertiary = t, error = e,
        onPrimary = onPrimary.ensureContrast(p, textRatio),
        onSecondary = onSecondary.ensureContrast(s, textRatio),
        onTertiary = onTertiary.ensureContrast(t, textRatio),
        onError = onError.ensureContrast(e, textRatio),
        onSurface = onSurface.ensureContrast(bgs, textRatio),
        onBackground = onBackground.ensureContrast(bgs, textRatio),
        onSurfaceVariant = onSurfaceVariant.ensureContrast(bgs, textRatio),
        onPrimaryContainer = onPrimaryContainer.ensureContrast(primaryContainer, textRatio),
        onSecondaryContainer = onSecondaryContainer.ensureContrast(secondaryContainer, textRatio),
        onTertiaryContainer = onTertiaryContainer.ensureContrast(tertiaryContainer, textRatio),
        onErrorContainer = onErrorContainer.ensureContrast(errorContainer, textRatio),
        outline = outline.ensureContrast(bgs, Wcag.UI_GRAPHIC),
    )
}

/** The pairs the app actually draws, for the in-app contrast report and unit tests. */
fun ColorScheme.textPairs(card: Color): List<Triple<String, Color, Color>> = listOf(
    Triple("Value text (primary) on card", primary, card),
    Triple("Label (onSurfaceVariant) on card", onSurfaceVariant, card),
    Triple("Body (onSurface) on surface", onSurface, surface),
    Triple("Section title (primary) on surface", primary, surface),
    Triple("Selected page (onSecondaryContainer)", onSecondaryContainer, secondaryContainer),
    Triple("Badge / chip (onPrimaryContainer)", onPrimaryContainer, primaryContainer),
    Triple("Button text (onPrimary)", onPrimary, primary),
    Triple("Note (onTertiaryContainer)", onTertiaryContainer, tertiaryContainer),
    Triple("Error on surface", error, surface),
)
