package app.odin.ui.tools

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import app.odin.core.*
import app.odin.core.agent.AgentAccess
import app.odin.core.agent.AgentError
import app.odin.core.notebook.PageMode
import app.odin.core.api.CampaignApi
import app.odin.ui.AppState
import app.odin.ui.api
import app.odin.ui.kit.*
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** Un PDF, las páginas que interesan, y una lista de fichas para revisar antes de que entren a la campaña. */
@Composable
internal fun PdfImportDialog(state: AppState, c: Campaign) {
    val scope = rememberCoroutineScope()
    var path by remember { mutableStateOf<String?>(null) }
    var title by remember { mutableStateOf("") }
    var count by remember { mutableStateOf(0) }
    var range by remember { mutableStateOf("") }
    var drafts by remember { mutableStateOf<List<PdfImport.Draft>?>(null) }
    var selected by remember { mutableStateOf(0) }
    var note by remember { mutableStateOf<String?>(null) }
    var job by remember { mutableStateOf<Job?>(null) }
    val engine = state.platform.pdf()
    val close = { job?.cancel(); state.pdfImport = false }

    fun open(p: String, name: String) {
        job = scope.launch {
            runCatching { engine!!.pageCount(p) }.onSuccess { path = p; title = name; count = it; range = ""; drafts = null; note = null }.onFailure { note = "No se pudo abrir el PDF: ${it.message}" }
            job = null
        }
    }

    fun start(read: suspend (List<PdfImport.Page>) -> List<PdfImport.Draft>) {
        val wanted = PdfImport.pages(range, count) ?: run { note = "Escriban las páginas así: 3-5, 8. Este PDF tiene $count."; return }
        job = scope.launch {
            try {
                note = "Leyendo el PDF…"
                val pages = wanted.map { PdfImport.Page(it, engine!!.text(path!!, it - 1)) }
                if (pages.all { it.text.isBlank() }) { note = "Esas páginas no traen texto: han de ser imágenes escaneadas."; return@launch }
                val found = PdfImport.check(read(pages), state.campaign ?: c)
                note = if (found.isEmpty()) "No encontré fichas en esas páginas." else null
                if (found.isNotEmpty()) { drafts = found; selected = 0 }
            } catch (e: AgentError) { note = e.message } catch (e: IllegalArgumentException) { note = e.message } finally { job = null }
        }
    }

    YLargeOverlay(close) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            YText("SACAR FICHAS DE UN PDF", Modifier.weight(1f), style = Yg.type.title)
            YButton("Cerrar", close)
        }
        val list = drafts
        if (engine == null) YText("Solo se puede en la app de escritorio.")
        else if (list == null) Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            YText("Elijan un PDF y las páginas que quieren revisar. Nada entra a la campaña hasta que ustedes lo acepten.")
            ToolButtons {
                YButton("Abrir un PDF", { state.platform.pickOpenFile("PDF", listOf("pdf")) { p -> if (p != null) open(p, state.platform.displayName(p).substringBeforeLast('.')) } })
                val own = c.library.filter { it.kind == LibraryKind.PDF }
                if (own.isNotEmpty()) YPicker(null, "De la biblioteca…", own, { it.title }, { open(state.repo.absolutePath(c.id, it.location), it.title) }, Modifier.widthIn(max = 320.dp))
            }
            if (path != null) {
                YText("$title · $count páginas", style = Yg.type.heading)
                YTextField(range, { range = it }, Modifier.widthIn(max = 320.dp), label = "Páginas", placeholder = "Todas, o por ejemplo 3-5, 8")
                val source = title
                val agent = state.agent
                val ai = agent.missing() == null && agent.permission.access != AgentAccess.OFF
                ToolButtons {
                    YButton("Buscar criaturas", { start { PdfImport.creatures(it, source) } }, enabled = job == null)
                    YButton("Leer con IA", {
                        start { pages ->
                            val batches = PdfImport.batches(pages)
                            batches.flatMapIndexed { i, b -> note = "Leyendo con IA, parte ${i + 1} de ${batches.size}…"; PdfImport.read(agent.once(PdfImport.SYSTEM, PdfImport.prompt(b)), b, source) }
                        }
                    }, enabled = job == null && ai, kind = YButtonKind.FILLED)
                    YButton("Pasar el texto a la Libreta", {
                        start { pages ->
                            val body = pages.joinToString("\n\n") { "## Página ${it.page}\n\n${it.text.trim()}" }
                            state.api { now, t -> CampaignApi.createPage(now, source, "PDF", PageMode.FREE, body, t) }
                            state.notify("El texto quedó en la Libreta, carpeta PDF"); close(); emptyList()
                        }
                    }, enabled = job == null)
                    if (job != null) YButton("Detener", { job?.cancel(); note = "Detenido." })
                }
                YText("«Buscar criaturas» no usa internet: reconoce los bloques de estadísticas en español.", style = Yg.type.small, color = Yg.c.muted)
                YText(
                    if (ai) "«Leer con IA» manda el texto de esas páginas a ${agent.settings.provider?.name}." else "Para «Leer con IA»: " + (agent.missing() ?: "el agente está apagado en esta campaña."),
                    style = Yg.type.small, color = Yg.c.muted,
                )
                YText("Lo que salga de un libro es para su mesa: no lo compartan en paquetes si su licencia no lo permite.", style = Yg.type.small, color = Yg.c.muted)
            }
            note?.let { YText(it, color = if (job != null) Yg.c.muted else Yg.c.danger) }
        } else {
            fun set(i: Int, d: PdfImport.Draft) { drafts = list.toMutableList().also { it[i] = d } }
            val coming = list.count { it.chosen && it.entry.name.isNotBlank() && !(it.duplicateOf != null && it.onDuplicate == PdfImport.OnDuplicate.SKIP) }
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                LazyColumn(Modifier.weight(1f).fillMaxHeight(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    itemsIndexed(list, key = { _, d -> d.entry.id }) { i, d -> DraftRow(d, i == selected, { selected = i }) { set(i, it) } }
                }
                SourcePage(state, path!!, list[selected.coerceIn(list.indices)].page, Modifier.weight(0.8f).fillMaxHeight())
            }
            ToolButtons {
                YButton("Traer $coming", {
                    state.update { PdfImport.apply(it, list, nowMillis()) }
                    state.notify((if (coming == 1) "Se trajo 1 ficha" else "Se trajeron $coming fichas") + " de «$title». Se puede deshacer."); close()
                }, kind = YButtonKind.FILLED, enabled = coming > 0)
                YButton("Otras páginas", { drafts = null })
            }
        }
    }
}

