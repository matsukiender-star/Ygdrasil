package app.odin.desktop

import androidx.compose.ui.test.*
import app.odin.core.*
import app.odin.core.agent.*
import app.odin.core.api.ApiLog
import app.odin.core.api.Source
import app.odin.ui.App
import app.odin.ui.agent.AgentUi
import com.sun.net.httpserver.HttpServer
import java.io.File
import java.net.InetSocketAddress
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermissions
import kotlin.test.*

/** El agente de punta a punta contra un servicio de mentira que sí escucha en la red local. */
@OptIn(ExperimentalTestApi::class)
class AgentUiTest {
    private class Keys : SecretStore {
        val saved = java.util.concurrent.ConcurrentHashMap<String, String>()
        override fun get(id: String) = saved[id]
        override fun set(id: String, value: String?): String { if (value == null) saved.remove(id) else saved[id] = value; return "la prueba" }
    }
    private class TestPlatform(val keys: Keys, base: DesktopPlatform = DesktopPlatform()) : Platform by base { override fun secrets() = keys }

    private val seen = java.util.Collections.synchronizedList(mutableListOf<String>())
    private fun server(vararg replies: String): HttpServer = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply {
        val left = java.util.concurrent.LinkedBlockingQueue(replies.toList())
        createContext("/") { x ->
            val body = x.requestBody.readBytes().decodeToString()
            seen += "${x.requestURI} ${x.requestHeaders.getFirst("Authorization")} $body"
            val out = (if (x.requestURI.path.endsWith("/models")) """{"data":[{"id":"modelo-b"},{"id":"modelo-a"}]}""" else left.poll() ?: "{}").toByteArray()
            x.sendResponseHeaders(200, out.size.toLong()); x.responseBody.use { it.write(out) }
        }
        start()
    }
    private fun tool(name: String, args: String) = """{"choices":[{"finish_reason":"tool_calls","message":{"role":"assistant","content":"","tool_calls":[{"id":"c1","type":"function","function":{"name":"$name","arguments":${kotlinx.serialization.json.JsonPrimitive(args)}}}]}}]}"""
    private fun say(t: String) = """{"choices":[{"finish_reason":"stop","message":{"role":"assistant","content":${kotlinx.serialization.json.JsonPrimitive(t)}}}]}"""
    private val campaign = Campaign(id = "c1", name = "Prueba", entries = listOf(Entry("e1", Category.CHARACTER, "Lía", summary = "Bruja")))
    private fun ComposeUiTest.calm(ui: AgentUi) { waitUntil(timeoutMillis = 15_000) { !ui.busy || ui.proposal != null }; waitForIdle() }

