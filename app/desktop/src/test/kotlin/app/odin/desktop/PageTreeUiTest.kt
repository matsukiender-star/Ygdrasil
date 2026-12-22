package app.odin.desktop

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.dragAndDrop
import androidx.compose.ui.test.runComposeUiTest
import app.odin.core.Campaign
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

/** Arrastrar páginas en el índice de la Libreta. */
@OptIn(ExperimentalTestApi::class)
class PageTreeUiTest {
    @Test fun dragPageOntoFolderMovesItInside() = dragOntoFolder(edge = false)

    /** Soltar apenas dentro del borde de arriba de la carpeta: antes la página caía fuera por unos 17 px. */
    @Test fun dropAtFolderTopEdgeStillGoesInside() = dragOntoFolder(edge = true)

    /** La carpeta se crea con la Libreta ya abierta (como con el botón «Carpeta»). El fallo de las filas viejas solo salió
     * con el ratón real (esta prueba pasaba también antes); queda para cubrir el flujo. */
    @Test fun folderCreatedWhileOpenAcceptsDrop() = dragOntoFolder(edge = false, late = true)

    private fun dragOntoFolder(edge: Boolean, late: Boolean = false) = runComposeUiTest {
        val root = Files.createTempDirectory("ygd-tree").toFile().apply { deleteOnExit() }
        val s = AppState(FolderCampaignStore(root), DesktopPlatform(), CoroutineScope(Dispatchers.Main))
        s.openCampaign(Campaign(id = "c1", name = "Prueba", pages = listOf(
            Page("pg-1", "Uno.md", "Uno"), Page("pg-2", "Dos.md", "Dos"),
        )))
        s.tab = Tab.NOTEBOOK
        if (!late) s.notebook.addFolder("carpeta")
        setContent { App(s) }
        waitForIdle()
        if (late) { s.notebook.addFolder("carpeta"); waitForIdle() }
        val folder = onNodeWithText("carpeta").fetchSemanticsNode().boundsInRoot
        // La última página («Uno», van en orden alfabético) se arrastra hacia arriba hasta el renglón de la carpeta.
        val handle = onAllNodesWithContentDescription("Arrastrar para mover la página")[1]
        val hb = handle.fetchSemanticsNode().boundsInRoot
        val dy = (if (edge) folder.top + 4f else folder.center.y) - hb.center.y
        handle.performMouseInput {
            // La agarradera está a la izquierda de la fila (la fila entera lleva su descripción).
            val grip = Offset(19f, centerY)
            dragAndDrop(grip, grip + Offset(0f, dy), durationMillis = 400)
        }
        waitForIdle()
        assertEquals("carpeta/Uno.md", s.campaign!!.pages.first { it.id == "pg-1" }.path)
    }
}
