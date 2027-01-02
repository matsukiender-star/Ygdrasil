package app.odin.core.agent

import app.odin.core.agent.AgentWire.str
import app.odin.core.mcp.McpOut
import app.odin.core.mcp.McpTool
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.*

@Serializable
enum class ConnectorAccess(val label: String) { OFF("Apagado"), ASK("Preguntar cada vez"), ALLOW("Dejarlo usar sin preguntar") }

/** Un servidor MCP de fuera que el agente puede usar. Su llave, si pide, vive en el [SecretStore]. */
@Serializable
data class AgentConnector(val id: String, val name: String, val url: String, val access: ConnectorAccess = ConnectorAccess.ASK)

data class RemoteTool(val name: String, val description: String, val schema: JsonObject)

/** Lo justo del protocolo MCP por HTTP para usar herramientas ajenas: saludar, listar y llamar. */
class McpClient(private val url: String, private val token: String?, private val send: suspend (WireRequest) -> HttpReply) {
    private var session: String? = null
    private var version: String? = null
    private var id = 0

    suspend fun tools(): List<RemoteTool> {
        hello()
        val out = mutableListOf<RemoteTool>()
        var cursor: String? = null
        // Con tope: un servidor descompuesto no puede tener a la app pidiendo páginas para siempre.
        repeat(20) {
            val r = rpc("tools/list", buildJsonObject { cursor?.let { put("cursor", it) } })
            (r["tools"] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }.forEach { t ->
                t.str("name")?.let { out += RemoteTool(it, t.str("description").orEmpty(), t["inputSchema"] as? JsonObject ?: EMPTY_SCHEMA) }
            }
            cursor = r.str("nextCursor")?.takeIf { it.isNotEmpty() } ?: return out
        }
        return out
    }

    /** El texto que contestó y si fue un error. */
    suspend fun call(tool: String, args: JsonObject): Pair<String, Boolean> {
        if (version == null) hello()
        val r = rpc("tools/call", buildJsonObject { put("name", tool); put("arguments", args) })
        val text = (r["content"] as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }.joinToString("\n") { c -> c.str("text") ?: (c["resource"] as? JsonObject)?.str("text") ?: "[${c.str("type") ?: "contenido"} que no se puede leer aquí]" }
        return text.ifBlank { r["structuredContent"]?.toString() ?: "Listo, sin respuesta." }.let { if (it.length > MAX_TEXT) it.take(MAX_TEXT) + "\n[recortado]" else it } to ((r["isError"] as? JsonPrimitive)?.booleanOrNull == true)
    }

    private suspend fun hello() {
        session = null; version = null
        val r = rpc("initialize", buildJsonObject {
            put("protocolVersion", PROTOCOL); put("capabilities", buildJsonObject { })
            put("clientInfo", buildJsonObject { put("name", "Ygdrasil"); put("version", "0.4") })
        })
        version = r.str("protocolVersion") ?: PROTOCOL
        post(buildJsonObject { put("jsonrpc", "2.0"); put("method", "notifications/initialized") })
    }

    private suspend fun rpc(method: String, params: JsonObject): JsonObject {
        val n = ++id
        var r = post(buildJsonObject { put("jsonrpc", "2.0"); put("id", n); put("method", method); put("params", params) })
        // El servidor olvidó la sesión (se reinició): se saluda otra vez y se repite.
        if (r.status == 404 && session != null && method != "initialize") { hello(); r = post(buildJsonObject { put("jsonrpc", "2.0"); put("id", n); put("method", method); put("params", params) }) }
        when (r.status) {
            in 200..299 -> Unit
            401, 403 -> throw AgentError(if (token == null) "El conector pide una llave." else "El conector no aceptó la llave.")
            404, 405 -> throw AgentError("Esa dirección no es de un conector MCP.")
            else -> throw AgentError("El conector contestó con un error (${r.status}).")
        }
        val m = messages(r).firstOrNull { (it["id"] as? JsonPrimitive)?.content == "$n" } ?: throw AgentError("El conector contestó algo que no se entiende.")
        (m["error"] as? JsonObject)?.let { throw AgentError("El conector dijo: ${it.str("message")?.take(300) ?: "error"}") }
        return m["result"] as? JsonObject ?: JsonObject(emptyMap())
    }

    private suspend fun post(body: JsonObject): HttpReply {
        val h = buildMap {
            put("Accept", "application/json, text/event-stream")
            token?.let { put("Authorization", "Bearer $it") }
            session?.let { put("Mcp-Session-Id", it) }
            version?.let { put("MCP-Protocol-Version", it) }
        }
        return send(WireRequest(url, h, body.toString())).also { r -> r.headers["mcp-session-id"]?.let { session = it } }
    }

    companion object {
        const val PROTOCOL = "2025-06-18"
        const val MAX_TEXT = 60_000
        private val EMPTY_SCHEMA = buildJsonObject { put("type", "object"); put("properties", buildJsonObject { }) }

        /** La respuesta viene en JSON de una vez o en eventos (`data: …`). */
        internal fun messages(r: HttpReply): List<JsonObject> {
            fun one(t: String): List<JsonObject> = when (val e = runCatching { Json.parseToJsonElement(t) }.getOrNull()) { is JsonObject -> listOf(e); is JsonArray -> e.filterIsInstance<JsonObject>(); else -> emptyList() }
            if (r.body.trimStart().let { it.startsWith("{") || it.startsWith("[") }) return one(r.body)
            return r.body.replace("\r\n", "\n").split("\n\n").flatMap { ev -> one(ev.lines().filter { it.startsWith("data:") }.joinToString("\n") { it.removePrefix("data:").removePrefix(" ") }) }
        }

        /** Nombre único y con las letras que aceptan los servicios de IA. */
        fun toolName(index: Int, tool: String): String = "x${index}_" + tool.map { if (it.isLetterOrDigit() && it.code < 128 || it == '_' || it == '-') it else '_' }.joinToString("").take(56)

        /** La herramienta ajena con la cara de las de casa; correrla de verdad le toca a la app, con permiso. */
        fun asTool(index: Int, c: AgentConnector, t: RemoteTool): McpTool =
            McpTool(toolName(index, t.name), "[Conector ${c.name}] ${t.description}".take(1500), emptyList(), true, t.schema) { _, _, _ -> McpOut.Fail("Solo la app puede usarla.") }
    }
}
