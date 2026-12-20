@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package app.odin.ui.notebook

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.LibraryItem
import app.odin.core.LibraryKind
import app.odin.core.newId
import app.odin.core.api.ApiResult
import app.odin.core.api.CampaignApi
import app.odin.core.notebook.PdfClip
import app.odin.core.notebook.PdfEngine
import app.odin.core.notebook.PdfHit
import app.odin.core.notebook.PdfMarks
import app.odin.core.notebook.PdfMarksFile
import app.odin.core.notebook.PdfRect
import app.odin.ui.AppState
import app.odin.ui.api
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YButtonKind
import app.odin.ui.kit.YPicker
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.YTextField
import app.odin.ui.kit.Yg
import kotlinx.coroutines.launch

/** Cuántos píxeles de ancho se dibuja la página; el panel la ajusta al ancho disponible. */
private const val PAGE_PX = 760
private const val CLIP_PX = 900

/** Pestaña PDF del panel derecho: elegir un PDF de la Biblioteca, leerlo, buscar, marcar páginas y recortar. */
@Composable
internal fun PdfPanel(state: AppState, ns: NotebookState, c: Campaign) {
    val pdfs = c.library.filter { it.kind == LibraryKind.PDF }
    val colors = Yg.c
    val engine = state.platform.pdf()
    val item = pdfs.firstOrNull { it.id == ns.pdfItemId }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (pdfs.isEmpty()) {
            YText("No hay PDF en la Biblioteca. Agrégalos desde la pestaña Biblioteca.", color = colors.muted)
            return
        }
        YPicker("PDF", item?.title ?: "Elegir…", pdfs, { it.title }, { ns.pdfItemId = it.id; ns.pdfPage = 0 })
        if (item == null) return
        if (engine == null) {
            YText("Este dispositivo abre el PDF con la app del sistema.", color = colors.muted)
            YButton("Abrir PDF", { if (!state.platform.open(state.filePath(item.location))) state.notify("No se pudo abrir: ${item.title}") })
            return
        }
        PdfReader(state, ns, c, engine, item)
    }
}

