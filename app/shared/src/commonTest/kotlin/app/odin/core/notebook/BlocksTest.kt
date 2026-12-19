package app.odin.core.notebook

import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.Entry
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class BlocksTest {
    private val body = "Intro\n\n> [!leer] Niebla\n> Sal y brea ^b-a81\n\n> [!cd 15 Percepción] Ruido\n> Ven a Tadeo\n\nFin\n"

    @Test fun parseKinds() {
        val bs = Blocks.parse(body)
        val callouts = bs.filterIsInstance<Block.Callout>()
        assertEquals(listOf(CalloutKind.READ, CalloutKind.CHECK), callouts.map { it.kind })
        assertEquals("b-a81", callouts[0].id)
        assertEquals("Niebla", callouts[0].title)
        assertEquals("Sal y brea", callouts[0].content)
        assertNull(callouts[1].id)
        assertEquals(body, bs.joinToString("") { body.substring(it.start, it.end) })
    }

    @Test fun duplicateIdChangesOnlySecond() {
        val b = "> [!nota] A\n> x ^b-a81\n\n> [!nota] B\n> y ^b-a81\n"
        var n = 0
        val out = Blocks.ensureIds(b) { "b-n${n++}" }
        assertEquals("> [!nota] A\n> x ^b-a81\n\n> [!nota] B\n> y ^b-n0\n", out)
    }

    @Test fun missingIdAdded() {
        val out = Blocks.ensureIds("> [!secreto]\n> algo\n\ntexto\n") { "b-z" }
        assertEquals("> [!secreto]\n> algo ^b-z\n\ntexto\n", out)
    }

    @Test fun unknownCalloutUntouched() {
        val b = "> [!warning] Ojo\n> cuidado\n"
        assertEquals(b, Blocks.ensureIds(b) { "b-z" })
        val c = Blocks.parse(b).first() as Block.Callout
        assertEquals(CalloutKind.OTHER, c.kind)
    }

    @Test fun checkParsed() {
        val c = Blocks.parse("> [!cd 15 Percepción] Ruido\n> x\n").first()
        assertEquals(Check(15, "Percepción"), Blocks.check(c))
        assertNull(Blocks.check(Blocks.parse("> [!cd] Ruido\n").first()))
        assertNull(Blocks.check(Blocks.parse("> [!leer] x\n").first()))
    }

    @Test fun calloutInsideCodeFenceIgnored() {
        val b = "```\n> [!secreto] no\n> x\n```\n"
        assertTrue(Blocks.parse(b).none { it is Block.Callout })
        assertEquals(b, Blocks.ensureIds(b) { "b-z" })
    }

    @Test fun encounterCreatures() {
        val b = "> [!encuentro] Emboscada\n> - 3 × @[Lobo](cri-lobo)\n> - 1 × @[Bandido]\n> - 2 × @[Nadie] ^b-a84\n"
        val c = Campaign(id = "c", name = "C", entries = listOf(Entry(id = "cri-bandido", category = Category.CHARACTER, name = "Bandido")))
        assertEquals(listOf(3 to "cri-lobo", 1 to "cri-bandido"), Blocks.encounterCreatures(Blocks.parse(b).first(), c))
    }
}
