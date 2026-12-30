package app.odin

import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.ClassLevel
import app.odin.core.DeathSaves
import app.odin.core.Entry
import app.odin.core.PartyRest
import app.odin.core.PlayerOps
import app.odin.core.PlayerProfile
import app.odin.core.Spellcasting
import app.odin.core.StatBlock
import app.odin.core.effectiveHp
import app.odin.core.system.Recurso
import app.odin.core.system.SystemRegistry
import app.odin.core.system.rules
import app.odin.core.withCategory
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PartyRestTest {
    private fun pj(
        id: String = "pj1",
        name: String = "Lyra",
        level: Int = 5,
        hp: Int = 30,
        currentHp: Int? = 30,
        tempHp: Int = 0,
        archived: Boolean = false,
        slots: Map<Int, Int> = mapOf(1 to 4, 2 to 3),
        usedSlots: Map<Int, Int> = emptyMap(),
        resourcesUsed: Map<String, Int> = emptyMap(),
        deathSaves: DeathSaves = DeathSaves(),
        sheet: Map<String, String> = emptyMap(),
    ): Entry = Entry(id, Category.PLAYER, name, archived = archived, sheet = sheet).withCategory(Category.PLAYER).copy(
        stats = StatBlock(hitPoints = hp, currentHp = currentHp, tempHp = tempHp),
        player = PlayerProfile(
            classes = listOf(ClassLevel("Mago", level)),
            spellcasting = Spellcasting(slots = slots, used = usedSlots),
            resourcesUsed = resourcesUsed,
            deathSaves = deathSaves,
        ),
    )

    private fun campaign(vararg entries: Entry) = Campaign("c1", "Campaña", entries = entries.toList())
    private fun Entry.hp() = stats!!.effectiveHp()

    @Test
    fun ownResourcesCountAndRechargeWithTheirRest() {
        val own = listOf(
            Recurso("rec1", "Ki", "3", listOf("corto", "largo")),
            Recurso("rec2", "Furia", "2", listOf("largo")),
            Recurso("rec3", "Rota", "3 +* x"),
        )
        val e = pj(level = 3).let { it.copy(player = it.player!!.copy(resources = own, inspired = true)) }
        var c = campaign(e)
        fun left(id: String) = PartyRest.resourceRemaining(c.rules, c.entries.single(), id)
        assertEquals(listOf("Ki", "Furia", "Rota"), PartyRest.counters(c.rules, e).map { it.nombre })
        assertEquals(0, left("rec3"))
        c = PartyRest.spendResource(c, "pj1", "rec1", 2, 1)
        c = PartyRest.spendResource(c, "pj1", "rec2", 2, 1)
        assertFailsWith<IllegalArgumentException> { PartyRest.spendResource(c, "pj1", "rec2", 1, 1) }
        c = PartyRest.rest(c, "pj1", "corto", 2)
        assertEquals(3, left("rec1"))
        assertEquals(0, left("rec2"))
        c = PartyRest.rest(c, "pj1", "largo", 3)
        assertEquals(2, left("rec2"))
        assertTrue(c.entries.single().player!!.inspired) // un descanso no quita la inspiración
        // Se guardan y se leen igual.
        assertEquals(c.entries.single(), Json.decodeFromString(Entry.serializer(), Json.encodeToString(Entry.serializer(), c.entries.single())))
    }

    @Test
    fun spendAndRestoreResourcesAndInspiration() {
        val c0 = campaign(pj(level = 3))
        var c = PartyRest.spendResource(c0, "pj1", "dados_golpe", amount = 2, now = 1)
        assertEquals(2, PartyRest.resourceUsed(c.entries.single(), "dados_golpe"))
        assertEquals(1, PartyRest.resourceRemaining(c.rules, c.entries.single(), "dados_golpe"))

        assertFailsWith<IllegalArgumentException> {
            PartyRest.spendResource(c, "pj1", "dados_golpe", amount = 2, now = 2)
        }

        c = PartyRest.spendResource(c, "pj1", "inspiracion", now = 3)
        assertEquals(0, PartyRest.resourceRemaining(c.rules, c.entries.single(), "inspiracion"))
        assertFailsWith<IllegalArgumentException> {
            PartyRest.spendResource(c, "pj1", "inspiracion", now = 4)
        }

        c = PartyRest.restoreResource(c, "pj1", "dados_golpe", amount = 5, now = 5)
        assertEquals(0, PartyRest.resourceUsed(c.entries.single(), "dados_golpe"))
        assertFalse("dados_golpe" in c.entries.single().player!!.resourcesUsed)

        // Recurso libre sin máximo en la plantilla ni en sheet.
        c = PartyRest.spendResource(c, "pj1", "suerte", now = 6)
        assertNull(PartyRest.resourceRemaining(c.rules, c.entries.single(), "suerte"))
        assertEquals(1, PartyRest.resourceUsed(c.entries.single(), "suerte"))
    }

    @Test
    fun spendHitDieHealsCapsAtMaxAndClearsDeathSaves() {
        val c0 = campaign(pj(level = 2, hp = 20, currentHp = 0, deathSaves = DeathSaves(1, 2)))
        var c = PartyRest.spendHitDie(c0, "pj1", rollResult = 0, now = 1)
        assertEquals(1, PartyRest.resourceUsed(c.entries.single(), "dados_golpe"))
        assertEquals(0, c.entries.single().hp())
        assertEquals(DeathSaves(1, 2), c.entries.single().player!!.deathSaves)

        c = PartyRest.spendHitDie(c, "pj1", rollResult = 25, now = 2)
        assertEquals(2, PartyRest.resourceUsed(c.entries.single(), "dados_golpe"))
        assertEquals(20, c.entries.single().hp())
        assertEquals(DeathSaves(), c.entries.single().player!!.deathSaves)

        assertFailsWith<IllegalArgumentException> {
            PartyRest.spendHitDie(c, "pj1", rollResult = 5, now = 3)
        }
    }

    @Test
    fun shortAndLongRestFollowDnd5eTemplate() {
        val e5 = pj(
            id = "p5",
            level = 5,
            hp = 40,
            currentHp = 10,
            usedSlots = mapOf(1 to 2, 2 to 1),
            resourcesUsed = mapOf("dados_golpe" to 4, "inspiracion" to 1),
            deathSaves = DeathSaves(1, 1),
        )
        val e1 = pj(
            id = "p1",
            level = 1,
            hp = 12,
            currentHp = 3,
            resourcesUsed = mapOf("dados_golpe" to 1),
        )
        val c0 = campaign(e5, e1)

        val afterShort = PartyRest.rest(c0, "p5", "corto", now = 1)
        val p5Short = afterShort.entries.first { it.id == "p5" }
        assertEquals(10, p5Short.hp())
        assertEquals(4, PartyRest.resourceUsed(p5Short, "dados_golpe"))
        assertEquals(mapOf(1 to 2, 2 to 1), p5Short.player!!.spellcasting!!.used)

        val afterLong5 = PartyRest.rest(c0, "p5", "largo", now = 2)
        val p5Long = afterLong5.entries.first { it.id == "p5" }
        assertEquals(40, p5Long.hp())
        assertEquals(DeathSaves(), p5Long.player!!.deathSaves)
        assertEquals(2, PartyRest.resourceUsed(p5Long, "dados_golpe")) // nivel 5 recupera floor(5/2) = 2
        assertEquals(1, PartyRest.resourceUsed(p5Long, "inspiracion")) // no se recarga en largo
        assertEquals(emptyMap(), p5Long.player!!.spellcasting!!.used)

        val afterLong1 = PartyRest.rest(afterLong5, "p1", "largo", now = 3)
        val p1Long = afterLong1.entries.first { it.id == "p1" }
        assertEquals(0, PartyRest.resourceUsed(p1Long, "dados_golpe")) // mínimo 1 en nivel 1
    }

    @Test
    fun restPartyAppliesToActivePlayersOnly() {
        val c0 = campaign(
            pj(id = "a", hp = 20, currentHp = 5, usedSlots = mapOf(1 to 1)),
            pj(id = "b", hp = 20, currentHp = 10, archived = true, usedSlots = mapOf(1 to 1)),
            Entry("npc", Category.CHARACTER, "Guardia", stats = StatBlock(hitPoints = 15, currentHp = 2)),
        )
        val after = PartyRest.restParty(c0, "largo", now = 10)
        assertEquals(20, after.entries.first { it.id == "a" }.hp())
        assertEquals(emptyMap(), after.entries.first { it.id == "a" }.player!!.spellcasting!!.used)
        assertEquals(10, after.entries.first { it.id == "b" }.hp())
        assertEquals(mapOf(1 to 1), after.entries.first { it.id == "b" }.player!!.spellcasting!!.used)
        assertEquals(2, after.entries.first { it.id == "npc" }.hp())

        assertFailsWith<IllegalArgumentException> { PartyRest.restParty(c0, "inexistente", now = 11) }
    }

    @Test
    fun restReadsCustomSystemTemplateWithout5eRules() {
        val customJson = """
            {
              "id": "custom-test",
              "nombre": "Sistema propio",
              "recursos": [
                { "id": "energia", "nombre": "Energía", "maximo": "floor(nivel / 2) + 2", "recarga": ["respiro"] }
              ],
              "descansos": [
                { "id": "respiro", "nombre": "Respiro", "devuelve": [ { "que": "hp", "cuanto": "mitad" } ] },
                { "id": "meditacion", "nombre": "Meditación", "devuelve": [ { "que": "energia", "cuanto": "2" } ] }
              ]
            }
        """.trimIndent()
        val rules = SystemRegistry.parse(customJson)
        val c0 = campaign(pj(id = "h", level = 6, hp = 20, currentHp = 2, resourcesUsed = mapOf("energia" to 4)))

        assertEquals(5, PartyRest.resourceMax(rules, c0.entries.single(), "energia"))

        val afterMed = PartyRest.rest(c0, "h", "meditacion", now = 1, rules = rules)
        assertEquals(2, PartyRest.resourceUsed(afterMed.entries.single(), "energia"))
        assertEquals(2, afterMed.entries.single().hp())

        val afterRespiro = PartyRest.rest(afterMed, "h", "respiro", now = 2, rules = rules)
        assertEquals(0, PartyRest.resourceUsed(afterRespiro.entries.single(), "energia"))
        assertEquals(12, afterRespiro.entries.single().hp())
    }

    @Test
    fun deathSavesRules() {
        var c = campaign(pj(hp = 20, currentHp = 20))
        assertFailsWith<IllegalArgumentException> { PartyRest.deathSave(c, "pj1", 10, now = 1) }

        // Bajar de >0 PG a 0 PG no añade fallo de muerte.
        c = PartyRest.damage(c, "pj1", 20, now = 2)
        assertEquals(0, c.entries.single().hp())
        assertEquals(DeathSaves(0, 0), c.entries.single().player!!.deathSaves)

        assertFailsWith<IllegalArgumentException> { PartyRest.deathSave(c, "pj1", 0, now = 3) }
        assertFailsWith<IllegalArgumentException> { PartyRest.deathSave(c, "pj1", 21, now = 4) }

        // 3 éxitos -> estable.
        c = PartyRest.deathSave(c, "pj1", 10, now = 5)
        c = PartyRest.deathSave(c, "pj1", 15, now = 6)
        c = PartyRest.deathSave(c, "pj1", 19, now = 7)
        assertTrue(c.entries.single().player!!.deathSaves.isStable)
        assertFalse(c.entries.single().player!!.deathSaves.isDead)

        // Daño a 0 PG mientras está estable quita estabilidad y da 1 fallo.
        c = PartyRest.damage(c, "pj1", 4, now = 8)
        assertEquals(DeathSaves(0, 1), c.entries.single().player!!.deathSaves)

        // Sacar 1 suma 2 fallos -> 3 fallos, muerto.
        c = PartyRest.deathSave(c, "pj1", 1, now = 9)
        assertTrue(c.entries.single().player!!.deathSaves.isDead)

        // Reiniciar y probar 20 natural -> vuelve con 1 PG y borra salvaciones.
        c = PartyRest.resetDeathSaves(c, "pj1", now = 10)
        c = PartyRest.deathSave(c, "pj1", 5, now = 11)
        assertEquals(DeathSaves(0, 1), c.entries.single().player!!.deathSaves)
        c = PartyRest.deathSave(c, "pj1", 20, now = 12)
        assertEquals(1, c.entries.single().hp())
        assertEquals(DeathSaves(), c.entries.single().player!!.deathSaves)

        // Daño a 0 PG absorbido solo por PG temporales no añade fallo.
        val withTemp = campaign(pj(hp = 20, currentHp = 0, tempHp = 5))
        val afterTempHit = PartyRest.damage(withTemp, "pj1", 5, now = 13)
        assertEquals(DeathSaves(0, 0), afterTempHit.entries.single().player!!.deathSaves)
        assertEquals(0, afterTempHit.entries.single().stats!!.tempHp)

        // Curarse borra salvaciones de muerte.
        val dying = campaign(pj(hp = 20, currentHp = 0, deathSaves = DeathSaves(2, 2)))
        val healed = PartyRest.heal(dying, "pj1", 3, now = 14)
        assertEquals(3, healed.entries.single().hp())
        assertEquals(DeathSaves(), healed.entries.single().player!!.deathSaves)
    }

    @Test
    fun oldCampaignWithoutNewPlayerFieldsOpensCleanly() {
        val oldJson = """
            {
              "id": "c_old",
              "name": "Campaña vieja",
              "entries": [
                {
                  "id": "p_old",
                  "category": "PLAYER",
                  "name": "Aldo",
                  "stats": { "hitPoints": 18, "armorClass": 13 },
                  "player": {
                    "playerName": "Sam",
                    "classes": [ { "name": "Guerrero", "level": 2 } ]
                  }
                }
              ]
            }
        """.trimIndent()
        val decoded = Json { ignoreUnknownKeys = true }.decodeFromString(Campaign.serializer(), oldJson)
        val p = decoded.entries.single().player!!
        assertEquals(emptyMap(), p.resourcesUsed)
        assertEquals(DeathSaves(0, 0), p.deathSaves)
        assertEquals(2, PartyRest.resourceMax(decoded.rules, decoded.entries.single(), "dados_golpe"))
    }
}
