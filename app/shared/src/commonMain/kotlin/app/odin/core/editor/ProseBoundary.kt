package app.odin.core.editor

/**
 * Separa los saltos estructurales que rodean a un bloque especial (`Callout`, `Table`, `Image`, `CodeBlock`)
 * del texto editable de una pieza `Segment.Prose`, evitando:
 * 1. Espacios vacíos gigantes entre bloques.
 * 2. Que escribir antes o después de un bloque se pegue a `> [!` o `|` y lo desarme.
 * 3. Convertir saltos simples (`\n`) en dobles (`\n\n`) sin que el usuario lo pida.
 */
object ProseBoundary {
    fun leadingStripLength(raw: String, hasPrevSpecial: Boolean): Int {
        if (!hasPrevSpecial) return 0
        return when {
            raw.startsWith("\n\n") -> 2
            raw.startsWith("\n") -> 1
            else -> 0
        }
    }

    fun trailingStripLength(raw: String, hasNextSpecial: Boolean): Int {
        if (!hasNextSpecial) return 0
        return when {
            raw.endsWith("\n\n") -> 2
            raw.endsWith("\n") -> 1
            else -> 0
        }
    }

    fun strip(raw: String, hasPrevSpecial: Boolean, hasNextSpecial: Boolean): String {
        val lead = leadingStripLength(raw, hasPrevSpecial)
        val trail = trailingStripLength(raw, hasNextSpecial)
        if (lead + trail >= raw.length) return ""
        return raw.substring(lead, raw.length - trail)
    }

    fun restore(edited: String, hasPrevSpecial: Boolean, hasNextSpecial: Boolean): String {
        if (edited.isEmpty()) {
            return if (hasPrevSpecial || hasNextSpecial) "\n\n" else ""
        }
        val prefix = if (hasPrevSpecial) "\n\n" else ""
        val suffix = if (hasNextSpecial) "\n\n" else ""
        return prefix + edited + suffix
    }

    /** Conserva la cantidad de saltos (`\n` vs `\n\n`) que tenía [originalRaw] en cada borde. */
    fun restorePreserving(
        originalRaw: String,
        edited: String,
        hasPrevSpecial: Boolean,
        hasNextSpecial: Boolean,
    ): String {
        if (edited.isEmpty()) return originalRaw.ifEmpty { if (hasPrevSpecial || hasNextSpecial) "\n\n" else "" }
        val lead = leadingStripLength(originalRaw, hasPrevSpecial)
        val trail = trailingStripLength(originalRaw, hasNextSpecial)
        val prefix = if (hasPrevSpecial) "\n".repeat(if (lead > 0) lead else 2) else ""
        val suffix = if (hasNextSpecial) "\n".repeat(if (trail > 0) trail else 2) else ""
        return prefix + edited + suffix
    }
}
