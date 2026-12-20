package app.odin.ui.notebook

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.odin.core.Campaign
import app.odin.core.Entry
import app.odin.core.Mentions
import app.odin.core.notebook.Page
import app.odin.core.notebook.PageMode
import app.odin.core.notebook.Template
import app.odin.core.notebook.Templates
import app.odin.core.api.ApiResult
import app.odin.core.api.CampaignApi
import app.odin.ui.AppState
import app.odin.ui.api
import kotlin.random.Random

enum class InspectTab(val label: String) { ENTRY("Ficha"), PDF("PDF"), NOTE("Nota"), DICE("Dados") }

enum class PageView { EDIT, BOOK }

/** Texto seleccionado en el editor: posición en el cuerpo de la página y el texto (para comprobar que no cambió). */
data class TextSel(val start: Int, val end: Int, val text: String)

/** Estado de la pantalla Libreta: qué página y qué ficha están abiertas, y las operaciones sobre páginas (todas por [CampaignApi]). */
class NotebookState(private val app: AppState) {
    var openPageId by mutableStateOf<String?>(null)
    var inspect by mutableStateOf(InspectTab.ENTRY)
    var inspectEntryId by mutableStateOf<String?>(null)
    /** Forma de ver cada página; no se guarda. */
    var view by mutableStateOf<Map<String, PageView>>(emptyMap())
    var mesa by mutableStateOf(false)
    var leftOpen by mutableStateOf(true)
    var rightOpen by mutableStateOf(true)
    /** Carpetas sin páginas: las carpetas reales salen de `Page.path`, así que estas viven solo mientras la app está abierta. */
    var emptyFolders by mutableStateOf<Set<String>>(emptySet())

    /** El diálogo "Versiones anteriores" de la página abierta. */
    var historyOpen by mutableStateOf(false)
    /** Biblioteca: el PDF abierto en el panel y su página (empieza en 0). */
    var pdfItemId by mutableStateOf<String?>(null)
    var pdfPage by mutableStateOf(0)
    /** La última selección de texto de la página abierta; la ponen los editores. */
    var selection by mutableStateOf<TextSel?>(null)
    /** El editor pidió "Pasar a ficha nueva" con la [selection] actual; lo atiende la barra de la página. */
    var cutRequested by mutableStateOf(false)
    /** Negritas y cursivas por el registro de atajos; lo pone el editor abierto. */
    var formatHandler: ((app.odin.ui.ShortcutAction) -> Boolean)? = null
    fun format(a: app.odin.ui.ShortcutAction) = formatHandler?.invoke(a) ?: false

    /** Plantillas de fábrica y las propias de la campaña (`plantillas/<nombre>.md`). */
    fun templates(): List<Template> {
        val c = app.campaign ?: return Templates.builtIn
        val own = runCatching { app.repo.campaignTemplates(c.id) }.getOrDefault(emptyMap())
        return Templates.builtIn + Templates.fromCampaign(own.mapKeys { "plantillas/${it.key}.md" })
    }

    /** Abre un PDF de la Biblioteca en el panel derecho de la Libreta. */
    fun openPdf(itemId: String, page: Int = 0) {
        pdfItemId = itemId; pdfPage = page; inspect = InspectTab.PDF; rightOpen = true
    }

    /** Posición inicial del cursor en el editor Libre (la usan las capturas). */
    var freeCursor: Int? = null
    /** Lo pone el editor de bloques mientras hay un bloque en edición; Alt+↑/↓ lo llaman. */
    var moveBlockHandler: ((Int) -> Boolean)? = null
    fun moveBlock(delta: Int): Boolean = moveBlockHandler?.invoke(delta) ?: false

    val pages: List<Page> get() = app.campaign?.pages.orEmpty()
    val openPage: Page? get() = pages.firstOrNull { it.id == openPageId }

    fun open(pageId: String) { openPageId = pageId }

    fun openEntry(id: String) {
        inspectEntryId = id
        inspect = InspectTab.ENTRY
        rightOpen = true
    }

    /** Un `@` apunta a una ficha (se abre a la derecha) o a una página (se abre al centro). */
    fun openMention(id: String) { if (pages.any { it.id == id }) open(id) else openEntry(id) }

    /** Esc: cierra la ficha de la derecha. False si no había nada. */
    fun closeInspect(): Boolean = (inspectEntryId != null).also { inspectEntryId = null }

    /** Fichas a las que apunta el texto con `@` (sin repetir), en orden. */
    fun mentioned(c: Campaign, body: String): List<Entry> =
        Mentions.resolve(body, c).mapNotNull { m -> c.entries.firstOrNull { it.id == m.id } }.distinctBy { it.id }

