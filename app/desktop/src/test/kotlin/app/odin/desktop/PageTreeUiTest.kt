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
    @Test fun dragPageOntoFolderMovesItInside() = runComposeUiTest {
        val root = Files.createTempDirectory("ygd-tree").toFile().apply { deleteOnExit() }
        val s = AppState(FolderCampaignStore(root), DesktopPlatform(), CoroutineScope(Dispatchers.Main))
        s.openCampaign(Campaign(id = "c1", name = "Prueba", pages = listOf(
            Page("pg-1", "Uno.md", "Uno"), Page("pg-2", "Dos.md", "Dos"),
        )))
        s.tab = Tab.NOTEBOOK
        s.notebook.addFolder("carpeta")
        setContent { App(s) }
        waitForIdle()
        val folder = onNodeWithText("carpeta").fetchSemanticsNode().boundsInRoot
        // La última página («Uno», van en orden alfabético) se arrastra hacia arriba hasta el renglón de la carpeta.
        val handle = onAllNodesWithContentDescription("Arrastrar para mover la página")[1]
        val hb = handle.fetchSemanticsNode().boundsInRoot
        val dy = folder.center.y - hb.center.y
        handle.performMouseInput {
            // La agarradera está a la izquierda de la fila (la fila entera lleva su descripción).
            val grip = Offset(19f, centerY)
            dragAndDrop(grip, grip + Offset(0f, dy), durationMillis = 400)
        }
        waitForIdle()
        assertEquals("carpeta/Uno.md", s.campaign!!.pages.first { it.id == "pg-1" }.path)
    }
}
