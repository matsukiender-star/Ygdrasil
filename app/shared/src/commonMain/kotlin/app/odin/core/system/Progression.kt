package app.odin.core.system

import app.odin.core.Ability
import app.odin.core.Category
import app.odin.core.ClassCasting
import app.odin.core.ClassLevel
import app.odin.core.Entry
import app.odin.core.Feature
import app.odin.core.PlayerProfile
import app.odin.core.Proficiency
import app.odin.core.Skill
import app.odin.core.Spellcasting
import app.odin.core.StatBlock
import app.odin.core.abilityModifier
import app.odin.core.effectiveHp
import app.odin.core.proficiency
import app.odin.core.totalLevel
import kotlin.random.Random

/** Lo que trae el siguiente nivel de una clase, para enseñarlo antes de aplicarlo. */
data class NextLevel(
    val clase: Clase,
    /** Nivel que tendrá en esa clase y el total. */
    val level: Int, val total: Int,
    val features: List<String>,
    /** Toca elegir subclase y todavía no tiene. */
    val pickSubclass: Boolean,
    val improves: Boolean,
    /** PG que da el promedio del dado, con Constitución y raza. */
    val averageHp: Int,
    val slots: Map<Int, Int>,
    /** «Trucos: 3 (+1)», «Conjuros preparados: 5 (+1)». */
    val spells: List<String>,
    val resources: List<String>,
)

/** Lo que eligió la persona al subir de nivel. */
data class LevelChoice(val hp: Int, val subclass: String = "", val boosts: Map<String, Int> = emptyMap(), val feat: String = "")

/** Lo que hace falta para crear un PJ de nivel 1. [scores] ya trae lo de la raza. */
data class NewPlayer(
    val name: String, val clase: Clase, val raza: Raza?, val scores: Map<String, Int>, val skills: Set<String>,
    val player: String = "", val background: String = "",
)

/** Crear personajes y subirlos de nivel con las clases de la plantilla. */
object Progression {
    const val MAX_LEVEL = 20
    private const val MAX_SCORE = 20
    private const val FEAT = "Dote"

    // Espacios de un lanzador completo: nivel de lanzador → espacios por nivel de conjuro.
    private val full = listOf(
        listOf(2), listOf(3), listOf(4, 2), listOf(4, 3), listOf(4, 3, 2), listOf(4, 3, 3), listOf(4, 3, 3, 1), listOf(4, 3, 3, 2),
        listOf(4, 3, 3, 3, 1), listOf(4, 3, 3, 3, 2), listOf(4, 3, 3, 3, 2, 1), listOf(4, 3, 3, 3, 2, 1), listOf(4, 3, 3, 3, 2, 1, 1),
        listOf(4, 3, 3, 3, 2, 1, 1), listOf(4, 3, 3, 3, 2, 1, 1, 1), listOf(4, 3, 3, 3, 2, 1, 1, 1), listOf(4, 3, 3, 3, 2, 1, 1, 1, 1),
        listOf(4, 3, 3, 3, 3, 1, 1, 1, 1), listOf(4, 3, 3, 3, 3, 2, 1, 1, 1), listOf(4, 3, 3, 3, 3, 2, 2, 1, 1),
    )

    /** Tres formas de empezar las características. */
    val standardArray = listOf(15, 14, 13, 12, 10, 8)
    const val POINTS = 27
    private val cost = mapOf(8 to 0, 9 to 1, 10 to 2, 11 to 3, 12 to 4, 13 to 5, 14 to 7, 15 to 9)
    /** Puntos gastados, o null si alguna se sale de 8 a 15. */
    fun pointCost(scores: Collection<Int>): Int? = scores.sumOf { cost[it] ?: return null }
    /** 4d6 sin el menor, seis veces, de mayor a menor. */
    fun rollScores(random: Random = Random.Default): List<Int> =
        List(6) { List(4) { random.nextInt(1, 7) }.sortedDescending().take(3).sum() }.sortedDescending()

    fun classOf(rules: SystemTemplate, name: String): Clase? = rules.clases.firstOrNull { it.nombre.equals(name.trim(), ignoreCase = true) }

