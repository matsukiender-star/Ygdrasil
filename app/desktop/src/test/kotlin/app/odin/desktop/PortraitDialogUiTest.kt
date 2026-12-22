package app.odin.desktop

import androidx.compose.ui.graphics.asSkiaBitmap
import androidx.compose.ui.graphics.toComposeImageBitmap
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runComposeUiTest
import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.Entry
import app.odin.data.FolderCampaignStore
import app.odin.ui.App
import app.odin.ui.AppState
import app.odin.ui.PortraitCropDraft
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.jetbrains.skia.Color
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skia.Paint
import org.jetbrains.skia.Rect
import org.jetbrains.skia.Surface
import java.nio.file.Files
import kotlin.test.Test

/** El diálogo de retrato deja alejar hasta ver la imagen completa (bug de Matsuki: «no se achica»). */
@OptIn(ExperimentalTestApi::class)
class PortraitDialogUiTest {
    @Test fun zoomOutStopsAtWholeImage() = runComposeUiTest {
        val root = Files.createTempDirectory("ygd-ret").toFile().apply { deleteOnExit() }
        val s = AppState(FolderCampaignStore(root), DesktopPlatform(), CoroutineScope(Dispatchers.Main))
        s.openCampaign(Campaign(id = "c1", name = "Prueba", entries = listOf(Entry("e1", Category.CHARACTER, "Kael"))))
        s.tab = app.odin.ui.Tab.NPCS // el tablero se anima sin parar y la prueba nunca queda en reposo
        val surf = Surface.makeRasterN32Premul(800, 400)
        listOf(Color.RED, Color.GREEN, Color.BLUE, Color.YELLOW).forEachIndexed { i, c ->
            surf.canvas.drawRect(Rect.makeXYWH(i * 200f, 0f, 200f, 400f), Paint().apply { color = c })
        }
        val png = surf.makeImageSnapshot().encodeToData(EncodedImageFormat.PNG)!!.bytes
        s.portraitCropDraft = PortraitCropDraft("e1", "ancha.png", png, Image.makeFromEncoded(png).toComposeImageBitmap())
        setContent { App(s) }
        repeat(3) { onAllNodesWithContentDescription("Alejar")[0].performClick() }
        onNodeWithText("Zoom: 50%").assertExists()
        val img = onAllNodes(isRoot())[0].captureToImage().asSkiaBitmap()
        System.getProperty("ygd.shots")?.let { dir ->
            java.io.File(dir, "retrato-alejado.png").writeBytes(Image.makeFromBitmap(img).encodeToData()!!.bytes)
        }
    }
}
