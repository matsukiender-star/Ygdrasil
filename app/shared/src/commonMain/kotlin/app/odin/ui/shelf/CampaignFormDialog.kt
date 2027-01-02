package app.odin.ui.shelf

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.Starters
import app.odin.core.CampaignStatus
import app.odin.core.system.BuiltInSystems
import app.odin.core.system.rules
import app.odin.core.computeAspectCrop
import app.odin.ui.AppState
import app.odin.ui.CampaignForm
import app.odin.ui.SUMMARY_MAX
import app.odin.ui.coverImage
import app.odin.ui.cropCover
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YButtonKind
import app.odin.ui.kit.YCheckbox
import app.odin.ui.kit.YDialog
import app.odin.ui.kit.YPicker
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.YTextField
import app.odin.ui.kit.Yg
import app.odin.ui.pickCover
import kotlin.math.roundToInt

private data class CroppedCoverPreview(
    val image: ImageBitmap,
    val centerX: Float,
    val centerY: Float,
    val zoom: Float,
)

/**
 * Ventana para crear o editar una campaña (dos columnas en escritorio, una en móvil).
 * La carátula recortada se guarda en memoria hasta darle Crear/Guardar.
 */
@Composable
fun CampaignFormDialog(
    state: AppState,
    editing: Campaign? = null,
    onDismiss: () -> Unit,
    onSave: (CampaignForm) -> Unit,
) {
    val isEdit = editing != null
    var form by remember(editing?.id) { mutableStateOf(editing?.let { CampaignForm.of(it) } ?: CampaignForm()) }
    var pendingCrop by remember { mutableStateOf<Pair<ByteArray, ImageBitmap>?>(null) }
    var previewCrop by remember(editing?.id) { mutableStateOf<CroppedCoverPreview?>(null) }
    val existingCover = remember(editing?.id, editing?.coverPath) { editing?.let { state.coverImage(it) } }
    val hasCover = previewCrop != null || (!form.removeCover && existingCover != null)

    YDialog(
        title = if (isEdit) "Editar campaña" else "Nueva campaña",
        onDismiss = onDismiss,
        maxWidth = if (state.platform.isMobile) 560.dp else 900.dp,
        actions = {
            YButton("Cancelar", onClick = onDismiss)
            YButton(
                if (isEdit) "Guardar" else "Crear",
                onClick = { onSave(form) },
                kind = YButtonKind.FILLED,
                enabled = form.isValid,
            )
        },
    ) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            val twoColumns = !state.platform.isMobile && maxWidth >= 600.dp
            if (twoColumns) {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
                    InfoColumn(
                        form = form,
                        isEdit = isEdit,
                        campaigns = state.campaigns,
                        existingCover = existingCover,
                        previewCrop = previewCrop,
                        hasCover = hasCover,
                        onFormChange = { form = it },
                        onPickCover = { state.pickCover { bytes, img -> pendingCrop = bytes to img } },
                        onRemoveCover = {
                            previewCrop = null
                            form = form.copy(newCover = null, removeCover = true)
                        },
                        modifier = Modifier.weight(1f),
                    )
                    DetailsColumn(
                        form = form,
                        onFormChange = { form = it },
                        modifier = Modifier.weight(1.15f),
                    )
                }
            } else {
                Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    InfoColumn(
                        form = form,
                        isEdit = isEdit,
                        campaigns = state.campaigns,
                        existingCover = existingCover,
                        previewCrop = previewCrop,
                        hasCover = hasCover,
                        onFormChange = { form = it },
                        onPickCover = { state.pickCover { bytes, img -> pendingCrop = bytes to img } },
                        onRemoveCover = {
                            previewCrop = null
                            form = form.copy(newCover = null, removeCover = true)
                        },
                        modifier = Modifier.fillMaxWidth(),
                    )
                    DetailsColumn(
                        form = form,
                        onFormChange = { form = it },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }

    pendingCrop?.let { (bytes, img) ->
        CoverCropDialog(
            image = img,
            onDismiss = { pendingCrop = null },
            onConfirm = { cx, cy, zoom ->
                val cropped = state.cropCover(bytes, cx, cy, zoom)
                previewCrop = CroppedCoverPreview(img, cx, cy, zoom)
                form = form.copy(newCover = cropped, removeCover = false)
                pendingCrop = null
            },
        )
    }
}

