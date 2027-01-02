package app.odin.desktop

import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.Entry
import app.odin.core.PlayerProfile
import app.odin.core.StatBlock
import app.odin.core.combat.BoardAction
import app.odin.core.combat.Combat
import app.odin.core.combat.CombatStatus
import app.odin.core.combat.Combatant
import app.odin.data.FolderCampaignStore
import app.odin.ui.AppState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotEquals
import kotlin.test.assertTrue

/** Los dos servidores de la mesa por HTTP de verdad: el del tablero y el de los celulares. */
class BoardServerTest {
    private val root = Files.createTempDirectory("ygd-board").toFile()
    private val http = HttpClient.newHttpClient()
    private val state = AppState(FolderCampaignStore(root), DesktopPlatform(), CoroutineScope(Dispatchers.Main))
    private val board = BoardServer(state)
    private val share = PlayerShareServer(state, "127.0.0.1")
    private fun <T> ui(f: () -> T): T = runBlocking(Dispatchers.Main) { f() }

    @AfterTest fun tearDown() { board.stop(); share.stop(); root.deleteRecursively() }

    private fun get(url: String) = http.send(HttpRequest.newBuilder(URI(url)).build(), HttpResponse.BodyHandlers.ofString())
    private fun post(url: String, body: String) = http.send(HttpRequest.newBuilder(URI(url)).POST(HttpRequest.BodyPublishers.ofString(body)).build(), HttpResponse.BodyHandlers.ofString())

    private fun open(): String = ui {
        val kael = Entry("kael", Category.PLAYER, "Kael", stats = StatBlock(hitPoints = 20), player = PlayerProfile())
        val nyra = Entry("nyra", Category.PLAYER, "Nyra", stats = StatBlock(hitPoints = 20), player = PlayerProfile())
        // theme queda en null: es lo normal cuando la campaña usa el tema general.
        state.openCampaign(Campaign("c1", "Alba", entries = listOf(kael, nyra), combats = listOf(Combat("p1", "Puente", listOf(Combatant("a", "Kael", "kael")), round = 1, turn = "a", status = CombatStatus.ACTIVE))))
        state.combatUi.openBattle()
        board.open("p1").substringBefore("index.html")
    }

    @Test fun boardServesPageThemeFontsAndShownImage() {
        val base = open()
        assertEquals(200, get(base + "index.html").statusCode())
        assertEquals(200, get(base + "tema.css").statusCode())
        assertEquals(200, get(base + "letra.ttf").statusCode()); assertEquals(200, get(base + "letra-fuerte.ttf").statusCode())
        assertEquals(404, get(base + "imagen").statusCode())
        assertFalse(get(base + "estado").headers().firstValue("X-Show").isPresent)
        ui { state.combatUi.boardForPlayers = true; state.combatUi.showImage(state.repo.storeFile("c1", "imagenes", "carta.png", byteArrayOf(1, 2, 3))) }
        assertTrue(get(base + "estado").headers().firstValue("X-Show").isPresent)
        assertEquals(200, get(base + "imagen").statusCode())
        assertFalse(ui { state.combatUi.playersWindow }, "con el tablero de jugadores abierto no hace falta otra ventana")
        ui { state.combatUi.closePlayersBoard() }
        assertEquals(null, ui { state.combatUi.shownImage })
        assertEquals(404, get(base.replace("p1/", "p1/../") + "x").statusCode())
    }

    @Test fun pageTellsOptionsAndShortcuts() {
        val base = open()
        fun act(a: BoardAction) = assertEquals(200, post(base + "accion", Json.encodeToString(a)).statusCode())
        act(BoardAction("options", text = """{"tool":"niebla","night":true,"sight":9,"map":true,"width":24.5,"otro":1}"""))
        ui { state.combatUi.boardOptions.let { assertEquals(listOf<Any>("niebla", true, 9, 24.5), listOf(it.tool, it.night, it.sight, it.width)) }; assertEquals("niebla", state.combatUi.boardTool) }
        act(BoardAction("options", text = "no es json")); assertEquals(24.5, ui { state.combatUi.boardOptions.width })
        act(BoardAction("key", ids = listOf("ctrl"), text = "k")); assertTrue(ui { state.searchOpen })
        act(BoardAction("key", text = "Dead"))
    }

    @Test fun phonesSeeOnlyTheirSheetAndCannotWrite() {
        open()
        state.combatUi.share = share
        assertEquals(null, ui { share.start() })
        val kael = share.link("kael", "127.0.0.1"); val nyra = share.link("nyra", "127.0.0.1")
        assertNotEquals(kael, nyra)
        assertEquals(200, get(kael).statusCode())
        assertTrue("\"name\":\"Kael\"" in get(kael + "estado").body()); assertTrue("\"name\":\"Nyra\"" in get(nyra + "estado").body())
        assertEquals(405, post(kael + "estado", "{}").statusCode())
        for (bad in listOf("http://127.0.0.1:${share.port}/", "http://127.0.0.1:${share.port}/otra/estado", kael + "tablero", kael + "estado/x")) assertEquals(404, get(bad).statusCode(), bad)
        ui { state.openCampaign(Campaign("c2", "Otra")) }
        assertFalse(share.running || runCatching { get(kael + "estado").statusCode() }.getOrNull() == 200, "al cambiar de campaña se deja de compartir")
    }

    @Test fun qrIsSquareWithItsCorners() {
        val q = share.qr("http://192.168.1.10:40000/abc/")
        assertTrue(q.size >= 21 && q.all { it.size == q.size })
        for ((x, y) in listOf(0 to 0, q.size - 7 to 0, 0 to q.size - 7)) assertTrue((0..6).all { q[y][x + it] && q[y + it][x] })
    }
}
