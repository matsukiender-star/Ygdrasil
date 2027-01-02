package app.odin.ui.notebook

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ChevronRight
import androidx.compose.material.icons.outlined.CreateNewFolder
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.ExpandMore
import androidx.compose.material.icons.outlined.MoreHoriz
import androidx.compose.material.icons.outlined.AutoStories
import androidx.compose.material.icons.outlined.NoteAdd
import androidx.compose.material.icons.outlined.Print
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.border
import kotlin.math.roundToInt
import androidx.compose.ui.unit.IntOffset
import androidx.compose.foundation.layout.offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.draw.drawBehind
import androidx.compose.material.icons.outlined.DragIndicator
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.notebook.Page
import app.odin.core.notebook.Stories
import app.odin.core.notebook.Template
import app.odin.ui.AppState
import app.odin.ui.ConfirmDeleteDialog
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YButtonKind
import app.odin.ui.kit.YDialog
import app.odin.ui.kit.YDivider
import app.odin.ui.kit.YIcon
import app.odin.ui.kit.YMenu
import app.odin.ui.kit.YMenuItem
import app.odin.ui.kit.YPicker
import app.odin.ui.kit.YText
import app.odin.ui.kit.YTextField
import app.odin.ui.kit.Yg
import app.odin.ui.kit.matchesQuery

private sealed interface TreeRow {
    data class Folder(val path: String, val depth: Int, val open: Boolean) : TreeRow
    data class PageRow(val page: Page, val depth: Int) : TreeRow
}

private fun Page.folder() = path.substringBeforeLast('/', "")

