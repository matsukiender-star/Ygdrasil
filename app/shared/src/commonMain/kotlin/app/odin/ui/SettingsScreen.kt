package app.odin.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Backup
import androidx.compose.material.icons.outlined.Casino
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Keyboard
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.SystemUpdate
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YIcon
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.YTextField
import app.odin.ui.kit.Yg
import app.odin.ui.settings.AboutSettings
import app.odin.ui.settings.AppearanceSettings
import app.odin.ui.settings.BackupsSettings
import app.odin.ui.settings.BoardSettings
import app.odin.ui.settings.DiceSettings
import app.odin.ui.settings.QuickButtonsSettings
import app.odin.ui.settings.ShortcutsSettings
import app.odin.ui.settings.TableViewSettings
import app.odin.ui.settings.UpdatesSettings
import app.odin.ui.settings.McpConnectionSettings

private enum class SettingsCategory(val title: String, val icon: ImageVector, val options: List<String>) {
    APPEARANCE("Apariencia", Icons.Outlined.Palette, listOf("Fondo base", "Tamaño de letra", "Tono del fondo", "Color de acento", "Colores por categoría")),
    BOARD("Tablero", Icons.Outlined.AccountTree, listOf("Vista del tablero", "Relaciones secretas", "Hilos de pertenencia", "Ver todas las relaciones en el Copo")),
    BAR("Barra y botones", Icons.Outlined.Tune, listOf("Botones rápidos", "Relación", "Sesión", "Buscar", "Notas")),
    DICE("Dados", Icons.Outlined.Casino, listOf("Color de los dados", "Distancias", "Bandeja 3D")),
    SHORTCUTS("Atajos de teclado", Icons.Outlined.Keyboard, listOf("Atajos", "Cambiar tecla", "Volver a los de fábrica")),
    TABLE("Vista para la mesa", Icons.Outlined.Visibility, listOf("Vista para la mesa", "Secretos", "Proyectar a los jugadores")),
    BACKUPS("Datos y respaldos", Icons.Outlined.Backup, listOf("Respaldos", "Carpeta de respaldos", "Restaurar respaldo", "Carpeta de campañas")),
    UPDATES("Actualizaciones", Icons.Outlined.SystemUpdate, listOf("Buscar actualizaciones", "Versiones de prueba", "Buscar ahora")),
    AGENT("Agente de IA", Icons.Outlined.AutoAwesome, listOf("Agente de IA", "Servicios de IA", "Llave", "Modelo", "Ollama", "Permisos por campaña")),
    MCP("Experimental", Icons.Outlined.Hub, listOf("Conexión con IA", "MCP", "Claude Code", "Token", "Puerto", "Solo leer")),
    ABOUT("Acerca de", Icons.Outlined.Info, listOf("Versión", "GPL-3.0", "SRD 5.1", "Créditos")),
}

