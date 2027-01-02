package app.odin.desktop

import app.odin.core.combat.BoardAction
import app.odin.core.combat.boardFight
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import app.odin.ui.AppState
import app.odin.ui.kit.Yg
import io.ktor.http.ContentType
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.ApplicationCall
import io.ktor.server.application.ApplicationCallPipeline
import io.ktor.server.application.call
import io.ktor.server.cio.CIO
import io.ktor.server.engine.EmbeddedServer
import io.ktor.server.engine.embeddedServer
import io.ktor.server.request.contentLength
import io.ktor.server.request.httpMethod
import io.ktor.server.request.path
import io.ktor.server.request.receiveText
import io.ktor.server.response.header
import io.ktor.server.response.respondBytes
import io.ktor.server.response.respondText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File
import java.security.SecureRandom
import java.util.Base64

/**
 * Sirve el tablero (`resources/tablero`) a la ventana de la app, en 127.0.0.1 y con una llave nueva en la dirección cada vez.
 * El dibujo se guarda por pelea en `tableros/<pelea>.json`, dentro de la campaña; PG, estados y turno viven en el combate.
 */
class BoardServer(private val state: AppState) {
    private val json = Json { ignoreUnknownKeys = true }
    private val key = Base64.getUrlEncoder().withoutPadding().encodeToString(ByteArray(24).also { SecureRandom().nextBytes(it) })
    private var engine: EmbeddedServer<*, *>? = null
    private var port = 0
    /** Lo último que el DM eligió con el selector; la página solo puede pedir este archivo. */
    @Volatile private var picked: File? = null
    /** El tema de la app en CSS. La página lo vuelve a pedir cuando cambia. */
    @Volatile private var theme = ""
    /** Cuántas veces se guardó cada tablero: así la ventana de jugadores sabe cuándo volver a leerlo. */
    private val revisions = java.util.concurrent.ConcurrentHashMap<String, Int>()

    /** Dirección del tablero de la pelea [combatId]. */
    fun open(combatId: String): String {
        if (engine == null) {
            engine = embeddedServer(CIO, host = "127.0.0.1", port = 0) {
                intercept(ApplicationCallPipeline.Call) { answer(call); finish() }
            }.start(wait = false).also { port = runBlocking { it.engine.resolvedConnectors().first().port } }
        }
        return "http://127.0.0.1:$port/$key/$combatId/index.html?app"
    }

    /** Lleva a la página los colores, la letra y la escala del tema con que se está dibujando. */
    @Composable
    fun Theme() {
        val c = Yg.c
        fun hex(x: Color) = "#%06x".format(x.toArgb() and 0xFFFFFF)
        val css = """
            @font-face{font-family:Ygd;src:url(letra.ttf);font-weight:400}@font-face{font-family:Ygd;src:url(letra-fuerte.ttf);font-weight:600 700}
            :root{--bg:${hex(c.bg)};--surface:${hex(c.surface)};--text:${hex(c.text)};--muted:${hex(c.muted)};--line:${hex(c.line)};--accent:${hex(c.accent)};--on-accent:${hex(c.onAccent)};--danger:${hex(c.danger)};--scale:${state.settings.scale.factor};--font:Ygd,system-ui}
        """.trimIndent()
        SideEffect { theme = css }
    }

    fun stop() { engine?.stop(100, 500); engine = null }

