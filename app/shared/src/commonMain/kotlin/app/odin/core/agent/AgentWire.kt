package app.odin.core.agent

import app.odin.core.mcp.McpTool
import app.odin.core.mcp.McpTools
import kotlinx.serialization.json.*

data class ToolCall(val id: String, val name: String, /** null = el modelo mandó un JSON roto. */ val args: JsonObject?, val rawArgs: String = "")
data class ToolOutcome(val call: ToolCall, val text: String, val failed: Boolean)

/** Lo que contestó el modelo. [raw] se guarda y se regresa tal cual: el servicio lo necesita idéntico. */
data class AgentReply(val raw: JsonObject?, val text: String, val calls: List<ToolCall>, val note: String? = null)

data class WireRequest(val url: String, val headers: Map<String, String>, val body: String)

class AgentError(message: String) : Exception(message)

/** Traduce entre la app y cada tipo de servicio. Funciones puras: la red la pone la plataforma. */
object AgentWire {
    private val json = McpTools.json
    private const val MAX_TOKENS = 16_000
    private const val FALLBACK_BETA = "server-side-fallback-2026-07-01"

    private fun headers(p: AiProvider, key: String?): Map<String, String> = when (p.wire) {
        Wire.ANTHROPIC -> mapOf("anthropic-version" to "2026-10-21") + (key?.let { mapOf("x-api-key" to it) } ?: emptyMap())
        Wire.OPENAI -> key?.let { mapOf("Authorization" to "Bearer $it") } ?: emptyMap()
    }

    fun modelsRequest(p: AiProvider, key: String?) =
        WireRequest(p.base + "/models" + if (p.wire == Wire.ANTHROPIC) "?limit=100" else "", headers(p, key), "")

    /** Los ids de modelo que ofrece el servicio. */
    fun models(body: String): List<String> = runCatching {
        json.parseToJsonElement(body).jsonObject["data"]!!.jsonArray.mapNotNull { it.jsonObject.str("id")?.removePrefix("models/") }
    }.getOrElse { throw AgentError("El servicio no contestó con una lista de modelos. Escriban el nombre a mano.") }

    fun user(text: String): JsonObject = buildJsonObject { put("role", "user"); put("content", text) }

    /**
     * [history] solo crece: ni el sistema ni las herramientas cambian a media conversación, porque el servicio guarda
     * lo ya leído y revisa que su razonamiento siga donde lo dejó.
     */
    fun request(p: AiProvider, key: String?, system: String, tools: List<McpTool>, history: List<JsonObject>, fallbacks: Boolean = true): WireRequest = when (p.wire) {
        Wire.ANTHROPIC -> {
            val body = buildJsonObject {
                put("model", p.model); put("max_tokens", MAX_TOKENS); put("system", system)
                put("cache_control", buildJsonObject { put("type", "ephemeral") })
                // Si sus filtros rechazan algo inofensivo (pasa con venenos y peleas), contesta otro modelo suyo.
                if (fallbacks) put("fallbacks", "default")
                if (tools.isNotEmpty()) put("tools", buildJsonArray {
                    tools.forEach { t -> add(buildJsonObject { put("name", t.name); put("description", t.description); put("input_schema", McpTools.schema(t)) }) }
                })
                put("messages", JsonArray(history))
            }
            WireRequest(p.base + "/messages", headers(p, key) + if (fallbacks) mapOf("anthropic-beta" to FALLBACK_BETA) else emptyMap(), body.toString())
        }
        Wire.OPENAI -> {
            val body = buildJsonObject {
                put("model", p.model)
                if (tools.isNotEmpty()) put("tools", buildJsonArray {
                    tools.forEach { t ->
                        add(buildJsonObject {
                            put("type", "function")
                            put("function", buildJsonObject { put("name", t.name); put("description", t.description); put("parameters", McpTools.schema(t)) })
                        })
                    }
                })
                put("messages", JsonArray(listOf(buildJsonObject { put("role", "system"); put("content", system) }) + history))
            }
            WireRequest(p.base + "/chat/completions", headers(p, key), body.toString())
        }
    }

    fun parse(wire: Wire, body: String): AgentReply {
        val root = runCatching { json.parseToJsonElement(body).jsonObject }.getOrElse { throw AgentError("El servicio contestó algo que no se entiende.") }
        return if (wire == Wire.ANTHROPIC) parseAnthropic(root) else parseOpenAi(root)
    }

