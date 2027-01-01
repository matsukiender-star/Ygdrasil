package app.odin.desktop

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.test.captureToImage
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
import androidx.compose.ui.test.runDesktopComposeUiTest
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

    /** El botón «Daño / Cura» de un combatiente: cantidad y qué hacer. */
    private fun ComposeUiTest.hit(name: String, amount: Int, action: String) {
        onNode(hasContentDescription("Cambiar PG de $name")).performScrollTo().performClick()
        waitForIdle()
        onNode(hasSetTextAction() and androidx.compose.ui.test.isFocused()).performTextInput("$amount")
        waitForIdle()
        onAllNodesWithText(action).let { it[it.fetchSemanticsNodes().lastIndex] }.performClick()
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

        hit("Nyra", 5, "Daño")
        assertEquals(15, s.hp()["Nyra"])
        hit("Nyra", 2, "Curar")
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

    /** Atacar tira todo junto y el daño se le pasa a quien toque con un clic, entero o a la mitad. */
    @Test fun rolledDamageGoesToTheTargetInOneClick() = runComposeUiTest {
        val s = state()
        val wolf = s.entry("wolf")!!
        s.saveEntry(wolf.copy(stats = wolf.stats!!.copy(attacks = listOf(app.odin.core.Attack("Mordisco", "+4", "1d4+5")))))
        setContent { App(s) }
        onNodeWithText("Iniciar combate").performClick()
        waitForIdle()
        onNodeWithText("Empezar").performClick()
        waitForIdle()
        s.combatUi.inspectId = s.combatUi.current(s.campaign!!)!!.combatants.first { it.name == "Lobo 1" }.id
        s.toast = null
        waitForIdle()
        onNode(hasContentDescription("Atacar con Mordisco")).performScrollTo().performClick()
        waitForIdle()
        val rolled = s.combatUi.rolledDamage!!
        shot("combate-atacar")
        onNode(hasContentDescription("Aplicar $rolled de daño a Nyra")).performScrollTo().performClick()
        waitForIdle()
        assertEquals(20 - rolled, s.hp()["Nyra"])
        // Ya recibió esta tirada: sus botones se van para que un doble clic no pegue dos veces.
        onNode(hasContentDescription("Aplicar la mitad del daño a Nyra")).assertDoesNotExist()
        onNode(hasContentDescription("Aplicar la mitad del daño a Lobo 2")).performScrollTo().performClick()
        waitForIdle()
        assertEquals(11 - rolled / 2, s.hp()["Lobo 2"])

        // Sin la bandeja a la vista ya no hay daño pendiente que picar por error.
        s.closeDice()
        waitForIdle()
        onNode(hasContentDescription("Cambiar PG de Nyra")).assertExists()

        // Las casillas solo salen al elegir a varios.
        onNode(hasContentDescription("Marcar a Nyra")).assertDoesNotExist()
        onNodeWithText("Varios a la vez").performScrollTo().performClick()
        waitForIdle()
        onNode(hasContentDescription("Marcar a Nyra")).assertExists()
        shot("combate-varios")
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
        onNode(hasContentDescription("Más opciones del combate")).performScrollTo().performClick()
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
        hit("Nyra", 20, "Daño")
        hit("Nyra", 3, "Daño")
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
        hit("Nyra", 20, "Daño")
        // Nyra sale en la pelea y en el panel del grupo; solo el de la pelea abre la ventana de PG.
        onNode(androidx.compose.ui.test.hasText("0/20") and hasClickAction() and !androidx.compose.ui.test.hasText("Nyra")).performScrollTo().performClick()
        waitForIdle()
        onNodeWithText("Temporales y estados").performClick()
        waitForIdle()
        onAllNodes(hasSetTextAction() and hasAnyAncestor(androidx.compose.ui.test.isPopup()))[0].performTextInput("3")
        onNodeWithText("Daño").performClick()
        onNodeWithText("Salvaciones de muerte: 1 de 3 fallos").assertExists()
        assertEquals(0, s.entry("nyra")!!.player!!.deathSaves.failures, "nada se guarda hasta picar Guardar")
        onNodeWithText("Guardar").performClick()
        waitForIdle()
        assertEquals(1, s.entry("nyra")!!.player!!.deathSaves.failures)
    }

    @Test fun classResourcesAreSpentAtTheTableAndComeBackWithARest() = runComposeUiTest {
        val s = state()
        val nyra = s.entry("nyra")!!
        s.saveEntry(nyra.copy(player = nyra.player!!.copy(resources = listOf(app.odin.core.system.Recurso("rec1", "Ki", "2", listOf("corto", "largo"))))))
        setContent { App(s) }
        waitForIdle()
        shot("mesa-recursos")
        repeat(3) { onNode(hasContentDescription("Gastar Ki") and hasClickAction()).performScrollTo().performClick(); waitForIdle() }
        onNodeWithText("Ki 0 de 2").assertExists() // el tercer clic no pasa de cero
        onNodeWithText("Inspiración").performClick()
        waitForIdle()
        assertTrue(s.entry("nyra")!!.player!!.inspired)
        onNodeWithText("Descanso corto").performScrollTo().performClick()
        waitForIdle()
        onNodeWithText("Ki 2 de 2").assertExists()
    }

    @Test fun advantageAndTheRulesAreAtHandInMesa() = runComposeUiTest {
        val s = state()
        setContent { App(s) }
        s.roll("Sigilo" to "1d20+3")
        waitForIdle()
        val first = s.rolls.single()
        onNodeWithText("Ventaja").performScrollTo().performClick()
        waitForIdle()
        assertTrue(s.rolls.single().total >= first.total)
        assertEquals(s.rolls.toList(), s.rollLog.toList(), "el historial cambia esa tirada, no agrega otra")
        mainClock.advanceTimeBy(2000)
        waitForIdle()
        shot("mesa-ventaja")
        s.roll("Daño" to "2d6")
        waitForIdle()
        onNodeWithText("Ventaja").assertDoesNotExist()

        onNodeWithText("Reglas").performClick()
        waitForIdle()
        shot("reglas")
        onNode(hasSetTextAction() and androidx.compose.ui.test.hasText("Buscar: cobertura", substring = true).or(hasSetTextAction() and androidx.compose.ui.test.isFocused())).performTextInput("asustado")
        waitForIdle()
        onNodeWithText("Asustado").assertExists()
        onNodeWithText("Mithril").assertDoesNotExist()
        assertTrue(s.onKey(Key.Escape, ctrl = false, shift = false, alt = false))
        assertTrue(!s.rulesOpen)
    }

    @Test fun finishingSharesTheExperienceOfTheFallen() = runComposeUiTest {
        val s = state()
        s.update { c -> c.copy(entries = c.entries.map { e ->
            if (e.id == "nyra") e.copy(player = PlayerProfile(classes = listOf(app.odin.core.ClassLevel("Guerrera", 1)), xp = 260)) else e.copy(stats = e.stats!!.copy(cr = "1/4"))
        }) }
        setContent { App(s) }
        onNodeWithText("Iniciar combate").performClick()
        onNodeWithText("Empezar").performClick()
        waitForIdle()
        hit("Lobo 1", 30, "Daño") // cae uno; el otro huye
        onNodeWithText("Terminar").performScrollTo().performClick()
        waitForIdle()
        onNodeWithText("Nyra ya alcanza el nivel 2.").assertExists()
        shot("repartir-px")
        onNodeWithText("Repartir y terminar").performClick()
        waitForIdle()
        assertEquals(310, s.entry("nyra")!!.player!!.xp)
        assertEquals(app.odin.core.combat.CombatStatus.FINISHED, s.campaign!!.combats.single().status)
        assertEquals(20, app.odin.core.combat.Rewards.levelFor(355000))
        assertEquals(1, app.odin.core.combat.Rewards.levelFor(299))
    }

    @Test fun aResourceIsCreatedInTheSheet() = runComposeUiTest {
        val s = state()
        s.sessionUi.exitMesa()
        s.tab = Tab.PLAYERS
        s.fullPlayerSheetId = "nyra"
        setContent { App(s) }
        waitForIdle()
        onNodeWithText("Recurso").performScrollTo().performClick()
        waitForIdle()
        onNode(hasSetTextAction() and androidx.compose.ui.test.hasText("Furia, Ki…")).performScrollTo().performTextInput("Furia")
        waitForIdle()
        shot("hoja-recursos")
        onNodeWithText("Furia 1 de 1").assertExists()
        assertEquals(listOf("largo"), s.entry("nyra")!!.player!!.resources.single().recarga)
    }

    @Test fun anOldRollDoesNotFollowIntoTheCampaign() = runComposeUiTest {
        val s = state()
        val c = s.campaign!!
        setContent { App(s) }
        s.closeCampaign(); s.diceRollerOpen = true; s.roll("d20" to "1d20")
        waitForIdle()
        onNodeWithText("Cerrar").performClick()
        waitForIdle()
        s.openCampaign(c)
        assertTrue(s.rolls.isEmpty() && s.rollLog.size == 1)
    }

    @Test fun theShelfRollsDiceWithoutACampaign() = runComposeUiTest {
        val s = state()
        s.closeCampaign()
        setContent { App(s) }
        waitForIdle()
        onNode(hasContentDescription("Tirar dados") and hasClickAction()).performClick()
        waitForIdle()
        onNodeWithText("d20").performClick()
        waitForIdle()
        onNodeWithText("Desventaja").performScrollTo().performClick()
        assertEquals(1, s.rollLog.size)
        assertEquals(app.odin.core.RollMode.DISADVANTAGE, s.rolls.single().mode)
    }

    /** Una pelea que no estaba en la página: se arma y se juega desde Mesa. */
    @Test fun anImprovisedFightFromMesa() = runComposeUiTest {
        val s = state()
        setContent { App(s) }
        waitForIdle()
        onNodeWithText("Combate").performClick()
        waitForIdle()
        val c = s.campaign!!
        val cb = s.combatUi.loose(c)!!
        assertEquals(listOf("Nyra"), cb.combatants.map { it.name })
        assertTrue(s.combatUi.adding)
        s.combatUi.adding = false
        s.combatUi.add(c.entries.first { it.id == "wolf" }, 1, grouped = false)
        s.combatUi.start()
        val first = s.turn()
        assertTrue(s.onKey(Key.Enter, ctrl = true, shift = false))
        assertTrue(first != s.turn()) // Ctrl+Enter pasa de turno en ella, no en el bloque de abajo
        s.combatUi.finish(s.combatUi.loose(s.campaign!!)!!)
        waitForIdle()
        assertEquals(null, s.combatUi.loose(s.campaign!!))
        onNodeWithText("Combate").assertExists()
    }

    @Test fun mesaListsEveryHeadingAndChecksUseTheSheet() {
        val s = state()
        val body = "## 1. Uno\ntexto\n\n## 2. Dos\n```\n# esto es código\n```\n> [!cd 12 percepcion] Pista\n> algo ^b-9\n\n## 3. Tres\nfin"
        val nyra = s.campaign!!.entries.first { it.id == "nyra" }.let { it.copy(player = it.player!!.copy(skillOverrides = mapOf("percepcion" to 30))) }
        s.openCampaign(s.campaign!!.copy(entries = listOf(nyra), pages = listOf(Page("pg", "P.md", "P", body = body))))
        s.sessionUi.startPage(s.campaign!!.pages.first())
        val (scenes, steps) = s.sessionUi.build(s.campaign!!)
        assertEquals(listOf("P", "1. Uno", "2. Dos", "3. Tres"), scenes.map { it.title })
        val check = steps.single { it.playable }
        assertEquals("2. Dos", scenes[check.scene].title)
        s.sessionUi.rollCheck(check, listOf(nyra))
        val total = s.rolls.single().total
        assertTrue(total in 31..50)
        assertEquals("Nyra $total éxito", s.sessionUi.marks(s.campaign!!).getValue("b-9").result)
    }

    @Test fun aTimedConditionEndsByItself() {
        val s = state()
        s.combatUi.create("Lobos", listOf(1 to "wolf"))
        s.combatUi.start()
        fun nyra() = s.combatUi.current(s.campaign!!)!!.combatants.first { it.name == "Nyra" }
        fun states() = s.campaign!!.entries.first { it.id == "nyra" }.stats!!.conditions
        s.combatUi.changeStats(nyra()) { it.copy(conditions = setOf("Aturdido", "Cegado")) }
        s.combatUi.changeOne(nyra()) { it.copy(timers = mapOf("Aturdido" to 2)) }
        fun endNyraTurn() { while (s.turn() != "Nyra") s.combatUi.turn(1); s.combatUi.turn(1) }
        endNyraTurn()
        assertEquals(mapOf("Aturdido" to 1), nyra().timers)
        assertEquals(setOf("Aturdido", "Cegado"), states())
        endNyraTurn()
        assertEquals(setOf("Cegado"), states())
        assertEquals("Se le acabó a Nyra: Aturdido", s.toast)
        s.combatUi.changeOne(nyra()) { it.copy(timers = mapOf("Cegado" to 3)) }
        s.combatUi.changeStats(nyra()) { it.copy(conditions = emptySet()) }
        assertEquals(emptyMap(), nyra().timers) // quitarlo a mano también borra su cuenta
    }

    @Test fun aHitThatDropsACreatureSaysSo() {
        val s = state()
        s.combatUi.create("Lobos", listOf(1 to "wolf"))
        fun wolf() = s.combatUi.current(s.campaign!!)!!.combatants.first { it.stats != null }
        s.toast = null
        s.combatUi.applyRolled(wolf(), 4)
        assertEquals(null, s.toast)
        s.combatUi.applyRolled(wolf(), 4) // el segundo clic de un doble clic no pega
        assertEquals(7, s.combatUi.current(s.campaign!!)!!.combatants.first { it.stats != null }.stats!!.effectiveHp())
        s.roll("Mordida" to "1d6")
        s.combatUi.applyRolled(wolf(), 50)
        assertEquals("${wolf().name} cae", s.toast)
    }

    @Test fun theTurnOfAGroupNamesOneThatIsStillUp() = runComposeUiTest {
        val s = state()
        s.campaign!!.let { c -> s.combatUi.create("Lobos", blockId = "b-1"); s.combatUi.add(c.entries.first { it.id == "wolf" }, 2, grouped = true) }
        s.combatUi.start()
        fun wolves() = s.combatUi.current(s.campaign!!)!!.combatants.filter { it.stats != null }
        while (s.combatUi.current(s.campaign!!)!!.turn != wolves().first().turnKey) s.combatUi.turn(1)
        s.combatUi.applyRolled(wolves().first(), 50)
        setContent { App(s) }
        waitForIdle()
        onNodeWithText("Le toca a ${wolves()[1].name}", substring = true).assertExists()
    }

    /** Con poco ancho el panel de Mesa es una pestaña aparte: la nota rápida sale encima y no hasta salir de Mesa. */
    @Test fun aQuickNoteInANarrowMesa() = runDesktopComposeUiTest(width = 700, height = 800) {
        val s = state()
        setContent { App(s) }
        waitForIdle()
        assertTrue(s.sessionUi.mesaShown)
        assertTrue(s.onKey(Key.N, ctrl = true, shift = true))
        waitForIdle()
        onNode(hasSetTextAction() and androidx.compose.ui.test.isFocused()).performTextInput("el barquero miente")
        onNode(hasSetTextAction() and androidx.compose.ui.test.isFocused()).performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertEquals("el barquero miente", s.campaign!!.notePad.single().text)
        assertTrue(!s.sessionUi.quickNoteOpen)
    }

    @Test fun theDiceWindowKeepsTheRollToItself() = runComposeUiTest {
        val s = state()
        s.sessionUi.exitMesa()
        s.tab = Tab.PLAYERS
        s.roll("Prueba" to "1d20")
        setContent { App(s) }
        waitForIdle()
        onNodeWithText("Desventaja").assertExists()
        s.diceWindow = true
        waitForIdle()
        onNodeWithText("Desventaja").assertDoesNotExist()
        s.closeDiceWindow()
        waitForIdle()
        onNodeWithText("Desventaja").assertDoesNotExist() // la tirada vieja no regresa abajo
    }

    @Test fun mesaStaysAliveWhileLookingElsewhere() = runComposeUiTest {
        val s = state()
        setContent { App(s) }
        waitForIdle()
        onNode(hasContentDescription("Tramas")).performClick() // un clic desde Mesa (el tablero se anima sin parar y la prueba no acabaría)
        waitForIdle()
        assertEquals(Tab.ENTRIES, s.tab)
        assertTrue(s.sessionUi.mesaActive && !s.sessionUi.mesaShown)
        onNodeWithText("VOLVER A MESA").performClick() // y un clic de regreso
        waitForIdle()
        assertTrue(s.sessionUi.mesaShown)

        // La nota se escribe y se queda a la vista dentro de Mesa.
        assertTrue(s.onKey(Key.N, ctrl = true, shift = true))
        waitForIdle()
        onNode(hasSetTextAction() and androidx.compose.ui.test.isFocused()).performTextInput("el barquero miente")
        onNode(hasSetTextAction() and androidx.compose.ui.test.isFocused()).performKeyInput { pressKey(Key.Enter) }
        waitForIdle()
        assertEquals("el barquero miente", s.campaign!!.notePad.single().text)
        s.toast = null
        onNodeWithText("el barquero miente").performScrollTo()
        shot("mesa-notas")

        // La barra de PG del grupo abre la calculadora.
        onNode(hasContentDescription("PG de Nyra")).performScrollTo().performClick()
        waitForIdle()
        onNodeWithText("Curar al máximo").assertExists()
        shot("grupo-pg")
    }

    @Test fun codeIsCopiedLiterallyFromMesaWithANotice() = runComposeUiTest {
        val s = state()
        val c = s.campaign!!
        s.openCampaign(c.copy(pages = c.pages.map { it.copy(body = "```\n**Espada** +1\n  daño 1d8\n```\n\n" + it.body) }))
        s.sessionUi.startPage(s.campaign!!.pages.first())
        var copied = ""
        setContent {
            val base = androidx.compose.ui.platform.LocalClipboardManager.current
            val spy = object : androidx.compose.ui.platform.ClipboardManager by base { override fun setText(annotatedString: androidx.compose.ui.text.AnnotatedString) { copied = annotatedString.text } }
            androidx.compose.runtime.CompositionLocalProvider(androidx.compose.ui.platform.LocalClipboardManager provides spy) { App(s) }
        }
        waitForIdle()
        onNodeWithText("Copiar").performScrollTo().performClick()
        waitForIdle()
        assertEquals("**Espada** +1\n  daño 1d8", copied)
        assertEquals("Copiado al portapapeles", s.toast)
        shot("mesa-codigo")
    }

    private fun ComposeUiTest.shot(name: String) = System.getProperty("ygd.shots")?.let { dir ->
        val img = onAllNodes(androidx.compose.ui.test.isRoot())[0].captureToImage().asSkiaBitmap()
        java.io.File(dir, "$name.png").writeBytes(org.jetbrains.skia.Image.makeFromBitmap(img).encodeToData()!!.bytes)
    }
}
