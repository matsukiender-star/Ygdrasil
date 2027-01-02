package app.odin

import app.odin.core.*
import app.odin.core.combat.*
import app.odin.core.notebook.Block
import app.odin.core.notebook.Blocks
import app.odin.core.system.rules
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class EncountersTest {
    private fun pj(id: String, level: Int) =
        Entry(id, Category.PLAYER, id, stats = StatBlock(hitPoints = 20), player = PlayerProfile(classes = if (level > 0) listOf(ClassLevel("Guerrera", level)) else emptyList()))
    private fun foe(id: String, cr: String) = Entry(id, Category.CREATURE, id, stats = StatBlock(hitPoints = 11, cr = cr))
    private val c = Campaign("c", "C", encounterRules = EncounterRules.XP_2024, entries = listOf(pj("a", 1), pj("b", 1), pj("d", 1), pj("e", 1), foe("lobo", "1/4"), foe("ogro", "2"), foe("raro", "")))

    @Test fun matchesTheSrdExampleBudgets() {
        val r = Encounters.rate(c, listOf(4 to "lobo"))
        assertEquals(listOf(200, 200, 300, 400), listOf(r.xp, r.low, r.moderate, r.high))
        assertEquals(Difficulty.LOW, r.difficulty)
        assertEquals(Difficulty.MODERATE, Encounters.rate(c, listOf(6 to "lobo")).difficulty)
        assertEquals(Difficulty.HIGH, Encounters.rate(c, listOf(8 to "lobo")).difficulty)
        assertEquals(Difficulty.BEYOND, Encounters.rate(c, listOf(1 to "ogro")).difficulty)
    }

    @Test fun measures2014WithTheA5esrdExamples() {
        fun rate(levels: List<Int>, vararg foes: Pair<Int, String>): EncounterRating {
            val crs = foes.mapIndexed { i, f -> foe("f$i", f.second) }
            val party = levels.mapIndexed { i, l -> pj("p$i", l) }
            return Encounters.rate(Campaign("x", "X", entries = party + crs), foes.mapIndexed { i, f -> f.first to "f$i" })
        }
        val goblins = rate(listOf(1, 1, 1), 2 to "1/4")
        assertEquals(EncounterRules.CR_2014, goblins.rules, "una campaña de 2014 se mide así de fábrica")
        assertEquals(1.0 to Difficulty.MEDIUM, goblins.totalCr to goblins.difficulty, "a nivel bajo un VD 1/4 cuenta como 1/2")
        assertEquals(Difficulty.HARD, rate(listOf(1, 1, 1, 1), 2 to "1/2").difficulty)
        assertEquals(Difficulty.HARD, rate(listOf(1, 1, 1, 1, 1), 2 to "1/2").difficulty)
        assertEquals(Difficulty.IMPOSSIBLE, rate(List(9) { 6 }, 1 to "18").difficulty, "VD 18 pasa de 1.5 veces el nivel 6")
        assertEquals(listOf(Difficulty.EASY, Difficulty.MEDIUM, Difficulty.HARD, Difficulty.DEADLY, Difficulty.IMPOSSIBLE), listOf(4, 8, 12, 13, 24).map { rate(listOf(6, 6, 6, 6), it to "1").difficulty })
        assertEquals(0.5, rate(listOf(5), 2 to "1/4").totalCr, "desde nivel 5 ya no se redondea")
        assertNull(rate(listOf(0), 1 to "1").difficulty)
    }

    @Test fun aRandomEncounterHasTheAskedDifficulty() {
        val pool = SrdCreatures.all.map { it.toEntry(0).copy(id = "srd:${it.name}") }
        for (rules in EncounterRules.entries) for (level in listOf(1, 3, 5, 11, 17)) {
            val camp = Campaign("x", "X", encounterRules = rules, entries = List(4) { pj("p$it", level) } + pool)
            for (t in Encounters.targets(camp)) repeat(3) { i ->
                val crew = Encounters.suggest(camp, t, pool.map { it.id }, kotlin.random.Random(i))
                // El SRD que trae la app no pasa de cierto VD: un grupo muy alto puede quedarse sin opciones.
                if (crew == null) assertTrue(level >= 11, "$rules nivel $level ${t.label}")
                else { assertEquals(t, Encounters.rate(camp, crew).difficulty); assertTrue(crew.sumOf { it.first } <= 8) }
            }
        }
        assertNull(Encounters.suggest(c, Difficulty.LOW, listOf("raro")), "sin VD no se puede sortear")
        assertNull(Encounters.suggest(c, Difficulty.LOW, emptyList()))
    }

    @Test fun warnsAboutCrowdsAndStrongCreatures() {
        assertEquals(0, Encounters.rate(c, listOf(8 to "lobo")).warnings.size)
        assertEquals(1, Encounters.rate(c, listOf(9 to "lobo")).warnings.size)
        assertTrue("ogro" in Encounters.rate(c, listOf(1 to "ogro")).warnings.single())
    }

    @Test fun saysWhatItCannotCount() {
        val r = Encounters.rate(c.copy(entries = c.entries + pj("nuevo", 0)), listOf(1 to "raro", 1 to "lobo"))
        assertEquals(listOf("raro"), r.unrated)
        assertEquals(listOf("nuevo"), r.withoutLevel)
        assertEquals(400, r.high)
        assertNull(Encounters.rate(c, listOf(2 to "raro")).difficulty)
        assertNull(Encounters.rate(c.copy(entries = listOf(foe("lobo", "1/4"))), listOf(2 to "lobo")).difficulty)
    }

    private fun crew(content: String) = Blocks.encounterCreatures(Blocks.parse("> [!encuentro] X\n" + content.lines().joinToString("\n") { "> $it" }).first() as Block.Callout, c)

    @Test fun rewritesTheCrewAndKeepsTheNotes() {
        val before = "Salen de noche.\n3 × @[lobo](lobo)\n2 x @[Fantasma]\nHuyen si cae el ogro: 1 × @[ogro](ogro)"
        val same = Blocks.withEncounterCreatures(before, c, listOf(5 to "lobo", 1 to "ogro"))
        assertEquals("Salen de noche.\n5 × @[lobo](lobo)\n2 x @[Fantasma]\nHuyen si cae el ogro: 1 × @[ogro](ogro)", same)
        val other = Blocks.withEncounterCreatures(before, c, listOf(2 to "raro"))
        assertEquals("Salen de noche.\n2 x @[Fantasma]\nHuyen si cae el ogro:\n2 × @[raro](raro)", other)
        assertEquals(listOf(2 to "raro"), crew(other))
        assertEquals("1 × @[lobo](lobo)", Blocks.withEncounterCreatures("", c, listOf(1 to "lobo")))
    }

    @Test fun playersNeverSeeWhatIsHidden() {
        val hurt = StatBlock(hitPoints = 10, currentHp = 4, conditions = setOf("Cegado"))
        val fight = Combat("f", "F", listOf(
            Combatant("1", "Jefe oculto", stats = hurt, hidden = true, initiative = 22),
            Combatant("2", "Guarida", lair = true, initiative = 20),
            Combatant("3", "Lobo 1", stats = hurt, initiative = 12, note = "miente", concentration = "Oscuridad"),
            Combatant("4", "a", entryId = "a", initiative = 9),
        ), round = 2, turn = "1", status = CombatStatus.ACTIVE)
        val seen = c.copy(combats = listOf(fight)).publicFight()!!
        assertEquals(listOf("Lobo 1", "a"), seen.turns.flatMap { it.fighters }.map { it.name })
        assertEquals(PublicFighter("3", "Lobo 1", Health.BLOODIED, setOf("Cegado")), seen.turns[0].fighters.single())
        val masked = c.copy(entries = c.entries.map { if (it.id == "a") it.copy(isPrivate = true) else it }, combats = listOf(fight)).publicFight()!!
        assertEquals(TableView.UNKNOWN, masked.turns.last().fighters.single().name)
        assertTrue(seen.turns.none { it.active }, "el turno de un oculto no se anuncia")
        assertNull(c.copy(combats = listOf(fight.copy(status = CombatStatus.PREPARING))).publicFight())
    }

    @Test fun hittingAFallenPlayerCountsAsAFailedDeathSave() {
        val down = c.entries.first { it.id == "a" }.let { it.copy(stats = it.stats!!.copy(currentHp = 0)) }
        val fight = Combat("f", "F", listOf(Combatant("1", "a", entryId = "a")), round = 1, turn = "1", status = CombatStatus.ACTIVE)
        val start = c.copy(entries = c.entries.map { if (it.id == "a") down else it }, combats = listOf(fight))
        fun Campaign.saves() = entries.first { it.id == "a" }.player!!.deathSaves
        val hit = CombatOps.damage(start, "f", listOf("1"), 5).campaign
        assertEquals(DeathSaves(failures = 1), hit.saves())
        assertEquals(DeathSaves(), CombatOps.updateStats(hit, "f", "1") { it.applyHeal(3) }.saves(), "curarse las borra desde el combate")
        val sheet = hit.entries.first { it.id == "a" }
        assertEquals(DeathSaves(), CampaignOps.upsertEntry(hit, sheet.copy(stats = sheet.stats!!.applyHeal(3)), 1).saves(), "y desde la hoja")
        val dead = CombatOps.damage(hit, "f", listOf("1"), 5).campaign.let { CombatOps.damage(it, "f", listOf("1"), 5).campaign }
        assertTrue(dead.saves().isDead)
        assertEquals(0, PartyRest.restParty(dead, "largo", 1).entries.first { it.id == "a" }.stats!!.effectiveHp(), "dormir no revive")
    }

    @Test fun aLongRestDropsTemporaryHitPoints() {
        val hurt = c.copy(entries = c.entries.map { if (it.id == "a") it.copy(stats = it.stats!!.copy(currentHp = 2, tempHp = 6)) else it })
        val st = PartyRest.restParty(hurt, "largo", 1).entries.first { it.id == "a" }.stats!!
        assertEquals(20 to 0, st.effectiveHp() to st.tempHp)
    }

    @Test fun theLevelCanBeJustWrittenOnTheSheet() {
        val typed = pj("x", 0).let { it.copy(stats = it.stats!!.copy(level = "Guerrera 3 / Pícara 2")) }
        assertEquals(5, typed.playerLevel())
        assertEquals(1, c.entries.first().playerLevel())
        assertEquals(0, pj("y", 0).playerLevel())
        assertEquals(500, Encounters.rate(c.copy(entries = listOf(typed)), emptyList()).low)
        assertEquals(5, PartyRest.resourceMax(c.rules, typed, "dados_golpe"))
    }

    private fun Campaign.with(id: String, change: (Entry) -> Entry) = copy(entries = entries.map { if (it.id == id) change(it) else it })

    @Test fun massiveDamageKillsAtOnce() {
        val pj = c.entries.first { it.id == "a" }
        fun after(hp: Int, temp: Int, amount: Int) = PartyRest.hurt(pj.copy(stats = pj.stats!!.copy(currentHp = hp, tempHp = temp)), amount).player!!.deathSaves
        assertEquals(DeathSaves(), after(6, 0, 25), "sobran 19 de 20: cae, no muere")
        assertTrue(after(6, 0, 26).isDead)
        assertEquals(DeathSaves(), after(6, 5, 30), "los temporales absorben antes")
        assertTrue(after(6, 5, 31).isDead)
        assertEquals(1, after(0, 0, 19).failures)
        assertTrue(after(0, 0, 20).isDead)
        assertNull(PartyRest.hurt(foe("x", "1"), 99).player, "una criatura solo cae")
    }

    @Test fun theDeadDoNotGetATurn() {
        val fight = Combat("f", "F", listOf("a", "b", "d").mapIndexed { i, id -> Combatant("$i", id, entryId = id, initiative = 20 - i) })
        val dead = c.copy(combats = listOf(fight)).with("a") { it.copy(stats = it.stats!!.copy(currentHp = 0), player = it.player!!.copy(deathSaves = DeathSaves(failures = 3))) }
            .with("b") { it.copy(stats = it.stats!!.copy(currentHp = 0)) }
        val ids = CombatOps.deadIn(dead, fight)
        assertEquals(setOf("0"), ids)
        val cb = CombatOps.start(dead, fight)
        assertEquals("1", cb.turn, "a 0 PG sí le toca: tira su salvación")
        val last = CombatOps.nextTurn(cb, ids)
        assertEquals("2", last.turn)
        assertEquals("1" to 2, CombatOps.nextTurn(last, ids).let { it.turn to it.round })
        assertEquals("2" to 1, CombatOps.previousTurn(CombatOps.nextTurn(last, ids), ids).let { it.turn to it.round })
        assertEquals("1", CombatOps.remove(last, "2", ids).turn)
    }

    @Test fun playersSeeTheLastFightPlayed() {
        fun fight(id: String) = Combat(id, id, listOf(Combatant("$id-1", id, stats = StatBlock(hitPoints = 5), initiative = 1)))
        var x = c.copy(combats = listOf(fight("vieja"), fight("nueva")))
        fun seen() = x.publicFight()!!.turns.single().fighters.single().name
        x = CombatOps.play(CombatOps.play(x, "nueva"), "vieja")
        assertEquals("vieja", seen())
        x = CombatOps.update(x, "vieja", CombatOps::pause)
        assertEquals("vieja", seen(), "en pausa sigue la que se jugó al último, no la más nueva")
    }
}
