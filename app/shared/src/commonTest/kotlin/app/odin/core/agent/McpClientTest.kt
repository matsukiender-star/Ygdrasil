package app.odin.core.agent

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.*
import kotlin.test.*

class McpClientTest {
    /** Un servidor de mentira: contesta a cada método y anota lo que le llega. */
    private class Fake(val sse: Boolean = false, val answers: (String, JsonObject) -> String?) {
        val seen = mutableListOf<Pair<String, Map<String, String>>>()
        suspend fun send(r: WireRequest): HttpReply {
            val b = Json.parseToJsonElement(r.body).jsonObject; val m = b["method"]!!.jsonPrimitive.content
            seen += m to r.headers
            if (b["id"] == null) return HttpReply(202, "")
            val out = answers(m, b["params"]!!.jsonObject) ?: return HttpReply(404, "")
            val j = """{"jsonrpc":"2.0","id":${b["id"]},$out}"""
            return HttpReply(200, if (sse) ": hola\r\n\r\nevent: message\r\ndata: {\"jsonrpc\":\"2.0\",\"method\":\"notifications/x\"}\r\n\r\ndata: $j\r\n\r\n" else j, mapOf("mcp-session-id" to "s${seen.count { it.first == "initialize" }}"))
        }
    }
    private val hello = """"result":{"protocolVersion":"2025-03-26"}"""

    @Test fun listsAllPagesAndCalls() = runBlocking<Unit> {
        for (sse in listOf(false, true)) {
            val f = Fake(sse) { m, p -> when (m) {
                "initialize" -> hello
                "tools/list" -> if (p["cursor"] == null) """"result":{"tools":[{"name":"uno","description":"U","inputSchema":{"type":"object","properties":{"q":{"type":"string"}}}}],"nextCursor":"2"}""" else """"result":{"tools":[{"name":"dos"}]}"""
                else -> """"result":{"content":[{"type":"text","text":"Hola ${p["arguments"]!!.jsonObject["q"]!!.jsonPrimitive.content}"},{"type":"image"}],"isError":true}"""
            } }
            val c = McpClient("http://localhost/mcp", "llave", f::send)
            assertEquals(listOf("uno", "dos"), c.tools().map { it.name })
            val (text, bad) = c.call("uno", buildJsonObject { put("q", "mundo") })
            assertTrue(text.startsWith("Hola mundo") && bad, text)
            f.seen.last().second.let { assertEquals("s1", it["Mcp-Session-Id"]); assertEquals("2025-03-26", it["MCP-Protocol-Version"]); assertEquals("Bearer llave", it["Authorization"]) }
        }
    }

    @Test fun comesBackWhenTheServerForgets() = runBlocking<Unit> {
        var hellos = 0
        val f = Fake { m, _ -> if (m == "initialize") { hellos++; hello } else if (hellos < 2) null else """"result":{"tools":[]}""" }
        assertTrue(McpClient("http://localhost/mcp", null, f::send).tools().isEmpty()); assertEquals(2, hellos)
    }

    @Test fun explainsWhatWentWrong() = runBlocking<Unit> {
        suspend fun why(r: HttpReply) = assertFailsWith<AgentError> { McpClient("http://localhost", null) { r }.tools() }.message!!
        assertTrue("llave" in why(HttpReply(401, ""))); assertTrue("no es de un conector" in why(HttpReply(404, ""))); assertTrue("no se entiende" in why(HttpReply(200, "<html>")))
        assertTrue("roto" in why(HttpReply(200, """{"jsonrpc":"2.0","id":1,"error":{"code":1,"message":"roto"}}""")))
    }

    @Test fun toolNamesAreSafe() {
        assertEquals("x2_buscar_cos_", McpClient.toolName(2, "buscar.cosá"))
        assertTrue(McpClient.toolName(0, "a".repeat(200)).length <= 64)
    }
}
