package app.odin.core.mcp

import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.Entry
import app.odin.core.NpcProfile
import app.odin.core.Relation
import app.odin.core.RelationKind
import app.odin.core.api.ApiResult
import app.odin.core.api.Audience
import app.odin.core.notebook.Page
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertTrue

class McpToolsTest {
    private val c = Campaign(
        id = "c", name = "Más allá del alba",
        entries = listOf(
            Entry("e1", Category.CHARACTER, "Kael", summary = "Herrero", npc = NpcProfile(fields = mapOf("bio" to "Nació en Alba", "voz" to "Grave"))),
            Entry("e2", Category.CHARACTER, "Villano", summary = "FRASE_PRIVADA", isPrivate = true),
            Entry("e3", Category.PLACE, "Alba"),
        ),
        relations = listOf(Relation("r1", "e1", "e2", RelationKind.entries.first())),
        pages = listOf(Page("pg-1", "Mundo/Intro.md", "Intro", body = "Hola\n> [!secreto] T ^b-s1\n> FRASE_SECRETA\n\nFin")),
    )

    private fun args(vararg p: Pair<String, String>) = JsonObject(p.associate { it.first to JsonPrimitive(it.second) })
    private fun call(name: String, a: JsonObject = JsonObject(emptyMap()), aud: Audience = Audience.DM, write: Boolean = true) =
        McpTools.call(name, a, c, aud, write)
    private fun textOf(o: McpOut) = assertIs<McpOut.Text>(o).text
    private fun apply(o: McpOut): Campaign = assertIs<ApiResult.Ok>(assertIs<McpOut.Write>(o).op(c, 1L)).campaign

    @Test fun readsWork() {
        assertTrue("\"Kael\"" in textOf(call("list_entries", args("category" to "character"))))
        assertTrue("Nació en Alba" in textOf(call("get_entry", args("id" to "e1"))))
        assertTrue("\"folders\":[\"Mundo\"]" in textOf(call("campaign_overview")))
        assertTrue("Intro" in textOf(call("search", args("query" to "hola"))))
        assertTrue("\"r1\"" in textOf(call("list_relations", args("entryId" to "e1"))))
    }

    @Test fun mesaAudienceHidesSecrets() {
        val all = listOf(
            call("list_entries", aud = Audience.MESA), call("get_page", args("id" to "pg-1"), Audience.MESA),
            call("list_relations", aud = Audience.MESA), call("search", args("query" to "villano"), Audience.MESA),
        ).joinToString { textOf(it) }
        assertFalse("FRASE_PRIVADA" in all); assertFalse("FRASE_SECRETA" in all); assertFalse("Villano" in all); assertFalse("r1" in all)
        assertIs<McpOut.Fail>(call("get_entry", args("id" to "e2"), Audience.MESA))
        assertIs<McpOut.Fail>(call("delete_entry", args("id" to "e2"), Audience.MESA))
    }

    @Test fun readOnlyRefusesWrites() {
        assertIs<McpOut.Fail>(call("delete_entry", args("id" to "e1"), write = false))
        assertTrue(McpTools.available(false).none { it.writes })
        assertTrue(McpTools.available(true).any { it.name == "upsert_entry" })
    }

    @Test fun upsertMergesOnlyGivenFields() {
        val patch = buildJsonObject { putJsonObject("entry") { put("id", "e1"); putJsonObject("npc") { putJsonObject("fields") { put("voz", "Aguda") } } } }
        val e = apply(call("upsert_entry", patch)).entries.first { it.id == "e1" }
        assertEquals("Kael", e.name); assertEquals("Herrero", e.summary)
        assertEquals("Aguda", e.npc!!.fields["voz"]); assertEquals("Nació en Alba", e.npc!!.fields["bio"])
    }

    @Test fun upsertCreatesNewEntry() {
        val patch = buildJsonObject { putJsonObject("entry") { put("name", "Mira"); put("category", "CHARACTER") } }
        val after = apply(call("upsert_entry", patch))
        assertEquals(4, after.entries.size)
        assertTrue(after.entries.any { it.name == "Mira" && it.id.isNotBlank() })
    }

    @Test fun pagesAndRelations() {
        val p = apply(call("create_page", args("title" to "Sesión 1", "folder" to "Sesiones", "body" to "# Hola"))).pages
        assertTrue(p.any { it.title == "Sesión 1" && it.body == "# Hola" })
        assertEquals("Nuevo", apply(call("update_page", args("id" to "pg-1", "body" to "Nuevo"))).pages.first().body)
        val r = apply(call("upsert_relation", args("sourceId" to "e1", "targetId" to "e3", "kind" to RelationKind.entries.first().name, "mutual" to "true")))
        assertEquals(2, r.relations.size)
        assertIs<McpOut.Fail>(call("upsert_relation", args("sourceId" to "e1", "targetId" to "zz", "kind" to "FRIEND")))
    }

    @Test fun badInputGivesSpanishError() {
        assertTrue("falta" in assertIs<McpOut.Fail>(call("get_entry")).message)
        assertTrue("desconocido" in assertIs<McpOut.Fail>(call("list_entries", args("category" to "dragón"))).message)
        assertIs<McpOut.Fail>(call("no_existe"))
    }

    @Test fun schemaMarksRequired() {
        val s = McpTools.schema(McpTools.all().first { it.name == "get_entry" }).toString()
        assertTrue("\"required\":[\"id\"]" in s)
    }
}
