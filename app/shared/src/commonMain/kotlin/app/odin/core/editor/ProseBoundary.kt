package app.odin.core.editor

/**
 * Separa los `\n\n` estructurales que rodean a un bloque especial (`Callout`, `Table`, `Image`, `CodeBlock`)
 * del texto editable de una pieza `Segment.Prose`, evitando:
 * 1. Espacios vacíos gigantes entre bloques.
 * 2. Que escribir antes o después de un bloque se pegue a `> [!` o `|` y lo desarme.
 */
object ProseBoundary {
    fun strip(raw: String, hasPrevSpecial: Boolean, hasNextSpecial: Boolean): String {
        var s = raw
        if (hasPrevSpecial) {
            if (s.startsWith("\n\n")) s = s.drop(2)
            else if (s.startsWith("\n")) s = s.drop(1)
        }
        if (hasNextSpecial) {
            if (s.endsWith("\n\n")) s = s.dropLast(2)
            else if (s.endsWith("\n")) s = s.dropLast(1)
        }
        return s
    }

    fun restore(edited: String, hasPrevSpecial: Boolean, hasNextSpecial: Boolean): String {
        if (edited.isEmpty()) {
            return if (hasPrevSpecial && hasNextSpecial) "\n\n"
            else if (hasPrevSpecial || hasNextSpecial) "\n\n"
            else ""
        }
        val prefix = if (hasPrevSpecial) "\n\n" else ""
        val suffix = if (hasNextSpecial) "\n\n" else ""
        return prefix + edited + suffix
    }
}
