package app.odin.core.notebook

import app.odin.core.Campaign
import app.odin.core.Entry

/**
 * v5 → v6: las menciones `@Nombre` y `@[Nombre]` de las fichas pasan a `@[Nombre](id)` cuando el nombre es de
 * una sola ficha. Si hay dos con el mismo nombre, el texto no cambia y se avisa.
 */
fun Campaign.upgradedToV6(): Pair<Campaign, List<String>> {
    if (version >= 6) return this to emptyList()
    val warnings = mutableListOf<String>()
    val byName = entries.filter { it.name.isNotBlank() }.groupBy { it.name.lowercase() }
    val longestFirst = byName.keys.sortedByDescending { it.length }

    fun fix(owner: Entry, text: String): String {
        if ('@' !in text) return text
        val sb = StringBuilder()
        var i = 0
        while (i < text.length) {
            if (text[i] != '@' || (i > 0 && text[i - 1].isLetterOrDigit())) { sb.append(text[i]); i++; continue }
            val bracket = if (text.startsWith("[", i + 1)) Regex("""\[([^\]]{1,80})](?!\()""").matchAt(text, i + 1) else null
            val name: String?
            val end: Int
            if (bracket != null) { name = bracket.groupValues[1].trim().lowercase(); end = bracket.range.last + 1 }
            else if (text.startsWith("[", i + 1)) { name = null; end = i + 1 }
            else {
                val rest = text.substring(i + 1).lowercase()
                name = longestFirst.firstOrNull { rest.startsWith(it) && !(it.length < rest.length && rest[it.length].isLetterOrDigit()) }
                end = i + 1 + (name?.length ?: 0)
            }
            val hits = name?.let { byName[it] }
            when {
                hits?.size == 1 -> sb.append("@[").append(hits[0].name).append("](").append(hits[0].id).append(")")
                hits != null -> {
                    warnings += "\"${owner.name}\" menciona a \"${hits[0].name}\", que es el nombre de ${hits.size} fichas; no se cambió."
                    sb.append(text, i, end)
                }
                else -> sb.append(text, i, end)
            }
            i = maxOf(end, i + 1)
        }
        return sb.toString()
    }

    val fixed = entries.map { e -> e.copy(body = fix(e, e.body), summary = fix(e, e.summary)) }
    return copy(entries = fixed, version = 6) to warnings
}
