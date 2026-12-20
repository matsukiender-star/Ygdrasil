package app.odin.core.editor

/**
 * Un reemplazo puntual sobre el Markdown: sustituye `[from, to)` por [insert].
 * Modelo inspirado en CodeMirror 6 (`@codemirror/state`, MIT).
 */
data class TextChange(
    val from: Int,
    val to: Int,
    val insert: String,
) {
    init {
        require(from >= 0 && to >= from) { "Rango inválido en TextChange: [$from, $to)" }
    }

    val oldLength: Int get() = to - from
    val newLength: Int get() = insert.length
    val delta: Int get() = newLength - oldLength
}

/**
 * Conjunto ordenado de cambios no solapados sobre un documento de longitud [oldLength].
 */
data class ChangeSet(
    val changes: List<TextChange>,
    val oldLength: Int,
) {
    val isEmpty: Boolean get() = changes.all { it.oldLength == 0 && it.newLength == 0 }
    val newLength: Int get() = oldLength + changes.sumOf { it.delta }

    /** Aplica los cambios a [doc]. */
    fun apply(doc: String): String {
        if (changes.isEmpty()) return doc
        val out = StringBuilder(newLength.coerceAtLeast(0))
        var cursor = 0
        for (ch in changes) {
            val from = ch.from.coerceIn(cursor, doc.length)
            val to = ch.to.coerceIn(from, doc.length)
            out.append(doc, cursor, from)
            out.append(ch.insert)
            cursor = to
        }
        out.append(doc, cursor, doc.length)
        return out.toString()
    }

    /**
     * Traduce una posición [pos] del documento anterior al documento nuevo.
     * [assoc]: `< 0` se queda antes de una inserción en ese punto; `>= 0` avanza después.
     */
    fun mapPos(pos: Int, assoc: Int = 1): Int {
        var shift = 0
        for (ch in changes) {
            if (ch.to < pos || (ch.to == pos && ch.from < pos)) {
                shift += ch.delta
            } else if (ch.from == pos && ch.to == pos) {
                if (assoc >= 0) shift += ch.delta
            } else if (ch.from <= pos && pos <= ch.to) {
                return if (assoc < 0) ch.from + shift else ch.from + shift + ch.newLength
            } else {
                break
            }
        }
        return (pos + shift).coerceIn(0, newLength.coerceAtLeast(0))
    }

    /** Genera el [ChangeSet] inverso para deshacer respecto a [originalDoc]. */
    fun invert(originalDoc: String): ChangeSet {
        var shift = 0
        val inv = ArrayList<TextChange>(changes.size)
        for (ch in changes) {
            val from = ch.from + shift
            val to = from + ch.newLength
            val oldFrom = ch.from.coerceIn(0, originalDoc.length)
            val oldTo = ch.to.coerceIn(oldFrom, originalDoc.length)
            val oldText = originalDoc.substring(oldFrom, oldTo)
            inv += TextChange(from, to, oldText)
            shift += ch.delta
        }
        return ChangeSet(inv, newLength)
    }

    /** Compone este [ChangeSet] seguido de [other] aplicándolo a [baseDoc]. */
    fun compose(other: ChangeSet, baseDoc: String): ChangeSet {
        val after = other.apply(apply(baseDoc))
        return diff(baseDoc, after)
    }

    companion object {
        fun empty(length: Int): ChangeSet = ChangeSet(emptyList(), length)

        fun single(oldLength: Int, from: Int, to: Int, insert: String): ChangeSet =
            ChangeSet(listOf(TextChange(from, to, insert)), oldLength)

        /** Calcula el cambio mínimo por prefijo/sufijo común entre [old] y [new]. */
        fun diff(old: String, new: String): ChangeSet {
            if (old == new) return empty(old.length)
            var prefix = 0
            val minLen = minOf(old.length, new.length)
            while (prefix < minLen && old[prefix] == new[prefix]) prefix++
            var suffix = 0
            while (suffix < minLen - prefix && old[old.length - 1 - suffix] == new[new.length - 1 - suffix]) suffix++
            val oldEnd = old.length - suffix
            val newEnd = new.length - suffix
            return single(old.length, prefix, oldEnd, new.substring(prefix, newEnd))
        }
    }
}

/** Selección con ancla y cabeza (puede ir invertida si se selecciona hacia atrás). */
data class EditorSelection(val anchor: Int, val head: Int = anchor) {
    val start: Int get() = minOf(anchor, head)
    val end: Int get() = maxOf(anchor, head)
    val isEmpty: Boolean get() = anchor == head

    fun map(changes: ChangeSet, assoc: Int = 1): EditorSelection =
        EditorSelection(changes.mapPos(anchor, assoc), changes.mapPos(head, assoc))
}

/** Transacción atómica del editor. */
data class Transaction(
    val changes: ChangeSet,
    val selection: EditorSelection? = null,
    val userEvent: String? = null,
    val timestampMs: Long = 0L,
)
