package app.odin.core

import kotlin.random.Random

/** Una fórmula de dados: "2d6+3", "1d20-1", "d8", "+5" (solo modificador: se tira 1d20). */
data class DiceFormula(val groups: List<Pair<Int, Int>>, val modifier: Int) {
    override fun toString(): String = buildString {
        groups.forEachIndexed { i, (n, sides) -> if (i > 0) append("+"); append("${n}d$sides") }
        if (modifier != 0 || groups.isEmpty()) append(formatModifier(modifier).let { if (groups.isEmpty()) it.removePrefix("+") else it })
    }

    companion object {
        private val dicePart = Regex("""([+-]?)\s*(\d*)\s*[dD]\s*(\d+)""")
        private val numPart = Regex("""([+-])\s*(\d+)(?!\s*[dD\d])""")
        val SIDES = setOf(4, 6, 8, 10, 12, 20, 100)

        /** Como [parse], pero también saca la fórmula de un texto como "1d8+3 cortante" o "Impacto: 2d6 + 1". */
        fun find(text: String): DiceFormula? = parse(text)
            ?: Regex("""\d*\s*[dD]\s*\d+(?:\s*[+\-−]\s*\d+(?:\s*[dD]\s*\d+)?)*""").find(text)?.value?.let(::parse)

        /** Lee la fórmula o null si no lo es. Un modificador suelto ("+2") es una tirada de d20. Tope: 100 dados. */
        fun parse(text: String): DiceFormula? {
            val t = text.trim().replace("−", "-")
            if (t.isEmpty() || Regex("""\d{5,}""").containsMatchIn(t)) return null
            if (Regex("""^[+-]?\s*\d+$""").matches(t)) return DiceFormula(listOf(1 to 20), t.replace(" ", "").toInt())
            if (!Regex("""^[\s\dDd+\-]+$""").matches(t)) return null
            val groups = dicePart.findAll(t).map { m ->
                val n = m.groupValues[2].ifEmpty { "1" }.toInt()
                n to m.groupValues[3].toInt()
            }.toList()
            if (groups.isEmpty() || groups.any { (n, s) -> n !in 1..100 || s !in SIDES }) return null
            if (groups.sumOf { it.first } > 100) return null
            val rest = dicePart.replace(t, " ")
            val mod = numPart.findAll(" $rest").sumOf { m -> m.groupValues[2].toInt() * if (m.groupValues[1] == "-") -1 else 1 }
            return DiceFormula(groups, mod)
        }
    }
}

/** Una tirada hecha: cada dado (caras y resultado), el modificador y el total. */
data class DiceRoll(val label: String, val formula: DiceFormula, val dice: List<Pair<Int, Int>>, val total: Int) {
    /** "Iniciativa: 1d20+2 = [14] + 2 = 16". */
    fun describe(): String {
        val faces = dice.joinToString(" + ") { "[${it.second}]" }
        val mod = if (formula.modifier != 0) " ${if (formula.modifier > 0) "+" else "−"} ${kotlin.math.abs(formula.modifier)}" else ""
        return "${label.ifBlank { "Tirada" }}: $formula = $faces$mod = $total"
    }
}

object Dice {
    /** Tira con un sorteo justo; la animación de los dados 3D solo enseña lo que ya salió. */
    fun roll(label: String, f: DiceFormula, rnd: Random = Random.Default): DiceRoll {
        val dice = f.groups.flatMap { (n, sides) -> List(n) { sides to rnd.nextInt(1, sides + 1) } }
        return DiceRoll(label, f, dice, dice.sumOf { it.second } + f.modifier)
    }
}

/** Unidad de distancia que prefiere el DM. Todo se guarda en pies (1 casilla = 5 pies; 1 pie = 0.3 m, como Nivel 20). */
@kotlinx.serialization.Serializable
enum class DistanceUnit(val label: String) {
    FEET("Pies"), METERS("Metros"), SQUARES("Casillas");

    fun format(feet: Int): String = when (this) {
        FEET -> "$feet pies"
        METERS -> (feet * 0.3).let { m -> if (m % 1.0 == 0.0) "${m.toInt()} m" else "${(m * 10).toLong() / 10.0} m" }
        SQUARES -> (feet / 5).let { if (feet % 5 == 0) "$it ${if (it == 1) "casilla" else "casillas"}" else "${feet / 5.0} casillas" }
    }

    /** Cambia cada "N pies" de un texto (p. ej. "30 pies, nadar 20 pies") a esta unidad. */
    fun convertText(text: String): String =
        if (this == FEET) text else Regex("""(\d+)\s*(pies|pie|ft\.?)""", RegexOption.IGNORE_CASE).replace(text) { format(it.groupValues[1].toInt()) }
}
