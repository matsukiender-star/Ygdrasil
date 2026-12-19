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
