package app.odin

import app.odin.core.*
import app.odin.core.combat.*
import app.odin.data.FolderCampaignStore
import java.nio.file.Files
import kotlin.random.Random
import kotlin.test.*

class CombatTest {
    private val wolf = Entry("wolf", Category.CREATURE, "Lobo", stats = StatBlock(hitPoints = 11, currentHp = 2, abilities = mapOf("dex" to 14)))
    private val pc = Entry("nyra", Category.PLAYER, "Nyra", stats = StatBlock(hitPoints = 20, abilities = mapOf("dex" to 16)), player = PlayerProfile())
    private val camp = Campaign("c", "C", entries = listOf(wolf, pc))

    private fun Combat.names() = combatants.map { it.name }
    private fun Combat.one(name: String) = combatants.first { it.name == name }
    private fun Combat.init(name: String, v: Int) = CombatOps.setInitiative(this, one(name).id, v)
    private fun Combat.now() = combatants.firstOrNull { it.turnKey == turn }?.name

    /** Nyra 15, Lobo 1 12, Lobo 2 8, en la ronda 1. */
    private fun started(): Combat =
        CombatOps.start(camp, CombatOps.fromEncounter(camp, "Emboscada", listOf(2 to "wolf")).init("Lobo 2", 8).init("Nyra", 15).init("Lobo 1", 12))

    @Test
    fun encounterBringsPartyAndNumberedCopiesWithFullHp() {
        val cb = CombatOps.fromEncounter(camp, "", listOf(2 to "wolf", 1 to "no-existe"))
        assertEquals(listOf("Nyra", "Lobo 1", "Lobo 2"), cb.names())
        assertEquals(11, camp.statsOf(cb.one("Lobo 1"))?.effectiveHp())
        assertEquals(3, cb.one("Nyra").bonus)
        assertEquals(cb, CombatOps.add(camp, cb, pc))
    }

    @Test
    fun loneCreatureGetsNumberedWhenAnotherArrives() {
        val one = CombatOps.add(camp, Combat("x", "X"), wolf)
        assertEquals(listOf("Lobo"), one.names())
        assertEquals(listOf("Lobo 1", "Lobo 2", "Lobo 3"), CombatOps.add(camp, one, wolf, 2).names())
    }

    @Test
    fun numbersAreNotReusedAfterRemoving() {
        val cb = CombatOps.add(camp, Combat("x", "X"), wolf, 3)
        val less = CombatOps.remove(cb, cb.one("Lobo 2").id)
        assertEquals(listOf("Lobo 1", "Lobo 3", "Lobo 4"), CombatOps.add(camp, less, wolf).names())
    }

    @Test
    fun turnsGoInOrderAndCountRounds() {
        var cb = started()
        val seen = (1..4).map { cb.now().also { cb = CombatOps.nextTurn(cb) } }
        assertEquals(listOf<String?>("Nyra", "Lobo 1", "Lobo 2", "Nyra"), seen)
        assertEquals(2, cb.round)
        cb = CombatOps.previousTurn(CombatOps.previousTurn(cb))
        assertEquals("Lobo 2" to 1, cb.now() to cb.round)
    }

    @Test
    fun previousTurnStopsAtTheBeginning() = started().let { assertEquals(it, CombatOps.previousTurn(it)) }

    @Test
    fun fallenCreaturesLoseTheirTurnButPlayersDoNot() {
        val cb = started()
        var c = camp.copy(combats = listOf(cb))
        c = CombatOps.damage(c, cb.id, listOf(cb.one("Lobo 1").id, cb.one("Nyra").id), 50).campaign
        val next = CombatOps.nextTurn(c.combats[0])
        assertEquals("Lobo 2", next.now())
        assertEquals("Nyra", CombatOps.nextTurn(next).now())
    }

    @Test
    fun manualTieOrderSurvivesOtherChanges() {
        val cb = started().init("Lobo 1", 15)
        assertEquals(listOf("Nyra", "Lobo 1", "Lobo 2"), cb.names())
        val moved = CombatOps.moveTie(cb, cb.one("Lobo 1").id, up = true)
        assertEquals(listOf("Lobo 1", "Nyra", "Lobo 2"), moved.names())
        assertEquals(listOf("Lobo 2", "Lobo 1", "Nyra"), moved.init("Lobo 2", 19).names())
        assertEquals(moved, CombatOps.moveTie(moved, moved.one("Lobo 2").id, up = true))
    }

    @Test
    fun groupSharesInitiativeAndTurn() {
        var cb = CombatOps.add(camp, Combat("x", "X"), wolf, 3, grouped = true)
        cb = CombatOps.start(camp, CombatOps.add(camp, cb, pc).init("Lobo 2", 18).init("Nyra", 5))
        assertEquals(listOf(3, 1), cb.turns().map { it.size })
        assertEquals("Nyra", CombatOps.nextTurn(cb).now())
        // Sacar a uno del grupo que va no le quita el turno a los demás.
        assertEquals(cb.turn, CombatOps.remove(cb, cb.one("Lobo 1").id).turn)
    }

