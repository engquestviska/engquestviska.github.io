package com.engquest.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.engquest.app.domain.Grade
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeTest {
    private fun contrast(a: Color, b: Color): Float { val x = a.luminance(); val y = b.luminance(); return (maxOf(x, y) + 0.05f) / (minOf(x, y) + 0.05f) }

    @Test fun grade10IsBlueAndGrade11IsTeal() {
        assertEquals(Color(0xFF1D4ED8), eqColors(Grade.G10).accent)
        assertEquals(Color(0xFF0F766E), eqColors(Grade.G11).accent)
    }

    @Test fun allTextIsEasyToRead() {
        for (g in Grade.entries) {
            val c = eqColors(g)
            val pairs = listOf(c.ink to c.bg, c.muted to c.bg, c.muted to c.card, c.accent to c.card, c.accent to c.bg, c.accent to c.accentSoft, Color.White to c.accent,
                Tint.greenInk to Tint.green, Tint.redInk to Tint.red, Tint.amberInk to Tint.amber, Tint.greyInk to Tint.grey, Tint.redInk to c.bg)
            for ((ink, bg) in pairs) assertTrue("$g $ink on $bg: ${contrast(ink, bg)}", contrast(ink, bg) >= 4.5f)
        }
    }
}
