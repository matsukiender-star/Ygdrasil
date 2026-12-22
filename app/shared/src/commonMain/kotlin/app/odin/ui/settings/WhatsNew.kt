package app.odin.ui.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.unit.dp
import app.odin.ui.AppState
import app.odin.ui.MarkdownText
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YButtonKind
import app.odin.ui.kit.YDialog

/**
 * ¿Toca enseñar las novedades? Solo si la app trae sus notas y ya se había abierto otra versión. Vacío = ajustes de
 * fábrica sin archivo (pruebas): no sale. SettingsStore pone la versión actual en una instalación nueva.
 */
internal fun whatsNewPending(lastSeen: String, notes: String?): Boolean = notes != null && lastSeen.isNotEmpty() && lastSeen != APP_VERSION

/** Ventana de novedades al abrir una versión nueva por primera vez (como en Sumizuri). */
@Composable
internal fun WhatsNewDialog(state: AppState) {
    val notes = remember { state.platform.releaseNotes() }
    if (!whatsNewPending(state.settings.lastSeenVersion, notes)) return
    val close = { state.changeAppSettings(state.settings.copy(lastSeenVersion = APP_VERSION)) }
    YDialog("Novedades de la $APP_VERSION", close, maxWidth = 680.dp, actions = {
        YButton("Entendido", close, kind = YButtonKind.FILLED)
    }) { MarkdownText(remember(notes) { forDialog(notes!!) }) }
}

/** La nota es texto plano (también va a GitHub): las líneas «Sección:» se vuelven títulos y se quitan los `código`. */
internal fun forDialog(notes: String): String = notes.lines().joinToString("\n") { line ->
    if (line.endsWith(":") && !line.startsWith("-") && !line.startsWith("#")) "### " + line.dropLast(1) else line
}.replace("`", "")