    /** Carpetas (con sus padres) de las páginas y las vacías, en orden. */
    fun folders(): List<String> =
        (pages.map { it.path.substringBeforeLast('/', "") } + emptyFolders).filter { it.isNotEmpty() }
            .flatMap { f -> f.split('/').runningReduce { acc, s -> "$acc/$s" } }.distinct().sorted()

    fun addFolder(name: String, parent: String = "") {
        val n = name.trim().trim('/')
        if (n.isNotEmpty()) emptyFolders = emptyFolders + (if (parent.isEmpty()) n else "$parent/$n")
    }

    /** Crea una página (vacía o desde [template]) y la abre. Devuelve su id. */
    fun newPage(title: String, folder: String, template: Template?): String? {
        var id: String? = null
        val f = folder.trim().trim('/')
        app.api { c, now ->
            val name = unique(c, f, title.trim().ifBlank { template?.title ?: "Página nueva" }, null)
            val body = template?.let { Templates.fill(it, c, Random(now), now) }.orEmpty()
            val mode = if (template?.forSession == true) PageMode.BLOCKS else PageMode.FREE
            CampaignApi.createPage(c, name, f, mode, body, now).also { r -> if (r is ApiResult.Ok) id = r.changes.first().id }
        }
        id?.let { open(it) }
        return id
    }

    fun renamePage(id: String, title: String) = app.api { c, now ->
        val p = c.pages.firstOrNull { it.id == id }
        CampaignApi.renamePage(c, id, if (p == null) title else unique(c, p.path.substringBeforeLast('/', ""), title.trim(), id), now)
    }

    /** Orden del índice dentro de una carpeta: primero las que tienen lugar, luego por título. */
    fun sorted(list: List<Page>) = list.sortedWith(compareBy<Page>({ it.order ?: Int.MAX_VALUE }, { it.title.lowercase() }))

    /** Suelta la página [id] en [folder], antes de [beforeId] (o al final si es null). */
    fun dropPage(id: String, folder: String, beforeId: String?) = app.api { c, now ->
        val p = c.pages.firstOrNull { it.id == id } ?: return@api CampaignApi.placePage(c, id, "", emptyList(), now)
        val path = if (p.path.substringBeforeLast('/', "") == folder) p.path
            else (if (folder.isEmpty()) "" else "$folder/") + unique(c, folder, p.title, id) + ".md"
        val siblings = sorted(c.pages.filter { it.id != id && it.path.substringBeforeLast('/', "") == folder }).map { it.id }.toMutableList()
        val at = beforeId?.let { siblings.indexOf(it) }?.takeIf { it >= 0 } ?: siblings.size
        siblings.add(at, id)
        CampaignApi.placePage(c, id, path, siblings, now)
    }

    fun deletePage(id: String) {
        app.api { c, now -> CampaignApi.deletePage(c, id, now) }
        if (openPageId == id) openPageId = null
    }

    fun setView(id: String, v: PageView) { view = view + (id to v) }

    /** Bloques o Libre: se guarda en la página. */
    fun setMode(id: String, mode: PageMode) = app.api("page:$id:mode") { c, now ->
        val p = c.pages.first { it.id == id }
        CampaignApi.updatePage(c, p.copy(mode = mode), now)
    }

    /** Guarda título y texto de la página en un solo paso de deshacer (seguidos, cuentan como uno). */
    fun save(id: String, title: String, body: String) {
        val p = pages.firstOrNull { it.id == id } ?: return
        val t = title.trim().ifBlank { p.title }
        if (t == p.title && body == p.body) return
        app.api("page:$id") { c, now ->
            val renamed = if (t == p.title) ApiResult.Ok(c, emptyList())
            else CampaignApi.renamePage(c, id, unique(c, p.path.substringBeforeLast('/', ""), t, id), now)
            if (renamed !is ApiResult.Ok) return@api renamed
            val cur = renamed.campaign.pages.first { it.id == id }
            when (val r = CampaignApi.updatePage(renamed.campaign, cur.copy(body = body), now)) {
                is ApiResult.Ok -> ApiResult.Ok(r.campaign, renamed.changes + r.changes)
                else -> r
            }
        }
    }

    /** Título que no choca con otra página de la misma carpeta (dos `.md` iguales se pisarían en disco). */
    private fun unique(c: Campaign, folder: String, title: String, exceptId: String?): String {
        val taken = c.pages.filter { it.id != exceptId }.map { it.path.lowercase() }.toSet()
        fun path(t: String) = (if (folder.isEmpty()) "" else "$folder/") + "$t.md"
        if (path(title).lowercase() !in taken) return title
        return generateSequence(2) { it + 1 }.map { "$title $it" }.first { path(it).lowercase() !in taken }
    }
}