@Composable
private fun PdfReader(state: AppState, ns: NotebookState, c: Campaign, engine: PdfEngine, item: LibraryItem) {
    val colors = Yg.c
    val scope = rememberCoroutineScope()
    val path = remember(item.location) { state.filePath(item.location) }
    val marksFile = "biblioteca/${item.id}.marcas.json"
    var marks by remember(item.id) { mutableStateOf(state.repo.readText(c.id, marksFile)?.let(PdfMarksFile::parse) ?: PdfMarks()) }
    fun saveMarks(m: PdfMarks) { marks = m; runCatching { state.repo.writeText(c.id, marksFile, PdfMarksFile.write(m)) }.onFailure { state.notify("No se pudieron guardar las marcas: ${it.message}") } }

    var count by remember(path) { mutableStateOf<Int?>(null) }
    var failed by remember(path) { mutableStateOf<String?>(null) }
    var image by remember(path) { mutableStateOf<ImageBitmap?>(null) }
    var goto by remember(path) { mutableStateOf("") }
    var query by remember(path) { mutableStateOf("") }
    var hits by remember(path) { mutableStateOf<List<PdfHit>?>(null) }
    var searching by remember(path) { mutableStateOf(false) }
    var drag by remember(path, ns.pdfPage) { mutableStateOf<Pair<Offset, Offset>?>(null) }
    var pending by remember(path, ns.pdfPage) { mutableStateOf<PdfRect?>(null) }
    var label by remember(path, ns.pdfPage) { mutableStateOf("") }
    var box by remember { mutableStateOf(IntSize.Zero) }
    var big by remember(path) { mutableStateOf(false) }

    LaunchedEffect(path) {
        runCatching { engine.pageCount(path) }.onSuccess { count = it; ns.pdfPage = ns.pdfPage.coerceIn(0, (it - 1).coerceAtLeast(0)) }
            .onFailure { failed = "No se pudo abrir el PDF: ${it.message}" }
    }
    LaunchedEffect(path, ns.pdfPage, count) {
        if (count == null) return@LaunchedEffect
        image = null
        runCatching { engine.render(path, ns.pdfPage, PAGE_PX) }.onSuccess { image = it }.onFailure { failed = "No se pudo dibujar la página: ${it.message}" }
    }

    failed?.let { YText(it, color = colors.danger) }
    val n = count ?: return run { if (failed == null) YText("Abriendo…", color = colors.muted) }
    val page = ns.pdfPage
    fun go(p: Int) { ns.pdfPage = p.coerceIn(0, n - 1) }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
        YButton("‹", { go(page - 1) }, enabled = page > 0)
        YText("Página ${page + 1} de $n", Modifier.weight(1f), style = Yg.type.label, maxLines = 1)
        YButton("›", { go(page + 1) }, enabled = page < n - 1)
    }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = androidx.compose.ui.Alignment.Bottom) {
        YTextField(goto, { goto = it.filter(Char::isDigit).take(5) }, Modifier.width(110.dp), placeholder = "Ir a…")
        YButton("Ir", { goto.toIntOrNull()?.let { go(it - 1) }; goto = "" }, enabled = goto.isNotEmpty())
        val marked = page in marks.pages
        YButton(if (marked) "Quitar marca" else "Marcar página", {
            saveMarks(marks.copy(pages = if (marked) marks.pages - page else (marks.pages + page).sorted()))
        })
    }
    if (marks.pages.isNotEmpty()) FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        YText("Marcadas:", style = Yg.type.small, color = colors.muted)
        marks.pages.forEach { p -> Box(Modifier.border(1.dp, colors.accent, YShape).clickable(role = Role.Button) { go(p) }.padding(horizontal = 8.dp, vertical = 2.dp)) { YText("${p + 1}", style = Yg.type.small) } }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = androidx.compose.ui.Alignment.Bottom) {
        YTextField(query, { query = it }, Modifier.weight(1f), placeholder = "Buscar en el PDF…")
        YButton(if (searching) "Buscando…" else "Buscar", {
            scope.launch { searching = true; hits = runCatching { engine.search(path, query) }.getOrDefault(emptyList()); searching = false }
        }, enabled = query.isNotBlank() && !searching)
    }
    hits?.let { list ->
        if (list.isEmpty()) YText("Sin resultados.", style = Yg.type.small, color = colors.muted)
        list.forEach { h ->
            Row(Modifier.fillMaxWidth().clickable(role = Role.Button) { go(h.page) }.padding(vertical = 2.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                YText("p. ${h.page + 1}", style = Yg.type.small, color = colors.accent)
                YText(h.snippet, Modifier.weight(1f), style = Yg.type.small, color = colors.muted, maxLines = 2)
            }
        }
    }

    val img = image
    if (img == null) YText("Dibujando la página…", color = colors.muted)
    else {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = androidx.compose.ui.Alignment.CenterVertically) {
            YButton("Ver en grande", { big = true }, kind = app.odin.ui.kit.YButtonKind.FILLED)
            YText("Clic para leer en grande · arrastra para recortar", Modifier.weight(1f), style = Yg.type.small, color = colors.muted)
        }
        Image(
            img, "Página ${page + 1}",
            Modifier.fillMaxWidth().aspectRatio(img.width.toFloat() / img.height).border(1.dp, colors.line)
                .onSizeChanged { box = it }
                .pointerInput(path, page, "tap") { detectTapGestures(onTap = { big = true }) }
                .pointerInput(path, page) {
                    detectDragGestures(
                        onDragStart = { drag = it to it },
                        onDrag = { ch, _ -> drag = drag?.copy(second = ch.position) },
                        onDragEnd = {
                            drag?.let { (a, b) ->
                                val w = box.width.toFloat().coerceAtLeast(1f); val h = box.height.toFloat().coerceAtLeast(1f)
                                val x0 = (minOf(a.x, b.x) / w).coerceIn(0f, 1f); val y0 = (minOf(a.y, b.y) / h).coerceIn(0f, 1f)
                                val x1 = (maxOf(a.x, b.x) / w).coerceIn(0f, 1f); val y1 = (maxOf(a.y, b.y) / h).coerceIn(0f, 1f)
                                if (x1 - x0 > 0.03f && y1 - y0 > 0.03f) pending = PdfRect(x0, y0, x1 - x0, y1 - y0)
                            }
                            drag = null
                        },
                        onDragCancel = { drag = null },
                    )
                }
                .drawWithContent {
                    drawContent()
                    val sel = drag?.let { (a, b) -> Offset(minOf(a.x, b.x), minOf(a.y, b.y)) to Offset(kotlin.math.abs(a.x - b.x), kotlin.math.abs(a.y - b.y)) }
                        ?: pending?.let { Offset(it.x * size.width, it.y * size.height) to Offset(it.w * size.width, it.h * size.height) }
                    sel?.let { (o, s) -> drawRect(colors.accent, o, androidx.compose.ui.geometry.Size(s.x, s.y), style = Stroke(2.dp.toPx())) }
                    marks.clips.filter { it.page == page }.forEach { k ->
                        drawRect(colors.accent.copy(alpha = 0.35f), Offset(k.rect.x * size.width, k.rect.y * size.height), androidx.compose.ui.geometry.Size(k.rect.w * size.width, k.rect.h * size.height))
                    }
                },
            contentScale = ContentScale.FillBounds,
        )
    }
    if (big) PdfBigView(engine, path, item.title, n, page, { go(it) }) { big = false }
    pending?.let { r ->
        Column(Modifier.fillMaxWidth().border(1.dp, colors.accent, YShape).padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            YTextField(label, { label = it }, label = "Etiqueta del recorte", placeholder = "Ej.: Mapa del nivel 1")
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                YButton("Guardar recorte", {
                    scope.launch {
                        runCatching {
                            val png = engine.crop(path, page, r, CLIP_PX)
                            val rel = state.repo.storeFile(c.id, "imagenes/recortes", "${item.title.take(30)}-p${page + 1}.png", png)
                            saveMarks(marks.copy(clips = marks.clips + PdfClip(newId("clip"), page, r, rel, label.trim())))
                        }.onFailure { state.notify("No se pudo guardar el recorte: ${it.message}") }
                        pending = null; label = ""
                    }
                }, kind = YButtonKind.FILLED)
                YButton("Cancelar", { pending = null })
            }
        }
    }
    if (marks.clips.isNotEmpty()) {
        YText("RECORTES", style = Yg.type.small, color = colors.muted)
        marks.clips.forEach { k -> ClipRow(state, ns, c, item, k, onGo = { go(k.page) }, onRemove = { saveMarks(marks.copy(clips = marks.clips - k)) }) }
    }
}

