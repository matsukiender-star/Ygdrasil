@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package app.odin.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.odin.core.AppSettings
import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.DistanceUnit
import app.odin.core.UiScale
import app.odin.core.QuickButtonAction
import app.odin.core.nowMillis
import app.odin.core.pickableColors
import app.odin.ui.kit.Accent
import app.odin.ui.kit.Backdrop
import app.odin.ui.kit.BaseTheme
import app.odin.ui.kit.CampaignTheme
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YDialog
import app.odin.ui.kit.YPicker
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.Yg
import app.odin.ui.kit.cat

/**
 * Configuración (etapa 7): apariencia, colores por categoría, dados y distancias, atajos, vista para la mesa,
 * tema de la campaña (etapa 8) y datos y respaldos. Todo se guarda al momento.
 */
@Composable
fun SettingsDialog(state: AppState, c: Campaign? = null) {
    val s = state.settings
    fun set(ns: AppSettings) = state.changeAppSettings(ns)
    val colors = Yg.c
    YDialog(title = "Configuración", onDismiss = { state.settingsOpen = false; state.capturingShortcut = null }, actions = {
        YButton("Listo", { state.settingsOpen = false; state.capturingShortcut = null })
    }) {
        Column(Modifier.fillMaxWidth().height(560.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SectionTitle("Apariencia")
            FlowRow(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                YPicker("Fondo base", s.base.label, BaseTheme.entries, { it.label }, { set(s.copy(base = it)) })
                YPicker("Tamaño", s.scale.label, UiScale.entries, { it.label }, { set(s.copy(scale = it)) })
                YPicker("Tono del fondo", s.backdrop.label, Backdrop.entries, { it.label }, { set(s.copy(backdrop = it)) })
            }
            YText("Color de acento (todos se leen bien en negro y en blanco)", style = Yg.type.small, color = colors.muted)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Accent.entries.forEach { a ->
                    Swatch(Color(if (colors.isDark) a.dark else a.light), a.label, s.accent == a) { set(s.copy(accent = a)) }
                }
            }

            if (c != null) {
                SectionTitle("Tema de esta campaña")
                YText("Si la campaña tiene tema, manda sobre el fondo y el acento de arriba. Cada campaña puede tener el suyo.", style = Yg.type.small, color = colors.muted)
                YPicker(null, c.theme?.label ?: "Sin tema (el de la app)", listOf<CampaignTheme?>(null) + CampaignTheme.entries, { it?.label ?: "Sin tema (el de la app)" }, { t ->
                    state.update { it.copy(theme = t, updatedAt = nowMillis()) }
                })
            }

            SectionTitle("Colores por categoría")
            Category.entries.forEach { cat ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    YText(cat.plural, style = Yg.type.label, color = colors.text, modifier = Modifier.width(110.dp))
                    FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        val current = s.categoryColors[cat] ?: cat.color
                        pickableColors.forEach { col ->
                            Swatch(Color(col), null, current == col, small = true) {
                                set(s.copy(categoryColors = if (col == cat.color) s.categoryColors - cat else s.categoryColors + (cat to col)))
                            }
                        }
                    }
                    Box(Modifier.size(18.dp).clip(CircleShape).background(Yg.cat(cat)))
                }
            }

            SectionTitle("Dados y distancias")
            YText("Color de los dados", style = Yg.type.small, color = colors.muted)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Swatch(colors.accent, "Acento", s.diceColor == null) { set(s.copy(diceColor = null)) }
                pickableColors.forEach { col -> Swatch(Color(col), null, s.diceColor == col, small = true) { set(s.copy(diceColor = col)) } }
            }
            YPicker("Distancias", s.distance.label, DistanceUnit.entries, { it.label }, { set(s.copy(distance = it)) })
            YText("Se guardan en pies; 1 casilla = 5 pies y 1 pie = 0.3 m.", style = Yg.type.small, color = colors.muted)

            SectionTitle("Botones rápidos")
            YText("El d20 queda al centro. Elige hasta dos acciones a cada lado.", style = Yg.type.small, color = colors.muted)
            val quickButtons = s.quickButtons.take(4).let { it + List(4 - it.size) { QuickButtonAction.EMPTY } }
            listOf("Izquierda · exterior", "Izquierda · interior", "Derecha · interior", "Derecha · exterior").forEachIndexed { index, label ->
                YPicker(
                    label,
                    quickButtons[index].label,
                    QuickButtonAction.entries,
                    { it.label },
                    { selected ->
                        val updated = quickButtons.toMutableList().also { it[index] = selected }
                        set(s.copy(quickButtons = updated))
                    },
                )
            }

            SectionTitle("Atajos de teclado")
            val bindings = Shortcuts.bindings(s.shortcuts)
            ShortcutAction.entries.forEach { action ->
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    YText(action.label, style = Yg.type.body, color = colors.text, modifier = Modifier.weight(1f))
                    val capturing = state.capturingShortcut == action
                    YText(
                        if (capturing) "Presiona la tecla…" else Shortcuts.describe(bindings.getValue(action)),
                        style = Yg.type.label,
                        color = if (capturing) colors.accent else colors.text,
                    )
                    YButton(if (capturing) "Cancelar" else "Cambiar", { state.capturingShortcut = if (capturing) null else action })
                }
            }
            if (s.shortcuts.isNotEmpty()) YButton("Volver a los de fábrica", { set(s.copy(shortcuts = emptyMap())) })

            SectionTitle("Vista para la mesa")
            YText(
                "Para proyectar la app a los jugadores: lo marcado como secreto sale como \"???\", las relaciones secretas no se ven y no se puede editar. También con el botón del ojo arriba.",
                style = Yg.type.small,
                color = colors.muted,
            )
            YButton(if (state.tableView) "Salir de la vista para la mesa" else "Entrar a la vista para la mesa", { state.settingsOpen = false; state.toggleTableView() })

            if (c != null) {
                SectionTitle("Datos y respaldos")
                BackupSection(state, c)
            }
        }
    }
}

/** Muestra de color que se elige con un clic; la elegida lleva doble borde. */
@Composable
private fun Swatch(color: Color, label: String?, selected: Boolean, small: Boolean = false, onClick: () -> Unit) {
    val colors = Yg.c
    Row(
        Modifier.clip(YShape).border(if (selected) 2.dp else 1.dp, if (selected) colors.text else colors.line, YShape)
            .clickable(role = Role.Button, onClick = onClick)
            .semantics { contentDescription = (label ?: "Color") + if (selected) " (elegido)" else "" }
            .padding(if (small) 3.dp else 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Box(Modifier.size(if (small) 18.dp else 22.dp).clip(CircleShape).background(color))
        if (label != null) YText(label, style = Yg.type.label, color = colors.text)
    }
}
