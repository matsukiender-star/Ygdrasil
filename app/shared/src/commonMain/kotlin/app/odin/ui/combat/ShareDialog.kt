package app.odin.ui.combat

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.odin.core.sharable
import app.odin.ui.AppState
import app.odin.ui.kit.*

/** Quien sirve la hoja a los celulares de la misma red; solo hay en computadora. */
interface ShareHost {
    val running: Boolean
    /** Empieza a compartir la campaña abierta. Devuelve el motivo si no se pudo. */
    fun start(): String?
    fun stop()
    /** Direcciones de esta computadora en la red, primero la que se usa para salir. */
    val addresses: List<String>
    /** Enlace personal de [entryId]: quien lo tenga ve los turnos y esa hoja. */
    fun link(entryId: String, address: String): String
    /** Cuadros del código QR, por renglones; true es oscuro. */
    fun qr(text: String): List<BooleanArray>
}

/** Compartir con los jugadores: se prende a mano y cada quien escanea el código de su personaje. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ShareDialog(state: AppState, host: ShareHost, onDismiss: () -> Unit) {
    val c = state.campaign ?: return onDismiss()
    val people = c.sharable()
    var on by remember { mutableStateOf(host.running) }
    var problem by remember { mutableStateOf<String?>(null) }
    var who by remember { mutableStateOf(people.firstOrNull()?.id) }
    val addresses = remember(on) { host.addresses }
    var address by remember(addresses) { mutableStateOf(addresses.firstOrNull()) }
    YDialog("Hojas en el celular", onDismiss, actions = { YButton("Cerrar", onDismiss) }) {
        YText("Los jugadores conectados a tu misma red ven en su celular los turnos y la hoja de su personaje. No pueden cambiar nada.")
        if (people.isEmpty()) return@YDialog YText("Esta campaña todavía no tiene personajes que compartir.", color = Yg.c.muted)
        YButton(if (on) "Dejar de compartir" else "Compartir", {
            problem = if (on) { host.stop(); null } else host.start()
            on = host.running
        }, kind = if (on) YButtonKind.OUTLINE else YButtonKind.FILLED)
        problem?.let { YText(it, color = Yg.c.danger) }
        val at = address
        if (on && at == null) YText("Esta computadora no está conectada a ninguna red.", color = Yg.c.danger)
        if (on && at != null) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                people.forEach { e -> YButton(e.name, { who = e.id }, kind = if (e.id == who) YButtonKind.FILLED else YButtonKind.OUTLINE) }
            }
            people.firstOrNull { it.id == who }?.let { e ->
                val link = host.link(e.id, at)
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    QrCode(remember(link) { host.qr(link) }, "Código QR de ${e.name}", Modifier.size(220.dp))
                    Column(Modifier.weight(1f), Arrangement.spacedBy(8.dp)) {
                        YText("Escanea el código con la cámara para abrir la hoja de ${e.name}.")
                        SelectionContainer { YText(link, style = Yg.type.small, color = Yg.c.muted) }
                        if (addresses.size > 1) YPicker("Si no abre, prueba otra dirección", at, addresses, { it }, { address = it })
                    }
                }
            }
            YText("Quien tenga el código ve esa hoja; los códigos cambian cada vez que compartes. Úsalo en una red de confianza: va sin cifrar.", style = Yg.type.small, color = Yg.c.muted)
        }
    }
}

/** Siempre negro sobre blanco y con su margen, sin importar el tema: así lo leen todas las cámaras. */
@Composable
internal fun QrCode(rows: List<BooleanArray>, description: String, modifier: Modifier) = Canvas(modifier.semantics { contentDescription = description }) {
    drawRect(Color.White)
    val side = size.minDimension / (rows.size + 2 * QUIET)
    rows.forEachIndexed { y, row -> row.forEachIndexed { x, dark -> if (dark) drawRect(Color.Black, Offset((x + QUIET) * side, (y + QUIET) * side), Size(side + .5f, side + .5f)) } }
}

private const val QUIET = 4
