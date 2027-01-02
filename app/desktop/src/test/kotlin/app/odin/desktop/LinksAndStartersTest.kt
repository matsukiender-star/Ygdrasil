package app.odin.desktop

import androidx.compose.ui.test.*
import app.odin.core.*
import app.odin.ui.App
import app.odin.ui.Tab
import app.odin.ui.createCampaign
import app.odin.ui.linkTo
import app.odin.ui.openLink
import java.io.File
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class LinksAndStartersTest {
    @Test fun aSecondCopyHandsTheLinkOver() {
        val f = File.createTempFile("enlace", ""); f.delete()
        assertFalse(LinkOpener.send(f, "ygdrasil://campana/a")) // nadie escucha
        val got = LinkedBlockingQueue<String>()
        val o = LinkOpener(f) { got += it }
        assertTrue(LinkOpener.send(f, "ygdrasil://campana/a")); assertEquals("ygdrasil://campana/a", got.poll(3, TimeUnit.SECONDS))
        val port = f.readLines()[0]; f.writeText("$port\nclave-falsa")
        assertFalse(LinkOpener.send(f, "ygdrasil://campana/b")); assertNull(got.poll(300, TimeUnit.MILLISECONDS))
        o.stop()
        assertEquals("Exec=\"/a b/Ygdrasil \\\"x\\\".AppImage\" %u", LinkOpener.desktopEntry("/a b/Ygdrasil \"x\".AppImage").lines()[3])
    }

    @Test fun aCampaignIsBornFromAStarterAndLinksCrossCampaigns() = runDesktopComposeUiTest(1280, 900) {
        val s = uiState(Campaign(id = "vieja", name = "Vieja"))
        s.closeCampaign()
        s.repo.save(Campaign(id = "vieja", name = "Vieja", entries = listOf(Entry("e1", Category.PLACE, "El pozo"), Entry("pj", Category.PLAYER, "Ana")))); s.refresh()
        setContent { App(s) }
        waitForIdle(); s.toast = null
        onAllNodesWithText("Nueva campaña", substring = true)[0].performClick(); waitForIdle()
        onNode(hasSetTextAction() and hasText("Ej. Bruma sobre Puerto Gris", substring = true)).performTextInput("Nueva")
        onNodeWithText("En blanco").performClick(); waitForIdle(); shot("empezar")
        onNodeWithText("Un pueblo con problemas").performClick(); waitForIdle()
        onNodeWithText("Crear").performClick(); waitForIdle()
        val made = s.campaigns.first { it.name == "Nueva" }
        assertTrue(made.entries.size >= 6 && made.mysteries.size == 1)
        s.openCampaign(s.repo.load(made.id)!!); s.tab = Tab.NOTEBOOK; waitForIdle()
        val page = s.linkTo(AppLink.Kind.PAGE, made.pages[0].id)
        assertTrue(s.openLink(page)); waitForIdle(); s.toast = null; shot("pueblo")
        assertTrue(s.openLink("ygdrasil://campana/vieja/ficha/e1")); assertEquals("e1", s.openEntryId); s.tab = Tab.NOTEBOOK; s.openEntryId = "e1"; waitForIdle() // el Copo no deja de animarse
        assertEquals("vieja", s.campaign!!.id); s.toast = null; onNodeWithContentDescription("Más acciones de la ficha").performClick(); waitForIdle(); shot("enlace"); onNodeWithText("Duplicar").assertExists()
        assertTrue(s.openLink(page)); assertEquals(made.id, s.campaign!!.id)
        assertFalse(s.openLink("hola"))
    }

    @Test fun anotherCampaignIsCopiedWithItsImages() = runDesktopComposeUiTest(800, 600) {
        val s = uiState(Campaign(id = "vieja", name = "Vieja"))
        s.repo.save(Campaign(id = "vieja", name = "Vieja"))
        val img = s.repo.storeFile("vieja", "imagenes", "x.png", byteArrayOf(1, 2, 3))
        s.repo.save(Campaign(id = "vieja", name = "Vieja", entries = listOf(Entry("e1", Category.PLACE, "El pozo", portraitPath = img), Entry("pj", Category.PLAYER, "Ana"))))
        assertTrue(s.createCampaign(app.odin.ui.CampaignForm(name = "Copia", start = Starters.FROM + "vieja")))
        val n = s.campaigns.first { it.name == "Copia" }
        assertEquals(listOf("El pozo"), n.entries.map { it.name }); assertTrue(File(s.repo.absolutePath(n.id, img)).isFile)
        assertEquals(2, s.repo.load("vieja")!!.entries.size)
    }
}
