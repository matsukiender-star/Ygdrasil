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
        const val MAX_DICE = 101
        val SIDES = setOf(4, 6, 8, 10, 12, 20, 100)

        /** Como [parse], pero también saca la fórmula de un texto como "1d8+3 cortante" o "Impacto: 2d6 + 1". */
        fun find(text: String): DiceFormula? = parse(text)
            ?: Regex("""\d*\s*[dD]\s*\d+(?:\s*[+\-−]\s*\d+(?:\s*[dD]\s*\d+)?)*""").find(text)?.value?.let(::parse)

        /** Lee la fórmula o null si no lo es. Un modificador suelto ("+2") es una tirada de d20. Tope: [MAX_DICE] dados. */
        fun parse(text: String): DiceFormula? {
            val t = text.trim().replace("−", "-")
            if (t.isEmpty() || Regex("""\d{5,}""").containsMatchIn(t)) return null
            if (Regex("""^[+-]?\s*\d+$""").matches(t)) return DiceFormula(listOf(1 to 20), t.replace(" ", "").toInt())
            if (!Regex("""^[\s\dDd+\-]+$""").matches(t)) return null
            val groups = dicePart.findAll(t).map { m ->
                val n = m.groupValues[2].ifEmpty { "1" }.toInt()
                n to m.groupValues[3].toInt()
            }.toList()
            if (groups.isEmpty() || groups.any { (n, s) -> n !in 1..MAX_DICE || s !in SIDES }) return null
            if (groups.sumOf { it.first } > MAX_DICE) return null
            val rest = dicePart.replace(t, " ")
            val mod = numPart.findAll(" $rest").sumOf { m -> m.groupValues[2].toInt() * if (m.groupValues[1] == "-") -1 else 1 }
            return DiceFormula(groups, mod)
        }
    }
}

/** Cómo se tiró el d20: dos dados y se queda el mejor o el peor. */
enum class RollMode(val label: String) { ADVANTAGE("Ventaja"), DISADVANTAGE("Desventaja") }

/** Una tirada hecha: cada dado (caras y resultado), el modificador y el total. */
data class DiceRoll(
    val label: String, val formula: DiceFormula, val dice: List<Pair<Int, Int>>, val total: Int,
    val mode: RollMode? = null,
    /** El d20 que no contó por la ventaja o desventaja. */
    val dropped: Int? = null,
    /** La mesa no ve el resultado. */
    val hidden: Boolean = false,
    /** En los sistemas de "igual o menos" (d100): hasta cuánto gana. */
    val target: Int? = null,
) {
    /** Cómo salió contra [target]: la mitad es difícil y la quinta parte, extremo. null si no hay contra qué. */
    val outcome: String? get() = target?.let { t ->
        when {
            total > t -> "Fallo"
            total <= t / 5 -> "Éxito extremo"
            total <= t / 2 -> "Éxito difícil"
            else -> "Éxito"
        }
    }

    fun displayLabel(): String = label.ifBlank { "Tirada" } + (mode?.let { " (${it.label.lowercase()})" } ?: "")

    /** Solo una tirada con un único d20 puede llevar ventaja. */
    val canHaveMode: Boolean get() = formula.groups.filter { it.second == 20 }.sumOf { it.first } == 1

    /**
     * La misma tirada con ventaja o desventaja: se tira el segundo d20 y se queda el que toque. Vale lo mismo que tirar los dos
     * juntos. Si ya tenía los dos dados no se tiran de nuevo: cambiar de una a otra solo cambia cuál cuenta.
     */
    fun with(next: RollMode, rnd: Random = Random.Default): DiceRoll {
        if (!canHaveMode || next == mode) return this
        val at = dice.indexOfFirst { it.first == 20 }
        val kept = dice[at].second
        val other = dropped ?: rnd.nextInt(1, 21)
        val best = if (next == RollMode.ADVANTAGE) maxOf(kept, other) else minOf(kept, other)
        return copy(
            dice = dice.mapIndexed { i, d -> if (i == at) 20 to best else d },
            total = total - kept + best, mode = next, dropped = kept + other - best,
        )
    }

    /** "1d20+2 = [14] + 2" (sin etiqueta ni total final). */
    fun detail(): String {
        val faces = dice.joinToString(" + ") { "[${it.second}]" }
        val mod = if (formula.modifier != 0) " ${if (formula.modifier > 0) "+" else "−"} ${kotlin.math.abs(formula.modifier)}" else ""
        return "$formula = $faces$mod" + (dropped?.let { ", sin contar [$it]" } ?: "") + (target?.let { ". $outcome (era $it o menos)" } ?: "")
    }

    /** "Iniciativa: 1d20+2 = [14] + 2 = 16". */
    fun describe(): String = "${displayLabel()}: ${copy(dropped = null, target = null).detail()} = $total" + (dropped?.let { ", sin contar [$it]" } ?: "") + (target?.let { ". $outcome (era $it o menos)" } ?: "")
}

/** Historial de tiradas de la sesión, de la más nueva a la más vieja. */
class RollHistory(val maxSize: Int = 100) {
    private val items = mutableListOf<DiceRoll>()
    val entries: List<DiceRoll> get() = items.toList()

    fun record(rolls: List<DiceRoll>) {
        if (rolls.isEmpty()) return
        items.addAll(0, rolls)
        while (items.size > maxSize) items.removeAt(items.lastIndex)
    }

    fun clear() {
        items.clear()
    }
}

object Dice {
    val QUICK_SIDES = listOf(4, 6, 8, 10, 12, 20, 100)

    /** Tira con un sorteo justo; la animación de los dados 3D solo enseña lo que ya salió. */
    fun roll(label: String, f: DiceFormula, rnd: Random = Random.Default): DiceRoll {
        val dice = f.groups.flatMap { (n, sides) -> List(n) { sides to rnd.nextInt(1, sides + 1) } }
        return DiceRoll(label, f, dice, dice.sumOf { it.second } + f.modifier)
    }

    /** Interpreta una expresión (p. ej. "2d6+3" o "1d20+5") y la tira, o devuelve null si no es válida. */
    fun rollExpression(expression: String, label: String = "", rnd: Random = Random.Default): DiceRoll? {
        val f = DiceFormula.parse(expression) ?: DiceFormula.find(expression) ?: return null
        return roll(label.ifBlank { f.toString() }, f, rnd)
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