    private suspend fun answer(call: ApplicationCall) {
        val parts = call.request.path().trim('/').split('/', limit = 3)
        if (parts.size < 3 || parts[0] != key || !SAFE.matches(parts[1])) return call.respondText("No encontrado", status = HttpStatusCode.NotFound)
        val (_, id, what) = parts
        val post = call.request.httpMethod == HttpMethod.Post
        call.response.header("Cache-Control", "no-store")
        when {
            what == "estado" -> {
                val fight = withContext(Dispatchers.Main) { state.campaign?.let { c -> c.combats.firstOrNull { it.id == id }?.let(c::boardFight) } }
                call.response.header("X-Rev", "${revisions[id] ?: 0}")
                call.response.header("X-Theme", "${theme.hashCode()}")
                withContext(Dispatchers.Main) { state.combatUi.shownImage }?.let { call.response.header("X-Show", "${it.hashCode()}") }
                if (fight == null) missing(call) else call.respondText(json.encodeToString(fight), ContentType.Application.Json)
            }
            what == "accion" && post -> {
                val action = runCatching { json.decodeFromString<BoardAction>(call.receiveText()) }.getOrNull() ?: return call.respondText("No se entendió", status = HttpStatusCode.BadRequest)
                if (action.kind == "pick") choose(action.text) else withContext(Dispatchers.Main) { if (state.combatUi.boardId == id) state.combatUi.onBoard(action) }
                call.respondText("")
            }
            what == "tablero" -> {
                val campaign = withContext(Dispatchers.Main) { state.campaign?.takeIf { c -> c.combats.any { it.id == id } }?.id } ?: return missing(call)
                val file = "tableros/$id.json"
                if (!post) return withContext(Dispatchers.IO) { state.repo.readText(campaign, file) }.let { if (it == null) call.respondText("", status = HttpStatusCode.NoContent) else call.respondText(it, ContentType.Application.Json) }
                if ((call.request.contentLength() ?: 0) > MAX_BOARD) return call.respondText("El tablero pesa demasiado", status = HttpStatusCode.PayloadTooLarge)
                val text = call.receiveText()
                if (runCatching { json.parseToJsonElement(text) }.isFailure) return call.respondText("No se entendió", status = HttpStatusCode.BadRequest)
                withContext(Dispatchers.IO) { state.repo.writeText(campaign, file, text) }
                revisions.merge(id, 1, Int::plus)
                call.respondText("")
            }
            what == "archivo" -> {
                val file = picked?.takeIf { it.isFile } ?: return missing(call)
                if (file.length() > MAX_FILE) return call.respondText("El archivo pesa demasiado", status = HttpStatusCode.PayloadTooLarge)
                call.response.header("X-Name", java.net.URLEncoder.encode(file.nameWithoutExtension, "UTF-8").replace("+", "%20"))
                call.respondBytes(withContext(Dispatchers.IO) { file.readBytes() }, if (file.extension.lowercase() in IMAGES) ContentType.Image.Any else ContentType.Application.OctetStream)
            }
            what.startsWith("retrato/") -> {
                val path = withContext(Dispatchers.Main) {
                    val c = state.campaign
                    val entry = c?.combats?.firstOrNull { it.id == id }?.combatants?.firstOrNull { it.id == what.substringAfter('/') }?.entryId
                    c?.entries?.firstOrNull { it.id == entry }?.portraitPath?.let(state::filePath)
                }
                image(call, path)
            }
            what == "imagen" -> image(call, withContext(Dispatchers.Main) { state.combatUi.shownImage?.let(state::filePath) })
            what == "tema.css" -> call.respondText(theme, ContentType.Text.CSS)
            what == "letra.ttf" || what == "letra-fuerte.ttf" -> {
                val font = if (what == "letra.ttf") "opensans_regular" else "opensans_semibold"
                val bytes = javaClass.getResourceAsStream("/composeResources/app.odin.resources/font/$font.ttf")?.use { it.readBytes() } ?: return missing(call)
                call.respondBytes(bytes, ContentType("font", "ttf"))
            }
            else -> {
                val bytes = what.takeIf { FILE.matches(it) }?.let { javaClass.getResourceAsStream("/tablero/$it") }?.use { it.readBytes() } ?: return missing(call)
                call.respondBytes(bytes, if (what.endsWith(".html")) ContentType.Text.Html else ContentType.Text.JavaScript)
            }
        }
    }

    /** Abre el selector de la app sin dejar esperando a la página, que se entera con una orden cuando ya hay archivo. */
    private fun choose(input: String) {
        if (input != "file" && input != "model") return
        kotlinx.coroutines.CoroutineScope(Dispatchers.Main).launch {
            state.platform.pickOpenFile(if (input == "file") "Imagen del mapa" else "Modelo 3D", if (input == "file") IMAGES else listOf("glb")) { path ->
                if (path != null) { picked = File(path); state.combatUi.command("file('$input')") }
            }
        }
    }

    private suspend fun image(call: ApplicationCall, path: String?) {
        val file = path?.let(::File)?.takeIf { it.isFile && it.length() < MAX_FILE } ?: return missing(call)
        call.respondBytes(withContext(Dispatchers.IO) { file.readBytes() }, ContentType.Image.Any)
    }

    private suspend fun missing(call: ApplicationCall) = call.respondText("No encontrado", status = HttpStatusCode.NotFound)

    private companion object {
        val IMAGES = listOf("png", "jpg", "jpeg", "webp")
        const val MAX_BOARD = 150L * 1024 * 1024
        const val MAX_FILE = 40L * 1024 * 1024
        val SAFE = Regex("[A-Za-z0-9_-]+")
        val FILE = Regex("([a-z]+/)?[A-Za-z.]+\\.(js|html)")
    }
}
