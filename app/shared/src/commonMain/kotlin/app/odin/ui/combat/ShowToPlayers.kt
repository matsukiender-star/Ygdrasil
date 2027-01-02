package app.odin.ui.combat

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.odin.core.nowMillis
import app.odin.ui.AppState
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YButtonKind

/** Botón para que los jugadores vean [relative] (ruta dentro de la campaña) en su ventana. No sale si no hay imagen ni en la vista para la mesa. */
@Composable
internal fun ShowToPlayers(state: AppState, relative: String?, text: String = "Enseñar a los jugadores", modifier: Modifier = Modifier) {
    if (relative == null || !state.platform.multiWindow || state.tableView) return
    val ui = state.combatUi
    val shown = ui.shownImage == relative && ui.playersLook
    YButton(if (shown) "Dejar de enseñar" else text, { ui.showImage(if (shown) null else relative) }, modifier, if (shown) YButtonKind.FILLED else YButtonKind.OUTLINE, Icons.Outlined.Visibility)
}

/** Elige una imagen de la computadora, la copia a la campaña y se la enseña a los jugadores. */
internal fun AppState.pickImageForPlayers() {
    val c = campaign ?: return
    platform.pickOpenFile("Imagen para los jugadores", listOf("png", "jpg", "jpeg", "webp")) { path ->
        if (path == null) return@pickOpenFile
        if (runCatching { platform.loadImage(path) }.getOrNull() == null) return@pickOpenFile notify("No se pudo abrir esa imagen")
        runCatching { repo.storeFile(c.id, "imagenes", "${nowMillis()}-${platform.displayName(path)}", platform.readBytes(path)) }
            .onSuccess { combatUi.showImage(it) }
            .onFailure { notify("No se pudo copiar la imagen: ${it.message}") }
    }
}
