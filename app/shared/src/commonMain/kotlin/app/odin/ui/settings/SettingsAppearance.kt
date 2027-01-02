@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package app.odin.ui.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.odin.core.Category
import app.odin.core.UiScale
import app.odin.core.pickableColors
import app.odin.ui.AppState
import app.odin.ui.kit.Accent
import app.odin.ui.kit.Backdrop
import app.odin.ui.kit.BaseTheme
import app.odin.ui.kit.YCheckbox
import app.odin.ui.kit.YPicker
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.Yg
import app.odin.ui.kit.cat

@Composable
internal fun AppearanceSettings(state: AppState) {
    val settings = state.settings
    val colors = Yg.c
    YPicker("Fondo base", settings.base.label, BaseTheme.entries, { it.label }, { state.changeAppSettings(settings.copy(base = it)) })
    YPicker("Tamaño de letra", settings.scale.label, UiScale.entries, { it.label }, { state.changeAppSettings(settings.copy(scale = it)) })
    YPicker("Tono del fondo", settings.backdrop.label, Backdrop.entries, { it.label }, { state.changeAppSettings(settings.copy(backdrop = it)) })
    YCheckbox(settings.reduceMotion, { state.changeAppSettings(settings.copy(reduceMotion = it)) }, "Reducir movimiento: sin giros ni animaciones")
    YPicker(
        "Editor de la Libreta",
        if (settings.useNativeEditor) "Nativo (Compose)" else "Web (respaldo)",
        listOf(true, false),
        { if (it) "Nativo (Compose)" else "Web (respaldo)" },
        { state.changeAppSettings(settings.copy(useNativeEditor = it)) },
    )
    YText("Color de acento", style = Yg.type.small, color = colors.muted)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Accent.entries.forEach { accent ->
            SettingsSwatch(
                Color(if (colors.isDark) accent.dark else accent.light),
                accent.label,
                settings.accent == accent,
            ) { state.changeAppSettings(settings.copy(accent = accent)) }
        }
    }
    YText("Colores por categoría", style = Yg.type.heading)
    Category.entries.forEach { category ->
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            YText(category.plural, style = Yg.type.label, color = colors.text, modifier = Modifier.width(110.dp))
            FlowRow(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                val current = settings.categoryColors[category] ?: category.color
                pickableColors.forEach { value ->
                    SettingsSwatch(Color(value), null, current == value, small = true) {
                        val next = if (value == category.color) settings.categoryColors - category
                        else settings.categoryColors + (category to value)
                        state.changeAppSettings(settings.copy(categoryColors = next))
                    }
                }
            }
            Box(Modifier.size(18.dp).clip(CircleShape).background(Yg.cat(category)))
        }
    }
}

@Composable
internal fun SettingsSwatch(color: Color, label: String?, selected: Boolean, small: Boolean = false, onClick: () -> Unit) {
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
