package app.odin.core.agent

import app.odin.core.agent.AgentWire.str
import app.odin.core.mcp.McpTool
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

/** Un renglón de la conversación como se ve en pantalla. */
data class ChatLine(val who: Who, val text: String) { enum class Who { USER, AGENT, TOOL, ERROR } }

/** Cómo mandar una petición. Lanza [AgentError] o una excepción de red. */
fun interface AgentHttp { suspend fun send(r: WireRequest): HttpReply }

/** Corre una herramienta en la app; aquí adentro se piden los permisos. */
fun interface AgentTools { suspend fun run(call: ToolCall): ToolOutcome }

/** Una conversación con el agente: manda, corre lo que pida y repite hasta que conteste. */
class AgentChat(private val system: String, private val tools: List<McpTool>, private val http: AgentHttp, private val runner: AgentTools, private val onLine: (ChatLine) -> Unit) {
    private var history: List<JsonObject> = emptyList()
    private var wire: Wire? = null
    private val spoken = mutableListOf<ChatLine>()
    private var fallbacks = true

    private fun say(l: ChatLine) { spoken += l; onLine(l) }

    /**
     * Manda [text] y sigue hasta la respuesta final. Si algo falla o se detiene, el historial vuelve al último punto
     * completo: el servicio no acepta una herramienta pedida y sin respuesta, y lo que ya se cambió no se olvida.
     */
    suspend fun ask(p: AiProvider, key: String?, text: String) {
        if (wire != p.wire) {
            // Cada servicio guarda su propio formato: al cambiar se vuelve a contar lo dicho, sin las herramientas.
            if (wire != null) history = spoken.filter { it.who == ChatLine.Who.USER || it.who == ChatLine.Who.AGENT }.map {
                buildJsonObject { put("role", if (it.who == ChatLine.Who.USER) "user" else "assistant"); put("content", it.text) }
            }.let(::alternate)
            wire = p.wire
        }
        var safe = history
        say(ChatLine(ChatLine.Who.USER, text))
        history = history + AgentWire.user(text)
        try {
            repeat(MAX_ROUNDS) {
                val reply = send(p, key)
                if (reply.raw == null) { say(ChatLine(ChatLine.Who.ERROR, reply.note.orEmpty())); return }
                history = history + reply.raw
                if (reply.text.isNotBlank()) say(ChatLine(ChatLine.Who.AGENT, reply.text))
                reply.note?.let { say(ChatLine(ChatLine.Who.ERROR, it)) }
                if (reply.calls.isEmpty()) { safe = history; return }
                val done = reply.calls.map { c ->
                    if (c.args == null) ToolOutcome(c, "Los argumentos no son un JSON válido: ${c.rawArgs.take(500)}", true) else runner.run(c)
                }
                history = history + AgentWire.results(p.wire, done)
                safe = history
            }
            say(ChatLine(ChatLine.Who.ERROR, "Se detuvo después de $MAX_ROUNDS pasos. Escriban «sigue» si va bien."))
        } catch (e: AgentError) {
            say(ChatLine(ChatLine.Who.ERROR, e.message.orEmpty()))
        } finally {
            history = safe
        }
    }

    private suspend fun send(p: AiProvider, key: String?): AgentReply {
        var r = http.send(AgentWire.request(p, key, system, tools, history, fallbacks))
        if (r.status == 400 && p.wire == Wire.ANTHROPIC) {
            val why = AgentWire.errorText(r.body).orEmpty()
            when {
                // No todos sus modelos aceptan suplente.
                fallbacks && "fallback" in why -> fallbacks = false
                "signature" in why && "thinking" in why -> history = AgentWire.withoutThinking(history)
                else -> throw AgentError(AgentWire.explain(r.status, r.body))
            }
            r = http.send(AgentWire.request(p, key, system, tools, history, fallbacks))
        }
        if (r.status !in 200..299) throw AgentError(AgentWire.explain(r.status, r.body))
        return AgentWire.parse(p.wire, r.body)
    }

    /** Junta los mensajes seguidos de la misma persona: los servicios los quieren alternados. */
    private fun alternate(list: List<JsonObject>): List<JsonObject> = list.fold(emptyList()) { acc, m ->
        val last = acc.lastOrNull()
        if (last != null && last.str("role") == m.str("role")) acc.dropLast(1) + buildJsonObject { put("role", m.str("role")); put("content", last.str("content") + "\n\n" + m.str("content")) }
        else acc + m
    }

    internal val sent: List<JsonObject> get() = history

    companion object { const val MAX_ROUNDS = 40 }
}
