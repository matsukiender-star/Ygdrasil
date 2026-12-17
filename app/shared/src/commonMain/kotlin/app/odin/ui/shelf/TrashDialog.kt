package app.odin.ui.shelf

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.Restore
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import app.odin.core.TRASH_DAYS
import app.odin.core.TrashedCampaign
import app.odin.core.nowMillis
import app.odin.ui.AppState
import app.odin.ui.deleteCampaignForever
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YButtonKind
import app.odin.ui.kit.YDialog
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.Yg
import app.odin.ui.restoreCampaign

private const val DAY_MS = 24L * 60L * 60L * 1000L

/** Ventana de papelera: lista las campañas borradas con opción de restaurar o borrar para siempre. */
@Composable
fun TrashDialog(state: AppState, onDismiss: () -> Unit) {
    val c = Yg.c
    val now = remember(state.trashed) { nowMillis() }
    var confirmingDelete by remember { mutableStateOf<TrashedCampaign?>(null) }

    YDialog(
        title = "Papelera",
        onDismiss = onDismiss,
        maxWidth = 640.dp,
        actions = {
            YButton("Cerrar", onClick = onDismiss)
        },
    ) {
        if (state.trashed.isEmpty()) {
            YText("La papelera está vacía.", color = c.muted)
        } else {
            YText(
                "Las campañas en la papelera se borran solas después de $TRASH_DAYS días.",
                style = Yg.type.small,
                color = c.muted,
            )
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                state.trashed.forEach { item ->
                    val elapsedDays = ((now - item.deletedAt).coerceAtLeast(0L) / DAY_MS).toInt()
                    val remaining = (TRASH_DAYS - elapsedDays).coerceAtLeast(0)
                    val remainingText = if (remaining == 1) "Se borra en 1 día" else "Se borra en $remaining días"
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(YShape)
                            .background(c.bg)
                            .border(1.dp, c.line, YShape)
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            YText(item.name, style = Yg.type.heading, maxLines = 2)
                            YText(
                                "Borrada el ${formatShortDate(item.deletedAt)} · $remainingText",
                                style = Yg.type.small,
                                color = c.muted,
                                maxLines = 2,
                            )
                        }
                        YButton(
                            "Restaurar",
                            onClick = { state.restoreCampaign(item.trashId) },
                            icon = Icons.Outlined.Restore,
                        )
                        YButton(
                            "Eliminar ya",
                            onClick = { confirmingDelete = item },
                            kind = YButtonKind.DANGER,
                            icon = Icons.Outlined.DeleteForever,
                        )
                    }
                }
            }
        }
    }

    confirmingDelete?.let { item ->
        YDialog(
            title = "Eliminar para siempre",
            onDismiss = { confirmingDelete = null },
            actions = {
                YButton("Cancelar", onClick = { confirmingDelete = null })
                YButton(
                    "Eliminar ya",
                    onClick = {
                        confirmingDelete = null
                        state.deleteCampaignForever(item.trashId)
                    },
                    kind = YButtonKind.DANGER,
                )
            },
        ) {
            YText("¿Eliminar «${item.name}» para siempre? No se puede deshacer.")
        }
    }
}

private val MONTHS_ES = listOf("ene", "feb", "mar", "abr", "may", "jun", "jul", "ago", "sep", "oct", "nov", "dic")

/** Convierte un timestamp en milisegundos a fecha corta en español (ej. "27 nov 2026") sin dependencias extra. */
internal fun formatShortDate(millis: Long): String {
    val z = millis.floorDiv(DAY_MS) + 719468L
    val era = (if (z >= 0) z else z - 146096L) / 146097L
    val doe = z - era * 146097L
    val yoe = (doe - doe / 1460L + doe / 36524L - doe / 146096L) / 365L
    val y = yoe + era * 400L
    val doy = doe - (365L * yoe + yoe / 4L - yoe / 100L)
    val mp = (5L * doy + 2L) / 153L
    val d = doy - (153L * mp + 2L) / 5L + 1L
    val m = mp + (if (mp < 10L) 3L else -9L)
    val year = y + (if (m <= 2L) 1L else 0L)
    val monthLabel = MONTHS_ES.getOrElse((m - 1).toInt()) { m.toString() }
    return "$d $monthLabel $year"
}
