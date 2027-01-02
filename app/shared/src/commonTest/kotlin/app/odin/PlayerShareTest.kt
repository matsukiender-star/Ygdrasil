package app.odin

import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.Entry
import app.odin.core.PlayerProfile
import app.odin.core.StatBlock
import app.odin.core.combat.Combat
import app.odin.core.combat.CombatStatus
import app.odin.core.combat.Combatant
import app.odin.core.sharable
import app.odin.core.sharedView
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class PlayerShareTest {
    private val c = Campaign(
        id = "c", name = "Alba", privateNotes = "SECRETO-campaña",
        entries = listOf(
            Entry("kael", Category.PLAYER, "Kael", body = "SECRETO-nota", stats = StatBlock(hitPoints = 20, currentHp = 12, hpNotes = "SECRETO-pg"), player = PlayerProfile(race = "Elfo")),
            Entry("nyra", Category.PLAYER, "Nyra", stats = StatBlock(hitPoints = 33), player = PlayerProfile()),
            Entry("doble", Category.PLAYER, "SECRETO-pj", isPrivate = true, player = PlayerProfile()),
            Entry("ogro", Category.CREATURE, "Ogro", stats = StatBlock(hitPoints = 59)),
        ),
        combats = listOf(
            Combat("p", "Puente", listOf(
                Combatant("a", "Kael", "kael"), Combatant("b", "Ogro", "ogro", stats = StatBlock(hitPoints = 59, currentHp = 20), note = "SECRETO-plan"),
                Combatant("x", "SECRETO-espía", stats = StatBlock(), hidden = true), Combatant("g", "SECRETO-guarida", lair = true),
            ), round = 2, turn = "a", status = CombatStatus.ACTIVE),
        ),
    )

    @Test fun showsOwnSheetAndPublicTurns() {
        val v = c.sharedView("kael")!!
        assertEquals(listOf(12, 20, 2), listOf(v.hp, v.maxHp, v.round))
        assertEquals(listOf("Kael", "Ogro"), v.turns.flatMap { it.fighters }.map { it.name })
        assertTrue(v.turns.first().active && v.turns.first().fighters.single().you)
        assertEquals("Malherido", v.turns[1].fighters.single().health)
    }

    @Test fun nothingOfTheDmGoesOut() {
        val text = Json.encodeToString(c.sharedView("kael"))
        assertFalse("SECRETO" in text, text)
        assertFalse("59" in text || "33" in text, text)
    }

    @Test fun onlyPlayersThatAreNotSecret() {
        assertEquals(listOf("kael", "nyra"), c.sharable().map { it.id })
        assertNull(c.sharedView("doble")); assertNull(c.sharedView("ogro")); assertNull(c.sharedView("nadie"))
        assertEquals(0, c.copy(combats = emptyList()).sharedView("nyra")!!.round)
    }
}
