package app.odin.core

import app.odin.core.system.Recurso
import kotlinx.serialization.Serializable

/**
 * Hoja completa del PJ (lo que trae Nivel 20). PG, CA, atributos, salvaciones y ataques siguen en la [StatBlock];
 * las notas del DM, en [Entry.body]. Todo tiene valor por defecto: una ficha de PJ vieja abre sin migrar.
 */
@Serializable
data class PlayerProfile(
    val playerName: String = "",
    val race: String = "",
    val classes: List<ClassLevel> = emptyList(),
    val background: String = "",
    val backgroundText: String = "",
    val alignment: String = "",
    val xp: Int = 0,
    val age: String = "",
    val languages: String = "",
    val appearance: String = "",
    val story: String = "",
    /** Null: se calcula con el nivel total. */
    val proficiencyBonus: Int? = null,
    /** Llave = [Skill.key]. */
    val skills: Map<String, Proficiency> = emptyMap(),
    /** Totales que vienen de Nivel 20 y mandan sobre el cálculo (bonos de objetos, rasgos…). */
    val skillOverrides: Map<String, Int> = emptyMap(),
    /** Totales de salvación que vienen de Nivel 20; llave = [Ability.key]. */
    val saveOverrides: Map<String, Int> = emptyMap(),
    /** Armaduras, armas y herramientas con competencia ("Armas marciales", "Arco largo"…). */
    val otherProficiencies: List<String> = emptyList(),
    val features: List<Feature> = emptyList(),
    val spellcasting: Spellcasting? = null,
    /** Fichas de criatura o NPC ligadas como compañeros (familiar, montura, aliado). */
    val companionIds: List<String> = emptyList(),
    /** Lista de acciones, acciones adicionales y reacciones en combate. */
    val actions: List<PlayerAction> = emptyList(),
    /** Unidades gastadas por id de recurso de la plantilla (p. ej. `dados_golpe`, `inspiracion`). */
    val resourcesUsed: Map<String, Int> = emptyMap(),
    /** Recursos propios del PJ (Furia, Ki…), con la misma forma que los de la plantilla. */
    val resources: List<Recurso> = emptyList(),
    /** Tiene inspiración para gastar. Se da en la partida, no se recarga con descansos. */
    val inspired: Boolean = false,
    /** Salvaciones de muerte actuales. */
    val deathSaves: DeathSaves = DeathSaves(),
)

/** Salvaciones de muerte de un PJ a 0 PG (0..3 éxitos y 0..3 fallos). */
@Serializable
data class DeathSaves(
    val successes: Int = 0,
    val failures: Int = 0,
) {
    val isStable: Boolean get() = successes >= 3 && failures < 3
    val isDead: Boolean get() = failures >= 3
}

@Serializable
enum class ActionKind(val label: String) {
    ACTION("Acción"),
    BONUS("Acción adicional"),
    REACTION("Reacción"),
}

@Serializable
data class PlayerAction(
    val id: String,
    val kind: ActionKind = ActionKind.ACTION,
    val name: String = "",
    val detail: String = "",
    val roll: String = "",
)

@Serializable
data class ClassLevel(val name: String, val level: Int = 1, val subclass: String = "")

@Serializable
enum class Proficiency(val label: String, val multiplier: Int) { NONE("Sin competencia", 0), PROFICIENT("Competente", 1), EXPERTISE("Pericia", 2) }

/** Un rasgo de raza, de clase o una dote. */
@Serializable
data class Feature(val name: String, val source: String = "", val text: String = "")

@Serializable
data class Spell(
    val name: String,
    val level: Int = 0,
    val text: String = "",
    val source: String = "",
    val prepared: Boolean = false,
    val castingTime: String = "",
    val range: String = "",
    val duration: String = "",
    val school: String = "",
    /** "V, S, M". */
    val components: String = "",
    val ritual: Boolean = false,
    val favorite: Boolean = false,
)

/** Lo de cada clase lanzadora: característica, CD, ataque y cuántos conoce o prepara. */
@Serializable
data class ClassCasting(
    val name: String,
    val ability: String = "",
    val saveDc: Int? = null,
    val attackBonus: Int? = null,
    val known: Int? = null,
    val prepared: Int? = null,
)

