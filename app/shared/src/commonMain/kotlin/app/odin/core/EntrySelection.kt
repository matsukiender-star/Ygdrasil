package app.odin.core

/** Selecciona una ficha, alternando con Ctrl o extendiendo desde el ancla con Shift. */
fun selectEntryRange(orderedIds: List<String>, selectedIds: Set<String>, anchorId: String?, clickedId: String, ctrl: Boolean, shift: Boolean): Set<String> {
    if (clickedId !in orderedIds) return selectedIds
    if (shift) {
        val anchor = anchorId?.takeIf { it in orderedIds } ?: clickedId
        val a = orderedIds.indexOf(anchor)
        val b = orderedIds.indexOf(clickedId)
        val range = orderedIds.subList(minOf(a, b), maxOf(a, b) + 1).toSet()
        return if (ctrl) selectedIds + range else range
    }
    if (ctrl) return if (clickedId in selectedIds) selectedIds - clickedId else selectedIds + clickedId
    return setOf(clickedId)
}
