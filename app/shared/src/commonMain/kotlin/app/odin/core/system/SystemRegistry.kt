package app.odin.core.system

import kotlinx.serialization.json.Json

/** Error en un archivo de sistema: dice qué parte falló para que quien lo escribió lo encuentre. */
class TemplateError(message: String) : Exception(message)

/** Nombre de un concepto en el sistema; si el sistema no lo define, se muestra el id tal cual. */
fun SystemTemplate.term(key: String): Termino = vocabulario[key] ?: Termino(key)

/** Lee, valida y calcula plantillas de sistema. */
object SystemRegistry {
    private val json = Json { ignoreUnknownKeys = true }

    /** Lee y valida un archivo de sistema. Cualquier problema sale como [TemplateError] con el lugar exacto. */
    fun parse(text: String): SystemTemplate {
        val t = try {
            json.decodeFromString(SystemTemplate.serializer(), text)
        } catch (e: Exception) {
            throw TemplateError("El archivo de sistema no es JSON válido: ${e.message}")
        }
        validate(t)
        return t
    }

    /** [t] si está bien escrita y todas sus fórmulas se pueden calcular con una ficha nueva; si no, [TemplateError]. */
    fun checked(t: SystemTemplate): SystemTemplate {
        validate(t)
        try {
            val values = compute(t, mapOf("nivel" to 0.0))
            val formulas = t.recursos.map { it.maximo } + t.combate.iniciativa + t.descansos.flatMap { it.devuelve }.map { it.cuanto }.filter { it != "todo" && it != "mitad" }
            formulas.filter { it.isNotBlank() }.forEach { Formula.parse(it).average(FormulaEnv(values, functions(t))) }
        } catch (e: FormulaError) {
            throw TemplateError("Hay una fórmula que no se puede calcular: ${e.message}")
        }
        if (app.odin.core.DiceFormula.parse(t.dados.prueba) == null) throw TemplateError("«${t.dados.prueba}» no es un dado: prueba con 1d20, 1d100 o 2d6")
        return t
    }

    fun write(t: SystemTemplate): String = pretty.encodeToString(SystemTemplate.serializer(), t)

    @OptIn(kotlinx.serialization.ExperimentalSerializationApi::class)
    private val pretty = Json { prettyPrint = true; prettyPrintIndent = "  " }

    @kotlinx.serialization.Serializable
    internal class Classes(val clases: List<Clase>, val razas: List<Raza>)

    internal fun readClasses(text: String): Classes = json.decodeFromString(Classes.serializer(), text)

    /**
     * Calcula todos los valores de una ficha: modificadores (`mod_<atributo>`), derivados, habilidades y salvaciones.
     * [inputs] trae los puntajes de los atributos, `nivel` y cualquier valor libre; [training] dice el grado de cada
     * habilidad o salvación (id del grado de [SystemTemplate.entrenamiento]). Un valor calculado que venga en [inputs]
     * se respeta tal cual (total escrito a mano o importado) y no se recalcula.
     */
    fun compute(t: SystemTemplate, inputs: Map<String, Double>, training: Map<String, String> = emptyMap()): Map<String, Double> {
        val fns = functions(t)
        val values = HashMap<String, Double>()
        t.atributos.forEach { a -> values[a.id] = inputs[a.id] ?: a.inicial }
        values.putAll(inputs)
        for (a in t.atributos) if (a.modificador.isNotBlank()) {
            values["mod_${a.id}"] = Formula.parse(a.modificador).average(FormulaEnv(values + ("valor" to values.getValue(a.id)), fns))
        }
        val nodes = nodes(t)
        for (id in order(nodes)) {
            if (id in inputs) continue
            val n = nodes.getValue(id)
            val extra = if (n.trainable) {
                val grado = t.entrenamiento.firstOrNull { it.id == training[id] }
                mapOf("entrenamiento" to (grado?.let { Formula.parse(it.suma).average(FormulaEnv(values, fns)) } ?: 0.0))
            } else emptyMap()
            values[id] = n.formula.average(FormulaEnv(values + extra, fns))
        }
        return values
    }

