package app.odin.core.system

import kotlin.math.ceil
import kotlin.math.floor
import kotlin.random.Random

/** Error al leer o calcular una fórmula de plantilla. [position] es el carácter donde falló (-1 si es al calcular). */
class FormulaError(message: String, val position: Int = -1) : Exception(message)

/** Función que define la plantilla, por ejemplo `mod(x) = floor((x-10)/2)`. */
data class FormulaFunction(val params: List<String>, val body: Formula)

/** Lo que una fórmula puede leer: valores con nombre y funciones de la plantilla. */
data class FormulaEnv(
    val values: Map<String, Double> = emptyMap(),
    val functions: Map<String, FormulaFunction> = emptyMap(),
)

/**
 * Fórmula de un sistema de juego: números, `+ - * /`, paréntesis, comparaciones (`== != < <= > >=`, dan 1 o 0),
 * `floor`, `ceil`, `min`, `max`, `abs`, `si(condición, sí, no)`, dados (`2d6`) y nombres (`nivel`, `mod(des)`).
 * Se lee una vez con [parse] y se calcula las veces que haga falta.
 */
class Formula private constructor(private val root: Node, val source: String) {
    /** Nombres de valores que lee (no las funciones). Sirve para detectar ciclos entre derivados. */
    val references: Set<String> by lazy { buildSet { root.collect(this) } }
    val hasDice: Boolean by lazy { root.hasDice() }

    /** Calcula tirando los dados con [random]. */
    fun eval(env: FormulaEnv, random: Random = Random.Default): Double = root.eval(env, Roll(random))

    /** Calcula con el promedio de cada dado (1d20 = 10.5): para mostrar un valor sin tirar. */
    fun average(env: FormulaEnv): Double = root.eval(env, null)

    override fun toString() = source

    companion object {
        fun parse(source: String): Formula = Parser(source).run()
    }

    // ---- árbol ----
    private class Roll(val random: Random)

    private sealed interface Node {
        fun eval(env: FormulaEnv, roll: Roll?): Double
        fun collect(out: MutableSet<String>) {}
        fun hasDice(): Boolean = false
    }

    private class Num(val v: Double) : Node {
        override fun eval(env: FormulaEnv, roll: Roll?) = v
    }

    private class Dice(val count: Int, val sides: Int) : Node {
        override fun eval(env: FormulaEnv, roll: Roll?): Double =
            if (roll == null) count * (sides + 1) / 2.0 else (1..count).sumOf { roll.random.nextInt(1, sides + 1) }.toDouble()
        override fun hasDice() = true
    }

    private class Ref(val name: String) : Node {
        override fun eval(env: FormulaEnv, roll: Roll?) =
            env.values[name] ?: throw FormulaError("No existe el valor \"$name\"")
        override fun collect(out: MutableSet<String>) { out += name }
    }

    private class Unary(val arg: Node) : Node {
        override fun eval(env: FormulaEnv, roll: Roll?) = -arg.eval(env, roll)
        override fun collect(out: MutableSet<String>) = arg.collect(out)
        override fun hasDice() = arg.hasDice()
    }

    private class Bin(val op: String, val a: Node, val b: Node) : Node {
        override fun eval(env: FormulaEnv, roll: Roll?): Double {
            val x = a.eval(env, roll)
            val y = b.eval(env, roll)
            fun bool(c: Boolean) = if (c) 1.0 else 0.0
            return when (op) {
                "+" -> x + y
                "-" -> x - y
                "*" -> x * y
                "/" -> if (y == 0.0) throw FormulaError("División entre cero") else x / y
                "==" -> bool(x == y)
                "!=" -> bool(x != y)
                "<" -> bool(x < y)
                "<=" -> bool(x <= y)
                ">" -> bool(x > y)
                else -> bool(x >= y)
            }
        }
        override fun collect(out: MutableSet<String>) { a.collect(out); b.collect(out) }
        override fun hasDice() = a.hasDice() || b.hasDice()
    }

