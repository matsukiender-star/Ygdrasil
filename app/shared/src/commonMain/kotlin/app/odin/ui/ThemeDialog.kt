package app.odin.ui

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.nowMillis
import app.odin.ui.kit.*
import app.odin.ui.settings.SettingsSwatch
import app.odin.ui.tools.ToolButtons

/** El tema propio de la campaña: se ve en vivo mientras se arma, y se guarda o se abre de un archivo. */
@Composable
internal fun OwnThemeDialog(state: AppState, c: Campaign, onDismiss: () -> Unit) {
    val t = c.ownTheme ?: c.theme.let { OwnTheme("", it?.backdrop ?: state.settings.backdrop, it?.accent ?: state.settings.accent, it?.texture) }
    fun save(n: OwnTheme) = state.update("theme") { it.copy(ownTheme = n, updatedAt = nowMillis()) }
    YDialog("Tema propio", onDismiss, actions = { YButton("Listo", onDismiss, kind = YButtonKind.FILLED) }) {
        YTextField(t.name, { save(t.copy(name = it)) }, Modifier.fillMaxWidth(), label = "Nombre")
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            YPicker("Fondo", t.backdrop.label, Backdrop.entries, { it.label }, { save(t.copy(backdrop = it)) })
            YPicker("Textura", ThemeFile.textureLabel(t.texture), ThemeFile.textures, { ThemeFile.textureLabel(it) }, { save(t.copy(texture = it)) })
        }
        YText("Color de acento", style = Yg.type.small, color = Yg.c.muted)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Accent.entries.forEach { a -> SettingsSwatch(Color(if (Yg.c.isDark) a.dark else a.light), a.label, t.accent == a) { save(t.copy(accent = a)) } }
        }
        YTextField(t.author, { save(t.copy(author = it)) }, Modifier.fillMaxWidth(), label = "Autor (opcional, para compartirlo)")
        ToolButtons {
            YButton("Guardar en un archivo", {
                val name = t.label.replace(Regex("""[\\/:*?"<>|]"""), " ").trim()
                state.platform.pickSaveFile("Guardar el tema", "$name.${ThemeFile.EXTENSION}") { p ->
                    if (p != null) runCatching { state.platform.writeText(p, ThemeFile.write(t)) }.onSuccess { state.notify("Tema guardado") }.onFailure { state.notify("No se pudo guardar: ${it.message}") }
                }
            })
            YButton("Abrir un tema", {
                state.platform.pickOpenFile("Tema de Ygdrasil", listOf(ThemeFile.EXTENSION, "json")) { p ->
                    if (p != null) runCatching { ThemeFile.read(state.platform.readText(p)) }.onSuccess(::save).onFailure { state.notify(it.message ?: "No se pudo abrir el tema") }
                }
            })
            if (c.ownTheme != null) YButton("Quitar", { state.update { it.copy(ownTheme = null, updatedAt = nowMillis()) }; onDismiss() })
        }
    }
}
