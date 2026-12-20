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

    @Test fun checkBothFormatsWithId() {
        val oldMultiline = "> [!cd 15 Percepción]\n> Ven a Tadeo ^b-a81\n"
        val oldWithTitle = "> [!cd 15 Percepción] Ruido\n> Ven a Tadeo ^b-a82\n"
        val newMultiline = "> [!cd] 15 Percepción\n> Ven a Tadeo ^b-a83\n"
        val newSingleLine = "> [!cd] 15 Percepción ^b-a84\n"

        val parsed = listOf(oldMultiline, oldWithTitle, newMultiline, newSingleLine)
            .map { Blocks.parse(it).first() as Block.Callout }

        assertEquals(listOf("b-a81", "b-a82", "b-a83", "b-a84"), parsed.map { it.id })
        parsed.forEach {
            assertEquals(CalloutKind.CHECK, it.kind)
            assertEquals(Check(15, "Percepción"), Blocks.check(it))
        }
    }

    @Test fun markdownRoundTripExact() {
        val doc = """
            # Puerto Gris

            Intro con @[Ilse](npc-ilse) y *cursiva*.

            > [!leer] Niebla
            > Sal y brea ^b-r01

            > [!cd 15 Percepción]
            > Ven a Tadeo ^b-c01

            > [!cd] 15 Percepción
            > Oyen pasos en el muelle ^b-c02

            > [!cd] 15 Percepción ^b-c03

            > [!secreto] Llave
            > Está bajo la tabla ^b-s01

            > [!encuentro] Muelle
            > - 2 × @[Lobo](cri-lobo) ^b-e01

            > [!nota] Recordar
            > Llevar cuerda ^b-n01

            > [!pregunta]
            > ¿Abren la compuerta? ^b-q01

            > [!warning] Ojo
            > Esto no se toca

            ```
            > [!secreto] Dentro de código
            > No debe parsearse
            ```

            | Columna | Valor |
            | --- | --- |
            | Pista | 15 |
        """.trimIndent() + "\n"

        val bs = Blocks.parse(doc)
        assertEquals(doc, bs.joinToString("") { doc.substring(it.start, it.end) })
        assertEquals(doc, Blocks.ensureIds(doc) { "b-extra" })

        val noTrailingNewline = doc.trimEnd('\n')
        val bs2 = Blocks.parse(noTrailingNewline)
        assertEquals(noTrailingNewline, bs2.joinToString("") { noTrailingNewline.substring(it.start, it.end) })
        assertEquals(noTrailingNewline, Blocks.ensureIds(noTrailingNewline) { "b-extra" })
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
