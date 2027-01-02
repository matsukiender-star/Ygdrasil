package app.odin.core.agent

import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.Entry
import app.odin.core.api.ApiResult
import app.odin.core.api.Audience
import app.odin.core.mcp.McpOut
import app.odin.core.mcp.McpTools
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import kotlin.test.*

class AgentTest {
    private val claude = AiProvider("a", "Uno", Wire.ANTHROPIC, "https://api.anthropic.com/v1/", "modelo-a")
    private val open = AiProvider("b", "Dos", Wire.OPENAI, "http://localhost:11434/v1", "modelo-b")

    /** Un servicio de mentira: contesta lo que toca y guarda lo que le mandaron. */
    private class Fake(vararg val replies: Any) : AgentHttp {
        val sent = mutableListOf<WireRequest>()
        override suspend fun send(r: WireRequest): HttpReply { sent += r; return when (val x = replies[sent.size - 1]) { is HttpReply -> x; is Throwable -> throw x; else -> HttpReply(200, x.toString()) } }
        fun body(i: Int) = Json.parseToJsonElement(sent[i].body).jsonObject
        fun messages(i: Int) = body(i).getValue("messages").jsonArray
    }

    private val lines = mutableListOf<ChatLine>()
    private val asked = mutableListOf<ToolCall>()
    private fun chat(http: AgentHttp, run: AgentTools = AgentTools { asked += it; ToolOutcome(it, "ok", false) }) = AgentChat("sistema", McpTools.all(), http, run) { lines += it }
    private fun text(t: String) = """{"stop_reason":"end_turn","content":[{"type":"text","text":"$t"}]}"""
    private val toolUse = """{"stop_reason":"tool_use","content":[{"type":"thinking","thinking":"","signature":"firma=="},{"type":"text","text":"Busco."},{"type":"tool_use","id":"t1","name":"search","input":{"query":"Lía"}},{"type":"tool_use","id":"t2","name":"list_pages","input":{}}]}"""

    @Test fun anthropicRunsToolsAndSendsItsBlocksBackUntouched() = runBlocking<Unit> {
        val f = Fake(toolUse, text("Es bruja"), text("De nada"))
        val c = chat(f); c.ask(claude, "llave", "¿Quién es Lía?"); c.ask(claude, "llave", "Gracias")
        assertEquals("https://api.anthropic.com/v1/messages", f.sent[0].url)
        assertEquals("llave", f.sent[0].headers["x-api-key"]); assertFalse("llave" in f.sent[0].body)
        assertEquals(listOf("search", "list_pages"), asked.map { it.name })
        // El razonamiento va idéntico y las dos respuestas, en un solo mensaje.
        assertEquals(Json.parseToJsonElement(toolUse).jsonObject["content"], f.messages(1)[1].jsonObject["content"])
        assertEquals(listOf("t1", "t2"), f.messages(1)[2].jsonObject.getValue("content").jsonArray.map { it.jsonObject.getValue("tool_use_id").jsonPrimitive.content })
        // La conversación solo crece, y ni el sistema ni las herramientas cambian.
        assertEquals(f.messages(1).toList(), f.messages(2).take(f.messages(1).size))
        assertEquals(f.body(0)["tools"], f.body(2)["tools"]); assertEquals(f.body(0)["system"], f.body(2)["system"])
        assertEquals(listOf("¿Quién es Lía?", "Busco.", "Es bruja", "Gracias", "De nada"), lines.map { it.text })
    }

    @Test fun openAiFormatWorksWithAndWithoutKeyAndAnswersBrokenArguments() = runBlocking<Unit> {
        val calls = """{"choices":[{"finish_reason":"tool_calls","message":{"role":"assistant","content":null,"tool_calls":[{"id":"c1","type":"function","function":{"name":"search","arguments":"{\"query\":\"Lía\"}"}},{"id":"c2","type":"function","function":{"name":"search","arguments":"{\"query\":"}}]}}]}"""
        val f = Fake(calls, """{"choices":[{"finish_reason":"stop","message":{"role":"assistant","content":"<think>mmm</think>Listo"}}]}""")
        chat(f).ask(open, null, "Hola")
        assertEquals("http://localhost:11434/v1/chat/completions", f.sent[0].url); assertNull(f.sent[0].headers["Authorization"])
        assertEquals("system", f.messages(0)[0].jsonObject.getValue("role").jsonPrimitive.content)
        assertEquals(1, asked.size, "los argumentos rotos no se ejecutan")
        val back = f.messages(1).takeLast(2).map { it.jsonObject }
        assertEquals(listOf("c1", "c2"), back.map { it.getValue("tool_call_id").jsonPrimitive.content })
        assertTrue(back[1].getValue("content").jsonPrimitive.content.startsWith("Error:"))
        assertEquals("Listo", lines.last().text)
    }

