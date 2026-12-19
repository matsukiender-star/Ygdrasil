package app.odin.core.notebook

import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.Entry
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

class TemplatesTest {
    private val ids = listOf("lazy-dm", "tres-actos", "cinco-salas", "lugar", "faccion", "capitulo")
    private fun callouts(t: Template) = Blocks.parse(t.text).filterIsInstance<Block.Callout>()
    private val empty = Campaign(id = "c", name = "C")
    private val withNpc = empty.copy(entries = listOf(Entry(id = "npc-1", category = Category.CHARACTER, name = "Ilse Montaraz")))

    @Test fun sixBuiltIn() = assertEquals(ids, Templates.builtIn.map { it.id })

    @Test fun parseWithoutWarnings() {
        for (t in Templates.builtIn) {
            val page = PageFile.parse("libreta/${t.id}.md", t.text) { "b-x" }
            assertEquals(t.id, page.path.substringAfterLast('/').removeSuffix(".md"))
            assertTrue(page.body.isNotBlank())
        }
    }

    @Test fun questionsAndKinds() {
        for (t in Templates.builtIn) {
            val n = callouts(t).count { it.kind == CalloutKind.QUESTION }
            assertTrue(n in 3..6, "${t.id}: $n preguntas")
            assertFalse(callouts(t).any { it.id != null }, "${t.id} lleva ^b-")
        }
        for (id in listOf("lazy-dm", "tres-actos", "cinco-salas")) {
            val t = Templates.builtIn.first { it.id == id }
            assertTrue(t.forSession)
            val kinds = callouts(t).map { it.kind }.toSet()
            assertTrue(CalloutKind.READ in kinds && CalloutKind.CHECK in kinds && CalloutKind.ENCOUNTER in kinds, id)
        }
        val cap = Templates.builtIn.first { it.id == "capitulo" }
        assertFalse(cap.forSession)
        assertTrue(callouts(cap).all { it.kind == CalloutKind.QUESTION })
    }

    @Test fun noVosotros() {
        for (t in Templates.builtIn) assertFalse(t.text.contains("vosotros", true), t.id)
    }

    @Test fun fillWithNpc() {
        val t = Templates.builtIn.first { it.id == "lazy-dm" }
        val out = Templates.fill(t, withNpc, Random(1), 0L)
        assertTrue(out.contains("@[Ilse Montaraz](npc-1)"))
        assertFalse(out.contains("{"))
    }

    @Test fun fillEmptyCampaignLeavesNoMarkers() {
        for (t in Templates.builtIn) {
            val out = Templates.fill(t, empty, Random(1), 0L)
            assertFalse(out.contains("{") || out.contains("}"), t.id)
            assertFalse(out.lines().any { it.contains("  ") && !it.startsWith(" ") && !it.startsWith(">") }, t.id)
        }
    }

    @Test fun sameSeedSameText() {
        val t = Templates.builtIn.first { it.id == "tres-actos" }
        assertEquals(Templates.fill(t, withNpc, Random(7), 0L), Templates.fill(t, withNpc, Random(7), 0L))
    }

    @Test fun dateMarker() {
        val t = Template("x", "X", false, "Hoy {fecha}")
        assertEquals("Hoy 2026-12-19", Templates.fill(t, empty, Random(1), 1_797_681_600_000L))
    }

    @Test fun fromCampaign() {
        val l = Templates.fromCampaign(mapOf("plantillas/mi-sesion.md" to "> [!leer]\n> hola\n", "otro/x.md" to "x", "plantillas/nota.txt" to "x"))
        assertEquals(1, l.size)
        assertEquals("mi-sesion", l[0].id)
        assertTrue(l[0].forSession)
        assertNotNull(l[0].title)
    }
}