/** Conjuros y espacios: [slots] es el máximo por nivel y [used] lo gastado. */
@Serializable
data class Spellcasting(
    val ability: String = "",
    val saveDc: Int? = null,
    val attackBonus: Int? = null,
    val slots: Map<Int, Int> = emptyMap(),
    val used: Map<Int, Int> = emptyMap(),
    val spells: List<Spell> = emptyList(),
    val classes: List<ClassCasting> = emptyList(),
)

/** Las 18 habilidades de 5e (SRD 5.1). La llave coincide con la de Nivel 20. */
enum class Skill(val key: String, val label: String, val ability: Ability) {
    ACROBATICS("acrobacias", "Acrobacias", Ability.DEX),
    ARCANA("arcanos", "Arcanos", Ability.INT),
    ATHLETICS("atletismo", "Atletismo", Ability.STR),
    DECEPTION("enganar", "Engaño", Ability.CHA),
    HISTORY("historia", "Historia", Ability.INT),
    PERFORMANCE("interpretacion", "Interpretación", Ability.CHA),
    INTIMIDATION("intimidar", "Intimidación", Ability.CHA),
    INVESTIGATION("investigacion", "Investigación", Ability.INT),
    SLEIGHT_OF_HAND("juego_de_manos", "Juego de manos", Ability.DEX),
    MEDICINE("medicina", "Medicina", Ability.WIS),
    NATURE("naturaleza", "Naturaleza", Ability.INT),
    PERCEPTION("percepcion", "Percepción", Ability.WIS),
    INSIGHT("perspicacia", "Perspicacia", Ability.WIS),
    PERSUASION("persuasion", "Persuasión", Ability.CHA),
    RELIGION("religion", "Religión", Ability.INT),
    STEALTH("sigilo", "Sigilo", Ability.DEX),
    SURVIVAL("supervivencia", "Supervivencia", Ability.WIS),
    ANIMAL_HANDLING("trato_con_animales", "Trato con animales", Ability.WIS),
}

/**
 * Quita los totales importados que dependen de [ability] (habilidades y su salvación), o todos si es null.
 * Se usa al cambiar un atributo o el bono de competencia: si no, el total viejo de Nivel 20 seguiría ganando.
 */
fun PlayerProfile.withoutOverridesFor(ability: Ability?): PlayerProfile =
    if (ability == null) copy(skillOverrides = emptyMap(), saveOverrides = emptyMap())
    else copy(
        skillOverrides = skillOverrides.filterKeys { k -> Skill.entries.firstOrNull { it.key == k }?.ability != ability },
        saveOverrides = saveOverrides - ability.key,
    )

fun PlayerProfile.totalLevel(): Int = classes.sumOf { it.level }

/** Nivel del PJ: el de sus clases o, si solo está escrito en la hoja ("Guerrera 5"), ese número. 0 si no hay. */
fun Entry.playerLevel(): Int = player?.totalLevel()?.takeIf { it > 0 }
    ?: Regex("""\d+""").findAll(stats?.level.orEmpty()).sumOf { it.value.toIntOrNull() ?: 0 }.coerceAtMost(20)

/** "Explorador 2 / Druida 5 (Círculo de la Luna)". */
fun PlayerProfile.classText(): String =
    classes.joinToString(" / ") { c -> "${c.name} ${c.level}" + if (c.subclass.isBlank()) "" else " (${c.subclass})" }

/** Bono de competencia: el importado o el de 5e por nivel total (2 a 6). */
fun PlayerProfile.proficiency(): Int = proficiencyBonus ?: (2 + (totalLevel().coerceAtLeast(1) - 1) / 4)

fun Entry.skillTotal(skill: Skill): Int {
    val p = player ?: PlayerProfile()
    p.skillOverrides[skill.key]?.let { return it }
    val score = stats?.abilities?.get(skill.ability.key) ?: 10
    return abilityModifier(score) + (p.skills[skill.key] ?: Proficiency.NONE).multiplier * p.proficiency()
}

