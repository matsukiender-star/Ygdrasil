package app.odin

import app.odin.core.contrastRatio
import app.odin.ui.kit.Accent
import app.odin.ui.kit.Backdrop
import app.odin.ui.kit.BaseTheme
import app.odin.ui.kit.CampaignTheme
import app.odin.ui.kit.EscapeStack
import app.odin.ui.kit.YgPalette
import app.odin.ui.kit.fanOffsets
import app.odin.ui.kit.horizontalFanOffsets
import app.odin.ui.kit.matchesQuery
import app.odin.ui.kit.paletteOf
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class KitTest {
    @Test
    fun contrastOfBlackOnWhiteIs21() = assertEquals(21.0, contrastRatio(0xFF000000, 0xFFFFFFFF), 0.01)

    @Test
    fun palettesAreReadable() {
        for (base in BaseTheme.entries) {
            val p = paletteOf(base)
            val pairs = listOf(
                p.text to p.bg, p.text to p.surface, p.muted to p.bg, p.muted to p.surface,
                p.accent to p.bg, p.accent to p.surface, p.onAccent to p.accent, p.danger to p.surface,
            )
            for ((fg, bg) in pairs) {
                assertTrue(contrastRatio(fg, bg) >= 4.5, "$base: ${fg.toString(16)} sobre ${bg.toString(16)}")
            }
        }
    }

    @Test
    fun everyAccentAndBackdropIsReadable() {
        for (base in BaseTheme.entries) for (accent in app.odin.ui.kit.Accent.entries) for (bd in app.odin.ui.kit.Backdrop.entries) {
            val p = paletteOf(base, accent, bd)
            val pairs = listOf(p.text to p.bg, p.text to p.surface, p.muted to p.bg, p.muted to p.surface,
                p.accent to p.bg, p.accent to p.surface, p.onAccent to p.accent, p.danger to p.surface,
                0xFFFFFFFF to p.barStart, 0xFFFFFFFF to p.barEnd, p.ok to p.bg, p.ok to p.surface)
            for ((fg, bg) in pairs) assertTrue(contrastRatio(fg, bg) >= 4.5, "$base $accent $bd: ${fg.toString(16)} sobre ${bg.toString(16)} = ${contrastRatio(fg, bg)}")
        }
    }

    @Test
    fun allPalettesTextAndMutedContrast() {
        val palettes = buildList<Pair<String, YgPalette>> {
            for (base in BaseTheme.entries) {
                add("base:$base" to paletteOf(base))
                for (accent in Accent.entries) for (bd in Backdrop.entries) {
                    add("$base/$accent/$bd" to paletteOf(base, accent, bd))
                }
                for (theme in CampaignTheme.entries) {
                    add("campaign:$base/$theme" to paletteOf(base, theme.accent, theme.backdrop))
                }
            }
        }
        for ((name, p) in palettes) {
            for ((fgName, fg) in listOf("text" to p.text, "muted" to p.muted)) {
                for ((bgName, bg) in listOf("bg" to p.bg, "surface" to p.surface)) {
                    val ratio = contrastRatio(fg, bg)
                    assertTrue(
                        ratio >= 4.5,
                        "$name: $fgName (${fg.toString(16)}) sobre $bgName (${bg.toString(16)}) = $ratio (< 4.5)",
                    )
                }
            }
        }
    }

    @Test
    fun paletteValuesFromDesign() {
        with(paletteOf(BaseTheme.DARK)) {
            assertEquals(0xFF141414, bg); assertEquals(0xFF232323, surface)
            assertEquals(0xFFDA8466, accent); assertEquals(0xFFE9E9E9, text)
        }
        with(paletteOf(BaseTheme.LIGHT)) {
            assertEquals(0xFFF5F7FA, bg); assertEquals(0xFFFFFFFF, surface)
            assertEquals(0xFFC33838, accent); assertEquals(0xFF212529, text)
        }
    }

    @Test
    fun escapeClosesOnlyTheTopmost() {
        val s = EscapeStack()
        val closed = mutableListOf<String>()
        s.push { closed += "ventana" }
        s.push { closed += "menú" }
        assertTrue(s.closeTop()); assertEquals(listOf("menú"), closed)
        assertTrue(s.closeTop()); assertEquals(listOf("menú", "ventana"), closed)
        assertFalse(s.closeTop())
    }

    @Test
    fun removedCloserIsSkipped() {
        val s = EscapeStack()
        var hit = false
        val t = s.push { hit = true }
        s.remove(t)
        assertFalse(s.closeTop()); assertFalse(hit)
    }

    @Test
    fun fanSpreadsOverTheTopFromLeftToRight() {
        val pts = fanOffsets(9, 100f)
        assertEquals(9, pts.size)
        assertEquals(-100f, pts.first().first, 0.01f)
        assertEquals(100f, pts.last().first, 0.01f)
        assertEquals(-100f, pts[4].second, 0.01f) // el del centro queda justo arriba
        assertTrue(pts.all { it.second <= 0.01f })
        assertEquals(listOf(0f to -100f), fanOffsets(1, 100f))
    }

    @Test
    fun horizontalFanIsCenteredSymmetrically() {
        val pts = horizontalFanOffsets(5, 80f)
        assertEquals(listOf(-160f, -80f, 0f, 80f, 160f), pts)
        assertEquals(listOf(0f), horizontalFanOffsets(1, 80f))
        assertEquals(emptyList(), horizontalFanOffsets(0, 80f))
    }

    @Test
    fun pickerSearchIgnoresCaseAndAccents() {
        assertTrue(matchesQuery("Elara Lunaverde", "elara"))
        assertTrue(matchesQuery("Iglesia del Alba", "ALBA"))
        assertTrue(matchesQuery("Facción del Río", "faccion rio"))
        assertFalse(matchesQuery("Lord Varn", "nyra"))
        assertTrue(matchesQuery("Lord Varn", "  "))
    }
}