    private fun casterLevel(clase: Clase, level: Int, alone: Boolean) = when (clase.magia) {
        "completa" -> level
        "media" -> if (!alone) level / 2 else if (level < 2) 0 else (level + 1) / 2
        "media_arriba" -> (level + 1) / 2
        else -> 0
    }

    /** Espacios de conjuro de [classes]. La magia de pacto no va aquí: es un recurso aparte, que vuelve con el descanso corto. */
    fun slots(rules: SystemTemplate, classes: List<ClassLevel>): Map<Int, Int> {
        val casters = classes.mapNotNull { c -> classOf(rules, c.name)?.takeIf { it.magia.isNotBlank() && it.magia != "pacto" }?.let { it to c.level } }
        val level = casters.sumOf { (c, n) -> casterLevel(c, n, casters.size == 1) }.coerceAtMost(MAX_LEVEL)
        return if (level == 0) emptyMap() else full[level - 1].mapIndexed { i, n -> i + 1 to n }.toMap()
    }

    /** Cuántos espacios de pacto hay y de qué nivel. */
    fun pact(level: Int): Pair<Int, Int> = when { level < 2 -> 1; level < 11 -> 2; level < 17 -> 3; else -> 4 } to ((level + 1) / 2).coerceIn(1, 5)

    /** null si no puede: ya está en el nivel 20. */
    fun next(rules: SystemTemplate, e: Entry, clase: Clase): NextLevel? {
        val p = e.player ?: return null
        val total = p.totalLevel() + 1
        if (total > MAX_LEVEL) return null
        val now = p.classes.firstOrNull { it.name.equals(clase.nombre, ignoreCase = true) }
        val level = (now?.level ?: 0) + 1
        val after = raised(p, clase, "")
        fun grew(label: String, table: List<Int>): String? {
            val n = table.getOrNull(level - 1) ?: return null
            val before = if (level > 1) table[level - 2] else 0
            return if (n == before) null else "$label: $n" + if (before > 0) " (${signed(n - before)})" else ""
        }
        val sub = clase.subclases.firstOrNull { it.nombre.equals(now?.subclass?.trim(), ignoreCase = true) }
        return NextLevel(
            clase, level, total,
            features = clase.rasgos[level].orEmpty() + sub?.rasgos?.get(level).orEmpty(),
            pickSubclass = level >= (clase.subclase.firstOrNull() ?: Int.MAX_VALUE) && now?.subclass.isNullOrBlank(),
            improves = level in clase.mejoras,
            averageHp = (clase.dado / 2 + 1 + conMod(e) + racePg(rules, p)).coerceAtLeast(1),
            slots = slots(rules, after),
            spells = listOfNotNull(
                grew("Trucos", clase.trucos), grew("Conjuros conocidos", clase.conocidos), grew("Conjuros preparados", clase.preparados),
                if (clase.magia == "pacto") pact(level).let { (n, l) -> "Espacios de pacto: $n de nivel $l" } else null,
            ),
            resources = clase.recursos.mapNotNull { r -> amount(r, level)?.let { "${r.nombre}: ${if (r.tabla.isNotEmpty()) it else "según su hoja"}" } },
        )
    }

