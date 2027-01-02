package app.odin.desktop

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import app.odin.core.*
import app.odin.core.world.*
import app.odin.ui.App
import app.odin.ui.Tab
import java.awt.Color
import java.awt.image.BufferedImage
import java.io.ByteArrayOutputStream
import javax.imageio.ImageIO
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class MapsUiTest {
    private fun png(): ByteArray {
        val i = BufferedImage(800, 600, BufferedImage.TYPE_INT_RGB); val g = i.createGraphics()
        g.color = Color(196, 178, 138); g.fillRect(0, 0, 800, 600); g.color = Color(84, 120, 84); g.fillOval(60, 60, 320, 240); g.color = Color(80, 110, 150); g.fillRect(500, 0, 90, 600)
        return ByteArrayOutputStream().also { ImageIO.write(i, "png", it) }.toByteArray()
    }

    @Test fun pinsRoutesPortalsAndThePlayersView() = runDesktopComposeUiTest(1280, 860) {
        val c = Campaign(id = "c1", name = "Prueba", entries = listOf(Entry("e", Category.PLACE, "El pozo")))
        val s = uiState(c)
        s.repo.save(c)
        val image = s.repo.storeFile("c1", "imagenes", "region.png", png())
        s.update { it.copy(maps = listOf(WorldMap("m", "Región", image, listOf(MapPin("p", .25f, .3f, PinKind.TRAP, "Foso"), MapPin("q", .7f, .6f, PinKind.PORTAL, "Cripta", mapId = "n", secret = false)), grid = 20, across = 40f, public = true), WorldMap("n", "Cripta", image))) }
        s.tab = Tab.MAPS
        setContent { App(s) }
        waitForIdle()
        onNodeWithText("Poner pin").performClick()
        onNodeWithContentDescription("Mapa Región").performMouseInput { click(Offset(width * .5f, height * .4f)) }
        waitForIdle()
        val made = s.campaign!!.maps[0].pins.last()
        assertEquals(3, s.campaign!!.maps[0].pins.size); assertEquals(.5f, made.x, .01f)
        onNodeWithText("Ruta del grupo").performClick()
        for (x in listOf(.3f, .5f, .65f)) { onNodeWithContentDescription("Mapa Región").performMouseInput { click(Offset(width * x, height * .8f)) }; mainClock.advanceTimeBy(600); waitForIdle() }
        assertEquals(3, s.campaign!!.maps[0].route.size)
        onNodeWithText("km", substring = true).assertExists()
        onNodeWithText("Mover").performClick()
        // Arrastrar un pin lo cambia de lugar.
        onNodeWithContentDescription("Pin Foso").performMouseInput { dragAndDrop(center, center + Offset(120f, 60f)) }
        waitForIdle()
        assertTrue(s.campaign!!.maps[0].pins[0].x > .3f, "${s.campaign!!.maps[0].pins[0]}")
        onNodeWithContentDescription("Pin Cripta").performClick(); waitForIdle(); s.toast = null; shot("mapa")
        onNodeWithText("Ir a Cripta").performClick(); waitForIdle()
        onNodeWithText("Salir a Región").performClick(); waitForIdle()
        onNodeWithText("Opciones").performClick(); waitForIdle(); s.update { x -> x.copy(maps = x.maps.map { it.copy(layer = MapLayer.RAIN) }) }; waitForIdle(); shot("mapa-opciones")
        s.tableView = true; waitForIdle(); shot("mapa-mesa")
        onNodeWithContentDescription("Pin Cripta").assertExists(); onNodeWithContentDescription("Pin Foso").assertDoesNotExist(); onNodeWithText("Poner pin").assertDoesNotExist()
        assertNotNull(s.pageImage(image))
    }
}
