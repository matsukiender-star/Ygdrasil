package app.odin.core.table

import app.odin.core.Dice
import app.odin.core.DiceFormula
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlin.random.Random

/** Un renglón de una tabla al azar. [weight] son cuántos números del dado le tocan. */
@Serializable
data class TableRow(val text: String, val weight: Int = 1)

/**
 * Una tabla al azar de la campaña. El texto de un renglón puede traer `{2d6}` (se tira) y `[Otra tabla]` (se tira esa tabla).
 * [fuente], [licencia] y [autor] acompañan a las que trae la app o llegan en un paquete.
 */
@Serializable
data class RandomTable(
    val id: String,
    val name: String,
    val rows: List<TableRow> = emptyList(),
    val fuente: String = "",
    val licencia: String = "",
    val autor: String = "",
) {
    /** Caras del dado con que se tira. */
    val faces: Int get() = rows.sumOf { it.weight.coerceAtLeast(1) }
}

/** Lo que salió: [number] es la tirada y [text] el renglón con sus dados y tablas ya resueltos. */
data class TableResult(val table: String, val number: Int, val faces: Int, val text: String)

object RandomTables {
    private val dice = Regex("""\{([^{}]+)\}""")
    private val other = Regex("""\[([^\[\]]+)\](?!\()""") // las menciones son @[Nombre](id)
    private val numbered = Regex("""^(\d{1,3})(?:\s*[-–—]\s*(\d{1,3}))?\s*[.:)\t|]?\s+(.+)$""")
    private val times = Regex("""^(.+?)\s+[x×](\d{1,3})$""")

    /** Tablas dentro de tablas: más hondo que esto es una vuelta sin fin. */
    private const val DEEP = 6

    fun roll(t: RandomTable, all: List<RandomTable>, random: Random = Random.Default): TableResult? = roll(t, all, random, 0)

    private fun roll(t: RandomTable, all: List<RandomTable>, random: Random, depth: Int): TableResult? {
        if (t.rows.isEmpty()) return null
        val n = random.nextInt(1, t.faces + 1)
        return TableResult(t.name, n, t.faces, fill(rowAt(t, n).text, all, random, depth))
    }

    /** El renglón que toca con el número [n] (de 1 a [RandomTable.faces]). */
    fun rowAt(t: RandomTable, n: Int): TableRow {
        var left = n
        return t.rows.firstOrNull { left -= it.weight.coerceAtLeast(1); left <= 0 } ?: t.rows.last()
    }

    /** Resuelve los dados y las tablas que nombra [text]. Lo que no se entiende se queda como está. */
    fun fill(text: String, all: List<RandomTable>, random: Random, depth: Int = 0): String =
        other.replace(dice.replace(text) { m -> DiceFormula.parse(m.groupValues[1])?.let { "${Dice.roll("", it, random).total}" } ?: m.value }) { m ->
            val name = m.groupValues[1].trim()
            val next = all.firstOrNull { it.name.equals(name, ignoreCase = true) }
            if (next == null || depth >= DEEP) m.value else roll(next, all, random, depth + 1)?.text ?: m.value
        }

    /**
     * Lee una tabla escrita o pegada, un renglón por línea. Si todas las líneas empiezan con números seguidos desde el 1
     * («1-3 Goblins», «4. Nada»), esos son sus números; si no, el número es parte del texto. «Goblins x3» pesa 3.
     */
    fun parse(text: String): List<TableRow> {
        val lines = text.lines().map { it.trim().trim('|').trim() }.filter { it.isNotEmpty() }
        val marks = lines.map { numbered.matchEntire(it) }
        var next = 1
        val rows = marks.map { m ->
            if (m == null) return@map null
            val from = m.groupValues[1].toInt()
            val to = (m.groupValues[2].ifEmpty { m.groupValues[1] }.toInt()).let { if (it == 0) 100 else it } // «00» es 100
            if ((from != next && !(from == 0 && next == 100)) || to < next) return@map null
            TableRow(m.groupValues[3].trim(' ', '|'), to - next + 1).also { next = to + 1 }
        }
        if (lines.isNotEmpty() && rows.all { it != null }) return rows.filterNotNull()
        return lines.map { l -> times.matchEntire(l)?.let { TableRow(it.groupValues[1], it.groupValues[2].toInt().coerceAtLeast(1)) } ?: TableRow(l) }
    }

    /** La tabla como texto para editarla; con pesos, cada línea dice sus números. */
    fun write(rows: List<TableRow>): String {
        if (rows.all { it.weight <= 1 }) {
            val plain = rows.joinToString("\n") { it.text }
            if (parse(plain) == rows) return plain
        }
        var next = 1
        return rows.joinToString("\n") { r ->
            val to = next + r.weight.coerceAtLeast(1) - 1
            (if (to == next) "$next. ${r.text}" else "$next-$to. ${r.text}").also { next = to + 1 }
        }
    }

    /** Las tablas que nombra [t] y no están en [all]. */
    fun missing(t: RandomTable, all: List<RandomTable>): List<String> =
        t.rows.flatMap { r -> other.findAll(r.text).map { it.groupValues[1].trim() } }.distinct()
            .filter { n -> all.none { it.name.equals(n, ignoreCase = true) } }

    /** Las de fábrica, para agregarlas a una campaña y cambiarlas. */
    val starters: List<RandomTable> by lazy { Json.decodeFromString(STARTER_TABLES) }
}
