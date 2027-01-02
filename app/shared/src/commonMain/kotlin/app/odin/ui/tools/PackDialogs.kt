package app.odin.ui.tools

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import app.odin.core.*
import app.odin.core.system.isGeneric
import app.odin.core.system.rules
import app.odin.ui.AppState
import app.odin.ui.combat.QrCode
import app.odin.ui.kit.*
import app.odin.ui.rememberNotifyingClipboardManager

/** Lo que se va a compartir; null en [AppState] = ventana cerrada. */
data class PackDraft(val entryIds: Set<String> = emptySet(), val tableIds: Set<String> = emptySet())

/** Un QR más lleno ya no lo leen bien las cámaras. */
private const val QR_MAX = 1200

/** Pasar fichas y tablas a otra campaña o a otra persona: archivo, código o QR. */
@Composable
internal fun SharePackDialog(state: AppState, c: Campaign, d: PackDraft) {
    val close = { state.packDraft = null }
    val entries = c.entries.filter { it.id in d.entryIds }
    val tables = c.tables.filter { it.id in d.tableIds }
    var name by remember { mutableStateOf((entries.map { it.name } + tables.map { it.name }).singleOrNull() ?: c.name) }
    var author by remember { mutableStateOf("") }
    var license by remember { mutableStateOf("") }
    var source by remember { mutableStateOf("") }
    var secrets by remember { mutableStateOf(false) }
    val own = c.rules.isGeneric
    var system by remember { mutableStateOf(own && entries.isNotEmpty()) }
    val pack = remember(name, author, license, source, secrets, system, d, c) { ContentPacks.make(c, name, d.entryIds, d.tableIds, system, secrets, author, license, source) }
    val code = remember(pack) { ContentPacks.code(pack) }
    val clip = rememberNotifyingClipboardManager(state)
    YDialog("Compartir contenido", close, maxWidth = 640.dp, actions = {
        YButton("Cerrar", close)
        YButton("Copiar código", { clip.setText(AnnotatedString(code)) }, enabled = !pack.isEmpty)
        YButton("Guardar en un archivo", {
            state.platform.pickSaveFile("Paquete para compartir", name.replace(Regex("[^\\p{L}\\p{N} _-]"), "").ifBlank { "paquete" } + ".${ContentPack.EXTENSION}") { path ->
                if (path != null) runCatching { state.platform.writeText(path, ContentPacks.write(pack)) }
                    .onSuccess { state.notify("Listo. Se abre en otra campaña con Herramientas, Traer contenido."); close() }.onFailure { state.notify("No se pudo guardar: ${it.message}") }
            }
        }, kind = YButtonKind.FILLED, enabled = !pack.isEmpty)
    }) {
        YText(pack.contents())
        YTextField(name, { name = it }, Modifier.fillMaxWidth(), label = "Nombre del paquete")
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            YTextField(author, { author = it }, Modifier.weight(1f), label = "Autor", placeholder = "Quién lo hizo")
            YTextField(license, { license = it }, Modifier.weight(1f), label = "Licencia", placeholder = "CC-BY-4.0, uso personal…")
        }
        YTextField(source, { source = it }, Modifier.fillMaxWidth(), label = "De dónde sale (opcional)", placeholder = "SRD 5.1, un enlace, propio…")
        if (entries.isNotEmpty()) YCheckbox(secrets, { secrets = it }, "Incluir fichas y notas secretas")
        if (own) YCheckbox(system, { system = it }, "Incluir el sistema «${c.rules.nombre}»")
        YText("No van las imágenes. Lo que escribiste en la ficha sí va, aunque sea largo: revísalo si lo mandas a tus jugadores.", style = Yg.type.small, color = Yg.c.muted)
        val host = state.combatUi.share
        if (host != null && !pack.isEmpty) {
            if (code.length <= QR_MAX) Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                QrCode(remember(code) { host.qr(code) }, "Código QR del paquete", Modifier.size(240.dp))
                YText("Con la cámara del celular se copia el texto; en la otra computadora se pega en Traer contenido.", Modifier.weight(1f), color = Yg.c.muted)
            } else YText("Es mucho para un código QR: manda el archivo o el código copiado.", style = Yg.type.small, color = Yg.c.muted)
        }
    }
}

private val ContentPack.isEmpty get() = fichas.isEmpty() && tablas.isEmpty() && sistema == null

private fun ContentPack.contents(): String = listOfNotNull(
    fichas.size.takeIf { it > 0 }?.let { n -> if (n == 1) "1 ficha" else "$n fichas" },
    relaciones.size.takeIf { it > 0 }?.let { n -> if (n == 1) "1 relación" else "$n relaciones" },
    tablas.size.takeIf { it > 0 }?.let { n -> if (n == 1) "1 tabla" else "$n tablas" },
    sistema?.let { "el sistema ${it.nombre}" },
).joinToString(" · ").ifBlank { "No hay nada que compartir (lo elegido es secreto)." }

/** Traer un paquete a la campaña abierta: se enseña lo que trae y de quién es antes de agregarlo. */
@Composable
internal fun ImportPackDialog(state: AppState, c: Campaign) {
    val close = { state.packImport = false }
    var text by remember { mutableStateOf("") }
    var pack by remember { mutableStateOf<ContentPack?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var system by remember { mutableStateOf(false) }
    fun open(t: String) { runCatching { ContentPacks.read(t) }.onSuccess { pack = it; error = null }.onFailure { pack = null; error = it.message } }
    val p = pack
    YDialog("Traer contenido", close, maxWidth = 600.dp, actions = {
        YButton("Cancelar", close)
        YButton("Agregar a la campaña", {
            if (p != null) { state.update { ContentPacks.import(it, p, nowMillis(), system) }; state.notify("Se agregó «${p.nombre}». Se puede deshacer."); close() }
        }, kind = YButtonKind.FILLED, enabled = p != null)
    }) {
        YText("Abre un paquete de Ygdrasil o pega su código.")
        ToolButtons {
            YButton("Abrir un archivo", {
                state.platform.pickOpenFile("Paquete de Ygdrasil", listOf(ContentPack.EXTENSION, "json")) { path ->
                    if (path != null) runCatching { state.platform.readText(path) }.onSuccess(::open).onFailure { error = "No se pudo leer el archivo" }
                }
            })
        }
        YTextField(text, { text = it; if (it.isBlank()) { pack = null; error = null } else open(it) }, Modifier.fillMaxWidth().heightIn(max = 140.dp), label = "Código", placeholder = "YGD1-…", singleLine = false)
        error?.let { YText(it, color = Yg.c.danger) }
        if (p != null) {
            YText(p.nombre, style = Yg.type.title)
            YText(p.contents())
            if (p.credit.isNotBlank()) YText(p.credit, style = Yg.type.small, color = Yg.c.muted)
            p.fichas.take(12).forEach { YText("${it.category.singular}: ${it.name}", style = Yg.type.small, color = Yg.c.muted) }
            if (p.fichas.size > 12) YText("Y ${p.fichas.size - 12} más.", style = Yg.type.small, color = Yg.c.muted)
            val repeated = p.fichas.filter { f -> c.entries.any { it.category == f.category && it.name.equals(f.name, ignoreCase = true) } }
            if (repeated.isNotEmpty()) YText("Ya tienes fichas con esos nombres (${repeated.take(5).joinToString(", ") { it.name }}): se agregan aparte, sin cambiar las tuyas.", style = Yg.type.small, color = Yg.c.danger)
            p.sistema?.takeIf { it != c.rules }?.let { YCheckbox(system, { system = it }, "Usar también su sistema «${it.nombre}» en esta campaña") }
        }
    }
}