@Composable
private fun DraftRow(d: PdfImport.Draft, selected: Boolean, onSelect: () -> Unit, onChange: (PdfImport.Draft) -> Unit) {
    fun entry(f: Entry.() -> Entry) = onChange(d.copy(entry = d.entry.f()))
    Column(
        Modifier.fillMaxWidth().border(if (selected) 2.dp else 1.dp, if (selected) Yg.c.accent else Yg.c.line, YShape).clickable(onClick = onSelect).padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.weight(1f)) { YCheckbox(d.chosen, { onChange(d.copy(chosen = it)) }, d.entry.name.ifBlank { "Sin nombre" }) }
            YText("Página ${d.page}", style = Yg.type.small, color = Yg.c.muted)
        }
        if (d.duplicateOf != null && d.chosen) YPicker("Ya tienen una ficha con ese nombre", d.onDuplicate.label, PdfImport.OnDuplicate.entries, { it.label }, { onChange(d.copy(onDuplicate = it)) })
        if (!selected) { if (d.entry.summary.isNotBlank()) YText(d.entry.summary, color = Yg.c.muted, maxLines = 2); return@Column }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            YTextField(d.entry.name, { entry { copy(name = it) } }, Modifier.weight(1f), label = "Nombre")
            YPicker("Tipo", d.entry.category.singular, Category.entries.filter { it != Category.PLAYER }, { it.singular }, { cat -> entry { withCategory(cat) } })
        }
        YTextField(d.entry.summary, { entry { copy(summary = it) } }, Modifier.fillMaxWidth(), label = "Resumen")
        YTextField(d.entry.body, { entry { copy(body = it) } }, Modifier.fillMaxWidth(), label = "Texto", singleLine = false)
        d.entry.stats?.let { s -> YText("CA ${s.armorClass} · ${s.hitPoints} PG · ${s.level.ifBlank { "sin desafío" }} · ${s.attacks.size} ${if (s.attacks.size == 1) "ataque" else "ataques"}", style = Yg.type.small, color = Yg.c.muted) }
    }
}

/** La página de donde salió, para comparar. */
@Composable
private fun SourcePage(state: AppState, path: String, page: Int, modifier: Modifier) {
    var image by remember(path, page) { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(path, page) { image = runCatching { state.platform.pdf()!!.render(path, page - 1, 1000) }.getOrNull() }
    Column(modifier.border(1.dp, Yg.c.line, YShape).padding(8.dp).verticalScroll(rememberScrollState())) {
        image?.let { Image(it, "Página $page del PDF", Modifier.fillMaxWidth(), contentScale = ContentScale.FillWidth) } ?: YText("Página $page", color = Yg.c.muted)
    }
}
