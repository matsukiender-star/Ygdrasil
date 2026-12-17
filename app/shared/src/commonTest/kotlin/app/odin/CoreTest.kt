package app.odin

import app.odin.board.BoardFilter
import app.odin.board.BoardGraph
import app.odin.board.ForceLayout
import app.odin.core.Campaign
import app.odin.core.CampaignOps
import app.odin.core.Category
import app.odin.core.Entry
import app.odin.core.Mentions
import app.odin.core.Nivel20Import
import app.odin.core.NpcField
import app.odin.core.NpcGenerator
import app.odin.core.NpcProfile
import app.odin.core.SampleCampaign
import app.odin.core.Search
import app.odin.core.SeededRandom
import app.odin.core.abilityModifier
import kotlin.math.sqrt
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

class CoreTest {
    private fun sample() = SampleCampaign.build("Prueba", 1000L)

    @Test
    fun modifiers() {
        assertEquals(0, abilityModifier(10))
        assertEquals(-1, abilityModifier(9))
        assertEquals(4, abilityModifier(18))
        assertEquals(-5, abilityModifier(1))
    }

    @Test
    fun seededRandomIsDeterministic() {
        val a = SeededRandom(42)
        val b = SeededRandom(42)
        repeat(20) { assertEquals(a.nextInt(), b.nextInt()) }
        val r = SeededRandom(7)
        repeat(500) { assertTrue(r.int(3, 9) in 3..9) }
    }

    @Test
    fun generatorFillsEmptyAndRespectsPins() {
        val p = NpcProfile(fields = mapOf(NpcField.FEAR.key to "Las arañas"), pinnedFields = setOf(NpcField.SECRET.key))
        val r = NpcGenerator.fill("", p)
        assertTrue(r.name.isNotBlank())
        assertEquals("Las arañas", r.profile.get(NpcField.FEAR))
        assertEquals("", r.profile.get(NpcField.SECRET))
        assertTrue(r.profile.get(NpcField.MOTIVATION).isNotBlank())
        assertTrue(r.profile.get(NpcField.RACE).isNotBlank())
    }

    @Test
    fun sameSeedSameValue() {
        val ctx = mapOf(NpcField.RACE.key to "Elfo", NpcField.GENDER.key to "Mujer")
        val v1 = NpcGenerator.roll(NpcGenerator.NAME_KEY, SeededRandom(99), ctx)
        val v2 = NpcGenerator.roll(NpcGenerator.NAME_KEY, SeededRandom(99), ctx)
        assertEquals(v1, v2)
    }

    @Test
    fun deleteEntryCleansReferences() {
        val c = sample()
        val varn = c.entries.first { it.name == "Lord Varn" }
        val gremio = c.entries.first { it.name == "Gremio de la Ceniza" }
        val after = CampaignOps.deleteEntry(c, gremio.id, 2000L)
        assertTrue(after.entries.none { it.id == gremio.id })
        assertTrue(after.entries.none { it.factionId == gremio.id })
        assertTrue(after.relations.none { it.sourceId == gremio.id || it.targetId == gremio.id })
        assertTrue(after.entries.any { it.id == varn.id })
    }

    @Test
    fun mentions() {
        val es = listOf(Entry("1", Category.CHARACTER, "Lord Varn"), Entry("2", Category.CHARACTER, "Varn"), Entry("3", Category.PLACE, "Puerto Gris"))
        val found = Mentions.find("Hablaron con @Lord Varn en @[Puerto Gris] y @[Nadie]", es).map { it.id }
        assertEquals(setOf("1", "3"), found.toSet())
        assertEquals(listOf("Nadie"), Mentions.missing("@[Nadie] y @[Puerto Gris]", es))
    }

    @Test
    fun searchRanksByName() {
        val c = sample()
        val r = Search.run(c, "varn")
        assertEquals("Lord Varn", r.first().name)
    }

    @Test
    fun layoutSeparatesAndSettles() {
        val c = sample()
        val layout = ForceLayout()
        BoardGraph.toLayout(c, BoardFilter(), layout)
        var steps = 0
        while (layout.isRunning && steps < 2000) {
            layout.tick()
            steps++
        }
        assertFalse(layout.isRunning, "La simulación debe enfriarse sola")
        val nodes = layout.nodes.values.toList()
        for (i in nodes.indices) for (j in i + 1 until nodes.size) {
            val dx = nodes[i].x - nodes[j].x
            val dy = nodes[i].y - nodes[j].y
            assertTrue(sqrt(dx * dx + dy * dy) > 5f, "Los nodos no deben quedar encimados")
        }
        nodes.forEach { assertFalse(it.x.isNaN() || it.y.isNaN()) }
    }

