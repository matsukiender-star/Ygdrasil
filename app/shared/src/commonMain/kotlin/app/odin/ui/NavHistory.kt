package app.odin.ui

import app.odin.core.Category

/** Dónde está el DM: pestaña, lista, ficha u hoja abierta y página de la Libreta. */
data class NavSpot(
    val tab: Tab,
    val section: NavigationSection,
    val category: Category,
    val catalogAll: Boolean,
    val entryId: String?,
    val sheetId: String?,
    val pageId: String?,
)

/**
 * Atrás y Adelante, como en un navegador (Alt+←/→ y los botones laterales del ratón). No hay que avisarle en cada
 * botón que navega: App observa [spot] y llama a [onChange]; así cualquier forma de moverse queda en el historial.
 */
class NavHistory(private val app: AppState) {
    private val back = ArrayDeque<NavSpot>()
    private val forward = ArrayDeque<NavSpot>()
    private var current: NavSpot? = null

    fun spot() = NavSpot(
        app.tab, app.navigationSection, app.entriesCategory, app.catalogAll,
        app.openEntryId, app.fullPlayerSheetId, app.notebook.openPageId,
    )

    /** Al abrir otra campaña el historial empieza de cero. */
    fun reset() { back.clear(); forward.clear(); current = null }

    fun onChange(now: NavSpot) {
        val prev = current
        current = now
        if (prev == null || prev == now) return // la primera vez, o el eco de go()
        back.addLast(prev)
        if (back.size > MAX) back.removeFirst()
        forward.clear()
    }

    fun back(): Boolean = go(back, forward)
    fun forward(): Boolean = go(forward, back)

    private fun go(from: ArrayDeque<NavSpot>, to: ArrayDeque<NavSpot>): Boolean {
        val c = app.campaign ?: return false
        val now = spot()
        // Lo que ya no existe (ficha o página borrada) se salta.
        val target = generateSequence { from.removeLastOrNull() }.map { s ->
            s.copy(
                entryId = s.entryId?.takeIf { id -> c.entries.any { it.id == id } },
                sheetId = s.sheetId?.takeIf { id -> c.entries.any { it.id == id } },
                pageId = s.pageId?.takeIf { id -> c.pages.any { it.id == id } },
            )
        }.firstOrNull { it != now } ?: return false
        to.addLast(now)
        current = target
        app.navigationSection = target.section
        app.entriesCategory = target.category
        app.catalogAll = target.catalogAll
        app.tab = target.tab
        app.fullPlayerSheetId = target.sheetId
        app.openEntryId = target.entryId
        app.notebook.openPageId = target.pageId
        return true
    }

    private companion object { const val MAX = 50 }
}
