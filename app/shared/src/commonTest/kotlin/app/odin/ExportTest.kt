package app.odin

import app.odin.core.*
import app.odin.core.api.ApiResult
import app.odin.core.export.DocBlock
import app.odin.core.export.DocMaker
import app.odin.core.export.DocMarkdown
import app.odin.core.notebook.Page
import app.odin.core.notebook.Stories
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ExportTest {
    private val body = "# Llegada\n\nVen a @[Viejo nombre](n).\n\n> [!leer]\n> Huele a sal.\n\n> [!secreto] El faro\n> Es una trampa.\n\n> [!cd 15 Percepción]\n> Ven la sombra.\n\n| A | B |\n|---|---|\n| 1 | 2 |\n\n- [x] hecho\n- otro"
    private val c = Campaign(
        id = "c", name = "Marea", entries = listOf(
            Entry("n", Category.CHARACTER, "Ada", npc = NpcProfile(fields = mapOf("secret" to "es espía", "occupation" to "Farera"))),
            Entry("h", Category.CHARACTER, "Oculto", isPrivate = true),
            Entry("p", Category.PLAYER, "Bruna", stats = StatBlock(hitPoints = 22), player = PlayerProfile(story = "Nació en la costa."), body = "el DM sospecha de ella"),
        ),
        pages = listOf(Page("a", "Uno/Llegada.md", "Llegada", body = body), Page("b", "Uno/Parte 2/Salida.md", "Salida", body = "fin"), Page("z", "Dos.md", "Dos", private = true, body = "privado")),
        sessions = listOf(SessionLog(id = "s", number = 1, summary = "Llegaron.", openThreads = "El faro")),
    )

    @Test fun withoutSecretsNothingOfTheDmComesOut() {
        val open = DocMaker(c, players = true); val all = DocMaker(c, players = false)
        val mine = DocMarkdown.write(all.page("a")!!, all.c); val theirs = DocMarkdown.write(open.page("a")!!, open.c)
        assertTrue("trampa" in mine && "sombra" in mine && "CD 15 Percepción" in mine && "Ven a Ada." in mine, mine)
        assertTrue("Huele a sal" in theirs && "| 1 | 2 |" in theirs && "[x] hecho" in theirs, theirs)
        assertFalse("trampa" in theirs || "sombra" in theirs)
        val people = DocMarkdown.write(open.entries(Category.CHARACTER), open.c)
        assertTrue("Farera" in people); assertFalse("espía" in people || "Oculto" in people)
        assertNull(open.entry("h")); assertNull(open.page("z")); assertNull(open.form("h", true))
        assertFalse("sospecha" in DocMarkdown.write(open.entry("p")!!, open.c)); assertTrue("sospecha" in DocMarkdown.write(all.entry("p")!!, all.c))
        assertFalse("faro" in DocMarkdown.write(open.diary(), open.c)); assertTrue("faro" in DocMarkdown.write(all.diary(), all.c))
    }

    @Test fun aFolderBecomesABookWithItsPartsInOrder() {
        val d = DocMaker(c, false).notebook("Uno")
        assertEquals(listOf("Llegada", "Parte 2"), d.blocks.filterIsInstance<DocBlock.Heading>().filter { it.level == 1 }.map { it.text })
        assertTrue(DocMaker(c, false).notebook("").blocks.any { it is DocBlock.Heading && it.text == "Dos" })
    }

    @Test fun theFormHasEverySkillAndWhatWasWritten() {
        val f = DocMaker(c, false).form("p", compact = true)!!
        assertEquals(18, f.groups.first { it.title == "Habilidades" }.fields.size)
        assertTrue(f.groups.first { it.title == "Historia" }.text!!.startsWith("Nació"))
        assertEquals("22", f.groups.first { it.title == "Combate" }.fields.first { it.first == "PG máximos" }.second)
    }

    @Test fun aStoryIsAFolderWithGuidesThatDoNotCount() {
        val r = Stories.create(c, "Uno", Stories.shapes.first(), true, 1) as ApiResult.Ok
        val mine = r.campaign.pages.filter { it.path.startsWith("Uno 2/") } // la carpeta «Uno» ya existía
        assertEquals(9, mine.size); assertTrue(mine.all { "[!nota]" in it.body }); assertEquals(0, mine.sumOf { Stories.words(it.body) })
        assertEquals("El mundo de siempre", mine.minBy { it.order!! }.title)
        assertEquals(3, Stories.words("Hola, qué tal\n\n> [!nota] Guía\n> no cuenta"))
        assertEquals(1, (Stories.create(c, "", null, true, 1) as ApiResult.Ok).changes.size)
    }
}
