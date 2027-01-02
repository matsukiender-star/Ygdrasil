package app.odin

import app.odin.core.*
import app.odin.core.system.BuiltInSystems
import app.odin.core.table.RandomTable
import app.odin.core.table.TableRow
import kotlin.test.*

class ContentPackTest {
    private val inn = Entry("ent_posada", Category.PLACE, "La \"Ancla\"", body = "Aquí duerme @[Bram](ent_bram) y debe a @[Vera](ent_vera).\n\n\"Comillas\"")
    private val bram = Entry("ent_bram", Category.CHARACTER, "Bram", placeId = "ent_posada", factionId = "ent_gremio", portraitPath = "imagenes/b.png",
        npc = NpcProfile(fields = mapOf("secret" to "Es espía", "goal" to "Vivir"), privateFields = setOf("secret")), relationOrder = listOf("rel_1", "rel_2"))
    private val vera = Entry("ent_vera", Category.CHARACTER, "Vera", isPrivate = true)
    private val c = Campaign("c", "Puerto", entries = listOf(inn, bram, vera), relations = listOf(Relation("rel_1", "ent_bram", "ent_posada", RelationKind.FRIEND), Relation("rel_2", "ent_bram", "ent_vera", RelationKind.DEBT)),
        tables = listOf(RandomTable("tab_1", "Rumores", listOf(TableRow("Nada", 1)))))

    @Test fun travelsByCodeAndArrivesWithNewIds() {
        val pack = ContentPacks.make(c, "Posada", setOf("ent_posada", "ent_bram"), setOf("tab_1"), system = false, secrets = true, author = "Ana", license = "CC-BY-4.0")
        assertEquals(pack, ContentPacks.read(ContentPacks.code(pack))); assertEquals(pack, ContentPacks.read(ContentPacks.write(pack)))
        assertTrue(ContentPacks.code(pack).length < 1200, "cabe en un QR")
        // A la misma campaña: nada se pisa y todo lo nuevo se apunta entre sí.
        val x = ContentPacks.import(c, pack, 5)
        assertEquals(c.entries, x.entries.take(3)); assertEquals(5, x.entries.size); assertEquals(x.entries.size, x.entries.map { it.id }.toSet().size)
        val (inn2, bram2) = x.entries.drop(3)
        assertEquals(inn2.id, bram2.placeId); assertNull(bram2.factionId); assertNull(bram2.portraitPath)
        assertEquals("Aquí duerme @[Bram](${bram2.id}) y debe a Vera.\n\n\"Comillas\"", inn2.body)
        val rel = x.relations.last()
        assertEquals(bram2.id to inn2.id, rel.sourceId to rel.targetId); assertEquals(listOf(rel.id), bram2.relationOrder)
        assertEquals("Ana · CC-BY-4.0", inn2.credit); assertEquals("Ana", x.tables.last().autor); assertNotEquals("tab_1", x.tables.last().id)
    }

    @Test fun secretsStayHomeUnlessAsked() {
        val all = setOf("ent_posada", "ent_bram", "ent_vera")
        val open = ContentPacks.make(c, "x", all, emptySet(), system = false, secrets = false)
        assertEquals(listOf("La \"Ancla\"", "Bram"), open.fichas.map { it.name })
        assertFalse("espía" in ContentPacks.write(open)); assertFalse("ent_vera" in ContentPacks.write(open))
        assertEquals(3, ContentPacks.make(c, "x", all, emptySet(), system = false, secrets = true).fichas.size)
    }

    @Test fun theSystemOnlyChangesWhenAccepted() {
        val p = ContentPacks.make(c.copy(systemId = "percentil"), "x", setOf("ent_bram"), emptySet(), system = true, secrets = true)
        assertEquals("dnd5e-2014", ContentPacks.import(c, p, 1).systemId)
        assertEquals(BuiltInSystems.percentil, ContentPacks.import(c, p, 1, system = true).ownSystem)
    }

    @Test fun badCodesSayWhy() {
        for (bad in listOf("", "hola", "{}", "YGD1-zzz", ContentPacks.code(ContentPacks.make(c, "x", setOf("ent_bram"), emptySet(), false, true)).dropLast(12))) assertFailsWith<IllegalArgumentException>(bad) { ContentPacks.read(bad) }
        assertFailsWith<IllegalArgumentException> { inflate(deflate(ByteArray(100_000)), 1000) }
    }
}
