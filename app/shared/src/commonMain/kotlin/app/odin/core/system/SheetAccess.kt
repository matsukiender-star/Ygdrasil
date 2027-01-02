package app.odin.core.system

import app.odin.core.Campaign
import app.odin.core.Entry
import app.odin.core.GameSystem
import app.odin.core.Proficiency
import app.odin.core.playerLevel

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
    // Lo genérico primero: lo que la ficha tenga en `sheet` (otros sistemas); lo de 5e de abajo lo pisa.
    for ((k, v) in e.sheet) v.toDoubleOrNull()?.let { inputs[k.removePrefix("sheet.")] = it }
    val p = e.player
    inputs["nivel"] = (if (p != null) e.playerLevel() else 0).toDouble()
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
    val dnd5e2014: SystemTemplate by lazy { SystemRegistry.parse(DND5E_2014_JSON).withClasses(DND5E_2014_CLASSES) }

    /** Las reglas de 2024 comparten la hoja con las de 2014; cambian clases, especies, estados, descansos y tablas de consulta. */
    val dnd5e2024: SystemTemplate by lazy {
        val own = SystemRegistry.parse(DND5E_2024_JSON)
        val mine = own.referencia.mapTo(HashSet()) { it.titulo }
        dnd5e2014.copy(
            id = own.id, nombre = own.nombre, fuente = own.fuente, licencia = own.licencia, autor = own.autor,
            descansos = own.descansos, combate = dnd5e2014.combate.copy(estados = own.combate.estados),
            referencia = own.referencia + dnd5e2014.referencia.filter { it.titulo !in mine && it.titulo != "Trampas y peligros" },
        ).withClasses(DND5E_2024_CLASSES)
    }
    val all: List<SystemTemplate> get() = listOf(dnd5e2014, dnd5e2024)

    private fun SystemTemplate.withClasses(json: String): SystemTemplate = SystemRegistry.readClasses(json).let { copy(clases = it.clases, razas = it.razas) }

    /** La plantilla con ese id; si no existe (campaña de otra versión), la de 5e 2014. */
    fun byId(id: String): SystemTemplate = all.firstOrNull { it.id == id } ?: dnd5e2014
}

/** La plantilla de reglas de la campaña. */
val Campaign.rules: SystemTemplate get() = BuiltInSystems.byId(systemId)

/**
 * v4 → v5: la campaña guarda su sistema por id. Hoy solo hay plantilla de 5e 2014, así que todo cae ahí.
 * Devuelve la campaña al día y, si usaba otro sistema, el aviso para el usuario.
 */
fun Campaign.upgradedToV5(): Pair<Campaign, String?> {
    if (version >= 5) return this to null
    val warning = if (system == GameSystem.DND5E_2014) null
    else "\"$name\" usaba ${system.label}; por ahora se abre con las reglas de D&D 5e (2014)."
    return copy(systemId = "dnd5e-2014", version = 5) to warning
}