    /** [source] como tirada que se puede enseñar («1d20+3»), con los [values] ya sumados; null si no trae dados o no se entiende. */
    fun rollable(t: SystemTemplate, source: String, values: Map<String, Double>): app.odin.core.DiceFormula? = runCatching {
        val dice = Regex("""(?<![A-Za-z0-9_])(\d*)d(\d+)""").findAll(source).map { (it.groupValues[1].toIntOrNull() ?: 1) to it.groupValues[2].toInt() }.toList()
        if (dice.isEmpty()) return null
        val rest = Formula.parse(source).average(FormulaEnv(values, functions(t))) - dice.sumOf { (n, s) -> n * (s + 1) / 2.0 }
        app.odin.core.DiceFormula(dice, kotlin.math.floor(rest + 1e-9).toInt())
    }.getOrNull()

    /** Tira [source] con los [values] de una ficha y las funciones del sistema (p. ej. la iniciativa). */
    fun eval(t: SystemTemplate, source: String, values: Map<String, Double>, random: kotlin.random.Random): Double =
        Formula.parse(source).eval(FormulaEnv(values, functions(t)), random)

    // ---- interno ----

    private class Node(val formula: Formula, val deps: Set<String>, val trainable: Boolean)

    private fun functions(t: SystemTemplate) = t.funciones.associate { it.nombre to FormulaFunction(it.parametros, Formula.parse(it.formula)) }

    /** Derivados, habilidades y salvaciones como nodos de un solo grafo (pueden depender unos de otros). */
    private fun nodes(t: SystemTemplate): Map<String, Node> {
        val attrs = t.atributos.associateBy { it.id }
        val trainingRefs = t.entrenamiento.flatMap { compile("entrenamiento ${it.id}", it.suma).references }.toSet()
        val out = LinkedHashMap<String, Node>()
        for (d in t.derivados) {
            val f = compile("derivado ${d.id}", d.formula)
            out[d.id] = Node(f, f.references, trainable = false)
        }
        for (h in t.habilidades + t.salvaciones) {
            val attr = attrs[h.atributo]
            val src = h.total.ifBlank {
                when {
                    attr == null -> "entrenamiento"
                    attr.modificador.isNotBlank() -> "mod_${attr.id} + entrenamiento"
                    else -> "${attr.id} + entrenamiento"
                }
            }
            val f = compile("habilidad ${h.id}", src)
            out[h.id] = Node(f, f.references + trainingRefs - "entrenamiento", trainable = true)
        }
        return out
    }

    /** Orden de cálculo (cada nodo después de los que usa). Lanza [TemplateError] si hay un ciclo. */
    private fun order(nodes: Map<String, Node>): List<String> {
        val done = LinkedHashSet<String>()
        val visiting = HashSet<String>()
        fun visit(id: String, path: List<String>) {
            if (id in done || id !in nodes) return
            if (!visiting.add(id)) throw TemplateError("Hay un ciclo entre valores: ${(path + id).joinToString(" → ")}")
            nodes.getValue(id).deps.forEach { visit(it, path + id) }
            visiting.remove(id)
            done += id
        }
        nodes.keys.forEach { visit(it, emptyList()) }
        return done.toList()
    }

    private fun compile(where: String, src: String): Formula = try {
        Formula.parse(src)
    } catch (e: FormulaError) {
        throw TemplateError("Fórmula inválida en $where: ${e.message}")
    }

    private fun validate(t: SystemTemplate) {
        if (t.id.isBlank()) throw TemplateError("El sistema necesita un id")
        val ids = t.atributos.map { it.id } + t.habilidades.map { it.id } + t.salvaciones.map { it.id } +
            t.derivados.map { it.id } + t.recursos.map { it.id }
        ids.groupBy { it }.filter { it.value.size > 1 }.keys.firstOrNull()?.let { throw TemplateError("El id \"$it\" está repetido") }
        val attrIds = t.atributos.map { it.id }.toSet()
        for (h in t.habilidades + t.salvaciones) {
            if (h.atributo.isNotBlank() && h.atributo !in attrIds) {
                throw TemplateError("La habilidad ${h.id} usa el atributo \"${h.atributo}\", que no existe")
            }
        }
        t.funciones.forEach { compile("función ${it.nombre}", it.formula) }
        t.atributos.filter { it.modificador.isNotBlank() }.forEach { compile("atributo ${it.id}", it.modificador) }
        t.recursos.filter { it.maximo.isNotBlank() }.forEach { compile("recurso ${it.id}", it.maximo) }
        if (t.combate.iniciativa.isNotBlank()) compile("iniciativa", t.combate.iniciativa)
        (t.hojaPj + t.bloqueCriatura).flatMap { it.campos }.filter { it.formula.isNotBlank() }.forEach { compile("campo ${it.id}", it.formula) }
        compile("dado de prueba", t.dados.prueba)
        order(nodes(t))
    }
}