    @Test fun setsUpAServiceProposesAChangeAndAppliesItOnlyIfAccepted() = runDesktopComposeUiTest(1280, 900) {
        val change = tool("upsert_entry", """{"entry":{"id":"e1","summary":"Reina de las brujas"}}""")
        val http = server(change, say("Entendido, no la cambio."), change, say("Listo, **Lía** ya es reina."))
        try {
            val keys = Keys()
            val s = uiState(campaign, TestPlatform(keys))
            s.settingsStart = "AGENT"; s.settingsOpen = true
            setContent { App(s) }
            onNodeWithText("Ollama (en esta computadora)").performScrollTo().performClick(); waitForIdle()
            s.agent.saveProvider(s.agent.settings.providers.single().copy(url = "http://127.0.0.1:${http.address.port}/v1")); waitForIdle()
            onNodeWithText("Probar y ver modelos").performScrollTo().performClick()
            waitUntil(timeoutMillis = 10_000) { s.agent.models.isNotEmpty() }
            s.agent.setKey(s.agent.settings.provider!!, "secreta-123"); waitUntil(timeoutMillis = 5_000) { keys.saved.isNotEmpty() }; waitForIdle()
            s.toast = null; shot("agente-ajustes")
            assertEquals(listOf("modelo-a", "modelo-b"), s.agent.models.values.single())
            s.agent.saveProvider(s.agent.settings.provider!!.copy(model = "modelo-a"))
            assertFalse("secreta-123" in s.settings.toString(), "la llave no queda en los ajustes")

            s.settingsOpen = false; s.agent.open = true; waitForIdle(); shot("agente-vacio")
            onNode(hasSetTextAction() and isFocused()).performTextInput("Haz reina a Lía"); onNodeWithText("Mandar").performClick(); calm(s.agent)
            shot("agente-propuesta")
            onNodeWithText("Cambia la ficha Lía").assertExists(); onNodeWithText("Ahora: Reina de las brujas").assertExists()
            assertEquals("Bruja", s.entry("e1")!!.summary)
            onNodeWithText("Rechazar").performClick(); calm(s.agent)
            assertEquals("Bruja", s.entry("e1")!!.summary)
            s.agent.ask("Ahora sí"); calm(s.agent)
            onNodeWithText("Aceptar").performClick(); calm(s.agent)
            assertEquals("Reina de las brujas", s.entry("e1")!!.summary); assertEquals(Source.AGENT, ApiLog.recent.last().source)
            s.toast = null; shot("agente-listo")
            assertTrue(seen.filter { "completions" in it }.all { "Bearer secreta-123" in it })
            onAllNodesWithText("Guardar en la Libreta").onLast().performClick(); waitForIdle()
            assertEquals("Agente", s.campaign!!.pages.single().path.substringBeforeLast('/'))
            s.undoLast(); s.undoLast(); assertEquals("Bruja", s.entry("e1")!!.summary)
        } finally { http.stop(0) }
    }

    @Test fun permissionsAreObeyedEvenIfTheModelInsists() = runDesktopComposeUiTest(1280, 900) {
        val change = tool("upsert_entry", """{"entry":{"id":"e1","summary":"X"}}""")
        val http = server(change, say("a"), tool("list_entries", "{}"), say("b"), tool("list_campaigns", "{}"), say("c"), change, say("d"))
        try {
            val s = uiState(campaign, TestPlatform(Keys()))
            val p = AiProvider("p", "Local", Wire.OPENAI, "http://127.0.0.1:${http.address.port}/v1", "m")
            s.agent.change { AgentSettings(listOf(p), "p", mapOf("c1" to AgentPermission(AgentAccess.READ))) }
            setContent { App(s) }
            fun ask(a: AgentAccess) { s.agent.setPermission(AgentPermission(a)); s.agent.ask("x"); calm(s.agent) }
            ask(AgentAccess.READ); assertTrue("Solo leer" in seen.last()); assertEquals("Bruja", s.entry("e1")!!.summary)
            ask(AgentAccess.OFF); assertTrue("no permite" in seen.last()); assertFalse("Lía" in seen.last())
            ask(AgentAccess.OFF); assertFalse("Prueba" in seen.last(), "una campaña apagada ni se menciona")
            ask(AgentAccess.ALLOW); assertEquals("X", s.entry("e1")!!.summary)
        } finally { http.stop(0) }
    }

    @Test fun keysGoToAPrivateFileWhenThereIsNoKeyring() {
        val f = File(Files.createTempDirectory("ygd-llaves").toFile(), "sub/llaves.json")
        val s = DesktopSecrets(f, tool = "no-existe-este-programa")
        assertNull(s.get("ia:1")); assertTrue("archivo" in s.set("ia:1", "sk-ñ")); s.set("ia:2", "otra")
        assertEquals("sk-ñ", DesktopSecrets(f, null).get("ia:1"))
        assertEquals("rw-------", PosixFilePermissions.toString(Files.getPosixFilePermissions(f.toPath())))
        s.set("ia:1", null); assertNull(s.get("ia:1")); assertEquals("otra", s.get("ia:2"))
    }

