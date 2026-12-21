package app.odin.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.dp
import app.odin.core.nowMillis
import app.odin.core.update.PackageKind
import app.odin.core.update.Release
import app.odin.core.update.UpdateRun
import app.odin.core.update.Updater
import app.odin.ui.AppState
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YButtonKind
import app.odin.ui.kit.YCheckbox
import app.odin.ui.kit.YDialog
import app.odin.ui.kit.YText
import app.odin.ui.kit.Yg
import kotlinx.coroutines.launch

/** Buscar, bajar y aplicar una versión nueva. La lógica de red y de hash está en [UpdateRun]; aquí solo el estado de la pantalla. */
class UpdateUi(private val app: AppState) {
    /** El release que se ofrece (abre el diálogo). */
    var release by mutableStateOf<Release?>(null)
    var busy by mutableStateOf(false)
    var status by mutableStateOf<String?>(null)
    private var autoDone = false

    /** Al abrir la app: en escritorio, con paquete conocido, una vez al día y nunca durante la Mesa. */
    fun autoCheck() {
        val s = app.settings
        if (autoDone || app.platform.isMobile || !s.updateCheck || app.sessionUi.mesaActive) return
        if (app.platform.packageKind() == PackageKind.UNKNOWN || !Updater.shouldCheck(s.updateLastCheck, nowMillis())) return
        autoDone = true
        checkNow(manual = false)
    }

    fun checkNow(manual: Boolean) {
        if (busy) return
        app.scope.launch {
            busy = true; status = null
            val r = UpdateRun.check(app.platform, APP_VERSION, app.settings.updatePre)
            app.changeAppSettings(app.settings.copy(updateLastCheck = nowMillis()))
            busy = false
            if (r != null) release = r
            else if (manual) status = "No hay una versión más nueva (o no hay internet)."
        }
    }

    fun install(r: Release) {
        val kind = app.platform.packageKind()
        val folder = app.platform.updatesFolder()
        if (folder == null || Updater.pick(r, kind) == null) {
            app.platform.open("https://github.com/${Updater.REPO}/releases/tag/${r.tag}")
            release = null
            return
        }
        app.scope.launch {
            busy = true
            val d = UpdateRun.download(app.platform, r, kind, folder)
            busy = false
            if (d.path == null) { status = d.error; return@launch }
            release = null
            status = if (app.platform.installUpdate(d.path, kind)) "Listo: cierra y vuelve a abrir Ygdrasil para usar la ${Updater.formatVersion(r.tag)}."
            else "No se pudo aplicar la actualización. El paquete verificado quedó en $folder."
        }
    }
}

@Composable
internal fun UpdatesSettings(state: AppState) {
    val s = state.settings
    val ui = state.updates
    if (state.platform.isMobile) {
        YText("Las actualizaciones en el celular llegan en una versión próxima.", style = Yg.type.body)
        return
    }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        YText("Versión instalada: ${Updater.formatVersion(APP_VERSION)}", style = Yg.type.heading)
        YCheckbox(s.updateCheck, { state.changeAppSettings(s.copy(updateCheck = it)) }, "Buscar actualizaciones al abrir (una vez al día)")
        YCheckbox(s.updatePre, { state.changeAppSettings(s.copy(updatePre = it)) }, "Versiones de prueba")
        YText("Las versiones de prueba pueden traer fallos. Solo se ofrecen si las activas.", style = Yg.type.small, color = Yg.c.muted)
        YButton(if (ui.busy) "Buscando…" else "Buscar ahora", { ui.checkNow(manual = true) }, enabled = !ui.busy)
        ui.status?.let { YText(it, style = Yg.type.body) }
    }
}

/** Diálogo de versión nueva con las notas del release. No sale durante la Mesa. */
@Composable
fun UpdateDialog(state: AppState) {
    val ui = state.updates
    val r = ui.release ?: return
    if (state.sessionUi.mesaActive) return
    val manual = state.platform.packageKind().let { Updater.pick(r, it) == null }
    YDialog("Hay una versión nueva", { ui.release = null }, actions = {
        YButton("Ahora no", { ui.release = null })
        YButton(if (manual) "Abrir la página" else if (ui.busy) "Descargando…" else "Actualizar", { ui.install(r) }, enabled = !ui.busy, kind = YButtonKind.FILLED)
    }) {
        YText("${Updater.formatVersion(r.tag)} · tienes la ${Updater.formatVersion(APP_VERSION)}.", style = Yg.type.heading, color = Yg.c.accent)
        if (r.body.isBlank()) YText("Este release no trae notas.") else app.odin.ui.editor.ReadOnlyDocumentView(r.body, state.campaign, {})
        if (manual) YText("Este paquete se actualiza a mano: se abre la página del release.", style = Yg.type.small, color = Yg.c.muted)
        ui.status?.let { YText(it, color = Yg.c.danger) }
    }
}
