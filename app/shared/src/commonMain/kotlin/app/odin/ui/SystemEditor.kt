package app.odin.ui

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.system.*
import app.odin.ui.kit.*
import app.odin.ui.tools.ToolButtons

private const val OWN_ID = "propio"

/** Armar el sistema de esta campaña escribiéndolo, o traerlo de un archivo que alguien compartió. */
@Composable
internal fun SystemEditorDialog(state: AppState, c: Campaign, onDismiss: () -> Unit) {
    val base = c.rules
    var d by remember { mutableStateOf(SystemDraft.of(base)) }
    var error by remember { mutableStateOf<String?>(null) }
    val muted = Yg.c.muted
    fun use(t: SystemTemplate) {
        state.update { it.copy(systemId = t.id, ownSystem = t) }
        state.notify("Esta campaña ya usa «${t.nombre}». Se puede deshacer.")
        onDismiss()
    }
    YDialog("Sistema de la campaña", onDismiss, maxWidth = 760.dp, actions = {
        YButton("Cancelar", onDismiss)
        YButton("Guardar", {
            runCatching { d.build(OWN_ID, base) }.onSuccess(::use).onFailure { error = it.message }
        }, kind = YButtonKind.FILLED)
    }) {
        error?.let { YText(it, color = Yg.c.danger) }
        ToolButtons {
            YButton("Traer de un archivo", {
                state.platform.pickOpenFile("Sistema de Ygdrasil", listOf("json")) { path ->
                    if (path != null) runCatching { SystemRegistry.checked(SystemRegistry.parse(state.platform.readText(path))) }
                        .onSuccess { t -> if (t.isGeneric) use(t.copy(id = OWN_ID)) else error = "Ese archivo es de D&D, que ya viene en la app." }.onFailure { error = it.message }
                }
            })
            YButton("Guardar en un archivo", {
                runCatching { d.build(systemId(d.name).ifBlank { OWN_ID }, base) }.onFailure { error = it.message }.onSuccess { t ->
                    state.platform.pickSaveFile("Sistema para compartir", "${t.id}.json") { path ->
                        if (path != null) runCatching { state.platform.writeText(path, SystemRegistry.write(t)) }.onSuccess { state.notify("Listo. Quien lo reciba lo abre desde esta misma ventana.") }.onFailure { error = it.message }
                    }
                }
            })
        }
        YText("Un dato por renglón. En las fórmulas pueden usar los nombres que escribieron, números, + − * /, min, max, floor, ceil y dados.", style = Yg.type.small, color = muted)
        YTextField(d.name, { d = d.copy(name = it) }, Modifier.fillMaxWidth(), label = "Nombre")
        Side({ m -> YTextField(d.hp, { d = d.copy(hp = it) }, m, label = "Cómo se llama la vida") }, { m -> YTextField(d.armor, { d = d.copy(armor = it) }, m, label = "Cómo se llama la defensa") })
        Side({ m -> YTextField(d.check, { d = d.copy(check = it) }, m, label = "Dado de una prueba", placeholder = "1d20, 2d6, 1d100") }, { m -> YTextField(d.initiative, { d = d.copy(initiative = it) }, m, label = "Iniciativa", placeholder = "1d20 + Agilidad") })
        YCheckbox(d.under, { d = d.copy(under = it) }, "Se gana sacando el valor o menos (como en los juegos d100)")
        Side({ m -> Lines("Atributos", "Cuerpo = 2\nAgilidad = 2", d.attributes, m) { d = d.copy(attributes = it) } }, { m -> Lines("Habilidades", "Sigilo = Agilidad\nEsquivar = Agilidad * 2", d.skills, m) { d = d.copy(skills = it) } })
        YTextField(d.modifier, { d = d.copy(modifier = it) }, Modifier.fillMaxWidth(), label = "Modificador de un atributo (opcional)", placeholder = "floor((valor - 10) / 2)")
        Side({ m -> Lines("Valores calculados", "Carga = Cuerpo * 5", d.derived, m) { d = d.copy(derived = it) } }, { m -> Lines("Recursos", "Suerte = 3 | Descanso", d.resources, m) { d = d.copy(resources = it) } })
        Side({ m -> Lines("Descansos (y cuánta vida dan)", "Descanso = todo", d.rests, m) { d = d.copy(rests = it) } }, { m -> Lines("Datos de la hoja", "Motivación\nApariencia = largo", d.fields, m) { d = d.copy(fields = it) } })
        Lines("Estados", "Aturdido = Pierde su turno.", d.states, Modifier.fillMaxWidth()) { d = d.copy(states = it) }
    }
}

@Composable
private fun Side(a: @Composable (Modifier) -> Unit, b: @Composable (Modifier) -> Unit) = Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { a(Modifier.weight(1f)); b(Modifier.weight(1f)) }

@Composable
private fun Lines(label: String, example: String, text: String, modifier: Modifier, onChange: (String) -> Unit) =
    YTextField(text, onChange, modifier, label = label, placeholder = example, singleLine = false)
