package app.odin.ui.editor

import androidx.compose.foundation.gestures.BringIntoViewSpec

/** Marcas que el menú pone alrededor de la selección. */
internal val WRAP_MARKERS = mapOf(
    EditorMenuAction.BOLD to "**",
    EditorMenuAction.ITALIC to "*",
    EditorMenuAction.STRIKE to "~~",
    EditorMenuAction.CODE_INLINE to "`",
)

/** Prefijos de renglón: títulos, listas y cita. «Cuerpo» quita el que haya. */
internal val LINE_PREFIXES = mapOf(
    EditorMenuAction.H1 to "# ",
    EditorMenuAction.H2 to "## ",
    EditorMenuAction.H3 to "### ",
    EditorMenuAction.H4 to "#### ",
    EditorMenuAction.H5 to "##### ",
    EditorMenuAction.H6 to "###### ",
    EditorMenuAction.PARAGRAPH to "",
    EditorMenuAction.BULLET to "- ",
    EditorMenuAction.NUMBERED to "1. ",
    EditorMenuAction.TASK to "- [ ] ",
    EditorMenuAction.QUOTE to "> ",
)

/** Bloques que el menú inserta partiendo el párrafo donde está el cursor. */
internal val BLOCK_TEMPLATES = mapOf(
    EditorMenuAction.INSERT_TABLE to "| Columna | Columna |\n| --- | --- |\n|  |  |",
    EditorMenuAction.INSERT_READ to "> [!leer]\n> Texto.",
    EditorMenuAction.INSERT_CHECK to "> [!cd] 15 Percepción\n> Qué encuentran si lo logran.",
    EditorMenuAction.INSERT_SECRET to "> [!secreto]\n> Lo que solo sabe el DM.",
    EditorMenuAction.INSERT_ENCOUNTER to "> [!encuentro] Encuentro\n> 1 × criatura",
    EditorMenuAction.INSERT_QUESTION to "> [!pregunta]\n> ¿Qué quieres que pase aquí?",
    EditorMenuAction.INSERT_HR to "---",
    EditorMenuAction.INSERT_CODE to "```\n\n```",
)

/**
 * Solo acerca cosas chicas: el cursor, una celda, un bloque corto. Al enfocarse, un campo pide que se vea **entero**; con
 * un párrafo largo eso subía la página hasta su inicio al hacer clic en él (bug 19). El cursor pide aparte su propio
 * rectángulo, así que lo que se escribe sigue a la vista.
 */
internal object OnlyFitting : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float =
        if (size > containerSize / 3) 0f else super.calculateScrollDistance(offset, size, containerSize)
}

/** Texto sin las marcas de Markdown en línea (negritas, cursivas, tachado, código y menciones). */
internal fun plainText(md: String): String = md
    .replace(Regex("@\\[([^\\]]*)]\\([^)]*\\)"), "$1")
    .replace(Regex("\\*\\*|~~|`|(?<![\\w*])\\*(?!\\s)|(?<!\\s)\\*(?![\\w*])"), "")
