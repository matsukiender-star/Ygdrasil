package app.odin.desktop

import androidx.compose.ui.graphics.toAwtImage
import androidx.compose.ui.test.*
import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.Entry
import app.odin.core.system.BuiltInSystems
import app.odin.core.system.rules
import app.odin.core.totalLevel
import app.odin.core.withCategory
import app.odin.data.FolderCampaignStore
import app.odin.ui.App
import app.odin.ui.AppState
import app.odin.ui.Tab
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import java.io.File
import java.nio.file.Files
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** Con YGD_SHOTS=carpeta, las pruebas guardan ahí lo que se ve. */
@OptIn(ExperimentalTestApi::class)
internal fun ComposeUiTest.shot(name: String) {
    val dir = System.getenv("YGD_SHOTS") ?: return
    waitForIdle()
    val roots = onAllNodes(isRoot())
    ImageIO.write(roots[roots.fetchSemanticsNodes().size - 1].captureToImage().toAwtImage(), "png", File(dir, "$name.png"))
}

internal fun uiState(c: Campaign, platform: app.odin.core.Platform = DesktopPlatform()): AppState {
    val root = Files.createTempDirectory("ygd-ui").toFile().apply { deleteOnExit() }
    return AppState(FolderCampaignStore(root), platform, CoroutineScope(Dispatchers.Main)).apply {
        changeAppSettings(settings.copy(useNativeEditor = true))
        openCampaign(c)
        tab = Tab.NOTEBOOK
    }
}

/** Crear un personaje paso a paso y subirlo de nivel desde su hoja. */
@OptIn(ExperimentalTestApi::class)
class AssistantUiTest {
    private val blank = Entry("pj", Category.PLAYER, "PJ sin nombre").withCategory(Category.PLAYER)

    @Test fun createsAndLevelsUpFromTheSheet() = runDesktopComposeUiTest(1280, 900) {
        val s = uiState(Campaign(id = "c1", name = "Prueba", systemId = BuiltInSystems.dnd5e2024.id, entries = listOf(blank)))
        s.tab = Tab.PLAYERS; s.fullPlayerSheetId = "pj"
        setContent { App(s) }
        onNodeWithText("Crear paso a paso").performClick()
        waitForIdle()
        onAllNodes(hasSetTextAction() and hasAnyAncestor(isPopup()))[0].performTextInput("Lía")
        shot("crear")
        onNodeWithText("Crear").performClick()
        waitForIdle()
        fun e() = s.campaign!!.entries.single()
        assertEquals("Lía", e().name); assertEquals(1, e().player!!.totalLevel())
        onNodeWithText("Subir de nivel").performClick()
        waitForIdle()
        shot("subir")
        onAllNodesWithText("Subir de nivel")[1].performClick()
        waitForIdle()
        assertEquals(2, e().player!!.totalLevel())
        assertTrue(e().stats!!.hitPoints > 8)
        shot("hoja")
    }

    @Test fun aSheetOfAnotherSystemRollsAndTheSystemIsEdited() = runDesktopComposeUiTest(1280, 1000) {
        val s = uiState(Campaign(id = "c1", name = "Prueba", systemId = BuiltInSystems.percentil.id, entries = listOf(blank.copy(name = "Ana"))))
        s.tab = Tab.PLAYERS; s.fullPlayerSheetId = "pj"
        setContent { App(s) }
        waitForIdle()
        shot("percentil")
        onNodeWithContentDescription("Subir Observar").performClick()
        waitForIdle()
        assertEquals("26", s.campaign!!.entries.single().sheet["observar"])
        s.rollCheck("Ana: Observar" to 26)
        mainClock.advanceTimeBy(3000)
        shot("percentil-tirada")
        assertEquals(26, s.rolls.single().target)
        s.rolls = emptyList(); s.rulesOpen = true
        waitForIdle()
        onNodeWithText("Editar el sistema").performClick()
        shot("editor")
        onAllNodes(hasSetTextAction() and hasAnyAncestor(isPopup()))[0].performTextReplacement("Brumas")
        onNodeWithText("Guardar").performClick()
        waitForIdle()
        assertEquals("Brumas", s.campaign!!.rules.nombre)
        assertEquals("26", s.campaign!!.entries.single().sheet["observar"], "los valores de la ficha siguen")
    }
}