    private class Call(val name: String, val args: List<Node>) : Node {
        override fun eval(env: FormulaEnv, roll: Roll?): Double {
            if (name == "si") {
                if (args.size != 3) throw FormulaError("si() lleva 3 partes: condición, sí y no")
                return if (args[0].eval(env, roll) != 0.0) args[1].eval(env, roll) else args[2].eval(env, roll)
            }
            val v = args.map { it.eval(env, roll) }
            fun one() = v.singleOrNull() ?: throw FormulaError("$name() lleva un solo valor")
            fun some() = v.ifEmpty { throw FormulaError("$name() lleva al menos un valor") }
            return when (name) {
                "floor" -> floor(one())
                "ceil" -> ceil(one())
                "abs" -> kotlin.math.abs(one())
                "min" -> some().min()
                "max" -> some().max()
                else -> {
                    val fn = env.functions[name] ?: throw FormulaError("No existe la función \"$name\"")
                    if (fn.params.size != v.size) throw FormulaError("$name() lleva ${fn.params.size} valores")
                    fn.body.root.eval(env.copy(values = env.values + fn.params.zip(v)), roll)
                }
            }
        }
        override fun collect(out: MutableSet<String>) = args.forEach { it.collect(out) }
        override fun hasDice() = args.any { it.hasDice() }
    }

    // ---- lector (descenso recursivo) ----
    private class Parser(val s: String) {
        var i = 0

        fun run(): Formula {
            val n = comparison()
            skip()
            if (i < s.length) fail("Sobra \"${s.substring(i)}\"")
            return Formula(n, s)
        }

        fun fail(msg: String): Nothing = throw FormulaError("$msg (posición $i en \"$s\")", i)
        fun skip() { while (i < s.length && s[i].isWhitespace()) i++ }
        fun eat(t: String): Boolean { skip(); return if (s.startsWith(t, i)) { i += t.length; true } else false }

        fun comparison(): Node {
            val a = additive()
            for (op in listOf("==", "!=", "<=", ">=", "<", ">")) if (eat(op)) return Bin(op, a, additive())
            return a
        }

        fun additive(): Node {
            var n = term()
            while (true) n = when {
                eat("+") -> Bin("+", n, term())
                eat("-") -> Bin("-", n, term())
                else -> return n
            }
        }

        fun term(): Node {
            var n = unary()
            while (true) n = when {
                eat("*") -> Bin("*", n, unary())
                eat("/") -> Bin("/", n, unary())
                else -> return n
            }
        }

        fun unary(): Node = if (eat("-")) Unary(unary()) else primary()

        fun primary(): Node {
            skip()
            if (i >= s.length) fail("Falta un valor al final")
            val ch = s[i]
            return when {
                eat("(") -> comparison().also { if (!eat(")")) fail("Falta cerrar el paréntesis") }
                ch.isDigit() || ch == '.' -> number()
                ch.isLetter() || ch == '_' -> name()
                else -> fail("No se esperaba \"$ch\"")
            }
        }

        fun number(): Node {
            val start = i
            while (i < s.length && (s[i].isDigit() || s[i] == '.')) i++
            val text = s.substring(start, i)
            // "2d6": cantidad, la letra d y las caras.
            if (i < s.length && s[i] == 'd' && i + 1 < s.length && s[i + 1].isDigit()) {
                i++
                val sidesStart = i
                while (i < s.length && s[i].isDigit()) i++
                val count = text.toIntOrNull() ?: fail("Cantidad de dados inválida")
                val sides = s.substring(sidesStart, i).toInt()
                if (count < 1 || sides < 1) fail("Dado inválido")
                return Dice(count, sides)
            }
            return Num(text.toDoubleOrNull() ?: fail("Número inválido \"$text\""))
        }

        fun name(): Node {
            val start = i
            while (i < s.length && (s[i].isLetterOrDigit() || s[i] == '_')) i++
            val id = s.substring(start, i)
            // "d20" suelto = 1d20.
            if (id.length > 1 && id[0] == 'd' && id.drop(1).all { it.isDigit() }) return Dice(1, id.drop(1).toInt())
            if (!eat("(")) return Ref(id)
            val args = mutableListOf<Node>()
            if (!eat(")")) {
                do args += comparison() while (eat(","))
                if (!eat(")")) fail("Falta cerrar el paréntesis de $id()")
            }
            return Call(id, args)
        }
    }
}