    @Test fun aCutAnswerNeverRunsItsTools() = runBlocking<Unit> {
        val f = Fake(toolUse.replace("\"stop_reason\":\"tool_use\"", "\"stop_reason\":\"max_tokens\""), text("Sigo"))
        val c = chat(f); c.ask(claude, "k", "Hola"); c.ask(claude, "k", "sigue")
        assertTrue(asked.isEmpty()); assertTrue(lines.any { "cortada" in it.text })
        assertFalse("tool_use\"" in f.sent[1].body.substringAfter("\"messages\""), "no queda una herramienta sin respuesta")
    }

    @Test fun retriesOnceWithoutTheSubstituteModelOrTheOldReasoning() = runBlocking<Unit> {
        val f = Fake(HttpReply(400, """{"error":{"message":"fallbacks: not supported for this model"}}"""), toolUse, text("uno"),
            HttpReply(400, """{"error":{"message":"messages.1: Invalid `signature` in `thinking` block."}}"""), text("dos"))
        val c = chat(f); c.ask(claude, "k", "Hola"); c.ask(claude, "otra", "Hola")
        assertTrue("fallbacks" in f.body(0)); assertFalse("fallbacks" in f.body(1)); assertFalse("fallbacks" in f.body(4))
        assertTrue("firma==" in f.sent[3].body); assertFalse("firma==" in f.sent[4].body)
        assertEquals("dos", lines.last().text)
    }

    @Test fun failuresAreExplainedAndTheChatCanGoOn() = runBlocking<Unit> {
        val f = Fake(HttpReply(401, """{"error":{"message":"invalid x-api-key"}}"""), toolUse, AgentError("No hay conexión"), """{"stop_reason":"refusal","content":[]}""", text("ya"))
        val c = chat(f); c.ask(claude, "mala", "uno")
        assertTrue("llave" in lines.last().text); assertEquals(0, c.sent.size)
        c.ask(claude, "k", "dos"); assertEquals(3, c.sent.size, "lo que ya hizo no se olvida")
        c.ask(claude, "k", "tres"); c.ask(claude, "k", "cuatro")
        assertEquals("ya", lines.last().text); assertFalse("tres" in f.sent.last().body)
    }

    @Test fun stoppingLeavesNoToolWithoutAnswer() = runBlocking<Unit> {
        val c = chat(Fake(toolUse)) { throw CancellationException("alto") }
        assertFailsWith<CancellationException> { c.ask(claude, "k", "uno") }
        assertEquals(0, c.sent.size)
    }

    @Test fun changingServiceRetellsTheConversation() = runBlocking<Unit> {
        val f = Fake(toolUse, text("Es bruja"), """{"choices":[{"finish_reason":"stop","message":{"role":"assistant","content":"Sí"}}]}""")
        val c = chat(f); c.ask(claude, "k", "¿Quién es Lía?"); c.ask(open, null, "¿Segura?")
        assertEquals(listOf("system", "user", "assistant", "user"), f.messages(2).map { it.jsonObject.getValue("role").jsonPrimitive.content })
        assertTrue("Busco.\\n\\nEs bruja" in f.sent[2].body); assertFalse("firma" in f.sent[2].body)
    }

    @Test fun aKeyNeverTravelsInTheClear() {
        assertNull(AiUrl.problem("https://api.ejemplo.com/v1")); assertNull(AiUrl.problem("http://localhost:11434/v1")); assertNull(AiUrl.problem("http://192.168.1.20:1234/v1"))
        listOf("http://api.ejemplo.com/v1", "http://localhost.malo.com/v1", "http://127.0.0.1@malo.com/v1", "http://10.malo.com", "http://malo.com?x=@localhost/v1", "ftp://x", "").forEach { assertNotNull(AiUrl.problem(it), it) }
    }

    @Test fun theProposalSaysWhatChanges() {
        val c = Campaign(id = "c", name = "C", entries = listOf(Entry("e1", Category.CHARACTER, "Lía", summary = "Bruja")))
        fun preview(tool: String, args: String): List<ChangePreview.Item> {
            val w = assertIs<McpOut.Write>(McpTools.call(tool, Json.parseToJsonElement(args).jsonObject, c, Audience.DM, true))
            return ChangePreview.of(c, assertIs<ApiResult.Ok>(w.op(c, 5)).campaign)
        }
        assertEquals(listOf(ChangePreview.Item("Cambia la ficha Lía", listOf(ChangePreview.Field("Resumen", "Bruja", "Reina")))), preview("upsert_entry", """{"entry":{"id":"e1","summary":"Reina"}}"""))
        assertEquals("Borra la ficha Lía", preview("delete_entry", """{"id":"e1"}""").single().title)
        assertEquals(ChangePreview.Field("Texto", null, "Hola"), preview("create_page", """{"title":"Rumor","body":"Hola"}""").single().fields.single())
    }
}