    /** [e] con un nivel más. Lo que ya traía escrito a mano se queda; los totales fijos (importados) suben lo que toca. */
    fun levelUp(rules: SystemTemplate, e: Entry, clase: Clase, choice: LevelChoice): Entry {
        val next = next(rules, e, clase) ?: return e
        val p = e.player ?: return e
        val stats = e.stats ?: StatBlock()
        val scores = stats.abilities + choice.boosts.mapValues { (k, n) -> ((stats.abilities[k] ?: 10) + n).coerceAtMost(maxOf(MAX_SCORE, stats.abilities[k] ?: 10)) }
        fun mod(s: Map<String, Int>, k: String) = abilityModifier(s[k] ?: 10)
        // Si sube Constitución, todos los niveles anteriores valen más PG.
        val conGain = (mod(scores, "con") - mod(stats.abilities, "con")).coerceAtLeast(0) * next.total
        val maxHp = stats.hitPoints + choice.hp.coerceAtLeast(1) + conGain
        val classes = raised(p, clase, choice.subclass)
        val sub = clase.subclases.firstOrNull { it.nombre.equals(classes.first { c -> c.name.equals(clase.nombre, true) }.subclass.trim(), ignoreCase = true) }
        val source = "${clase.nombre} ${next.level}"
        val gained = next.features + if (next.pickSubclass) sub?.rasgos.orEmpty().filterKeys { it <= next.level }.values.flatten() else emptyList()
        val features = p.features + gained.filter { n -> p.features.none { it.name.equals(n, ignoreCase = true) } }.map { Feature(it, source) } +
            listOfNotNull(choice.feat.trim().takeIf { it.isNotEmpty() }?.let { Feature(it, "$FEAT · $source") })
        val grown = (2 + (next.total - 1) / 4) - (2 + (next.total - 2).coerceAtLeast(0) / 4)
        fun delta(key: String) = mod(scores, key) - mod(stats.abilities, key)
        val profile = p.copy(
            classes = classes, features = features,
            proficiencyBonus = p.proficiencyBonus?.plus(grown),
            skillOverrides = p.skillOverrides.mapValues { (k, v) ->
                val skill = Skill.entries.firstOrNull { it.key == k }
                v + (p.skills[k] ?: Proficiency.NONE).multiplier * grown + (skill?.let { delta(it.ability.key) } ?: 0)
            },
            saveOverrides = p.saveOverrides.mapValues { (k, v) -> v + (if (k in stats.savingThrows) grown else 0) + delta(k) },
        )
        return e.copy(
            stats = stats.copy(abilities = scores, hitPoints = maxHp, currentHp = (stats.effectiveHp() + maxHp - stats.hitPoints).coerceAtMost(maxHp)),
            player = withCasting(rules, withResources(profile, clase, next.level), scores, grown, stats.abilities),
        )
    }

    /** Un PJ de nivel 1 listo para jugar; faltan su equipo y sus conjuros. */
    fun create(rules: SystemTemplate, id: String, n: NewPlayer, now: Long): Entry {
        fun mod(k: String) = abilityModifier(n.scores[k] ?: 10)
        val hp = (n.clase.dado + mod("con") + (n.raza?.pg ?: 0)).coerceAtLeast(1)
        val stats = StatBlock(
            armorClass = 10 + mod("dex"), hitPoints = hp, speed = "${n.raza?.velocidad ?: 30} pies", abilities = n.scores,
            savingThrows = n.clase.salvaciones.toSet(), size = n.raza?.tamano.orEmpty(),
        )
        val sub = if (1 in n.clase.subclase) n.clase.subclases.singleOrNull()?.nombre else null
        val source = "${n.clase.nombre} 1"
        val profile = PlayerProfile(
            playerName = n.player, race = n.raza?.nombre.orEmpty(), background = n.background, languages = n.raza?.idiomas.orEmpty(),
            classes = listOf(ClassLevel(n.clase.nombre, 1, "")),
            skills = (n.skills + n.raza?.habilidades.orEmpty()).associateWith { Proficiency.PROFICIENT },
            otherProficiencies = n.clase.competencias,
            features = n.raza?.rasgos.orEmpty().map { Feature(it, n.raza?.nombre.orEmpty()) } + n.clase.rasgos[1].orEmpty().map { Feature(it, source) } +
                if (sub != null) listOf(Feature("Elige tu subclase", source, "Escríbela en Editar clases. El SRD trae: $sub.")) else emptyList(),
        )
        return Entry(
            id, Category.PLAYER, n.name.trim().ifBlank { "Personaje sin nombre" }, updatedAt = now, stats = stats,
            player = withCasting(rules, withResources(profile, n.clase, 1), n.scores, 0, n.scores),
        )
    }

    private fun raised(p: PlayerProfile, clase: Clase, subclass: String): List<ClassLevel> {
        val at = p.classes.indexOfFirst { it.name.equals(clase.nombre, ignoreCase = true) }
        if (at < 0) return p.classes.filter { it.name.isNotBlank() } + ClassLevel(clase.nombre, 1, subclass)
        return p.classes.mapIndexed { i, c -> if (i == at) c.copy(level = c.level + 1, subclass = subclass.ifBlank { c.subclass }) else c }
    }