/** Configuración de la app a pantalla completa, compartida por la repisa y la campaña. */
@Composable
fun SettingsScreen(state: AppState) {
    var category by remember { mutableStateOf(SettingsCategory.entries.firstOrNull { it.name == state.settingsStart } ?: SettingsCategory.APPEARANCE) }
    var query by remember { mutableStateOf("") }
    var showCategory by remember { mutableStateOf(false) }
    val colors = Yg.c

    BoxWithConstraints(Modifier.fillMaxSize().background(colors.bg)) {
        val compact = maxWidth < 760.dp
        Column(Modifier.fillMaxSize()) {
            Row(
                Modifier.fillMaxWidth().background(colors.surface).border(1.dp, colors.line, YShape).padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                YButton("‹ Volver", {
                    state.settingsOpen = false
                    state.capturingShortcut = null
                })
                YText("CONFIGURACIÓN", style = Yg.type.title, color = colors.text, modifier = Modifier.weight(1f))
            }
            YTextField(
                query,
                { query = it },
                Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
                placeholder = "Buscar una opción…",
            )
            val matches = SettingsCategory.entries.flatMap { section ->
                section.options.filter { it.contains(query.trim(), ignoreCase = true) || section.title.contains(query.trim(), ignoreCase = true) }
                    .distinct().map { option -> option to section }
            }.takeIf { query.isNotBlank() }.orEmpty()

            if (query.isNotBlank() && matches.isEmpty()) {
                YText("No encontré opciones con «$query».", color = colors.muted, modifier = Modifier.padding(16.dp))
            } else if (matches.isNotEmpty()) {
                Column(
                    Modifier.fillMaxSize().padding(horizontal = 12.dp).verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    matches.forEach { (option, section) ->
                        SettingsOptionRow(option, section.title, section.icon) {
                            category = section
                            query = ""
                            if (compact) showCategory = true
                        }
                    }
                }
            } else if (compact) {
                if (showCategory) {
                    Column(Modifier.fillMaxSize().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        YButton("‹ Categorías", { showCategory = false })
                        SettingsDetail(category, state, Modifier.weight(1f).fillMaxWidth())
                    }
                } else {
                    SettingsCategoryList(category, Modifier.fillMaxSize().padding(12.dp)) { selected ->
                        category = selected
                        showCategory = true
                    }
                }
            } else {
                Row(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp)) {
                    SettingsCategoryList(category, Modifier.width(230.dp).fillMaxHeight()) { category = it }
                    Spacer(Modifier.width(12.dp))
                    SettingsDetail(category, state, Modifier.weight(1f).fillMaxHeight())
                }
            }
        }
    }
}

@Composable
private fun SettingsCategoryList(selected: SettingsCategory, modifier: Modifier = Modifier, onSelect: (SettingsCategory) -> Unit) {
    Column(
        modifier.clip(YShape).background(Yg.c.surface).border(1.dp, Yg.c.line, YShape).padding(8.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        SettingsCategory.entries.forEach { category ->
            val active = category == selected
            Row(
                Modifier.fillMaxWidth().clip(YShape).background(if (active) Yg.c.accent else Yg.c.surface)
                    .clickable { onSelect(category) }.padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                YIcon(category.icon, null, tint = if (active) Yg.c.onAccent else Yg.c.text)
                YText(category.title, style = Yg.type.label, color = if (active) Yg.c.onAccent else Yg.c.text)
            }
        }
    }
}

@Composable
private fun SettingsDetail(category: SettingsCategory, state: AppState, modifier: Modifier = Modifier) {
    Column(
        modifier.clip(YShape).background(Yg.c.surface).border(1.dp, Yg.c.line, YShape).padding(16.dp)
            .verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            YIcon(category.icon, null, tint = Yg.c.accent)
            YText(category.title.uppercase(), style = Yg.type.title)
        }
        when (category) {
            SettingsCategory.APPEARANCE -> AppearanceSettings(state)
            SettingsCategory.BOARD -> BoardSettings(state)
            SettingsCategory.BAR -> QuickButtonsSettings(state)
            SettingsCategory.DICE -> DiceSettings(state)
            SettingsCategory.SHORTCUTS -> ShortcutsSettings(state)
            SettingsCategory.TABLE -> TableViewSettings(state)
            SettingsCategory.BACKUPS -> BackupsSettings(state)
            SettingsCategory.UPDATES -> UpdatesSettings(state)
            SettingsCategory.AGENT -> app.odin.ui.settings.AgentSettingsView(state)
            SettingsCategory.MCP -> McpConnectionSettings(state)
            SettingsCategory.ABOUT -> AboutSettings(state)
        }
    }
}

@Composable
private fun SettingsOptionRow(label: String, section: String, icon: ImageVector, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(YShape).background(Yg.c.surface).border(1.dp, Yg.c.line, YShape)
            .clickable(onClick = onClick).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        YIcon(icon, null, tint = Yg.c.accent)
        Column(Modifier.weight(1f)) {
            YText(label, style = Yg.type.label)
            YText(section, style = Yg.type.small, color = Yg.c.muted)
        }
    }
}