/** Lo que suma en una prueba de [name]: una habilidad, una característica o una salvación. 0 si no se reconoce. */
fun Entry.checkBonus(name: String): Int {
    val n = name.foldAccents()
    Skill.entries.firstOrNull { n == it.label.foldAccents() }?.let { return skillTotal(it) }
    val ability = Ability.entries.firstOrNull { it.label.foldAccents() in n } ?: return 0
    return if ("salvacion" in n) saveTotal(ability) else abilityModifier(stats?.abilities?.get(ability.key) ?: 10)
}

/** Total de salvación: el importado o modificador + competencia si la tiene en la hoja. */
fun Entry.saveTotal(ability: Ability): Int {
    val p = player ?: PlayerProfile()
    p.saveOverrides[ability.key]?.let { return it }
    val mod = abilityModifier(stats?.abilities?.get(ability.key) ?: 10)
    return mod + if (ability.key in (stats?.savingThrows ?: emptySet())) p.proficiency() else 0
}

/** Espacios de conjuro: gastar, recuperar uno y descanso largo. */
object PlayerOps {
    fun useSlot(c: Campaign, entryId: String, level: Int, now: Long): Campaign = editCasting(c, entryId, now) { s ->
        val used = s.used[level] ?: 0
        require(used < (s.slots[level] ?: 0)) { "No quedan espacios de nivel $level" }
        s.copy(used = s.used + (level to used + 1))
    }

    fun restoreSlot(c: Campaign, entryId: String, level: Int, now: Long): Campaign = editCasting(c, entryId, now) { s ->
        val used = minOf(s.used[level] ?: 0, s.slots[level] ?: 0) // si bajó el máximo, lo gastado no puede pasarlo
        if (used <= 1) s.copy(used = s.used - level) else s.copy(used = s.used + (level to used - 1))
    }

    fun longRest(c: Campaign, entryId: String, now: Long): Campaign = editCasting(c, entryId, now) { it.copy(used = emptyMap()) }

    private fun editCasting(c: Campaign, entryId: String, now: Long, change: (Spellcasting) -> Spellcasting): Campaign {
        val e = c.entries.firstOrNull { it.id == entryId } ?: throw IllegalArgumentException("La ficha ya no existe")
        val p = e.player ?: throw IllegalArgumentException("${e.name} no es un PJ")
        return CampaignOps.upsertEntry(c, e.copy(player = p.copy(spellcasting = change(p.spellcasting ?: Spellcasting()))), now)
    }
}

/** Etiquetas de la campaña para los cuadritos: sugerir las que ya existen y agregar sin repetir. */
object Tags {
    fun all(c: Campaign): List<String> =
        c.entries.flatMap { it.tags }.map { it.trim() }.filter { it.isNotEmpty() }
            .distinctBy { it.lowercase() }.sortedBy { it.lowercase() }

    fun suggest(c: Campaign, query: String, exclude: List<String>, limit: Int = 8): List<String> {
        val q = query.trim().lowercase()
        if (q.isEmpty()) return emptyList()
        val taken = exclude.map { it.lowercase() }.toSet()
        return all(c).filter { q in it.lowercase() && it.lowercase() !in taken }
            .sortedBy { !it.lowercase().startsWith(q) }.take(limit)
    }

    /** Varias de un jalón (al pegar "orco, gremio, norte"), en un solo cambio. */
    fun addAll(tags: List<String>, raws: List<String>, c: Campaign): List<String> = raws.fold(tags) { acc, r -> add(acc, r, c) }

    /** Agrega [raw] a [tags] con la forma que ya tenga en la campaña ("gremio" → "Gremio"); no repite. */
    fun add(tags: List<String>, raw: String, c: Campaign): List<String> {
        val t = raw.trim()
        if (t.isEmpty() || tags.any { it.equals(t, ignoreCase = true) }) return tags
        return tags + (all(c).firstOrNull { it.equals(t, ignoreCase = true) } ?: t)
    }
}

private fun String.foldAccents() = "áéíóúü".zip("aeiouu").fold(trim().lowercase()) { s, (from, to) -> s.replace(from, to) }
