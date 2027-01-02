package app.odin.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.odin.core.Campaign
import app.odin.core.McpSettings
import app.odin.core.api.ApiLog
import app.odin.core.api.ApiResult
import app.odin.core.api.Source
import app.odin.core.nowMillis
import kotlinx.coroutines.launch

/** El servidor MCP de la plataforma (solo escritorio). [apply] lo prende, lo apaga o lo reinicia según los ajustes. */
interface McpHost {
    fun apply(s: McpSettings)
    /** Token nuevo, aleatorio y seguro (32 bytes en base64url). */
    fun newToken(): String
}

/** Estado del MCP que ven los Ajustes. */
class McpUi {
    var host: McpHost? = null
    /** Una línea para Ajustes: «Apagado», «Escuchando en 127.0.0.1:47213» o el error. */
    var status by mutableStateOf("Apagado")
}

/** Guarda los ajustes del MCP y se los pasa al servidor. Al prender sin token, genera uno. [newToken] fuerza uno nuevo. */
fun AppState.setMcp(s: McpSettings, newToken: Boolean = false) {
    val host = mcp.host ?: run { mcp.status = "No disponible en esta plataforma"; return }
    val withToken = if (newToken || (s.enabled && s.token.isBlank())) s.copy(token = host.newToken()) else s
    changeAppSettings(settings.copy(mcp = withToken))
    host.apply(withToken)
}

/**
 * Aplica un cambio pedido por el MCP: mismo historial de deshacer que la app, fuente MCP en [ApiLog] y un aviso.
 * Devuelve null si salió bien, o el motivo en español. Llamar en el hilo de la interfaz.
 */
fun AppState.applyMcp(summary: String, source: Source, op: (Campaign, Long) -> ApiResult): String? {
    val c = campaign ?: return "No hay campaña abierta en Ygdrasil."
    if (tableView) return "Ygdrasil está en la vista para la mesa; ahí no se edita."
    val now = nowMillis()
    val r = op(c, now)
    if (r is ApiResult.Fail) return r.message
    r as ApiResult.Ok
    update { r.campaign }
    ApiLog.record(source, r.changes, now)
    notify(if (source == Source.AGENT) "El agente $summary" else "La IA $summary")
    // El editor guarda su propio texto: si la IA cambió la página abierta, se vuelve a abrir para leer el nuevo.
    val open = notebook.openPageId
    if (open != null && r.changes.any { it.kind == "page" && it.id == open }) {
        notebook.openPageId = null
        scope.launch { notebook.openPageId = open.takeIf { id -> campaign?.pages?.any { it.id == id } == true } }
    }
    return null
}

/** Copia la imagen de [path] a `imagenes/`, la recorta como el diálogo de retratos y la pone en la ficha. */
fun AppState.setPortraitFromFile(entryId: String, path: String, centerX: Float, centerY: Float, zoom: Float): String? {
    val c = campaign ?: return "No hay campaña abierta en Ygdrasil."
    val e = entry(entryId) ?: return "No existe esa ficha."
    val bytes = runCatching { platform.readBytes(path) }.getOrElse { return "No se pudo leer la imagen: ${it.message}" }
    val png = runCatching { platform.cropPortraitPng(bytes, centerX, centerY, zoom) }.getOrElse { return "No se pudo recortar: ${it.message}" }
    val name = platform.displayName(path).substringBeforeLast('.').ifBlank { "retrato" } + ".png"
    val rel = runCatching { repo.storeFile(c.id, "imagenes", name, png) }.getOrElse { return "No se pudo guardar: ${it.message}" }
    return applyMcp("cambió el retrato de ${e.name}", Source.MCP) { cur, now -> app.odin.core.api.CampaignApi.upsertEntry(cur, e.copy(portraitPath = rel), now) }
}

/** Versión que el servidor MCP anuncia (la de la app). */
val mcpServerVersion: String get() = app.odin.ui.settings.APP_VERSION
