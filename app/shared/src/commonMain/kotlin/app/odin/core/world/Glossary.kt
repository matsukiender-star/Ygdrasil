package app.odin.core.world

import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.Entry

/** El glosario son fichas: un término es una Nota con la etiqueta «glosario», así que ya se puede mencionar, buscar y exportar. */
object Glossary {
    const val TAG = "glosario"

    fun isTerm(e: Entry) = e.category == Category.NOTE && e.tags.any { it.equals(TAG, ignoreCase = true) }

    /** En orden alfabético, por letra inicial sin acentos. Con [all] entran también las fichas que tienen resumen. */
    fun of(c: Campaign, query: String, all: Boolean): Map<Char, List<Entry>> = c.entries.asSequence()
        .filter { !it.archived && it.name.isNotBlank() && (isTerm(it) || all && it.summary.isNotBlank()) }
        .filter { query.isBlank() || plain(query) in plain("${it.name} ${it.nicknames} ${it.summary}") }
        .sortedBy { plain(it.name) }
        .groupBy { plain(it.name).first().uppercaseChar().takeIf { ch -> ch.isLetter() } ?: '#' }

    private fun plain(s: String): String = buildString { s.trim().lowercase().forEach { append("áéíóúüàèìòùâêîôû".indexOf(it).let { i -> if (i < 0) it else "aeiouuaeiouaeiou"[i] }) } }
}
