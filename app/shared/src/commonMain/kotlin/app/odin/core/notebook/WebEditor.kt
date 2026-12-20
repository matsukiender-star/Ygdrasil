package app.odin.core.notebook

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive

/**
 * Editor Libre de la Libreta: CodeMirror 6 (Atomic Editor) dentro del navegador de cada plataforma.
 * El código web está en `web/editor` y su paquete en `composeResources/files/editor`.
 * Cada plataforma pone su navegador; null donde no hay (la Libreta usa entonces el editor de Compose).
 */
interface WebEditorHost {
    /**
     * Muestra el editor. [bridge] lleva los mensajes de ida y vuelta con la página web.
     * [covered]: hay un menú o ventana de la app encima; un navegador nativo se esconde para no taparlo.
     * [onError]: avisa la causa si el navegador no arranca o falla al cargar, para caer al editor sencillo.
     */
    @Composable
    fun Editor(
        bridge: WebEditorBridge,
        covered: Boolean,
        modifier: Modifier,
        onError: (String) -> Unit = {},
    )

    /** Anota un fallo del editor en el registro de la plataforma. */
    fun logError(message: String, cause: Throwable? = null) {}
}

/** Tiempo máximo de espera antes de caer al editor sencillo si el navegador no arranca. */
const val WEB_EDITOR_TIMEOUT_MS = 20_000L

/**
 * Los mensajes entre la app y el editor web son JSON con un campo `t` (tipo).
 * La plataforma conecta [attach] (para mandar) y llama a [receive] con lo que llega de la página.
 */
class WebEditorBridge(private val onMessage: (WebMsg) -> Unit) {
    private var sender: ((String) -> Unit)? = null
    private val pending = mutableListOf<String>()
    private var ready = false

    /** La plataforma pasa cómo ejecutar `window.ygd.receive(json)` en la página. */
    fun attach(send: ((String) -> Unit)?) {
        sender = send
        if (send == null) ready = false
    }

    fun send(msg: JsonObject) {
        val json = msg.toString()
        val s = sender
        if (s != null && ready) s(json) else pending += json
    }

    fun receive(raw: String) {
        val msg = WebMsg.parse(raw) ?: return
        if (msg.type == "ready") {
            ready = true
            val s = sender
            if (s != null) { pending.forEach(s); pending.clear() }
        }
        onMessage(msg)
    }

    /** Orden de formato o inserción (`bold`, `h2`, `insert`...). */
    fun command(name: String, arg: String? = null) = send(buildJsonObject {
        put("t", JsonPrimitive("cmd")); put("name", JsonPrimitive(name)); arg?.let { put("arg", JsonPrimitive(it)) }
    })

    /** El script que la plataforma ejecuta en la página para entregarle [json]. */
    companion object {
        fun script(json: String) = "window.ygd && window.ygd.receive(${JsonPrimitive(json)})"
    }
}

/** Un mensaje de la página: su tipo y sus campos. */
class WebMsg(val type: String, private val fields: JsonObject) {
    fun str(key: String): String? = (fields[key] as? JsonPrimitive)?.contentOrNull
    fun int(key: String): Int? = (fields[key] as? JsonPrimitive)?.intOrNull
    fun bool(key: String): Boolean = (fields[key] as? JsonPrimitive)?.contentOrNull == "true"

    companion object {
        fun parse(raw: String): WebMsg? = runCatching {
            val o = Json.parseToJsonElement(raw).jsonObject
            WebMsg(o["t"]!!.jsonPrimitive.content, o)
        }.getOrNull()
    }
}

/** Archivos del editor web, en el orden en que se copian a disco antes de abrirlo. */
val WEB_EDITOR_FILES = listOf("index.html", "editor.js", "editor.css")
