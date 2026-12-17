package app.odin.ui

import androidx.compose.runtime.Composable
import app.odin.core.Entry
import app.odin.core.PlayerProfile
import app.odin.ui.kit.YTextField

/** Datos propios del personaje jugador (PJ). PG, CA, atributos y nivel van en StatBlockSection. */
@Composable
fun PlayerSection(e: Entry, save: (Entry) -> Unit) {
    val p = e.player ?: PlayerProfile()
    fun set(np: PlayerProfile) = save(e.copy(player = np))
    SectionTitle("Jugador")
    YTextField(
        p.playerName,
        { set(p.copy(playerName = it)) },
        label = "Nombre del jugador",
        placeholder = "Quién lo lleva en la mesa",
    )
    YTextField(
        p.race,
        { set(p.copy(race = it)) },
        label = "Raza",
        placeholder = "Humano, elfo, tiefling…",
    )
}