    @Test
    fun pinnedNodeDoesNotMove() {
        val c = sample()
        val id = c.entries.first().id
        val pinned = c.copy(board = listOf(app.odin.core.BoardNode(id, 123f, -45f, pinned = true)))
        val layout = ForceLayout()
        BoardGraph.toLayout(pinned, BoardFilter(), layout)
        layout.tick(300)
        assertEquals(123f, layout.nodes.getValue(id).x)
        assertEquals(-45f, layout.nodes.getValue(id).y)
    }

    @Test
    fun membershipEdges() {
        val c = sample()
        val edges = BoardGraph.edges(c, BoardFilter())
        val varn = c.entries.first { it.name == "Lord Varn" }
        assertTrue(edges.any { it.sourceId == varn.id && it.targetId == varn.factionId && it.type == null })
        val noMembership = BoardGraph.edges(c, BoardFilter(showMembership = false))
        assertTrue(noMembership.none { it.type == null })
        val noSecrets = BoardGraph.edges(c, BoardFilter(showSecrets = false))
        assertTrue(noSecrets.none { it.secret })
    }

    @Test
    fun nivel20Parse() {
        val json = """
            {"printable_hash":{"info":{"name":"Liriel Canavi","level_desc":"Explorador 2, Druida 5","hit_points":64,"race_name":"Elfo","speed":30},
             "armor":{"normal":15},"speed":{"total":35},
             "ability":{"fue":{"total":10},"des":{"value":16},"con":12,"int":{"score":11},"sab":{"total":18},"car":{"total":8}},
             "saving_throw":{"sab":{"proficient":true},"int":{"proficiency":"proficient"},"fue":{"proficiency":"none"}},
             "attacks":[{"name":"Arco","attack_bonus":6,"damage":"1d6+3"}],
             "fields":{"alineamiento":"NB","edad":"120","notas":""}}}
        """.trimIndent()
        val r = Nivel20Import.parse(json)
        assertEquals("Liriel Canavi", r.name)
        assertEquals("Elfo", r.race)
        assertEquals(64, r.stats.hitPoints)
        assertEquals(15, r.stats.armorClass)
        assertEquals("35 pies", r.stats.speed)
        assertEquals(16, r.stats.abilities["dex"])
        assertEquals(12, r.stats.abilities["con"])
        assertEquals(setOf("wis", "int"), r.stats.savingThrows)
        assertEquals("+6", r.stats.attacks.first().bonus)
        assertTrue(r.missing.isEmpty(), "Faltaron: ${r.missing}")
        assertFailsWith<IllegalArgumentException> { Nivel20Import.parse("no es json") }
        assertFailsWith<IllegalArgumentException> { Nivel20Import.parse("{\"x\":1}") }
    }

    @Test
    fun sampleIsConsistent() {
        val c: Campaign = sample()
        val ids = c.entries.map { it.id }.toSet()
        assertEquals(ids.size, c.entries.size)
        c.relations.forEach { assertTrue(it.sourceId in ids && it.targetId in ids) }
        assertNotEquals(0, c.relations.size)
    }

    @Test
    fun mentionQueryIsWhatFollowsTheAtUpToTheCursor() {
        assertEquals("Lo", Mentions.activeQuery("Se peleó con @Lo", 16))
        assertEquals("", Mentions.activeQuery("Hola @", 6))
        assertEquals("Lord V", Mentions.activeQuery("@[Lord V", 8))
        assertEquals(null, Mentions.activeQuery("correo a@b", 10))       // pegada a una letra: no es mención
        assertEquals(null, Mentions.activeQuery("@[Varn] y más", 13))     // ya cerrada
        assertEquals(null, Mentions.activeQuery("@Varn\nhola", 10))      // otro renglón
        assertEquals(null, Mentions.activeQuery("sin arroba", 10))
    }

    @Test
    fun completingAMentionInsertsTheExactName() {
        val (text, cursor) = Mentions.complete("Se peleó con @Lo en el puerto", 16, "Lord Varn")
        assertEquals("Se peleó con @[Lord Varn] en el puerto", text)
        assertEquals(26, cursor)
    }

    @Test
    fun suggestionsPutNamesThatStartWithTheQueryFirst() {
        val es = listOf(Entry("1", Category.CHARACTER, "Ilse Montaraz"), Entry("2", Category.CHARACTER, "Lord Varn"), Entry("3", Category.CHARACTER, "Varek"))
        assertEquals(listOf("Varek", "Lord Varn"), Mentions.suggest(es, "var").map { it.name })
        assertEquals(3, Mentions.suggest(es, "").size)
    }
}
