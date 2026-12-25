package app.odin.core.combat

import app.odin.core.Campaign
import app.odin.core.TableView

/** Lo que los jugadores pueden saber de alguien en la pelea: sin PG, sin concentración y sin notas. */
data class PublicFighter(val id: String, val name: String, val health: Health?, val conditions: Set<String>)

/** Una fila de la pantalla de los jugadores. */
data class PublicTurn(val key: String, val active: Boolean, val fighters: List<PublicFighter>)

/** [turns] sin ocultos ni guarida. Si le toca a alguien que no se ve, ninguna fila sale activa. */
data class PublicFight(val round: Int, val paused: Boolean, val turns: List<PublicTurn>)

/** La pelea que se muestra a los jugadores: la que está en curso o, si no, la última que se jugó y está en pausa. */
fun Campaign.publicFight(): PublicFight? {
    val cb = combats.firstOrNull { it.status == CombatStatus.ACTIVE } ?: combats.lastOrNull { it.status == CombatStatus.PAUSED } ?: return null
    // Una ficha privada se ve como en el resto de la vista para la mesa: está ahí, pero no se sabe quién es.
    val secret = entries.filter { it.isPrivate }.mapTo(HashSet()) { it.id }
    val turns = cb.turns().mapNotNull { turn ->
        val seen = turn.filter { !it.hidden && !it.lair }
        if (seen.isEmpty()) null else PublicTurn(
            turn.first().turnKey, turn.first().turnKey == cb.turn,
            seen.map { who -> statsOf(who).let { PublicFighter(who.id, if (who.entryId in secret) TableView.UNKNOWN else who.name, it?.health(), it?.conditions.orEmpty()) } },
        )
    }
    return PublicFight(cb.round, cb.status == CombatStatus.PAUSED, turns)
}
