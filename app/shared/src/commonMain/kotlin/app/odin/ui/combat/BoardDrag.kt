package app.odin.ui.combat

import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import app.odin.core.Category
import app.odin.core.Entry
import app.odin.core.combat.jsText
import app.odin.core.combat.sizeCells
import app.odin.ui.AppState

/**
 * Arrastrar de la lista al mapa. Todo va en coordenadas de la pantalla, porque la lista y el mapa pueden estar en ventanas distintas.
 * El mapa es un navegador que tapa lo que dibuje Compose: la marca de dónde cae la pinta la página.
 */
class BoardDrag(private val app: AppState) {
    /** El hueco del mapa. Se le pregunta dónde está hasta que hace falta: su ventana se puede mover. */
    var map: LayoutCoordinates? = null
    var entryId by mutableStateOf<String?>(null); private set
    /** El puntero está sobre el mapa. */
    var over by mutableStateOf(false); private set

    /** Punto del mapa en fracciones (0 a 1), o null si [screen] cae fuera. */
    private fun spot(screen: Offset): Offset? {
        val m = map?.takeIf { it.isAttached && it.size.width > 0 && it.size.height > 0 } ?: return null
        val p = screen - m.positionOnScreen()
        return Offset(p.x / m.size.width, p.y / m.size.height).takeIf { it.x in 0f..1f && it.y in 0f..1f }
    }

    fun move(e: Entry, screen: Offset) {
        entryId = e.id
        val at = spot(screen)
        if (at != null) app.combatUi.command("over(${at.x}, ${at.y}, ${sizeCells(e.stats?.size.orEmpty())}, ${jsText(e.name)})")
        else if (over) app.combatUi.command("leave()")
        over = at != null
    }

    fun cancel() {
        if (over) app.combatUi.command("leave()")
        entryId = null; over = false
    }

    /** Suelta a [e]: si es un PJ que ya pelea, su ficha se mueve ahí; los demás entran a la pelea en ese lugar. */
    fun drop(e: Entry, screen: Offset) {
        val at = spot(screen)
        cancel()
        if (at == null) return
        val ui = app.combatUi
        val fight = ui.boardId ?: return
        fun people() = app.campaign?.combats?.firstOrNull { it.id == fight }?.combatants.orEmpty()
        val before = people()
        val id = before.firstOrNull { e.category == Category.PLAYER && it.entryId == e.id }?.id ?: run {
            if (ui.openId != fight) ui.open(fight)
            ui.add(e, 1, false)
            val known = before.mapTo(HashSet()) { it.id }
            people().firstOrNull { it.id !in known }?.id
        } ?: return
        ui.command("put(${jsText(id)}, ${at.x}, ${at.y})")
    }
}

/** El renglón se puede arrastrar al mapa; un clic sigue haciendo lo suyo. */
internal fun Modifier.dragToBoard(drag: BoardDrag, entry: Entry): Modifier = composed {
    val current by rememberUpdatedState(entry)
    val place = remember { arrayOfNulls<LayoutCoordinates>(1) }
    onGloballyPositioned { place[0] = it }.pointerInput(entry.id) {
        var at = Offset.Zero
        fun screen() = place[0]?.takeIf { it.isAttached }?.localToScreen(at)
        detectDragGestures(
            onDragStart = { at = it; screen()?.let { p -> drag.move(current, p) } },
            onDragEnd = { screen()?.let { p -> drag.drop(current, p) } ?: drag.cancel() },
            onDragCancel = { drag.cancel() },
            onDrag = { change, _ -> change.consume(); at = change.position; screen()?.let { p -> drag.move(current, p) } },
        )
    }
}
