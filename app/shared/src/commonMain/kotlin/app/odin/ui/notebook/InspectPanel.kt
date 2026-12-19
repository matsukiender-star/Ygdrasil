package app.odin.ui.notebook

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Casino
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.ui.AppState
import app.odin.ui.DiceTray
import app.odin.ui.EntryReadView
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YText
import app.odin.ui.kit.Yg

/** Panel derecho: pestañas Ficha, PDF, Nota y Dados. Mismo componente que usarán Sesiones y el combate. */
@Composable
fun InspectPanel(state: AppState, ns: NotebookState, c: Campaign) {
    val colors = Yg.c
    Column(Modifier.fillMaxSize().background(colors.surface)) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            InspectTab.entries.forEach { t ->
                val on = ns.inspect == t
                Column(
                    Modifier.weight(1f).clickable(role = Role.Tab) { ns.inspect = t }.padding(vertical = 6.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                ) {
                    YText(t.label, style = Yg.type.label, color = if (on) colors.text else colors.muted, maxLines = 1)
                    Box(Modifier.padding(top = 4.dp).fillMaxWidth().height(2.dp).background(if (on) colors.accent else colors.surface))
                }
            }
        }
        Box(Modifier.fillMaxWidth().height(1.dp).background(colors.line))
        Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            when (ns.inspect) {
                InspectTab.ENTRY -> {
                    val e = state.entry(ns.inspectEntryId)
                    if (e == null) YText("Haz clic en un @ de la página para ver su ficha aquí.", color = colors.muted)
                    else {
                        YButton("Abrir ficha completa", { state.openEntryId = e.id })
                        EntryReadView(state, c, e)
                    }
                }
                InspectTab.PDF -> YText("Abre un PDF desde la Biblioteca", color = colors.muted)
                InspectTab.NOTE -> YText("Aquí van las notas rápidas de la sesión.", color = colors.muted)
                InspectTab.DICE -> {
                    YButton("Tirar dados", { state.diceRollerOpen = true }, icon = Icons.Outlined.Casino)
                    DiceTray(state, Modifier.fillMaxWidth().height(220.dp))
                }
            }
        }
    }
}
