package app.odin.desktop

import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.Entry
import app.odin.core.McpSettings
import app.odin.data.FolderCampaignStore
import app.odin.ui.AppState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.net.ServerSocket
import java.net.URI
import java.net.http.HttpClient
import java.net.http.HttpRequest
import java.net.http.HttpResponse
import java.nio.file.Files
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

/** Arranca el servidor MCP de verdad y le habla por HTTP, como lo haría Claude Code. */
class DesktopMcpServerTest {
    private val root = Files.createTempDirectory("ygd-mcp").toFile()
    private val port = ServerSocket(0).use { it.localPort }
    private val token = "token-de-prueba"
    private val http = HttpClient.newHttpClient()
    private val state = AppState(FolderCampaignStore(root), DesktopPlatform(), CoroutineScope(Dispatchers.Main))
    private val server = DesktopMcpServer(state) { null }
    private var session: String? = null

    @AfterTest fun tearDown() { server.stop(); root.deleteRecursively() }

    private fun post(body: String, auth: String? = "Bearer $token", origin: String? = null): HttpResponse<String> {
        val b = HttpRequest.newBuilder(URI("http://127.0.0.1:$port/mcp"))
            .header("Content-Type", "application/json")
            .header("Accept", "application/json, text/event-stream")
            .POST(HttpRequest.BodyPublishers.ofString(body))
        auth?.let { b.header("Authorization", it) }
        origin?.let { b.header("Origin", it) }
        session?.let { b.header("Mcp-Session-Id", it) }
        return http.send(b.build(), HttpResponse.BodyHandlers.ofString())
    }

    private val init = """{"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"2025-06-18","capabilities":{},"clientInfo":{"name":"prueba","version":"1"}}}"""

    private fun connect(canWrite: Boolean) {
        val c = Campaign(id = "c1", name = "Más allá del alba", entries = listOf(Entry("e1", Category.CHARACTER, "Kael")))
        runBlocking(Dispatchers.Main) { state.openCampaign(c) }
        runBlocking(Dispatchers.Main) { server.apply(McpSettings(enabled = true, canWrite = canWrite, port = port, token = token)) }
        val r = post(init)
        assertEquals(200, r.statusCode(), r.body())
        session = r.headers().firstValue("mcp-session-id").orElse(null)
        post("""{"jsonrpc":"2.0","method":"notifications/initialized"}""")
    }

    @Test fun rejectsMissingOrWrongToken() {
        connect(canWrite = false)
        session = null
        assertEquals(401, post(init, auth = null).statusCode())
        assertEquals(401, post(init, auth = "Bearer otro").statusCode())
    }

    @Test fun rejectsForeignOrigin() {
        connect(canWrite = false)
        session = null
        assertEquals(403, post(init, origin = "http://evil.example").statusCode())
    }

    @Test fun readOnlyListsNoWriteTools() {
        connect(canWrite = false)
        val list = post("""{"jsonrpc":"2.0","id":2,"method":"tools/list"}""").body()
        assertTrue("get_entry" in list, list)
        assertFalse("\"name\":\"upsert_entry\"" in list, list)
        assertTrue("\"name\":\"get_entry\"" in list, list)
        val call = post("""{"jsonrpc":"2.0","id":3,"method":"tools/call","params":{"name":"get_entry","arguments":{"id":"e1"}}}""").body()
        assertTrue("Kael" in call, call)
    }

    @Test fun writeChangesTheOpenCampaign() {
        connect(canWrite = true)
        val call = post("""{"jsonrpc":"2.0","id":4,"method":"tools/call","params":{"name":"upsert_entry","arguments":{"entry":{"id":"e1","summary":"Herrero de Alba"}}}}""").body()
        assertTrue("Hecho" in call, call)
        val e = runBlocking { withContext(Dispatchers.Main) { state.entry("e1") } }
        assertEquals("Herrero de Alba", e?.summary)
        assertEquals("Kael", e?.name)
    }
}
