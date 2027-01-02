package app.odin.core

import app.odin.core.system.computeFor
import app.odin.core.system.isGeneric
import app.odin.core.system.rules
import app.odin.core.system.term
import app.odin.core.combat.publicFight
import kotlinx.serialization.Serializable

// Lo que un jugador ve en su celular: los turnos como en la pantalla de jugadores y su propia hoja. Nada de aquí se puede cambiar.

@Serializable
data class SharedFighter(val name: String, val health: String? = null, val conditions: List<String> = emptyList(), val you: Boolean = false)

@Serializable
data class SharedTurn(val active: Boolean, val fighters: List<SharedFighter>)

/** Un dato con su nombre ("Destreza" y "16 (+3)") o un texto con título. */
@Serializable
data class SharedLine(val name: String, val value: String = "", val strong: Boolean = false)

@Serializable
data class SharedSection(val title: String, val lines: List<SharedLine>, /** Datos cortos: al imprimir van en cuadrícula. */ val grid: Boolean = false)

@Serializable
data class SharedView(
    val campaign: String,
    val name: String,
    val subtitle: String,
    val hp: Int,
    val maxHp: Int,
    val tempHp: Int,
    val armorClass: Int,
    val speed: String,
    val conditions: List<String>,
    /** 0 si no hay pelea. */
    val round: Int = 0,
    val paused: Boolean = false,
    val turns: List<SharedTurn> = emptyList(),
    val sections: List<SharedSection> = emptyList(),
)

/** Los PJ que se pueden compartir: los secretos y los archivados no. */
fun Campaign.sharable(): List<Entry> = entries.filter { it.category == Category.PLAYER && !it.isPrivate && !it.archived }.sortedBy { it.name.lowercase() }

internal fun Entry.sheetSubtitle(): String = (player ?: PlayerProfile()).let { p -> listOf(p.race, p.classText().ifBlank { stats?.level.orEmpty() }, p.background).filter { it.isNotBlank() }.joinToString(" · ") }

/** Lo que ve quien lleva a [entryId], o null si ya no se puede compartir. Las notas del DM ([Entry.body], notas de PG) no van. */
fun Campaign.sharedView(entryId: String): SharedView? {
    val e = sharable().firstOrNull { it.id == entryId } ?: return null
    val p = e.player ?: PlayerProfile()
    val s = e.stats ?: StatBlock()
    val fight = publicFight()
    val mine = combats.flatMap { it.combatants }.filter { it.entryId == e.id }.mapTo(HashSet()) { it.id }
    return SharedView(
        campaign = name, name = e.name,
        subtitle = e.sheetSubtitle(),
        hp = s.effectiveHp(), maxHp = s.hitPoints, tempHp = s.tempHp, armorClass = s.armorClass, speed = s.speed, conditions = s.conditions.sorted(),
        round = fight?.round ?: 0, paused = fight?.paused ?: false,
        turns = fight?.turns.orEmpty().map { t -> SharedTurn(t.active, t.fighters.map { SharedFighter(it.name, it.health?.label, it.conditions.sorted(), it.id in mine) }) },
        sections = sections(e, p, s).filter { it.lines.isNotEmpty() },
    )
}

/** La hoja por secciones, también las vacías: la usan el celular y lo que se imprime. */
internal fun Campaign.printedSheet(e: Entry): List<SharedSection> = sections(e, e.player ?: PlayerProfile(), e.stats ?: StatBlock())

/** Atributos, salvaciones y habilidades de un sistema que no es 5e. */
private fun Campaign.ownSections(e: Entry): List<SharedSection> {
    val rules = rules
    val v = rules.computeFor(e)
    fun n(id: String) = (v[id] ?: 0.0).let { if (it % 1.0 == 0.0) it.toInt().toString() else it.toString() }
    return listOf(
        SharedSection(rules.term("abilities").nombre, rules.atributos.map { SharedLine(it.nombre, n(it.id)) } + rules.derivados.map { SharedLine(it.nombre, n(it.id)) }, grid = true),
        SharedSection(rules.term("saves").nombre, rules.salvaciones.map { SharedLine(it.nombre, n(it.id)) }, grid = true),
        SharedSection(rules.term("skills").nombre, rules.habilidades.map { SharedLine(it.nombre, n(it.id), strong = it.id in e.sheet) }, grid = true),
        SharedSection("Recursos", PartyRest.counters(rules, e).map { r -> SharedLine(r.nombre, "${PartyRest.resourceRemaining(rules, e, r.id) ?: 0} de ${PartyRest.resourceMax(rules, e, r.id) ?: 0}") }, grid = true),
        SharedSection("Datos", rules.hojaPj.flatMap { it.campos }.mapNotNull { f -> e.sheet[f.id]?.takeIf { it.isNotBlank() }?.let { SharedLine(f.nombre.ifBlank { f.id }, it) } }, grid = true),
    )
}