/** Índice de la Libreta: carpetas reales (de `Page.path`), buscador, "Página nueva" y "Carpeta nueva". */
@Composable
fun PageTree(state: AppState, ns: NotebookState, c: Campaign) {
    val colors = Yg.c
    var query by remember { mutableStateOf("") }
    var closed by remember { mutableStateOf(setOf<String>()) }
    var newPage by remember { mutableStateOf(false) }
    var newStory by remember { mutableStateOf(false) }
    var newFolder by remember { mutableStateOf(false) }
    var renaming by remember { mutableStateOf<Page?>(null) }
    var deleting by remember { mutableStateOf<Page?>(null) }
    val searching = query.isNotBlank()
    val pages = ns.pages
    val folders = ns.folders()

    val rows = buildList {
        if (searching) {
            pages.filter { matchesQuery(it.title, query) }.sortedBy { it.path }.forEach { add(TreeRow.PageRow(it, 0)) }
            return@buildList
        }
        fun emit(parent: String, depth: Int) {
            folders.filter { it.substringBeforeLast('/', "") == parent }.forEach { f ->
                val open = f !in closed
                add(TreeRow.Folder(f, depth, open))
                if (open) emit(f, depth + 1)
            }
            ns.sorted(pages.filter { it.folder() == parent }).forEach { add(TreeRow.PageRow(it, depth)) }
        }
        emit("", 0)
    }

    Column(Modifier.fillMaxSize().background(colors.surface)) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            YText("ÍNDICE DE PÁGINAS", style = Yg.type.heading, color = colors.muted)
            YTextField(query, { query = it }, placeholder = "Buscar páginas…")
        }
        YDivider()
        // Arrastre: la página se suelta sobre una carpeta (va al final) o sobre otra página (antes o después de ella).
        var dragId by remember { mutableStateOf<String?>(null) }
        var pointerY by remember { mutableStateOf(0f) }
        var grabDy by remember { mutableStateOf(0f) }
        var listTop by remember { mutableStateOf(0f) }
        val bounds = remember { mutableMapOf<String, Rect>() }
        fun key(r: TreeRow) = when (r) { is TreeRow.Folder -> "f:" + r.path; is TreeRow.PageRow -> "p:" + r.page.id }
        // Las filas de ahora: las funciones de abajo se guardan entre dibujos y con `rows` a secas veían la lista vieja
        // (una carpeta recién creada no existía para ellas y la página no entraba).
        val currentRows by rememberUpdatedState(rows)
        fun findTarget() = dragId?.let { currentRows.firstOrNull { r -> key(r) != "p:$it" && bounds[key(r)]?.let { b -> pointerY >= b.top && pointerY < b.bottom } == true } }
        fun isLower(t: TreeRow?) = t?.let { bounds[key(it)]?.let { b -> pointerY > b.center.y } } == true
        val target = findTarget()
        val lowerHalf = isLower(target)
        fun drop() {
            val id = dragId ?: return
            val t = findTarget()
            val lowerHalf = isLower(t)
            dragId = null
            when (t) {
                is TreeRow.Folder -> { closed = closed - t.path; ns.dropPage(id, t.path, null) }
                is TreeRow.PageRow -> {
                    val folder = t.page.folder()
                    val siblings = ns.sorted(ns.pages.filter { it.folder() == folder && it.id != id })
                    val before = if (lowerHalf) siblings.getOrNull(siblings.indexOfFirst { it.id == t.page.id } + 1)?.id else t.page.id
                    ns.dropPage(id, folder, before)
                }
                null -> if (pointerY > (bounds.values.maxOfOrNull { it.bottom } ?: Float.MAX_VALUE)) ns.dropPage(id, "", null)
            }
        }
        // La fila arrastrada se queda quieta (atenuada) y una copia flotante sigue al ratón por encima de las demás.
        // Antes la fila misma se movía: la agarradera medía el arrastre desde algo que se movía con ella, la
        // posición se perdía y al soltar sobre una carpeta la página no entraba.
        Box(Modifier.weight(1f).fillMaxWidth().onGloballyPositioned { listTop = it.boundsInRoot().top }) {
        Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(vertical = 6.dp)) {
            rows.forEach { r ->
                val k = key(r)
                val isTarget = target != null && key(target) == k
                val dragging = r is TreeRow.PageRow && r.page.id == dragId
                val rowMod = Modifier.onGloballyPositioned { bounds[k] = it.boundsInRoot() }
                    .graphicsLayer { if (dragging) alpha = 0.35f }
                    .drawBehind {
                        if (!isTarget) return@drawBehind
                        if (r is TreeRow.Folder) drawRect(colors.accent.copy(alpha = 0.25f))
                        else drawRect(colors.accent, topLeft = Offset(0f, if (lowerHalf) size.height - 2.dp.toPx() else 0f), size = Size(size.width, 2.dp.toPx()))
                    }
                when (r) {
                    is TreeRow.Folder -> Row(
                        rowMod.fillMaxWidth().clickable(role = Role.Button) { closed = if (r.open) closed + r.path else closed - r.path }
                            .padding(start = (10 + r.depth * 14).dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        YIcon(if (r.open) Icons.Outlined.ExpandMore else Icons.Outlined.ChevronRight, null, tint = colors.muted, size = 18.dp)
                        YText(r.path.substringAfterLast('/'), Modifier.weight(1f), style = Yg.type.label, maxLines = 1)
                        if (r.open) {
                            val words = remember(pages, r.path) { pages.filter { it.path.startsWith(r.path + "/") }.sumOf { Stories.words(it.body) } }
                            if (words > 0) YText("$words pal.", style = Yg.type.small, color = colors.muted)
                        }
                        Box(
                            Modifier.size(28.dp).clickable(role = Role.Button) { state.exportDraft = app.odin.ui.tools.ExportWhat.Folder(r.path) }.semantics { contentDescription = "Exportar la carpeta ${r.path.substringAfterLast('/')}" },
                            contentAlignment = Alignment.Center,
                        ) { YIcon(Icons.Outlined.Print, null, tint = colors.muted, size = 16.dp) }
                    }
                    is TreeRow.PageRow -> PageRowView(
                        ns, r, ns.openPageId == r.page.id, rowMod, searching,
                        onDragStart = { y -> dragId = r.page.id; pointerY = y; grabDy = y - (bounds[k]?.top ?: y) },
                        onDrag = { y -> pointerY = y }, onDragEnd = ::drop, onDragCancel = { dragId = null },
                        onRename = { renaming = r.page }, onDelete = { deleting = r.page },
                    )
                }
            }
            if (rows.isEmpty()) YText(if (searching) "Sin resultados" else "Aún no hay páginas", Modifier.padding(12.dp), color = colors.muted)
        }
        pages.firstOrNull { it.id == dragId }?.let { p ->
            Row(
                Modifier.offset { IntOffset(0, (pointerY - grabDy - listTop).roundToInt()) }.fillMaxWidth()
                    .background(colors.surface).border(1.dp, colors.accent).heightIn(min = 32.dp).padding(start = 34.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) { YText(p.title, maxLines = 1) }
        }
        }
        YDivider()
        Row(Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            YButton("Página", { newPage = true }, Modifier.weight(1f), icon = Icons.Outlined.NoteAdd)
            YButton("Carpeta", { newFolder = true }, Modifier.weight(1f), icon = Icons.Outlined.CreateNewFolder)
        }
        YButton("Historia larga", { newStory = true }, Modifier.fillMaxWidth().padding(start = 10.dp, end = 10.dp, bottom = 10.dp), icon = Icons.Outlined.AutoStories)
    }

    if (newPage) NewPageDialog(ns, folders) { newPage = false }
    if (newStory) NewStoryDialog(state, ns) { newStory = false }
    if (newFolder) NameDialog("Carpeta nueva", "Nombre de la carpeta", "", "Crear", { newFolder = false }) { ns.addFolder(it) }
    renaming?.let { p -> NameDialog("Renombrar página", "Título", p.title, "Guardar", { renaming = null }) { ns.renamePage(p.id, it) } }
    deleting?.let { p ->
        ConfirmDeleteDialog(state, "Eliminar página", "la página \"${p.title}\"", { ns.deletePage(p.id) }, { deleting = null })
    }
}

