package app.odin

import app.odin.core.ActionKind
import app.odin.core.Campaign
import app.odin.core.CampaignOps
import app.odin.core.Category
import app.odin.core.Entry
import app.odin.core.PlayerAction
import app.odin.core.PlayerProfile
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class PlayerCompanionsAndActionsTest {
    @Test
    fun oldPlayerProfileDeserializesWithoutCompanionsOrActions() {
        val oldJson = """{"playerName":"Ana","race":"Elfa"}"""
        val decoded = Json { ignoreUnknownKeys = true }.decodeFromString(PlayerProfile.serializer(), oldJson)
        assertTrue(decoded.companionIds.isEmpty())
        assertTrue(decoded.actions.isEmpty())
    }

    @Test
    fun deletingCompanionCleansPlayerCompanionIds() {
        val wolf = Entry("wolf", Category.CREATURE, "Lobo")
        val pj = Entry(
            "pj",
            Category.PLAYER,
            "Kael",
            player = PlayerProfile(
                companionIds = listOf("wolf"),
                actions = listOf(PlayerAction("a1", ActionKind.BONUS, "Paso astuto")),
            ),
        )
        val c = Campaign("c1", "Prueba", entries = listOf(wolf, pj))
        val after = CampaignOps.deleteEntry(c, "wolf", 10L)
        val updatedPj = after.entries.single { it.id == "pj" }
        assertTrue(updatedPj.player!!.companionIds.isEmpty())
        assertEquals(1, updatedPj.player.actions.size)
    }
}