private fun Campaign.sections(e: Entry, p: PlayerProfile, s: StatBlock) = if (rules.isGeneric) ownSections(e) + commonSections(e, p, s) else sheetSections(e, p, s)

private fun Campaign.sheetSections(e: Entry, p: PlayerProfile, s: StatBlock) = listOf(
    SharedSection("Estado", buildList {
        if (p.inspired) add(SharedLine("Inspiración", "Sí", strong = true))
        if (s.effectiveHp() <= 0) add(SharedLine("Salvaciones de muerte", "${p.deathSaves.successes} éxitos, ${p.deathSaves.failures} fallos", strong = true))
        p.spellcasting?.slots?.entries?.sortedBy { it.key }?.forEach { (level, max) -> if (max > 0) add(SharedLine("Espacios de nivel $level", "${(max - (p.spellcasting.used[level] ?: 0)).coerceAtLeast(0)} de $max")) }
    }, grid = true),
    SharedSection("Atributos", Ability.entries.map { a -> (s.abilities[a.key] ?: 10).let { SharedLine(a.label, "$it (${formatModifier(abilityModifier(it))})") } }, grid = true),
    SharedSection("Ataques", s.attacks.map { a -> SharedLine(a.name, listOf(a.bonus, a.damage).filter { it.isNotBlank() }.joinToString(" · ")) }),
    SharedSection("Acciones", p.actions.map { a -> SharedLine(a.name, listOf(a.kind.label, a.roll, a.detail).filter { it.isNotBlank() }.joinToString(" · ")) }),
    SharedSection("Salvaciones", Ability.entries.map { SharedLine(it.label, formatModifier(e.saveTotal(it)), strong = it.key in s.savingThrows) }, grid = true),
    SharedSection("Habilidades", Skill.entries.map { SharedLine(it.label, formatModifier(e.skillTotal(it)), strong = (p.skills[it.key] ?: Proficiency.NONE) != Proficiency.NONE) }, grid = true),
    SharedSection("Conjuros", p.spellcasting?.spells.orEmpty().sortedWith(compareBy({ it.level }, { it.name.lowercase() })).map { SharedLine(it.name, listOf(if (it.level == 0) "Truco" else "Nivel ${it.level}", if (it.prepared) "preparado" else "", it.castingTime, it.range, it.duration).filter { t -> t.isNotBlank() }.joinToString(" · "), strong = it.prepared) }),
    SharedSection("Rasgos", p.features.map { SharedLine(it.name, it.text) }),
    SharedSection("Inventario", e.inventory.items.map { SharedLine(it.name + if (it.quantity != 1) " ×${it.quantity}" else "", if (it.equipped) "Equipado" else "") } + e.inventory.money.filterValues { it != 0 }.map { (coin, n) -> SharedLine(coin, "$n") }),
)

private fun commonSections(e: Entry, p: PlayerProfile, s: StatBlock) = listOf(
    SharedSection("Ataques", s.attacks.map { a -> SharedLine(a.name, listOf(a.bonus, a.damage).filter { it.isNotBlank() }.joinToString(" · ")) }),
    SharedSection("Acciones", p.actions.map { a -> SharedLine(a.name, listOf(a.kind.label, a.roll, a.detail).filter { it.isNotBlank() }.joinToString(" · ")) }),
    SharedSection("Rasgos", p.features.map { SharedLine(it.name, it.text) }),
    SharedSection("Inventario", e.inventory.items.map { SharedLine(it.name + if (it.quantity != 1) " ×${it.quantity}" else "", if (it.equipped) "Equipado" else "") } + e.inventory.money.filterValues { it != 0 }.map { (coin, n) -> SharedLine(coin, "$n") }),
)