/** Markdown de un recorte en una página: caja `recorte` con la imagen y de dónde salió. */
internal fun clipBlock(item: LibraryItem, k: PdfClip): String =
    "> [!recorte] ${k.label.ifBlank { "Recorte" }}\n> ![](${k.image})\n> ${item.title}, página ${k.page + 1}"

@Composable
private fun ClipRow(state: AppState, ns: NotebookState, c: Campaign, item: LibraryItem, k: PdfClip, onGo: () -> Unit, onRemove: () -> Unit) {
    val colors = Yg.c
    Column(Modifier.fillMaxWidth().background(colors.bg, YShape).border(1.dp, colors.line, YShape).padding(8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        YText("${k.label.ifBlank { "Recorte" }} · p. ${k.page + 1}", style = Yg.type.label, maxLines = 1, modifier = Modifier.clickable(role = Role.Button) { onGo() })
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            YButton("Insertar en la página", {
                val p = ns.openPage
                if (p == null) state.notify("Abre una página de la Libreta primero.")
                else state.api { cc, now -> CampaignApi.updatePage(cc, p.copy(body = p.body.trimEnd() + "\n\n" + clipBlock(item, k) + "\n"), now) }
            })
            YPicker(null, "Enlazar a ficha", c.entries.filter { !it.archived }.sortedBy { it.name }, { it.name }, { e ->
                state.api { cc, now ->
                    val text = e.body.trimEnd() + (if (e.body.isBlank()) "" else "\n\n") + "![${k.label.ifBlank { "Recorte" }}](${k.image})\n${item.title}, página ${k.page + 1}"
                    val linked = cc.library.map { if (it.id == item.id) it.copy(entryIds = (it.entryIds + e.id).distinct()) else it }
                    when (val r = CampaignApi.upsertEntry(cc.copy(library = linked), e.copy(body = text), now)) { is ApiResult.Ok -> r; else -> r }
                }
                state.notify("Recorte enlazado a ${e.name}")
            })
            YButton("Quitar", onRemove, kind = YButtonKind.DANGER)
        }
    }
}
