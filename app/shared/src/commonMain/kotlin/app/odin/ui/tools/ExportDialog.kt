package app.odin.ui.tools

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.export.*
import app.odin.ui.AppState
import app.odin.ui.Chip
import app.odin.ui.kit.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Qué se exporta. */
sealed interface ExportWhat {
    data class OneEntry(val id: String) : ExportWhat
    data class OnePage(val id: String) : ExportWhat
    /** "" = toda la Libreta. */
    data class Folder(val path: String) : ExportWhat
    data class Entries(val category: Category) : ExportWhat
    data object Diary : ExportWhat
}

private enum class Format(val label: String, val ext: String) { PDF("PDF", "pdf"), JPG("Imagen JPG", "jpg"), MD("Markdown", "md") }

private fun ExportWhat.label(c: Campaign): String = when (this) {
    is ExportWhat.OneEntry -> c.entries.firstOrNull { it.id == id }?.name ?: "Ficha"
    is ExportWhat.OnePage -> c.pages.firstOrNull { it.id == id }?.title ?: "Página"
    is ExportWhat.Folder -> if (path.isEmpty()) "Toda la Libreta" else "Carpeta «$path»"
    is ExportWhat.Entries -> category.plural
    ExportWhat.Diary -> "Diario de sesiones"
}

/** Guardar en PDF, imagen o Markdown lo que se quiera imprimir o mandar. */
@Composable
internal fun ExportDialog(state: AppState, c: Campaign, start: ExportWhat) {
    val close = { state.exportDraft = null }
    val printer = state.platform.printer()
    val scope = rememberCoroutineScope()
    var what by remember { mutableStateOf(start) }
    var format by remember { mutableStateOf(if (printer == null) Format.MD else Format.PDF) }
    var players by remember { mutableStateOf(false) }
    var paper by remember { mutableStateOf(Paper.LETTER) }
    var sheet by remember { mutableStateOf<Boolean?>(null) } // null = normal; false = amplia; true = compacta
    var cards by remember { mutableStateOf(false) }
    var busy by remember { mutableStateOf(false) }
    val options = remember(c, start) {
        (listOf(start, ExportWhat.Diary) + listOf("").plus(c.pages.map { it.path.substringBeforeLast('/', "") }.flatMap { f -> f.split('/').runningReduce { a, b -> "$a/$b" } }.filter { it.isNotEmpty() }.distinct().sorted()).map { ExportWhat.Folder(it) } +
            Category.entries.filter { k -> c.entries.any { it.category == k } }.map { ExportWhat.Entries(it) }).distinct()
    }
    val entry = (what as? ExportWhat.OneEntry)?.let { w -> c.entries.firstOrNull { it.id == w.id } }
    val isSheet = entry?.category == Category.PLAYER && printer != null
    val isList = what is ExportWhat.Entries
    val form = isSheet && sheet != null && format != Format.MD

    fun save() {
        val w = what
        val title = w.label(c)
        val name = (title.replace(Regex("[^\\p{L}\\p{N} _-]"), "").trim().ifBlank { "ygdrasil" }) + "." + format.ext
        state.platform.pickSaveFile("Guardar ${format.label}", name) { path ->
            if (path == null) return@pickSaveFile
            busy = true
            scope.launch {
                runCatching {
                    withContext(Dispatchers.Default) {
                        val m = DocMaker(c, players)
                        fun doc(): Doc = when (w) {
                            is ExportWhat.OneEntry -> m.entry(w.id)
                            is ExportWhat.OnePage -> m.page(w.id)
                            is ExportWhat.Folder -> m.notebook(w.path)
                            is ExportWhat.Entries -> if (cards) m.cards(w.category) else m.entries(w.category)
                            ExportWhat.Diary -> m.diary()
                        } ?: error("es secreto: elige «Con todo»")
                        if (format == Format.MD) { state.platform.writeText(path, DocMarkdown.write(doc(), m.c)); return@withContext 1 }
                        val print = printer!!
                        val pdf = if (form) print.form(m.form(w.let { (it as ExportWhat.OneEntry).id }, sheet == true) ?: error("es secreto: elige «Con todo»"), paper)
                        else doc().let { d -> if (d.blocks.isEmpty()) error("no hay nada que exportar"); print.pdf(d, m.c, paper, state::campaignImage) }
                        if (format == Format.PDF) { state.platform.writeBytes(path, pdf); return@withContext 1 }
                        val images = print.jpg(pdf)
                        images.forEachIndexed { i, b -> state.platform.writeBytes(if (i == 0) path else "${path.removeSuffix(".jpg")} ${i + 1}.jpg", b) }
                        images.size
                    }
                }.onSuccess { n -> close(); state.notify(if (n > 1) "Se guardaron $n imágenes, una por página" else "Se guardó «${state.platform.displayName(path)}»"); if (format == Format.PDF) state.platform.open(path) }
                    .onFailure { busy = false; state.notify("No se pudo exportar: ${it.message}") }
            }
        }
    }

    YDialog("Exportar o imprimir", close, maxWidth = 620.dp, actions = {
        YButton("Cancelar", close)
        YButton(if (busy) "Guardando…" else "Guardar", ::save, kind = YButtonKind.FILLED, enabled = !busy)
    }) {
        YPicker("Qué", what.label(c), options, { it.label(c) }, { what = it }, Modifier.fillMaxWidth())
        YText("Formato", style = Yg.type.label, color = Yg.c.muted)
        ToolButtons { Format.entries.filter { it == Format.MD || printer != null }.forEach { f -> Chip(f.label, format == f) { format = f } } }
        if (isSheet && format != Format.MD) {
            YText("Hoja de personaje", style = Yg.type.label, color = Yg.c.muted)
            ToolButtons {
                Chip("Para leer", sheet == null) { sheet = null }
                Chip("Para llenar, amplia", sheet == false) { sheet = false }
                Chip("Para llenar, compacta", sheet == true) { sheet = true }
            }
            if (form) YText("Los campos se llenan en la computadora o a mano ya impresa.", style = Yg.type.small, color = Yg.c.muted)
        }
        if (isList && format != Format.MD) {
            YText("Acomodo", style = Yg.type.label, color = Yg.c.muted)
            ToolButtons {
                Chip("Libro con índice", !cards) { cards = false }
                Chip("Tarjetas para recortar", cards) { cards = true }
            }
        }
        if (format != Format.MD) {
            YText("Papel", style = Yg.type.label, color = Yg.c.muted)
            ToolButtons { Paper.entries.forEach { p -> Chip(p.label, paper == p) { paper = p } } }
        }
        YText("Para quién", style = Yg.type.label, color = Yg.c.muted)
        ToolButtons {
            Chip("Con todo", !players) { players = false }
            Chip("Sin secretos", players) { players = true }
        }
        YText(if (players) "Para jugadores o lectores: sin fichas secretas, pruebas, encuentros ni notas del DM." else "Solo para quien dirige: incluye secretos y notas.", style = Yg.type.small, color = Yg.c.muted)
    }
}

/** Una imagen guardada en la campaña; null si la ruta apunta fuera de ella. */
internal fun AppState.campaignImage(relative: String): ByteArray? {
    val c = campaign ?: return null
    if (".." in relative || ":" in relative || relative.startsWith("/") || relative.startsWith("\\")) return null
    return runCatching { platform.readBytes(repo.absolutePath(c.id, relative)) }.getOrNull()
}