@Composable
private fun InfoColumn(
    form: CampaignForm,
    isEdit: Boolean,
    campaigns: List<Campaign>,
    existingCover: ImageBitmap?,
    previewCrop: CroppedCoverPreview?,
    hasCover: Boolean,
    onFormChange: (CampaignForm) -> Unit,
    onPickCover: () -> Unit,
    onRemoveCover: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Yg.c
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        YText("INFORMACIÓN", style = Yg.type.heading, color = c.muted)

        YTextField(
            value = form.name,
            onChange = { onFormChange(form.copy(name = it)) },
            label = "Nombre *",
            placeholder = "Ej. Bruma sobre Puerto Gris",
        )

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            YPicker(
                label = "Juego",
                current = BuiltInSystems.byId(form.systemId).nombre,
                options = BuiltInSystems.all,
                optionLabel = { it.nombre },
                onPick = { onFormChange(form.copy(systemId = it.id)) },
                modifier = Modifier.weight(1f),
            )
            YPicker(
                label = "Estado",
                current = form.status.label,
                options = CampaignStatus.entries,
                optionLabel = { it.label },
                onPick = { onFormChange(form.copy(status = it)) },
                modifier = Modifier.weight(1f),
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            YText("Carátula (2:3)", style = Yg.type.small, color = c.muted)
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                CoverPreviewBox(
                    existingCover = if (form.removeCover) null else existingCover,
                    previewCrop = previewCrop,
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    YButton(
                        "Elegir imagen",
                        onClick = onPickCover,
                        icon = Icons.Outlined.Image,
                    )
                    if (hasCover) {
                        YButton(
                            "Quitar",
                            onClick = onRemoveCover,
                            kind = YButtonKind.DANGER,
                            icon = Icons.Outlined.DeleteOutline,
                        )
                    }
                }
            }
        }

        YTextField(
            value = form.nextSession,
            onChange = { onFormChange(form.copy(nextSession = it)) },
            label = "Próxima sesión",
            placeholder = "Ej. Sábado 8 pm",
        )
        SessionDateField(form.nextSessionDate, { onFormChange(form.copy(nextSessionDate = it)) })

        if (!isEdit) {
            val options = Starters.all.map { it.id to it.title } + campaigns.map { Starters.FROM + it.id to "Como «${it.name}»" }
            YPicker("Empezar con", options.first { it.first == form.start }.second, options, { it.second }, { picked ->
                val other = campaigns.firstOrNull { Starters.FROM + it.id == picked.first }
                onFormChange(form.copy(start = picked.first, systemId = other?.rules?.id ?: form.systemId))
            }, Modifier.fillMaxWidth())
            YText(Starters.all.firstOrNull { it.id == form.start }?.hint ?: "Copia su mundo, sistema, tablas, sonidos y tema. No se llevan sesiones, peleas ni avances.", style = Yg.type.small, color = c.muted)
            if (form.start.startsWith(Starters.FROM)) YCheckbox(form.withPlayers, { onFormChange(form.copy(withPlayers = it)) }, "Llevarse también a los PJ")
        }
    }
}

@Composable
private fun CoverPreviewBox(
    existingCover: ImageBitmap?,
    previewCrop: CroppedCoverPreview?,
) {
    val c = Yg.c
    Box(
        Modifier
            .width(88.dp)
            .height(132.dp)
            .clip(YShape)
            .background(c.bg)
            .border(1.dp, c.line, YShape),
        contentAlignment = Alignment.Center,
    ) {
        when {
            previewCrop != null -> Canvas(Modifier.fillMaxSize()) {
                val crop = computeAspectCrop(
                    previewCrop.image.width,
                    previewCrop.image.height,
                    previewCrop.centerX,
                    previewCrop.centerY,
                    previewCrop.zoom,
                    COVER_RATIO,
                )
                drawImage(
                    image = previewCrop.image,
                    srcOffset = IntOffset(crop.left.roundToInt(), crop.top.roundToInt()),
                    srcSize = IntSize(crop.width.roundToInt().coerceAtLeast(1), crop.height.roundToInt().coerceAtLeast(1)),
                    dstOffset = IntOffset.Zero,
                    dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                )
            }
            existingCover != null -> Image(
                bitmap = existingCover,
                contentDescription = "Vista previa de la carátula",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
            else -> YText(
                "Sin carátula",
                style = Yg.type.small,
                color = c.muted,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(8.dp),
            )
        }
    }
}

@Composable
private fun DetailsColumn(
    form: CampaignForm,
    onFormChange: (CampaignForm) -> Unit,
    modifier: Modifier = Modifier,
) {
    val c = Yg.c
    val remaining = (SUMMARY_MAX - form.summary.length).coerceAtLeast(0)
    Column(modifier, verticalArrangement = Arrangement.spacedBy(12.dp)) {
        YText("DETALLES", style = Yg.type.heading, color = c.muted)

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            YTextField(
                value = form.summary,
                onChange = { onFormChange(form.copy(summary = it.take(SUMMARY_MAX))) },
                label = "Descripción corta",
                placeholder = "Un resumen breve de la premisa…",
                singleLine = false,
            )
            YText(
                "$remaining/$SUMMARY_MAX caracteres restantes",
                style = Yg.type.small,
                color = c.muted,
            )
        }

        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            YTextField(
                value = form.description,
                onChange = { onFormChange(form.copy(description = it)) },
                label = "Descripción",
                placeholder = "Historia, ambientación, reglas de la mesa…",
                singleLine = false,
            )
            YText(
                "Formato: **negritas**, *cursiva*, - listas",
                style = Yg.type.small,
                color = c.muted,
            )
        }

        YTextField(
            value = form.privateNotes,
            onChange = { onFormChange(form.copy(privateNotes = it)) },
            label = "Notas privadas (solo tú)",
            placeholder = "Giros, secretos o recordatorios del DM…",
            singleLine = false,
        )
    }
}
