package app.odin.ui.notebook

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.FormatBold
import androidx.compose.material.icons.outlined.FormatItalic
import androidx.compose.material.icons.outlined.FormatListBulleted
import androidx.compose.material.icons.outlined.FormatListNumbered
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.notebook.Page
import app.odin.core.notebook.WEB_EDITOR_TIMEOUT_MS
import app.odin.core.notebook.WebEditorBridge
import app.odin.core.notebook.WebEditorHost
import app.odin.core.notebook.WebMsg
import app.odin.ui.AppState
import app.odin.ui.ShortcutAction
import app.odin.ui.Shortcuts
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YIconButton
import app.odin.ui.kit.YMenu
import app.odin.ui.kit.YMenuItem
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.Yg
import app.odin.ui.kit.cat
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlin.io.encoding.Base64

/** Dirección de la carpeta de la campaña, para que las imágenes `imagenes/x.png` de la página se vean en el editor. */
private fun campaignBase(state: AppState, c: Campaign): String? = runCatching {
    val file = state.repo.absolutePath(c.id, "campana.json").replace('\\', '/')
    "file://" + (if (file.startsWith("/")) "" else "/") + file.substringBeforeLast('/') + "/"
}.getOrNull()

private fun hex(c: Color) = "#" + (c.toArgb() and 0xFFFFFF).toString(16).padStart(6, '0')

/**
 * Modo Libre con CodeMirror (como Obsidian): el texto se ve con formato y guarda Markdown tal cual.
 * [rev] cambia cuando la página cambia desde afuera (restaurar, enlazar nombres...) y la recarga en el editor.
 */