@Composable
private fun PageRowView(
    ns: NotebookState, r: TreeRow.PageRow, selected: Boolean, modifier: Modifier, searching: Boolean,
    /** Las dos reciben la altura del puntero en la ventana. */
    onDragStart: (Float) -> Unit, onDrag: (Float) -> Unit, onDragEnd: () -> Unit, onDragCancel: () -> Unit,
    onRename: () -> Unit, onDelete: () -> Unit,
) {
    val colors = Yg.c
    var menu by remember { mutableStateOf(false) }
    val p = r.page
    val start by rememberUpdatedState(onDragStart)
    val move by rememberUpdatedState(onDrag)
    val end by rememberUpdatedState(onDragEnd)
    val cancel by rememberUpdatedState(onDragCancel)
    var handleTop by remember { mutableStateOf(0f) }
    Row(
        modifier.fillMaxWidth().background(if (selected) colors.line else colors.surface).clickable(role = Role.Button) { ns.open(p.id) }
            .padding(start = (10 + r.depth * 14).dp, end = 6.dp).heightIn(min = 32.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        // Asa para arrastrar, como la de los bloques. En la búsqueda no hay orden que cambiar.
        Box(
            Modifier.size(18.dp).let { m ->
                // Posición absoluta del puntero, no la suma de los movimientos: esa suma perdía lo que se mueve antes de que
                // empiece el arrastre (unos 17 px) y al soltar justo sobre una carpeta la página caía fuera.
                if (searching) m else m.onGloballyPositioned { handleTop = it.boundsInRoot().top }.pointerInput(p.id) {
                    detectDragGestures(
                        onDragStart = { start(handleTop + it.y) }, onDragEnd = { end() }, onDragCancel = { cancel() },
                    ) { change, _ -> change.consume(); move(handleTop + change.position.y) }
                }
            },
            contentAlignment = Alignment.Center,
        ) { if (!searching) YIcon(Icons.Outlined.DragIndicator, "Arrastrar para mover la página", tint = colors.muted, size = 16.dp) }
        if (p.sessionId != null) Box(Modifier.size(8.dp).background(colors.accent, CircleShape).semantics { contentDescription = "Página de sesión" })
        YText(p.title, Modifier.weight(1f), maxLines = 1)
        Box {
            Box(
                Modifier.size(28.dp).clickable(role = Role.Button) { menu = true }.semantics { contentDescription = "Opciones de ${p.title}" },
                contentAlignment = Alignment.Center,
            ) { YIcon(Icons.Outlined.MoreHoriz, null, tint = colors.muted, size = 18.dp) }
            YMenu(menu, { menu = false }) {
                YMenuItem("Renombrar", { menu = false; onRename() }, Icons.Outlined.Edit)
                YMenuItem("Eliminar", { menu = false; onDelete() }, Icons.Outlined.Delete)
            }
        }
    }
}

@Composable
private fun NewPageDialog(ns: NotebookState, folders: List<String>, onDismiss: () -> Unit) {
    var title by remember { mutableStateOf("") }
    var folder by remember { mutableStateOf("") }
    val templates = remember { ns.templates() }
    var template by remember { mutableStateOf<Template?>(null) }
    val noFolder = "(sin carpeta)"
    YDialog("Página nueva", onDismiss, actions = {
        YButton("Cancelar", onDismiss)
        YButton("Crear", { onDismiss(); ns.newPage(title, folder, template) }, kind = YButtonKind.FILLED)
    }) {
        YTextField(title, { title = it }, label = "Título", placeholder = template?.title ?: "Página nueva")
        YPicker("Plantilla", template?.title ?: "Página vacía", listOf<Template?>(null) + templates, { it?.title ?: "Página vacía" }, { template = it })
        YPicker("Carpeta", folder.ifEmpty { noFolder }, listOf("") + folders, { it.ifEmpty { noFolder } }, { folder = it })
    }
}

@Composable
private fun NameDialog(title: String, label: String, initial: String, ok: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var text by remember { mutableStateOf(initial) }
    YDialog(title, onDismiss, actions = {
        YButton("Cancelar", onDismiss)
        YButton(ok, { onDismiss(); onConfirm(text) }, enabled = text.isNotBlank(), kind = YButtonKind.FILLED)
    }) { YTextField(text, { text = it }, label = label) }
}
