package app.odin.ui.agent

import app.odin.core.Campaign
import app.odin.core.api.ApiLog
import app.odin.core.mcp.McpArg
import app.odin.core.mcp.McpOut
import app.odin.core.mcp.McpTool
import app.odin.ui.AppState
import kotlinx.serialization.json.*

/** Herramientas que tocan la app y no solo la campaña abierta. Las usan el MCP y el agente; [allowed] esconde campañas. */
fun appTools(state: AppState, allowed: (Campaign) -> Boolean = { true }): List<McpTool> = listOf(
    McpTool("list_campaigns", "Campañas de la repisa (id, nombre, sistema) y cuál está abierta.", emptyList(), false) { _, _, _ ->
        McpOut.Text(buildJsonObject {
            put("open", state.campaign?.takeIf(allowed)?.id)
            put("campaigns", buildJsonArray { state.campaigns.filter(allowed).forEach { c -> add(buildJsonObject { put("id", c.id); put("name", c.name); put("system", c.systemId) }) } })
        }.toString())
    },
    McpTool("open_campaign", "Abre una campaña de la repisa en Ygdrasil.", listOf(McpArg("id", "string", "Id de la campaña", true)), false) { _, _, a ->
        val id = (a["id"] as? JsonPrimitive)?.contentOrNull ?: return@McpTool McpOut.Fail("falta «id»")
        val target = state.campaigns.firstOrNull { it.id == id && allowed(it) } ?: return@McpTool McpOut.Fail("No existe esa campaña.")
        if (state.campaign?.id == id) return@McpTool McpOut.Text("Ya estaba abierta: ${target.name}.")
        if (state.campaign != null && !state.flush()) return@McpTool McpOut.Fail("No se pudo guardar la campaña abierta; el DM tiene que revisarla.")
        state.closeCampaign()
        state.campaigns.firstOrNull { it.id == id }?.let { state.openCampaign(it) }
        McpOut.Text("Abierta: ${target.name}.")
    },
    McpTool("recent_changes", "Últimos cambios (de la app, del agente o del MCP).", emptyList(), false) { _, _, _ ->
        McpOut.Text(JsonArray(ApiLog.recent.takeLast(30).map { l ->
            buildJsonObject { put("source", l.source.name); put("at", l.at); put("changes", l.changes.joinToString { "${it.op} ${it.kind} ${it.id}" }) }
        }).toString())
    },
)