    @Test fun keysUseTheSystemKeyringWithoutShowingThemInTheCommand() {
        val dir = Files.createTempDirectory("ygd-llavero").toFile()
        val tool = File(dir, "llavero").apply {
            writeText("#!/bin/sh\necho \"\$@\" >> $dir/args\ncase \$1 in store) cat > $dir/k;; lookup) cat $dir/k 2>/dev/null;; clear) rm -f $dir/k;; esac\n"); setExecutable(true)
        }
        val f = File(dir, "llaves.json"); val s = DesktopSecrets(f, tool.path)
        assertTrue("llavero" in s.set("ia:1", "sk-1")); assertEquals("sk-1", s.get("ia:1")); assertFalse(f.exists())
        assertFalse("sk-1" in File(dir, "args").readText())
        s.set("ia:1", null); assertNull(s.get("ia:1"))
    }

    /** El conector es el servidor MCP de verdad de otra Ygdrasil, con su llave. */
    @Test fun usesAnOutsideMcpServerOnlyWithPermission() = runDesktopComposeUiTest(1280, 900) {
        val root = Files.createTempDirectory("ygd-otra").toFile()
        val scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main)
        val other = app.odin.ui.AppState(app.odin.data.FolderCampaignStore(root), DesktopPlatform(), scope)
        val mcp = DesktopMcpServer(other) { null }
        val port = java.net.ServerSocket(0).use { it.localPort }
        val ask = tool("x0_search", """{"query":"Kael"}""")
        val http = server(ask, say("Ni modo."), ask, say("Kael vive allá."))
        try {
            kotlinx.coroutines.runBlocking(kotlinx.coroutines.Dispatchers.Main) {
                other.openCampaign(Campaign(id = "o", name = "Otra", entries = listOf(Entry("k", Category.CHARACTER, "Kael", summary = "Herrero del puerto"))))
                mcp.apply(McpSettings(enabled = true, port = port, token = "ficha-77"))
            }
            val keys = Keys()
            val s = uiState(campaign, TestPlatform(keys)); val ui = s.agent
            ui.change { AgentSettings(listOf(AiProvider("p", "Local", Wire.OPENAI, "http://127.0.0.1:${http.address.port}/v1", "m")), "p") }
            s.settingsStart = "AGENT"; s.settingsOpen = true
            setContent { App(s) }
            onNodeWithText("Agregar un conector").performScrollTo().performClick(); waitForIdle()
            ui.saveConnector(ui.settings.connectors.single().copy(name = "La otra", url = "http://127.0.0.1:$port/mcp"))
            val con = ui.settings.connectors.single()
            ui.testConnector(con); waitUntil(timeoutMillis = 15_000) { ui.connectorNotes[con.id].orEmpty() != "Preguntando…" }; assertEquals("El conector pide una llave.", ui.connectorNotes[con.id])
            ui.setConnectorKey(con, "ficha-77"); waitUntil(timeoutMillis = 5_000) { keys.saved.isNotEmpty() }
            ui.testConnector(con); waitUntil(timeoutMillis = 15_000) { "search" in ui.connectorNotes[con.id].orEmpty() }; waitForIdle(); s.toast = null
            onNodeWithText("Agregar un conector").performScrollTo(); shot("agente-conector")
            assertFalse("ficha-77" in s.settings.toString())
            s.settingsOpen = false; ui.open = true; waitForIdle()
            ui.ask("¿Quién es Kael?"); calm(ui); shot("agente-conector-pide")
            onNodeWithText("La otra: search").assertExists(); onNodeWithText("Aceptar todo").assertDoesNotExist()
            onNodeWithText("Rechazar").performClick(); calm(ui); assertTrue(seen.none { "Herrero" in it })
            ui.ask("Ándale"); calm(ui); onNodeWithText("Aceptar").performClick(); calm(ui)
            assertTrue("Herrero" in seen.last(), seen.last()); assertEquals("Kael vive allá.", ui.lines.last().text)
            assertTrue(seen.none { "ficha-77" in it }, "la llave del conector no le llega al modelo")
        } finally { http.stop(0); mcp.stop(); root.deleteRecursively() }
    }
}