    private fun amount(r: RecursoClase, level: Int): String? =
        if (r.tabla.isNotEmpty()) r.tabla.getOrNull(level - 1)?.takeIf { it > 0 }?.toString()
        else r.maximo.replace("nivel_clase", "$level").takeIf { it.isNotBlank() }

    /** Pone o sube los recursos de la clase; los que la persona hizo a mano no se tocan. */
    private fun withResources(p: PlayerProfile, clase: Clase, level: Int): PlayerProfile {
        val mine = clase.recursos.mapNotNull { r -> amount(r, level)?.let { Recurso("clase_${clase.id}_${r.id}", r.nombre, it, if (r.cortoDesde in 1..level) (listOf("corto") + r.recarga).distinct() else r.recarga) } } +
            if (clase.magia == "pacto") listOf(pact(level).let { (n, l) -> Recurso("clase_${clase.id}_pacto", "Espacios de pacto (nivel $l)", "$n", listOf("corto", "largo")) }) else emptyList()
        // Un recurso que su tabla ya no cuenta (furias sin límite en el nivel 20) se va.
        val gone = clase.recursos.map { "clase_${clase.id}_${it.id}" }.filter { id -> mine.none { it.id == id } }.toSet()
        val kept = p.resources.filter { it.id !in gone }.map { old -> mine.firstOrNull { it.id == old.id } ?: old }
        return p.copy(resources = kept + mine.filter { m -> kept.none { it.id == m.id } })
    }

    private fun withCasting(rules: SystemTemplate, p: PlayerProfile, scores: Map<String, Int>, grown: Int, before: Map<String, Int>): PlayerProfile {
        val casters = p.classes.mapNotNull { c -> classOf(rules, c.name)?.takeIf { it.magia.isNotBlank() }?.let { it to c.level } }
        if (casters.isEmpty()) return p
        val old = p.spellcasting ?: Spellcasting()
        fun mod(k: String) = abilityModifier(scores[k] ?: 10)
        fun delta(k: String) = grown + mod(k) - abilityModifier(before[k] ?: 10)
        val known = casters.associate { (c, n) -> c.nombre.lowercase() to (c to n) }
        val updated = old.classes.map { cc ->
            val (c, n) = known[cc.name.trim().lowercase()] ?: return@map cc
            cc.copy(saveDc = cc.saveDc?.plus(delta(c.aptitud)), attackBonus = cc.attackBonus?.plus(delta(c.aptitud)), known = c.conocidos.getOrNull(n - 1) ?: cc.known, prepared = c.preparados.getOrNull(n - 1) ?: cc.prepared)
        }
        // La hoja guarda el nombre ("Sabiduría"), no la llave.
        fun label(key: String) = rules.atributos.firstOrNull { it.id == key }?.nombre ?: key
        val main = rules.atributos.firstOrNull { it.nombre.equals(old.ability.trim(), ignoreCase = true) || it.id == old.ability }?.id ?: casters.first().first.aptitud
        val added = casters.filter { (c, _) -> old.classes.none { it.name.trim().equals(c.nombre, ignoreCase = true) } }.map { (c, n) ->
            val bonus = p.proficiency() + mod(c.aptitud)
            ClassCasting(c.nombre, label(c.aptitud), 8 + bonus, bonus, c.conocidos.getOrNull(n - 1), c.preparados.getOrNull(n - 1))
        }
        val slots = slots(rules, p.classes)
        return p.copy(spellcasting = old.copy(
            ability = old.ability.ifBlank { label(main) },
            saveDc = old.saveDc?.plus(delta(main)) ?: (8 + p.proficiency() + mod(main)),
            attackBonus = old.attackBonus?.plus(delta(main)) ?: (p.proficiency() + mod(main)),
            slots = slots.ifEmpty { old.slots }, classes = updated + added,
        ))
    }

    private fun conMod(e: Entry) = abilityModifier(e.stats?.abilities?.get(Ability.CON.key) ?: 10)
    private fun racePg(rules: SystemTemplate, p: PlayerProfile) = rules.razas.firstOrNull { it.nombre.equals(p.race.trim(), ignoreCase = true) }?.pg ?: 0
    private fun signed(n: Int) = if (n < 0) "$n" else "+$n"
}
