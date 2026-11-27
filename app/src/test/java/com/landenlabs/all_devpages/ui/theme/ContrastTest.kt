package com.landenlabs.all_devpages.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class ContrastTest {

    @Test fun blackOnWhiteIs21() = assertEquals(21.0, contrastRatio(Color.Black, Color.White), 0.01)

    @Test fun sameColorIs1() = assertEquals(1.0, contrastRatio(Color.Gray, Color.Gray), 0.001)

    /** The exact failure reported from the tablet: blue values on a grey card. */
    @Test fun reportedBlueOnGreyIsFixed() {
        val blue = Color(0xFF387AFF); val grey = Color(0xFF4D4D52)
        assertTrue(contrastRatio(blue, grey) < Wcag.AA_TEXT)
        val fixed = blue.ensureContrast(grey, Wcag.AA_TEXT)
        assertTrue("got ${contrastRatio(fixed, grey)}", contrastRatio(fixed, grey) >= Wcag.AA_TEXT)
    }

    @Test fun ensureContrastAlwaysReachesTarget() {
        val rnd = Random(42)
        repeat(2000) {
            val fg = Color(rnd.nextFloat(), rnd.nextFloat(), rnd.nextFloat())
            val bg = Color(rnd.nextFloat(), rnd.nextFloat(), rnd.nextFloat())
            val out = fg.ensureContrast(bg, Wcag.AA_TEXT)
            assertTrue("fg=$fg bg=$bg -> ${contrastRatio(out, bg)}", contrastRatio(out, bg) >= Wcag.AA_TEXT - 1e-6)
        }
    }

    private fun check(name: String, scheme: ColorScheme, dark: Boolean, min: Double) {
        val s = scheme.withMinContrast(min)
        val card = if (dark) s.surfaceContainer else s.surfaceContainerLowest
        s.textPairs(card).forEach { (label, fg, bg) ->
            val r = contrastRatio(fg, bg)
            assertTrue("$name: $label = ${"%.2f".format(r)} < $min", r >= min - 1e-6)
        }
    }

    @Test fun brandLightMeetsAA() = check("brand light", LightBrand, false, Wcag.AA_TEXT)
    @Test fun brandDarkMeetsAA() = check("brand dark", DarkBrand, true, Wcag.AA_TEXT)
    @Test fun highContrastLightMeetsAAA() = check("hc light", LightHighContrast, false, Wcag.AAA_TEXT)
    @Test fun highContrastDarkMeetsAAA() = check("hc dark", DarkHighContrast, true, Wcag.AAA_TEXT)

    @Test fun searchHighlightsMeetAA() {
        assertTrue(contrastRatio(Color.Black, Color(0xFFFFD54F)) >= Wcag.AA_TEXT)
        assertTrue(contrastRatio(Color.White, Color(0xFFB3360C)) >= Wcag.AA_TEXT)
        assertTrue(contrastRatio(Color.White, Color(0xFF7A2600)) >= Wcag.AAA_TEXT)
    }
}
