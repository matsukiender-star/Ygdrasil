package app.odin.ui.settings

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.odin.core.agent.*
import app.odin.ui.AppState
import app.odin.ui.kit.*

/** Los servicios de IA del DM (con su llave o locales) y qué puede hacer el agente en cada campaña. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun AgentSettingsView(state: AppState) {
    val ui = state.agent
    if (state.platform.secrets() == null) return YText("El agente solo está en la app de escritorio.")
    YText("Un ayudante que lee la campaña, contesta dudas y propone fichas y páginas. Se abre con el botón de la barra de arriba. Viene sin ningún servicio: ustedes ponen el suyo.")
    YText("Función en prueba. Lo que el agente lea se manda al servicio elegido; con Ollama o LM Studio todo se queda en esta computadora.", style = Yg.type.small, color = Yg.c.muted)
    ui.settings.providers.forEach { p -> key(p.id) { Provider(ui, p) } }
    YText("Agregar un servicio", style = Yg.type.heading)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AiPresets.all.forEach { preset -> YButton(preset.name, { ui.addProvider(preset) }) }
    }
    YDivider()
    YText("Conectores", style = Yg.type.heading)
    YText("Otros servidores MCP que el agente puede usar, por su dirección web. Los cambios valen desde la siguiente conversación.", color = Yg.c.muted)
    ui.settings.connectors.forEach { c -> key(c.id) { Connector(ui, c) } }
    YButton("Agregar un conector", { ui.addConnector() })
    YDivider()
    YText("Permisos por campaña", style = Yg.type.heading)
    YText("De fábrica, el agente pregunta antes de cada cambio.", color = Yg.c.muted)
    val open = state.campaign
    (listOfNotNull(open) + state.campaigns.filter { it.id != open?.id }).forEach { c ->
        val perm = ui.settings.permission(c.id)
        fun set(x: AgentPermission) = ui.change { it.copy(campaigns = it.campaigns + (c.id to x)) }
        Column(Modifier.fillMaxWidth().border(1.dp, Yg.c.line, YShape).padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            YPicker(c.name, perm.access.label, AgentAccess.entries, { it.label }, { set(perm.copy(access = it)) }, Modifier.widthIn(max = 420.dp).fillMaxWidth())
            YText(perm.access.help, style = Yg.type.small, color = Yg.c.muted)
            if (perm.access != AgentAccess.OFF) YCheckbox(perm.noSecrets, { set(perm.copy(noSecrets = it)) }, "No enseñarle los secretos")
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Provider(ui: app.odin.ui.agent.AgentUi, p: AiProvider) {
    LaunchedEffect(p.id) { ui.checkKey(p) }
    var keyText by remember { mutableStateOf("") }
    val active = ui.settings.provider?.id == p.id
    Column(Modifier.fillMaxWidth().border(if (active) 2.dp else 1.dp, if (active) Yg.c.accent else Yg.c.line, YShape).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            YText(p.name.ifBlank { "Servicio" }, Modifier.weight(1f), style = Yg.type.heading)
            if (active) YText("En uso", color = Yg.c.accent) else YButton("Usar este", { ui.change { it.copy(current = p.id) } })
            YButton("Quitar", { ui.removeProvider(p) })
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            YTextField(p.name, { ui.saveProvider(p.copy(name = it)) }, Modifier.width(200.dp), label = "Nombre")
            YTextField(p.url, { ui.saveProvider(p.copy(url = it.trim())) }, Modifier.width(360.dp), label = "Dirección")
            YPicker("Tipo", p.wire.label, Wire.entries, { it.label }, { ui.saveProvider(p.copy(wire = it)) }, Modifier.width(220.dp))
        }
        AiUrl.problem(p.url)?.let { YText(it, color = Yg.c.danger) }
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            YTextField(keyText, { keyText = it }, Modifier.width(360.dp), label = when { ui.hasKey[p.id] == true -> "Llave (ya hay una guardada)"; AiUrl.isLocal(p.url) -> "Llave (los locales casi nunca piden)"; else -> "Llave" }, placeholder = if (ui.hasKey[p.id] == true) "••••••••" else null, hidden = true)
            YButton("Guardar llave", { ui.setKey(p, keyText); keyText = "" }, enabled = keyText.isNotBlank())
            if (ui.hasKey[p.id] == true) YButton("Borrar llave", { ui.setKey(p, null) })
        }
        Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            YTextField(p.model, { ui.saveProvider(p.copy(model = it.trim())) }, Modifier.width(360.dp), label = "Modelo")
            val list = ui.models[p.id].orEmpty()
            if (list.isNotEmpty()) YPicker(null, "Elegir de la lista", list, { it }, { ui.saveProvider(p.copy(model = it)) }, Modifier.width(220.dp))
            YButton("Probar y ver modelos", { ui.loadModels(p) })
        }
        if (active) ui.providerNote?.let { YText(it, color = Yg.c.muted) }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Connector(ui: app.odin.ui.agent.AgentUi, c: AgentConnector) {
    var keyText by remember { mutableStateOf("") }
    Column(Modifier.fillMaxWidth().border(1.dp, Yg.c.line, YShape).padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            YTextField(c.name, { ui.saveConnector(c.copy(name = it)) }, Modifier.width(200.dp), label = "Nombre del conector")
            YTextField(c.url, { ui.saveConnector(c.copy(url = it.trim())) }, Modifier.width(360.dp), label = "Dirección del conector")
            YPicker("Permiso", c.access.label, ConnectorAccess.entries, { it.label }, { ui.saveConnector(c.copy(access = it)) }, Modifier.width(260.dp))
        }
        AiUrl.problem(c.url)?.let { YText(it, color = Yg.c.danger) }
        FlowRow(itemVerticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            YTextField(keyText, { keyText = it }, Modifier.width(300.dp), label = "Llave, si la pide", hidden = true)
            YButton("Guardar llave", { ui.setConnectorKey(c, keyText); keyText = "" }, enabled = keyText.isNotBlank())
            YButton("Probar", { ui.testConnector(c) })
            YButton("Quitar", { ui.removeConnector(c) })
        }
        ui.connectorNotes[c.id]?.let { YText(it, color = Yg.c.muted) }
    }
}
