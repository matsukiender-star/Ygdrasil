package app.odin.core.system

import app.odin.core.Entry
import app.odin.core.Proficiency
import app.odin.core.totalLevel

/** Grado de entrenamiento de 5e como id de la plantilla. */
private fun Proficiency.gradeId() = when (this) {
    Proficiency.NONE -> "none"
    Proficiency.PROFICIENT -> "proficient"
    Proficiency.EXPERTISE -> "expertise"
}

/**
 * Lee de una ficha lo que la plantilla necesita para calcular: valores de entrada (atributos, `nivel` y totales
 * fijados a mano) y el grado de cada habilidad. Las pantallas no saben dónde se guarda cada dato: todo pasa por aquí.
 * ponytail: por ahora solo entiende las rutas `guardar` de 5e (StatBlock y PlayerProfile); los demás sistemas
 * leerán de `Entry.sheet` cuando ese campo exista (paso de la migración).
 */
fun SystemTemplate.readSheet(e: Entry): Pair<Map<String, Double>, Map<String, String>> {
    val inputs = HashMap<String, Double>()
    val training = HashMap<String, String>()
    val p = e.player
    inputs["nivel"] = (p?.totalLevel() ?: 0).toDouble()
    p?.proficiencyBonus?.let { inputs["bc"] = it.toDouble() }
    for (a in atributos) {
        val key = a.guardar.removePrefix("stats.abilities.")
        if (key != a.guardar) e.stats?.abilities?.get(key)?.let { inputs[a.id] = it.toDouble() }
    }
    for (h in habilidades) {
        val key = h.guardar.removePrefix("player.skills.")
        if (key == h.guardar) continue
        p?.skills?.get(key)?.let { training[h.id] = it.gradeId() }
        p?.skillOverrides?.get(key)?.let { inputs[h.id] = it.toDouble() }
    }
    for (s in salvaciones) {
        val key = s.guardar.removePrefix("stats.savingThrows.")
        if (key == s.guardar) continue
        if (key in (e.stats?.savingThrows ?: emptySet())) training[s.id] = "proficient"
        p?.saveOverrides?.get(key)?.let { inputs[s.id] = it.toDouble() }
    }
    return inputs to training
}

/** Todos los valores calculados de una ficha según la plantilla. */
fun SystemTemplate.computeFor(e: Entry): Map<String, Double> {
    val (inputs, training) = readSheet(e)
    return SystemRegistry.compute(this, inputs, training)
}

/** Las plantillas que trae la app. */
object BuiltInSystems {
    val dnd5e2014: SystemTemplate by lazy { SystemRegistry.parse(DND5E_2014_JSON) }
    val all: List<SystemTemplate> get() = listOf(dnd5e2014)
}
