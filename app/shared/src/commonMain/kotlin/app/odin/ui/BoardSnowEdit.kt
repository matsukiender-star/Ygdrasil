package app.odin.ui

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import app.odin.core.Campaign
import app.odin.core.CampaignOps
import app.odin.core.Category
import app.odin.core.Entry
import app.odin.core.Hierarchy
import app.odin.core.newId
import app.odin.core.nowMillis
import app.odin.core.withCategory
import app.odin.ui.kit.YgColors

// Acciones del Copo: crear con el (+), mover de rama arrastrando y la marca de destino al arrastrar.

/** Crea una ficha de [cat] colgando de [parent] (null = la campaña) y la abre. */
internal fun addEntryUnder(state: AppState, parent: Entry?, cat: Category): String {
    val e = Hierarchy.attach(Entry(id = newId("e"), category = cat, name = "${cat.displaySingular()} sin nombre").withCategory(cat), parent)
    state.update { CampaignOps.upsertEntry(it, e, nowMillis()) }
    state.openEntryId = e.id
    return e.id
}

/**
 * Suelta [id] en [pos] (mundo) en el Copo: sobre otra ficha la cuelga de ella; sobre la campaña, del núcleo. Si la
 * jerarquía no lo permite (o haría un círculo), avisa y no cambia nada.
 */
/** Devuelve true si la ficha cambió de rama. */
internal fun dropUnder(state: AppState, c: Campaign, id: String, pos: Offset, nodes: List<DrawNode>, ui: Float): Boolean {
    val e = c.entries.firstOrNull { it.id == id } ?: return false
    val target = nodes.firstOrNull { it.entry.id != id && (it.pos - pos).getDistance() <= it.radius * 1.3f }?.entry
    if (target == null && pos.getDistance() > 56f * ui) return false // soltada en el vacío: se queda donde estaba
    if (target != null && target !in Hierarchy.possibleParents(c, e)) {
        state.notify(
            if (!Hierarchy.canHold(target.category, e.category)) "${e.category.singular} no puede ir dentro de ${target.category.singular}"
            else "${target.name} ya cuelga de ${e.name}: sería un círculo",
        )
        return false
    }
    state.update { CampaignOps.upsertEntry(it, Hierarchy.attach(e, target), nowMillis()) }
    state.notify("${e.name} ahora cuelga de ${target?.name ?: "la campaña"}")
    return true
}

/** Marca de destino al mover una ficha en el Copo: brillo azul con ✓ si acepta, rojo con ✕ si no. */
internal fun DrawScope.drawTargetMark(c: Offset, r: Float, ok: Boolean, under: Boolean, pulse: Float, colors: YgColors, scale: Float, ui: Float) {
    val col = if (ok) colors.ok else colors.danger
    val glow = (if (under) 0.55f else 0.22f) + 0.3f * pulse
    drawCircle(col.copy(alpha = glow), r + (6f + 6f * pulse) * ui * scale, c, style = Stroke((if (under) 7f else 4f) * ui * scale))
    // Insignia arriba a la derecha.
    val b = Offset(c.x + r * 0.75f, c.y - r * 0.75f)
    val br = 9f * ui * scale.coerceIn(0.7f, 1.4f)
    drawCircle(col, br, b)
    val w = 2.2f * ui * scale.coerceIn(0.7f, 1.4f)
    if (ok) {
        drawLine(colors.bg, Offset(b.x - br * 0.45f, b.y), Offset(b.x - br * 0.1f, b.y + br * 0.4f), w)
        drawLine(colors.bg, Offset(b.x - br * 0.1f, b.y + br * 0.4f), Offset(b.x + br * 0.5f, b.y - br * 0.4f), w)
    } else {
        drawLine(colors.bg, Offset(b.x - br * 0.4f, b.y - br * 0.4f), Offset(b.x + br * 0.4f, b.y + br * 0.4f), w)
        drawLine(colors.bg, Offset(b.x + br * 0.4f, b.y - br * 0.4f), Offset(b.x - br * 0.4f, b.y + br * 0.4f), w)
    }
}