@Composable
internal fun WebFreeEditor(host: WebEditorHost, state: AppState, ns: NotebookState, c: Campaign, page: Page, body: String, rev: Int, onBody: (String) -> Unit, modifier: Modifier = Modifier) {
    val colors = Yg.c
    val type = Yg.type
    val clipboard = LocalClipboardManager.current
    var style by remember(page.id) { mutableStateOf("p") }
    var reloads by remember(page.id) { mutableStateOf(0) }
    val seenReady = remember(page.id) { booleanArrayOf(false) }
    var ready by remember(page.id) { mutableStateOf(false) }
    var fallbackCause by remember(page.id) { mutableStateOf<String?>(null) }
    var words by remember(page.id) { mutableStateOf(0) }
    var chars by remember(page.id) { mutableStateOf(0) }
    val latestBody by rememberUpdatedState(body)
    val latestCampaign by rememberUpdatedState(c)

    fun storeImage(bytes: ByteArray, ext: String, bridge: WebEditorBridge) {
        val rel = runCatching { state.repo.storeFile(latestCampaign.id, "imagenes", "pegada-${app.odin.core.nowMillis()}.$ext", bytes) }.getOrNull()
        if (rel == null) state.notify("No se pudo guardar la imagen") else bridge.command("insert", "![]($rel)")
    }

    val bridge = remember(page.id) {
        lateinit var b: WebEditorBridge
        b = WebEditorBridge { msg: WebMsg ->
            when (msg.type) {
                // El primer "ready" ya recibe la página que estaba en espera; uno después es una recarga.
                "ready" -> {
                    ready = true
                    if (seenReady[0]) reloads++ else seenReady[0] = true
                }
                "md" -> msg.str("md")?.let { if (it != latestBody) onBody(it) }
                "status" -> {
                    style = msg.str("style") ?: "p"; words = msg.int("words") ?: 0; chars = msg.int("chars") ?: 0
                    val from = msg.int("from"); val to = msg.int("to")
                    ns.selection = if (from != null && to != null && to > from && to <= latestBody.length) TextSel(from, to, latestBody.substring(from, to)) else null
                }
                "open" -> msg.str("id")?.let { ns.openMention(it) }
                // Un enlace de internet se abre en el navegador del sistema; uno a una ficha o página, en la Libreta.
                "link" -> msg.str("url")?.let { url -> if (url.startsWith("http")) state.platform.open(url) else ns.openMention(url.substringAfterLast('/')) }
                "roll" -> { ns.inspect = InspectTab.DICE; ns.rightOpen = true }
                "copy" -> msg.str("text")?.let { clipboard.setText(AnnotatedString(it)) }
                "paste" -> clipboard.getText()?.text?.let { b.command("text", it) }
                "cut" -> if (ns.selection != null) ns.cutRequested = true
                "image" -> msg.str("data")?.let { data ->
                    val ext = msg.str("type")?.substringAfter('/')?.replace("jpeg", "jpg") ?: "png"
                    runCatching { Base64.decode(data) }.getOrNull()?.let { storeImage(it, ext, b) }
                }
                "pickImage" -> state.platform.pickOpenFile("Elegir imagen", listOf("png", "jpg", "jpeg", "webp", "gif")) { path ->
                    path?.let { p -> runCatching { state.platform.readBytes(p) }.getOrNull()?.let { storeImage(it, p.substringAfterLast('.').lowercase(), b) } }
                }
                // Atajos que el editor no usa: van al registro central, como si se presionaran en la app.
                "key" -> msg.str("key")?.let { name -> Shortcuts.keyFromWeb(name)?.let { state.onKey(it, msg.bool("ctrl"), msg.bool("shift"), msg.bool("alt")) } }
            }
        }
        b
    }

    // La página, el tema y las fichas, cada vez que cambian.
    // El fondo del editor imita el de la app: mismo color y la textura del tema alineada con la de afuera.
    var area by remember { mutableStateOf(androidx.compose.ui.geometry.Rect.Zero) }
    val texName = app.odin.ui.kit.LocalTextureName.current
    var texData by remember(texName) { mutableStateOf<String?>(null) }
    LaunchedEffect(texName) {
        texData = texName?.let { n -> runCatching { "data:image/jpeg;base64," + Base64.encode(app.odin.resources.Res.readBytes("drawable/textura_$n.jpg")) }.getOrNull() }
    }
    val theme = buildJsonObject {
        texData?.let {
            // ponytail: supone que el fondo con textura empieza en la esquina de la ventana (CampaignScreen).
            put("texture", JsonPrimitive(it)); put("texAlpha", JsonPrimitive(app.odin.ui.kit.textureAlpha(colors.isDark)))
            put("texX", JsonPrimitive(area.left)); put("texY", JsonPrimitive(area.top))
        }
        put("bg", JsonPrimitive(hex(colors.bg))); put("surface", JsonPrimitive(hex(colors.surface)))
        put("text", JsonPrimitive(hex(colors.text))); put("muted", JsonPrimitive(hex(colors.muted)))
        put("line", JsonPrimitive(hex(colors.line))); put("accent", JsonPrimitive(hex(colors.accent)))
        put("onAccent", JsonPrimitive(hex(colors.onAccent))); put("selection", JsonPrimitive(hex(colors.accent) + "55"))
        put("kinds", buildJsonObject {
            put("leer", JsonPrimitive(hex(colors.accent))); put("cd", JsonPrimitive(hex(colors.ok)))
            put("secreto", JsonPrimitive(hex(colors.muted))); put("encuentro", JsonPrimitive(hex(colors.danger)))
            put("pregunta", JsonPrimitive(hex(colors.muted)))
        })
        put("light", JsonPrimitive(!colors.isDark)); put("size", JsonPrimitive(type.body.fontSize.value))
    }
    val entries = JsonArray(c.entries.filter { !it.archived }.map { e ->
        buildJsonObject {
            put("id", JsonPrimitive(e.id)); put("name", JsonPrimitive(e.name)); put("kind", JsonPrimitive(e.category.singular))
            put("color", JsonPrimitive(hex(Yg.cat(e.category)))); put("summary", JsonPrimitive(e.summary.take(400)))
        }
    })
    LaunchedEffect(page.id, reloads) {
        bridge.send(buildJsonObject {
            put("t", JsonPrimitive("load")); put("id", JsonPrimitive(page.id)); put("rev", JsonPrimitive(reloads)); put("md", JsonPrimitive(latestBody))
            put("entries", entries); put("theme", theme)
            campaignBase(state, c)?.let { put("base", JsonPrimitive(it)) }
        })
    }
    // Cambio desde afuera (id de una caja, enlazar nombres, restaurar): solo la diferencia, sin recargar el editor.
    val firstRev = remember(page.id) { intArrayOf(rev) }
    LaunchedEffect(rev) {
        if (rev != firstRev[0]) bridge.send(buildJsonObject { put("t", JsonPrimitive("set")); put("md", JsonPrimitive(latestBody)) })
    }
    LaunchedEffect(theme) { bridge.send(buildJsonObject { put("t", JsonPrimitive("theme")); put("theme", theme) }) }
    LaunchedEffect(entries) { bridge.send(buildJsonObject { put("t", JsonPrimitive("entries")); put("entries", entries) }) }
    LaunchedEffect(page.id, host) {
        kotlinx.coroutines.delay(WEB_EDITOR_TIMEOUT_MS)
        if (!ready && fallbackCause == null) {
            val cause = "El editor tardó más de 20 s en arrancar."
            host.logError(cause)
            fallbackCause = cause
        }
    }
    DisposableEffect(page.id, fallbackCause) {
        ns.formatHandler = if (fallbackCause == null) {
            { a -> bridge.command(if (a == ShortcutAction.BOLD) "bold" else "italic"); true }
        } else {
            null
        }
        onDispose { ns.formatHandler = null; ns.selection = null }
    }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        val cause = fallbackCause
        if (cause != null) {
            Box(
                Modifier.fillMaxWidth().background(colors.surface, YShape)
                    .border(1.dp, colors.danger, YShape)
                    .padding(horizontal = 12.dp, vertical = 8.dp),
            ) {
                YText("No se pudo abrir el editor avanzado ($cause). Se usa el editor sencillo.", style = type.small, color = colors.text)
            }
            Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())) {
                FreeEditor(body, onBody, c, ns)
            }
        } else {
            host.Editor(
                bridge, app.odin.ui.kit.FloatingLayers.covers(area),
                Modifier.fillMaxWidth().weight(1f).border(1.dp, colors.line, YShape)
                    .onGloballyPositioned { area = it.boundsInWindow() },
                onError = { err -> if (fallbackCause == null) fallbackCause = err },
            )
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                YText("Clic derecho: formato e insertar · @ para mencionar · $words palabras · $chars caracteres", style = type.small, color = colors.muted)
            }
        }
    }
}
