package app.odin.desktop

import app.odin.core.McpSettings
import app.odin.core.api.ApiLog
import app.odin.core.api.Audience
import app.odin.core.mcp.McpArg
import app.odin.core.mcp.McpOut
import app.odin.core.mcp.McpTool
import app.odin.core.mcp.McpTools
import app.odin.ui.mcpServerVersion
import app.odin.ui.AppState
import app.odin.ui.McpHost
import app.odin.ui.applyMcp
import app.odin.ui.setPortraitFromFile
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCallPipeline
import io.ktor.server.application.call
import io.ktor.server.cio.CIO
import io.ktor.server.engine.EmbeddedServer
import io.ktor.server.engine.embeddedServer
import io.ktor.server.request.header
import io.ktor.server.response.respondText
import io.modelcontextprotocol.kotlin.sdk.server.Server
import io.modelcontextprotocol.kotlin.sdk.server.ServerOptions
import io.modelcontextprotocol.kotlin.sdk.server.mcpStreamableHttp
import io.modelcontextprotocol.kotlin.sdk.types.CallToolResult
import io.modelcontextprotocol.kotlin.sdk.types.ImageContent
import io.modelcontextprotocol.kotlin.sdk.types.Implementation
import io.modelcontextprotocol.kotlin.sdk.types.ServerCapabilities
import io.modelcontextprotocol.kotlin.sdk.types.TextContent
import io.modelcontextprotocol.kotlin.sdk.types.ToolSchema
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonArray
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.floatOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import org.jetbrains.skia.EncodedImageFormat
import org.jetbrains.skia.Image
import org.jetbrains.skiko.SkiaLayer

/**
 * Servidor MCP dentro de la app, en 127.0.0.1 (Streamable HTTP en `/mcp`). Pide el token en `Authorization: Bearer`;
 * el SDK ya rechaza `Host` y `Origin` que no sean locales (DNS rebinding). Cada cambio de ajustes lo reinicia.
 */
class DesktopMcpServer(private val state: AppState, private val window: () -> java.awt.Window?) : McpHost {
    private var engine: EmbeddedServer<*, *>? = null
    private var running: McpSettings? = null

