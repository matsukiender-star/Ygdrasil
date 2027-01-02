package app.odin.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import app.odin.ui.kit.LocalEscapeStack
import app.odin.ui.kit.LocalMentionCampaign
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YButtonKind
import app.odin.ui.kit.YDialog
import app.odin.ui.kit.YText
import app.odin.ui.kit.Yg
import app.odin.ui.kit.look
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import app.odin.ui.kit.YgTheme
import app.odin.core.system.BuiltInSystems
import app.odin.core.system.rules
import app.odin.ui.shelf.ShelfScreen

@Composable
fun App(state: AppState) {
    YgTheme(state.settings, state.campaign?.look.takeUnless { state.settingsOpen }) {
        val system = state.campaign?.rules ?: BuiltInSystems.dnd5e2014
        CompositionLocalProvider(LocalEscapeStack provides state.escape, LocalSystem provides system, LocalMentionCampaign provides state.campaign,
            androidx.compose.ui.platform.LocalClipboard provides rememberNotifyingClipboard(state), androidx.compose.ui.platform.LocalClipboardManager provides rememberNotifyingClipboardManager(state), app.odin.ui.notebook.LocalImageLoader provides state::pageImage) {
            Box(Modifier.fillMaxSize().background(Yg.c.bg)) {
                val c = state.campaign
                LaunchedEffect(c?.id) {
                    state.nav.reset()
                    if (c != null) snapshotFlow { state.nav.spot() }.collect { state.nav.onChange(it) }
                }
                when {
                    state.settingsOpen -> SettingsScreen(state)
                    c == null -> ShelfScreen(state)
                    else -> CampaignScreen(state, c)
                }
            }
            if (state.agent.open && !state.tableView && !state.settingsOpen) app.odin.ui.agent.AgentPanel(state)
            DiceSurprise(state)
            if (state.unsavedPrompt != null) UnsavedDialog(state)
            androidx.compose.runtime.LaunchedEffect(state.sessionUi.mesaActive) { state.updates.autoCheck() }
            app.odin.ui.settings.UpdateDialog(state)
            app.odin.ui.settings.WhatsNewDialog(state)
        }
    }
}

/** Si el guardado falla al cerrar o salir, no se pierde nada sin preguntar. */
@Composable
private fun UnsavedDialog(state: AppState) {
    YDialog("No se pudo guardar", onDismiss = { state.cancelUnsaved() }, actions = {
        YButton("Salir sin guardar", { state.leaveWithoutSaving() }, kind = YButtonKind.DANGER)
        YButton("Cancelar", { state.cancelUnsaved() })
        YButton("Reintentar", { state.retryUnsaved() }, kind = YButtonKind.FILLED)
    }) {
        YText("Los últimos cambios de la campaña no se pudieron guardar en el disco.")
        state.lastError?.let { YText(it, color = Yg.c.danger) }
        YText("Revisa que haya espacio libre y vuelve a intentar. Si sales sin guardar, se pierden esos cambios.", color = Yg.c.muted)
    }
}