    @Test
    fun removingWhoeverIsActingPassesTheTurn() {
        val cb = started()
        assertEquals("Lobo 1", CombatOps.remove(cb, cb.one("Nyra").id).now())
        val last = CombatOps.nextTurn(CombatOps.nextTurn(cb))
        val wrapped = CombatOps.remove(last, last.one("Lobo 2").id)
        assertEquals("Nyra" to 2, wrapped.now() to wrapped.round)
        assertNull(cb.combatants.fold(cb) { x, w -> CombatOps.remove(x, w.id) }.turn)
    }

    @Test
    fun rollUsesTheSystemFormulaAndRespectsWhatIsSet() {
        val cb = CombatOps.fromEncounter(camp, "X", listOf(1 to "wolf")).init("Nyra", 40)
        val rolled = CombatOps.rollMissing(camp, cb, rnd = Random(1))
        assertEquals(40, rolled.one("Nyra").initiative)
        assertEquals(Random(1).nextInt(1, 21) + 2, rolled.one("Lobo").initiative)
        val waiting = CombatOps.rollMissing(camp, CombatOps.fromEncounter(camp, "X", listOf(1 to "wolf")), skipPlayers = true)
        assertNull(waiting.one("Nyra").initiative)
    }

    @Test
    fun areaDamageWithHalfTouchesCopiesAndThePlayerSheet() {
        val cb = started()
        val ids = cb.combatants.map { it.id }
        val c = CombatOps.damage(camp.copy(combats = listOf(cb)), cb.id, ids, 9, half = setOf(cb.one("Lobo 2").id)).campaign
        val hp = c.combats[0].combatants.associate { it.name to c.statsOf(it)?.effectiveHp() }
        assertEquals(mapOf<String, Int?>("Nyra" to 11, "Lobo 1" to 2, "Lobo 2" to 7), hp)
        assertEquals(11, c.entries.first { it.id == "nyra" }.stats?.currentHp)
        assertEquals(wolf, c.entries.first { it.id == "wolf" })
    }

    @Test
    fun concentrationAsksForASaveAndEndsAtZero() {
        val cb = started()
        val id = cb.one("Nyra").id
        val c = CombatOps.updateOne(camp.copy(combats = listOf(cb)), cb.id, id) { it.copy(concentration = "Bendición") }
        assertEquals(listOf(10), CombatOps.damage(c, cb.id, listOf(id), 6).checks.map { it.dc })
        val down = CombatOps.damage(c, cb.id, listOf(id), 60)
        assertEquals(emptyList(), down.checks)
        assertEquals("", down.campaign.combats[0].one("Nyra").concentration)
    }

    @Test
    fun ownTurnGivesBackReactionAndLegendaryActions() {
        val cb = started()
        val used = cb.copy(combatants = cb.combatants.map { it.copy(reactionUsed = true, legendaryMax = 3, legendaryUsed = 2) })
        val next = CombatOps.nextTurn(used)
        assertEquals(false to 0, next.one("Lobo 1").let { it.reactionUsed to it.legendaryUsed })
        assertEquals(true to 2, next.one("Lobo 2").let { it.reactionUsed to it.legendaryUsed })
    }

    @Test
    fun lairActsOnTwentyAndLosesTies() {
        val cb = CombatOps.addLair(started().init("Lobo 2", 20))
        assertEquals(listOf("Lobo 2", "Guarida", "Nyra", "Lobo 1"), cb.names())
        assertEquals(listOf("Nyra", "Lobo 2", "Guarida", "Lobo 1"), cb.init("Nyra", 20).names())
        assertEquals(cb, CombatOps.addLair(cb))
    }

    @Test
    fun hpTextAndHealth() {
        val s = StatBlock(hitPoints = 20)
        assertEquals(listOf<Int?>(6, 14, 5, 20), listOf("-14", "+8", "5", "99").runningFold(s as StatBlock?) { a, t -> a?.applyHpText(t) }.drop(1).map { it?.effectiveHp() })
        assertNull(s.applyHpText("abc")); assertNull(s.applyHpText("")); assertNull(s.applyHpText("-"))
        assertEquals(listOf(Health.HEALTHY, Health.BLOODIED, Health.DOWN), listOf(11, 10, 0).map { s.copy(currentHp = it).health() })
    }

    @Test
    fun pausedCombatSurvivesDiskAndResumesWhereItWas() {
        val dir = Files.createTempDirectory("ygd-combat").toFile()
        try {
            val cb = CombatOps.pause(CombatOps.nextTurn(started()))
            FolderCampaignStore(dir).save(camp.copy(combats = listOf(cb)))
            val read = FolderCampaignStore(dir).load("c")!!
            assertEquals(cb, read.combats.single())
            assertEquals(cb.copy(status = CombatStatus.ACTIVE), CombatOps.start(read, read.combats.single()))
        } finally {
            dir.deleteRecursively()
        }
    }

    @Test
    fun tableNeverSeesCombatsAndDeletedPlayerKeepsItsHp() {
        val c = camp.copy(combats = listOf(started()))
        assertTrue(TableView.mask(c).combats.isEmpty())
        assertTrue(app.odin.core.api.AudienceFilter.mesa(c).combats.isEmpty())
        val gone = CampaignOps.deleteEntry(c, "nyra", 1)
        assertEquals(20, gone.statsOf(gone.combats[0].one("Nyra"))?.effectiveHp())
    }
}
