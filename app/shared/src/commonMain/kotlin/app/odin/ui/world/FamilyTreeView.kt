package app.odin.ui.world

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.Category
import app.odin.core.Entry
import app.odin.core.world.FamilyTree
import app.odin.core.world.Kin
import app.odin.ui.AppState
import app.odin.ui.SectionTitle
import app.odin.ui.kit.*

/** El árbol de una familia, armado con las relaciones que ya hay entre su gente. */
@Composable
internal fun FamilyTreeSection(state: AppState, c: Campaign, family: Entry) {
    val colors = Yg.c
    val tree = remember(c.entries, c.relations, family.id) { FamilyTree.of(c, family.id) }
    var adding by remember { mutableStateOf(false) }
    SectionTitle("Árbol familiar")
    if (tree.generations.isEmpty()) YText("Pon esta familia en las fichas de su gente y aquí sale su árbol.", color = colors.muted)
    else {
        val scale = Yg.type.body.fontSize.value / 14f
        val w = 140.dp * scale
        val h = 44.dp * scale
        val stepX = w + 16.dp
        val stepY = h + 34.dp
        val widest = tree.generations.maxOf { it.size }
        val at = tree.generations.flatMapIndexed { g, row -> row.mapIndexed { i, e -> e.id to (stepX * (i + (widest - row.size) / 2f) to stepY * g) } }.toMap()
        Box(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState())) {
            Canvas(Modifier.size(stepX * widest, stepY * tree.generations.size - 34.dp)) {
                fun center(id: String) = at.getValue(id).let { (x, y) -> Offset((x + w / 2).toPx(), (y + h / 2).toPx()) }
                tree.couples.forEach { (a, b) -> drawLine(colors.accent, center(a), center(b), 3.dp.toPx()) }
                tree.parents.forEach { (p, k) ->
                    val (a, b) = center(p) to center(k)
                    // Con pareja, la línea baja de en medio de los dos.
                    val other = tree.parents.firstOrNull { (q, kk) -> kk == k && q != p && tree.couples.any { it == p to q || it == q to p } }?.first
                    val x = if (other != null) (a.x + center(other).x) / 2 else a.x
                    val mid = b.y - (h / 2 + 17.dp).toPx()
                    drawLine(colors.muted, Offset(x, a.y), Offset(x, mid), 1.5.dp.toPx())
                    drawLine(colors.muted, Offset(x, mid), Offset(b.x, mid), 1.5.dp.toPx())
                    drawLine(colors.muted, Offset(b.x, mid), b, 1.5.dp.toPx())
                }
            }
            tree.generations.flatten().forEach { e ->
                val (x, y) = at.getValue(e.id)
                Box(
                    Modifier.offset(x, y).size(w, h).background(colors.bg, YShape).border(1.dp, if (e.familyId == family.id) colors.accent else colors.line, YShape)
                        .clickable(role = Role.Button) { state.openEntryId = e.id }.padding(horizontal = 8.dp, vertical = 4.dp),
                    contentAlignment = androidx.compose.ui.Alignment.CenterStart,
                ) { YText(e.name, style = Yg.type.small, maxLines = 2) }
            }
        }
    }
    if (!state.tableView) YButton("Agregar parentesco", { adding = true })
    if (adding) KinDialog(state, c, family) { adding = false }
}

@Composable
private fun KinDialog(state: AppState, c: Campaign, family: Entry, close: () -> Unit) {
    val people = remember(c.entries) { c.entries.filter { it.category == Category.CHARACTER || it.category == Category.PLAYER }.sortedBy { it.familyId != family.id } }
    var from by remember { mutableStateOf<Entry?>(null) }
    var to by remember { mutableStateOf<Entry?>(null) }
    var kin by remember { mutableStateOf(Kin.PARENT) }
    val (a, b) = from to to
    YDialog("Parentesco", close, actions = {
        YButton("Cancelar", close)
        YButton("Guardar", {
            if (a != null && b != null) {
                state.saveRelationDraft(a.id, b.id, kin.kind, kin.label, 3, kin.mutual, "", false)
                listOf(a, b).forEach { e -> state.entry(e.id)?.takeIf { it.familyId == null }?.let { state.saveEntry(it.copy(familyId = family.id)) } }
                close()
            }
        }, kind = YButtonKind.FILLED, enabled = a != null && b != null && a.id != b.id)
    }) {
        YPicker("Persona", a?.name ?: "Elegir…", people, { it.name }, { from = it })
        YPicker("Es", kin.label, Kin.entries, { it.label }, { kin = it })
        YPicker(if (kin.mutual) "Con" else "De quién", b?.name ?: "Elegir…", people, { it.name }, { to = it })
        YText("Se guarda como una relación normal. Quien no tenga familia queda en ${family.name}.", style = Yg.type.small, color = Yg.c.muted)
    }
}
