package app.odin.core.table

import app.odin.core.SeededRandom

/** Nombres nuevos que suenan como los de una lista: cadena de Markov por letras. */
object Markov {
    private const val ORDER = 2

    fun names(samples: List<String>, count: Int, r: SeededRandom): List<String> {
        val known = samples.map { it.trim().lowercase() }.filter { it.length > 2 }.distinct()
        if (known.size < 3) return emptyList()
        val next = mutableMapOf<String, MutableList<Char>>()
        for (n in known) {
            val t = "^".repeat(ORDER) + n + "$"
            for (i in ORDER until t.length) next.getOrPut(t.substring(i - ORDER, i)) { mutableListOf() } += t[i]
        }
        val long = known.maxOf { it.length } + 2
        val out = LinkedHashSet<String>()
        // Con pocas muestras casi todo sale repetido: se intenta muchas veces y se entrega lo que haya.
        repeat(count * 60) {
            if (out.size >= count) return@repeat
            val s = StringBuilder("^".repeat(ORDER))
            while (s.length <= long + ORDER) { val ch = r.pick(next.getValue(s.takeLast(ORDER).toString())); if (ch == '$') break; s.append(ch) }
            val name = s.drop(ORDER).toString()
            if (name.length in 3..long && name !in known) out += name.split(' ').joinToString(" ") { w -> w.replaceFirstChar { it.uppercase() } }
        }
        return out.toList()
    }
}
