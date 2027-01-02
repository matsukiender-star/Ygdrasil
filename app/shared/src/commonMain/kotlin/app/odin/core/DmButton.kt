package app.odin.core

import kotlinx.serialization.Serializable

@Serializable
enum class DmButtonKind(val label: String) { ROLL("Tirada"), TABLE("Tabla al azar"), ENTRY("Ficha"), SOUND("Sonido") }

/**
 * Un botón de la barra del DM. [value] es lo que usa: la tirada («1d20+5», o varias: «Ataque: 1d20+5; Daño: 2d6+3») o el id
 * de la ficha, la tabla o el sonido. [hidden] es una tirada que la mesa no ve.
 */
@Serializable
data class DmButton(val id: String, val name: String, val kind: DmButtonKind = DmButtonKind.ROLL, val value: String = "", val hidden: Boolean = false)

object DmButtons {
    /** Las tiradas de un botón como (nombre, fórmula). Lo que no es una tirada se queda fuera. */
    fun rolls(name: String, value: String): List<Pair<String, String>> = value.split(';').mapNotNull { part ->
        val formula = part.substringAfterLast(':').trim()
        val own = part.substringBeforeLast(':', "").trim()
        DiceFormula.parse(formula)?.let { listOf(name.trim(), own).filter(String::isNotEmpty).joinToString(": ") to formula }
    }

    /** null si el botón sirve; si no, por qué. */
    fun problem(c: Campaign, b: DmButton): String? = when (b.kind) {
        DmButtonKind.ROLL -> "Escribe una tirada, por ejemplo 2d6+3".takeIf { rolls(b.name, b.value).size < b.value.split(';').size }
        DmButtonKind.TABLE -> "Esa tabla ya no está".takeIf { c.tables.none { it.id == b.value } }
        DmButtonKind.ENTRY -> "Esa ficha ya no está".takeIf { c.entries.none { it.id == b.value } }
        DmButtonKind.SOUND -> "Ese sonido ya no está".takeIf { c.sounds.none { it.id == b.value } }
    }

    /** Fija o quita de la barra la ficha [e]. */
    fun togglePin(c: Campaign, e: Entry): Campaign =
        if (isPinned(c, e.id)) c.copy(buttons = c.buttons.filterNot { it.kind == DmButtonKind.ENTRY && it.value == e.id })
        else c.copy(buttons = c.buttons + DmButton(newId("bot"), e.name, DmButtonKind.ENTRY, e.id))

    fun isPinned(c: Campaign, entryId: String) = c.buttons.any { it.kind == DmButtonKind.ENTRY && it.value == entryId }
}
