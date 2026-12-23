package app.odin.desktop

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.runComposeUiTest
import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.Entry
import app.odin.core.PlayerProfile
import app.odin.core.StatBlock
import app.odin.core.combat.statsOf
import app.odin.core.effectiveHp
import app.odin.core.notebook.Page
import app.odin.data.FolderCampaignStore
import app.odin.ui.App
import app.odin.ui.AppState
import app.odin.ui.Tab
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class CombatUiTest {
    private fun state(): AppState {
        val root = Files.createTempDirectory("ygd-combat-ui").toFile().apply { deleteOnExit() }
        val s = AppState(FolderCampaignStore(root), DesktopPlatform(), CoroutineScope(Dispatchers.Main))
        val entries = listOf(
            Entry("nyra", Category.PLAYER, "Nyra", stats = StatBlock(hitPoints = 20), player = PlayerProfile()),
            Entry("wolf", Category.CREATURE, "Lobo", stats = StatBlock(hitPoints = 11)),
        )
        s.openCampaign(Campaign("c1", "Prueba", entries = entries, pages = listOf(Page("pg", "P.md", "P", body = "> [!encuentro] Lobos\n> 2 × @[Lobo](wolf) ^b-1"))))
        s.tab = Tab.COMBAT
        return s
    }

    private fun AppState.hp() = campaign!!.let { c -> combatUi.current(c)!!.combatants.associate { it.name to c.statsOf(it)!!.effectiveHp() } }
    private fun AppState.turn() = combatUi.current(campaign!!)!!.let { cb -> cb.combatants.first { it.turnKey == cb.turn }.name }
    private fun ComposeUiTest.field(description: String) = onNode(hasSetTextAction() and hasAnyAncestor(hasContentDescription(description)))
    private fun ComposeUiTest.enter(description: String, text: String) {
        field(description).performTextReplacement(text)
        field(description).performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
    }

    @Test fun aWholeFightWithTheKeyboard() = runComposeUiTest {
        val s = state()
        setContent { App(s) }
        onNodeWithText("Nuevo combate").performClick()
        s.combatUi.add(s.entry("wolf")!!, 2, grouped = false)
        waitForIdle()
        enter("Iniciativa de Nyra", "15")
        enter("Iniciativa de Lobo 1", "18")
        enter("Iniciativa de Lobo 2", "3")
        onNodeWithText("Empezar").performClick()
        waitForIdle()
        assertEquals("Lobo 1", s.turn())

        enter("Cambiar PG de Nyra", "-5")
        assertEquals(15, s.hp()["Nyra"])
        enter("Cambiar PG de Nyra", "+2")
        assertEquals(17, s.hp()["Nyra"])
        assertEquals(17, s.entry("nyra")!!.stats!!.effectiveHp())

        assertTrue(s.onKey(Key.DirectionDown, ctrl = false, shift = false, alt = true))
        waitForIdle()
        assertEquals("Nyra", s.turn())

        s.combatUi.current(s.campaign!!)!!.combatants.filter { it.name.startsWith("Lobo") }.forEach { s.combatUi.mark(it, true) }
        s.combatUi.damage(9, half = true)
        waitForIdle()
        assertEquals(mapOf("Lobo 1" to 7, "Nyra" to 17, "Lobo 2" to 7), s.hp())
        assertEquals(11, s.entry("wolf")!!.stats!!.effectiveHp(), "la ficha de la criatura no se toca")

        s.undoLast()
        waitForIdle()
        assertEquals(11, s.hp()["Lobo 1"])
    }

    @Test fun addingFromTheDialogNumbersSrdCreatures() = runComposeUiTest {
        val s = state()
        setContent { App(s) }
        onNodeWithText("Nuevo combate").performClick()
        onNodeWithText("Agregar").performClick()
        waitForIdle()
        onNode(hasSetTextAction() and androidx.compose.ui.test.hasText("Buscar o escribir un nombre nuevo", substring = true).or(hasSetTextAction() and androidx.compose.ui.test.isFocused())).performTextInput("Arpía")
        waitForIdle()
        repeat(2) { onAllNodesWithText("SRD")[0].performClick(); waitForIdle() }
        assertEquals(listOf("Nyra", "Arpía 1", "Arpía 2"), s.combatUi.current(s.campaign!!)!!.combatants.map { it.name })
        assertTrue(s.campaign!!.entries.none { it.name == "Arpía" })
    }

    @Test fun mesaStartsTheFightAndEscGoesBackToTheScript() = runComposeUiTest {
        val s = state()
        setContent { App(s) }
        s.tab = Tab.NOTEBOOK
        s.notebook.open("pg")
        waitForIdle()
        assertTrue(s.sessionUi.toggle())
        waitForIdle()
        s.sessionUi.runAt(0)
        waitForIdle()
        onNodeWithText("Iniciar combate").performClick()
        waitForIdle()
        assertEquals(listOf("Nyra", "Lobo 1", "Lobo 2"), s.combatUi.current(s.campaign!!)!!.combatants.map { it.name })
        s.onKey(Key.Escape, ctrl = false, shift = false)
        assertTrue(s.sessionUi.mesaActive && !s.combatUi.inMesa)
    }
}
