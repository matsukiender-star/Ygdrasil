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
import androidx.compose.material.icons.outlined.NoteAdd
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.notebook.Page
import app.odin.core.notebook.Template
import app.odin.core.notebook.Templates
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
            pages.filter { it.folder() == parent }.sortedBy { it.title.lowercase() }.forEach { add(TreeRow.PageRow(it, depth)) }
        }
        emit("", 0)
    }

    Column(Modifier.fillMaxSize().background(colors.surface)) {
        Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            YText("ÍNDICE DE PÁGINAS", style = Yg.type.heading, color = colors.muted)
            YTextField(query, { query = it }, placeholder = "Buscar páginas…")
        }
        YDivider()
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(vertical = 6.dp)) {
            rows.forEach { r ->
                when (r) {
                    is TreeRow.Folder -> Row(
                        Modifier.fillMaxWidth().clickable(role = Role.Button) { closed = if (r.open) closed + r.path else closed - r.path }
                            .padding(start = (10 + r.depth * 14).dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        YIcon(if (r.open) Icons.Outlined.ExpandMore else Icons.Outlined.ChevronRight, null, tint = colors.muted, size = 18.dp)
                        YText(r.path.substringAfterLast('/'), style = Yg.type.label, maxLines = 1)
                    }
                    is TreeRow.PageRow -> PageRowView(ns, r, ns.openPageId == r.page.id, onRename = { renaming = r.page }, onDelete = { deleting = r.page })
                }
            }
            if (rows.isEmpty()) YText(if (searching) "Sin resultados" else "Aún no hay páginas", Modifier.padding(12.dp), color = colors.muted)
        }
        YDivider()
        Row(Modifier.fillMaxWidth().padding(10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            YButton("Página", { newPage = true }, Modifier.weight(1f), icon = Icons.Outlined.NoteAdd)
            YButton("Carpeta", { newFolder = true }, Modifier.weight(1f), icon = Icons.Outlined.CreateNewFolder)
        }
    }

    if (newPage) NewPageDialog(ns, folders) { newPage = false }
    if (newFolder) NameDialog("Carpeta nueva", "Nombre de la carpeta", "", "Crear", { newFolder = false }) { ns.addFolder(it) }
    renaming?.let { p -> NameDialog("Renombrar página", "Título", p.title, "Guardar", { renaming = null }) { ns.renamePage(p.id, it) } }
    deleting?.let { p ->
        ConfirmDeleteDialog(state, "Eliminar página", "la página \"${p.title}\"", { ns.deletePage(p.id) }, { deleting = null })
    }
}

@Composable
private fun PageRowView(ns: NotebookState, r: TreeRow.PageRow, selected: Boolean, onRename: () -> Unit, onDelete: () -> Unit) {
    val colors = Yg.c
    var menu by remember { mutableStateOf(false) }
    val p = r.page
    Row(
        Modifier.fillMaxWidth().background(if (selected) colors.line else colors.surface).clickable(role = Role.Button) { ns.open(p.id) }
            .padding(start = (10 + r.depth * 14 + 24).dp, end = 6.dp).heightIn(min = 32.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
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
    // ponytail: solo las de la app; las de `plantillas/` de la campaña entran cuando el repo exponga sus archivos.
    val templates = Templates.builtIn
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