    private fun parseAnthropic(root: JsonObject): AgentReply {
        val content = (root["content"] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
        val stop = root.str("stop_reason")
        if (stop == "refusal") return AgentReply(null, "", emptyList(), "El modelo no quiso contestar eso. Prueben con otras palabras o con otro modelo.")
        val text = content.filter { it.str("type") == "text" }.joinToString("\n\n") { it.str("text").orEmpty() }.trim()
        // Solo se ejecuta cuando paró a pedir herramientas: si se cortó, los argumentos pueden venir a medias.
        val calls = if (stop != "tool_use") emptyList() else content.filter { it.str("type") == "tool_use" }.map {
            ToolCall(it.str("id").orEmpty(), it.str("name").orEmpty(), it["input"] as? JsonObject)
        }
        val keep = if (stop == "tool_use") content else content.filter { it.str("type") != "tool_use" }
        val raw = if (text.isBlank() && calls.isEmpty()) null else buildJsonObject { put("role", "assistant"); put("content", JsonArray(keep)) }
        return AgentReply(raw, text, calls, cut(stop == "max_tokens" || stop == "model_context_window_exceeded", raw))
    }

    private fun parseOpenAi(root: JsonObject): AgentReply {
        val choice = (root["choices"] as? JsonArray)?.firstOrNull() as? JsonObject ?: throw AgentError("El servicio no mandó respuesta.")
        val msg = choice["message"] as? JsonObject ?: throw AgentError("El servicio no mandó respuesta.")
        val text = msg.str("content").orEmpty().replace(Regex("(?s)^\\s*<think>.*?</think>"), "").trim()
        val cut = choice.str("finish_reason") == "length"
        val rawCalls = if (cut) emptyList() else (msg["tool_calls"] as? JsonArray)?.mapNotNull { it as? JsonObject }.orEmpty()
        val calls = rawCalls.map { c ->
            val f = c["function"] as? JsonObject
            val args = f?.str("arguments").orEmpty()
            ToolCall(c.str("id").orEmpty(), f?.str("name").orEmpty(), if (args.isBlank()) JsonObject(emptyMap()) else runCatching { json.parseToJsonElement(args) as? JsonObject }.getOrNull(), args)
        }
        val refusal = msg.str("refusal")
        val raw = if (text.isBlank() && calls.isEmpty()) null else if (cut) JsonObject(msg - "tool_calls") else msg
        return AgentReply(raw, text, calls, refusal ?: cut(cut, raw))
    }

    private fun cut(cut: Boolean, raw: JsonObject?) = when {
        cut -> "La respuesta quedó cortada por larga. Pidan que siga o que lo haga por partes."
        raw == null -> "El modelo contestó vacío. Prueben otra vez."
        else -> null
    }

    /** Las respuestas de las herramientas, listas para el historial. Van todas, aunque hayan fallado. */
    fun results(wire: Wire, done: List<ToolOutcome>): List<JsonObject> = when (wire) {
        Wire.ANTHROPIC -> listOf(buildJsonObject {
            put("role", "user")
            put("content", buildJsonArray {
                done.forEach { o -> add(buildJsonObject { put("type", "tool_result"); put("tool_use_id", o.call.id); put("content", o.text); if (o.failed) put("is_error", true) }) }
            })
        })
        Wire.OPENAI -> done.map { o -> buildJsonObject { put("role", "tool"); put("tool_call_id", o.call.id); put("content", if (o.failed) "Error: ${o.text}" else o.text) } }
    }

    /** Sin el razonamiento guardado: sirve una vez, si el servicio dice que ya no lo reconoce (por ejemplo, con otra llave). */
    fun withoutThinking(history: List<JsonObject>): List<JsonObject> = history.map { m ->
        val blocks = m["content"] as? JsonArray ?: return@map m
        JsonObject(m + ("content" to JsonArray(blocks.filter { (it as? JsonObject)?.str("type") !in setOf("thinking", "redacted_thinking") })))
    }

    fun errorText(body: String): String? = runCatching {
        val root = json.parseToJsonElement(body).let { if (it is JsonArray) it.first() else it }.jsonObject
        when (val e = root["error"]) { is JsonObject -> e.str("message"); is JsonPrimitive -> e.contentOrNull; else -> root.str("message") }
    }.getOrNull()

    /** El error del servicio en palabras para el DM. */
    fun explain(status: Int, body: String): String {
        val detail = errorText(body)?.take(300)?.let { " ($it)" }.orEmpty()
        return when (status) {
            401, 403 -> "El servicio no aceptó la llave. Revísenla en Configuración, Agente de IA.$detail"
            402 -> "La cuenta del servicio no tiene saldo.$detail"
            404 -> "El servicio no conoce ese modelo o esa dirección.$detail"
            413 -> "La conversación ya es demasiado larga. Empiecen una nueva.$detail"
            429 -> "El servicio pide esperar: demasiadas peticiones o se acabó el saldo.$detail"
            in 500..599 -> "El servicio está fallando. Prueben en un rato.$detail"
            else -> "El servicio contestó con el error $status.$detail"
        }
    }

    internal fun JsonObject.str(k: String): String? = (this[k] as? JsonPrimitive)?.contentOrNull
}
