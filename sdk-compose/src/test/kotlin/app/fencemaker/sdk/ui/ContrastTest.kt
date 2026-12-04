package app.fencemaker.sdk.ui

import androidx.compose.ui.graphics.Color
import kotlin.math.pow
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** WCAG 2.x contrast ratio: (L1 + 0.05) / (L2 + 0.05) with sRGB relative luminance. */
class ContrastTest {

    private fun lin(c: Float): Double = c.toDouble().let { if (it <= 0.03928) it / 12.92 else ((it + 0.055) / 1.055).pow(2.4) }
    private fun luminance(c: Color) = 0.2126 * lin(c.red) + 0.7152 * lin(c.green) + 0.0722 * lin(c.blue)
    private fun ratio(a: Color, b: Color): Double {
        val (hi, lo) = luminance(a).let { la -> luminance(b).let { lb -> if (la >= lb) la to lb else lb to la } }
        return (hi + 0.05) / (lo + 0.05)
    }

    @Test fun `formula sanity - black on white is 21 to 1`() {
        assertEquals(21.0, ratio(Color.Black, Color.White), 0.01)
    }

    @Test fun `dark textFaint meets 4_5 to 1 on every dark surface`() {
        val c = FmDarkColors
        for ((name, bg) in listOf("bg" to c.bg, "raised" to c.raised, "sunken" to c.sunken)) {
            val r = ratio(c.textFaint, bg)
            assertTrue("dark textFaint on $name = $r", r >= 4.5)
        }
    }

    @Test fun `light textFaint still meets 4_5 to 1 on every light surface`() {
        val c = FmLightColors
        for ((name, bg) in listOf("bg" to c.bg, "raised" to c.raised, "sunken" to c.sunken)) {
            val r = ratio(c.textFaint, bg)
            assertTrue("light textFaint on $name = $r", r >= 4.5)
        }
    }
}