    override fun newToken(): String {
        val b = ByteArray(32).also { SecureRandom().nextBytes(it) }
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b)
    }

    override fun apply(s: McpSettings) {
        if (s == running && (engine != null) == s.enabled) return
        stop()
        if (!s.enabled) { state.mcp.status = "Apagado"; return }
        runCatching { start(s) }
            .onSuccess { running = s; state.mcp.status = "Escuchando en 127.0.0.1:${s.port}" }
            .onFailure { stop(); state.mcp.status = "No se pudo abrir el puerto ${s.port}: ${it.message ?: it::class.simpleName}" }
    }

    fun stop() {
        engine?.stop(200, 1000)
        engine = null
        running = null
    }

    private fun start(s: McpSettings) {
        val expected = "Bearer ${s.token}".toByteArray()
        engine = embeddedServer(CIO, host = "127.0.0.1", port = s.port) {
            intercept(ApplicationCallPipeline.Plugins) {
                val got = (call.request.header("Authorization") ?: "").toByteArray()
                if (s.token.isBlank() || !MessageDigest.isEqual(got, expected)) {
                    call.respondText("Falta el token de Ygdrasil o no es el correcto.", status = HttpStatusCode.Unauthorized)
                    finish()
                }
            }
            mcpStreamableHttp { buildServer(s) }
        }.start(wait = false)
    }

    /** Un `Server` por sesión, con las herramientas que el permiso deja. */
    private fun buildServer(s: McpSettings): Server {
        val server = Server(
            serverInfo = Implementation(name = "ygdrasil", version = mcpServerVersion),
            options = ServerOptions(capabilities = ServerCapabilities(tools = ServerCapabilities.Tools(listChanged = false))),
            instructions = "Ygdrasil es la app de campañas de rol del DM. Trabajas sobre la campaña abierta. " +
                "Los cambios se ven al momento y el DM los puede deshacer con Ctrl+Z. Responde y escribe en español.",
        )
        val audience = if (s.mesaView) Audience.MESA else Audience.DM
        for (t in McpTools.available(s.canWrite) + desktopTools(s)) {
            val schema = McpTools.schema(t)
            server.addTool(
                name = t.name,
                description = t.description,
                inputSchema = ToolSchema(properties = schema["properties"]?.jsonObject, required = schema["required"]?.jsonArray?.map { (it as JsonPrimitive).content }),
            ) { req ->
                val args = req.arguments ?: JsonObject(emptyMap())
                withContext(Dispatchers.Main) { runTool(t, args, audience, s.canWrite) }
            }
        }
        return server
    }

    private fun runTool(t: McpTool, args: JsonObject, audience: Audience, canWrite: Boolean): CallToolResult {
        val c = state.campaign
        val out = when {
            t.name in desktopNames -> t.run(c ?: EMPTY, c ?: EMPTY, args)
            c == null -> McpOut.Fail("No hay campaña abierta en Ygdrasil. Usa list_campaigns y open_campaign.")
            else -> McpTools.call(t.name, args, c, audience, canWrite)
        }
        return when (out) {
            is McpOut.Text -> CallToolResult(listOf(TextContent(out.text)))
            is McpOut.Fail -> CallToolResult(listOf(TextContent(out.message)), isError = true)
            is McpOut.Write -> state.applyMcp(out.summary, out.op)
                ?.let { CallToolResult(listOf(TextContent(it)), isError = true) }
                ?: CallToolResult(listOf(TextContent("Hecho: ${out.summary}.")))
            is McpOut.Image -> CallToolResult(listOf(ImageContent(out.pngBase64, "image/png")))
        }
    }

    // ---- Herramientas que necesitan la ventana, la repisa o archivos

    private val desktopNames = setOf("list_campaigns", "open_campaign", "capture_window", "recent_changes", "set_portrait_from_file")

    private fun JsonObject.str(k: String) = (this[k] as? JsonPrimitive)?.contentOrNull
    private fun JsonObject.float(k: String) = (this[k] as? JsonPrimitive)?.floatOrNull

    private fun desktopTools(s: McpSettings): List<McpTool> = buildList {
        add(McpTool("list_campaigns", "Campañas de la repisa (id, nombre, sistema) y cuál está abierta.", emptyList(), false) { _, _, _ ->
            McpOut.Text(buildJsonObject {
                put("open", state.campaign?.id)
                put("campaigns", buildJsonArray { state.campaigns.forEach { c -> add(buildJsonObject { put("id", c.id); put("name", c.name); put("system", c.systemId) }) } })
            }.toString())
        })
        add(McpTool("open_campaign", "Abre una campaña de la repisa en Ygdrasil.", listOf(McpArg("id", "string", "Id de la campaña", true)), false) { _, _, a ->
            val id = a.str("id") ?: return@McpTool McpOut.Fail("falta «id»")
            val target = state.campaigns.firstOrNull { it.id == id } ?: return@McpTool McpOut.Fail("No existe esa campaña.")
            if (state.campaign?.id == id) return@McpTool McpOut.Text("Ya estaba abierta: ${target.name}.")
            if (state.campaign != null && !state.flush()) return@McpTool McpOut.Fail("No se pudo guardar la campaña abierta; el DM tiene que revisarla.")
            state.closeCampaign()
            state.campaigns.firstOrNull { it.id == id }?.let { state.openCampaign(it) }
            McpOut.Text("Abierta: ${target.name}.")
        })
        add(McpTool("recent_changes", "Últimos cambios (de la app, del agente o del MCP).", emptyList(), false) { _, _, _ ->
            McpOut.Text(JsonArray(ApiLog.recent.takeLast(30).map { l ->
                buildJsonObject { put("source", l.source.name); put("at", l.at); put("changes", l.changes.joinToString { "${it.op} ${it.kind} ${it.id}" }) }
            }).toString())
        })
        add(McpTool("capture_window", "Captura PNG de la ventana de Ygdrasil, para ver cómo se ve.", emptyList(), false) { _, _, _ -> capture() })
        if (s.canWrite) add(
            McpTool(
                "set_portrait_from_file",
                "Pone el retrato de una ficha desde una imagen de esta computadora y la recorta cuadrada. centerX/centerY de 0 a 1 (0.5 = centro), zoom de 1 a 5.",
                listOf(
                    McpArg("entryId", "string", "Id de la ficha", true), McpArg("path", "string", "Ruta absoluta de la imagen", true),
                    McpArg("centerX", "number", "Centro horizontal (0.5)"), McpArg("centerY", "number", "Centro vertical (0.5)"), McpArg("zoom", "number", "Zoom (1)"),
                ),
                true,
            ) { _, _, a ->
                val err = state.setPortraitFromFile(
                    a.str("entryId") ?: return@McpTool McpOut.Fail("falta «entryId»"), a.str("path") ?: return@McpTool McpOut.Fail("falta «path»"),
                    a.float("centerX") ?: 0.5f, a.float("centerY") ?: 0.5f, a.float("zoom") ?: 1f,
                )
                err?.let { McpOut.Fail(it) } ?: McpOut.Text("Hecho: retrato actualizado.")
            },
        )
    }

    /**
     * Lo que la app ya dibujó, sacado de la capa de Skia de la ventana. No usa java.awt.Robot: en Wayland Robot abre
     * el selector «compartir pantalla» y deja la app esperando un permiso.
     */
    private fun capture(): McpOut {
        val w = window() ?: return McpOut.Fail("No hay ventana de Ygdrasil.")
        val layer = findSkiaLayer(w) ?: return McpOut.Fail("No se encontró la capa de dibujo de la ventana.")
        val bmp = runCatching { layer.screenshot() }.getOrNull() ?: return McpOut.Fail("No se pudo capturar la ventana.")
        val png = Image.makeFromBitmap(bmp).encodeToData(EncodedImageFormat.PNG)?.bytes ?: return McpOut.Fail("No se pudo codificar la captura.")
        return McpOut.Image(Base64.getEncoder().encodeToString(png))
    }

    private fun findSkiaLayer(c: java.awt.Component): SkiaLayer? =
        c as? SkiaLayer ?: (c as? java.awt.Container)?.components?.firstNotNullOfOrNull { findSkiaLayer(it) }

    private companion object {
        val EMPTY = app.odin.core.Campaign(id = "", name = "")
    }
}

