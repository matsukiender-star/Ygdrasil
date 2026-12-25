package app.odin.desktop

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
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
        s.tab = Tab.NOTEBOOK
        s.sessionUi.startPage(s.campaign!!.pages.first())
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
        onNodeWithText("Iniciar combate").performClick()
        waitForIdle()
        assertEquals(listOf("Nyra", "Lobo 1", "Lobo 2"), s.combatUi.current(s.campaign!!)!!.combatants.map { it.name })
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
        onNodeWithText("Iniciar combate").performClick()
        onNodeWithText("Agregar").performClick()
        waitForIdle()
        onNode(hasSetTextAction() and androidx.compose.ui.test.hasText("Buscar o escribir un nombre nuevo", substring = true).or(hasSetTextAction() and androidx.compose.ui.test.isFocused())).performTextInput("Arpía")
        waitForIdle()
        repeat(2) { onAllNodesWithText("SRD")[0].performClick(); waitForIdle() }
        assertEquals(listOf("Nyra", "Lobo 1", "Lobo 2", "Arpía 1", "Arpía 2"), s.combatUi.current(s.campaign!!)!!.combatants.map { it.name })
        assertTrue(s.campaign!!.entries.none { it.name == "Arpía" })
    }

    @Test fun theFightLivesInItsBlockUntilItEnds() = runComposeUiTest {
        val s = state()
        val wolf = s.entry("wolf")!!
        s.saveEntry(wolf.copy(stats = wolf.stats!!.copy(attacks = listOf(app.odin.core.Attack("Mordisco", "+4", "2d4+2")))))
        setContent { App(s) }
        onNodeWithText("Iniciar combate").performClick()
        waitForIdle()
        onNodeWithText("Empezar").performClick()
        waitForIdle()

        // Tocar a alguien abre sus tiradas en el mismo renglón.
        val lobo = s.combatUi.current(s.campaign!!)!!.combatants.first { it.name == "Lobo 2" }
        s.combatUi.inspectId = lobo.id
        s.toast = null // el aviso de abajo tapa el botón según el orden que salga
        waitForIdle()
        onNodeWithText("+4").performScrollTo().performClick()
        waitForIdle()
        assertEquals("Mordisco: ataque", s.rolls.single().label)

        // Ctrl+Enter pasa de turno: no da el encuentro por jugado a media pelea.
        val before = s.turn()
        assertTrue(s.sessionUi.run())
        waitForIdle()
        assertTrue(s.turn() != before)

        // Al salir de Mesa y volver, la pelea sigue en su bloque.
        s.sessionUi.exitMesa()
        waitForIdle()
        s.sessionUi.startPage(s.campaign!!.pages.first())
        waitForIdle()
        onNodeWithText("Siguiente turno").assertExists()

        onNodeWithText("Terminar").performScrollTo().performClick()
        waitForIdle()
        assertEquals("1 ronda", s.sessionUi.marks(s.campaign!!)["b-1"]?.result)
        onNodeWithText("Siguiente turno").assertDoesNotExist()
    }

    @Test fun aFightCanStartAndResumeFromTheNotebook() = runComposeUiTest {
        val s = state()
        s.sessionUi.exitMesa()
        s.notebook.open("pg")
        setContent { App(s) }
        waitForIdle()
        onNodeWithText("Iniciar combate").performScrollTo().performClick()
        waitForIdle()
        assertTrue(s.sessionUi.mesaActive)
        onNodeWithText("Empezar").performClick()
        waitForIdle()
        onNodeWithText("Pausar").performClick()
        s.sessionUi.exitMesa()
        waitForIdle()
        onNodeWithText("En pausa", substring = true).assertExists()
        onNodeWithText("Seguir el combate").performScrollTo().performClick()
        waitForIdle()
        onNodeWithText("Continuar").assertExists()
        assertEquals(1, s.campaign!!.combats.size)
    }

    @Test fun theBuilderWritesTheBlockAndCreatesTheSheet() = runComposeUiTest {
        val s = state()
        s.sessionUi.exitMesa()
        s.notebook.open("pg")
        setContent { App(s) }
        waitForIdle()
        onNodeWithText("Armar encuentro").performScrollTo().performClick()
        waitForIdle()
        onNode(hasSetTextAction() and androidx.compose.ui.test.hasText("Buscar criatura", substring = true).or(hasSetTextAction() and androidx.compose.ui.test.isFocused())).performTextInput("Arpía")
        waitForIdle()
        onNodeWithText("VD 1 · 200 PX").performClick()
        waitForIdle()
        onNodeWithText("Guardar").performClick()
        waitForIdle()
        mainClock.advanceTimeBy(1500)
        waitForIdle()
        val harpy = s.campaign!!.entries.single { it.name == "Arpía" }
        assertEquals(listOf(2 to "wolf", 1 to harpy.id), app.odin.core.notebook.Blocks.parse(s.campaign!!.pages.first().body).flatMap { app.odin.core.notebook.Blocks.encounterCreatures(it, s.campaign!!) })
    }

    @Test fun theEncounterCanBeMeasuredWithEitherRules() = runComposeUiTest {
        val s = state()
        s.sessionUi.exitMesa()
        s.notebook.open("pg")
        s.update { c -> c.copy(entries = c.entries.map { e ->
            when (e.id) { "nyra" -> e.copy(player = PlayerProfile(classes = listOf(app.odin.core.ClassLevel("Guerrera", 3)))); else -> e.copy(stats = e.stats!!.copy(cr = "1/4")) }
        }) }
        setContent { App(s) }
        waitForIdle()
        onNodeWithText("Armar encuentro").performScrollTo().performClick()
        waitForIdle()
        onAllNodesWithText("contra 3 niveles", substring = true)[0].assertExists()
        onNodeWithText("5e 2014 · VD contra niveles").performClick()
        onNodeWithText("5e 2024 · presupuesto de PX").performClick()
        waitForIdle()
        assertEquals(app.odin.core.combat.EncounterRules.XP_2024, s.campaign!!.encounterRules)
        onAllNodesWithText("Dificultad: Baja · 100 PX")[0].assertExists()
    }

    @Test fun theTableViewShowsTheFightWithoutHitPoints() = runComposeUiTest {
        val s = state()
        setContent { App(s) }
        onNodeWithText("Iniciar combate").performClick()
        onNodeWithText("Empezar").performClick()
        waitForIdle()
        s.toggleTableView()
        waitForIdle()
        onNodeWithText("Lobo 1").assertExists()
        onNodeWithText("RONDA 1").assertExists()
        onNodeWithText("11/11", substring = true).assertDoesNotExist()
        onNodeWithText("Siguiente turno").assertDoesNotExist()
    }

    @Test fun aFallenPlayerRollsDeathSavesAndTheGroupRests() = runComposeUiTest {
        val s = state()
        setContent { App(s) }
        onNodeWithText("Iniciar combate").performClick()
        waitForIdle()
        enter("Cambiar PG de Nyra", "-20")
        enter("Cambiar PG de Nyra", "-3")
        assertEquals(1, s.entry("nyra")!!.player!!.deathSaves.failures)
        onAllNodesWithText("Éxito")[0].performScrollTo().performClick()
        waitForIdle()
        assertEquals(1, s.entry("nyra")!!.player!!.deathSaves.successes)
        onNodeWithText("Descanso largo").performScrollTo().performClick()
        waitForIdle()
        assertEquals(20, s.entry("nyra")!!.stats!!.effectiveHp())
        onNodeWithText("Tirar salvación").assertDoesNotExist()
    }

    @Test fun buildingABrandNewBlockSurvivesItsFirstSave() = runComposeUiTest {
        val s = state()
        s.sessionUi.exitMesa()
        s.update { c -> c.copy(pages = c.pages.map { it.copy(body = "> [!encuentro] Nuevo\n> Sin id todavía") }) }
        s.notebook.open("pg")
        setContent { App(s) }
        waitForIdle()
        // Un cambio de título hace que haya algo que guardar, y al guardar el bloque recibe su id.
        s.notebook.save("pg", "Otro", s.campaign!!.pages.first().body)
        onNodeWithText("Armar encuentro").performScrollTo().performClick()
        mainClock.advanceTimeBy(2500)
        waitForIdle()
        onNodeWithText("Guardar").assertExists()
    }

    @Test fun theTurnButtonsWorkFromAnotherBlock() = runComposeUiTest {
        val s = state()
        s.update { c -> c.copy(pages = c.pages.map { it.copy(body = it.body + "\n\n> [!leer] Fin\n> Se acabó. ^b-2") }) }
        setContent { App(s) }
        onNodeWithText("Iniciar combate").performClick()
        onNodeWithText("Empezar").performClick()
        waitForIdle()
        val before = s.turn()
        s.sessionUi.cur = 1
        waitForIdle()
        onNodeWithText("Siguiente turno").performScrollTo().performClick()
        waitForIdle()
        assertTrue(s.turn() != before)
    }

    @Test fun theHitPointsWindowCountsFailedDeathSaves() = runComposeUiTest {
        val s = state()
        setContent { App(s) }
        onNodeWithText("Iniciar combate").performClick()
        waitForIdle()
        enter("Cambiar PG de Nyra", "-20")
        // Nyra sale en la pelea y en el panel del grupo; solo el de la pelea abre la ventana de PG.
        onNode(androidx.compose.ui.test.hasText("0/20") and hasClickAction() and !androidx.compose.ui.test.hasText("Nyra")).performScrollTo().performClick()
        waitForIdle()
        onAllNodes(hasSetTextAction() and hasAnyAncestor(androidx.compose.ui.test.isPopup()))[0].performTextInput("3")
        onNodeWithText("Daño").performClick()
        onNodeWithText("Salvaciones de muerte: 1 de 3 fallos").assertExists()
        assertEquals(0, s.entry("nyra")!!.player!!.deathSaves.failures, "nada se guarda hasta picar Guardar")
        onNodeWithText("Guardar").performClick()
        waitForIdle()
        assertEquals(1, s.entry("nyra")!!.player!!.deathSaves.failures)
    }
}
