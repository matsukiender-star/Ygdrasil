package app.odin.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Remove
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.odin.core.computeSquareCrop
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YButtonKind
import app.odin.ui.kit.YDialog
import app.odin.ui.kit.YIconButton
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.Yg
import kotlin.math.roundToInt

/** Ventana para encuadrar y hacer zoom al retrato antes de guardarlo en la campaña. */
@Composable
internal fun PortraitCropDialog(state: AppState, draft: PortraitCropDraft) {
    val colors = Yg.c
    var centerX by remember(draft) { mutableStateOf(0.5f) }
    var centerY by remember(draft) { mutableStateOf(0.5f) }
    var zoom by remember(draft) { mutableStateOf(1f) }

    YDialog(
        title = "Recortar retrato",
        onDismiss = { state.portraitCropDraft = null },
        actions = {
            YButton("Restablecer", onClick = { centerX = 0.5f; centerY = 0.5f; zoom = 1f })
            YButton("Cancelar", onClick = { state.portraitCropDraft = null })
            YButton(
                "Guardar retrato",
                onClick = { state.saveCroppedPortrait(draft, centerX, centerY, zoom) },
                kind = YButtonKind.FILLED,
            )
        },
    ) {
        YText(
            "Arrastra la imagen para encuadrarla y usa el zoom. El círculo punteado muestra cómo se verá la ficha en el tablero.",
            style = Yg.type.small,
            color = colors.muted,
        )
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Box(
                Modifier.size(280.dp).clip(YShape).background(colors.bg).border(2.dp, colors.accent, YShape),
            ) {
                Canvas(
                    Modifier.size(280.dp)
                        .pointerInput(draft) {
                            awaitPointerEventScope {
                                while (true) {
                                    val ev = awaitPointerEvent()
                                    if (ev.type == PointerEventType.Scroll) {
                                        val dy = ev.changes.first().scrollDelta.y
                                        zoom = (zoom - dy * 0.15f).coerceIn(1f, 5f)
                                    }
                                }
                            }
                        }
                        .pointerInput(draft) {
                            detectDragGestures { change, drag ->
                                change.consume()
                                val imgW = draft.image.width.coerceAtLeast(1)
                                val imgH = draft.image.height.coerceAtLeast(1)
                                val crop = computeSquareCrop(imgW, imgH, centerX, centerY, zoom)
                                val scaleX = crop.size / size.width.coerceAtLeast(1)
                                val scaleY = crop.size / size.height.coerceAtLeast(1)
                                val halfX = (crop.size / 2f) / imgW
                                val halfY = (crop.size / 2f) / imgH
                                centerX = (centerX - (drag.x * scaleX) / imgW).coerceIn(halfX, 1f - halfX)
                                centerY = (centerY - (drag.y * scaleY) / imgH).coerceIn(halfY, 1f - halfY)
                            }
                        },
                ) {
                    val crop = computeSquareCrop(draft.image.width, draft.image.height, centerX, centerY, zoom)
                    drawImage(
                        image = draft.image,
                        srcOffset = IntOffset(crop.left.roundToInt(), crop.top.roundToInt()),
                        srcSize = IntSize(crop.size.roundToInt().coerceAtLeast(1), crop.size.roundToInt().coerceAtLeast(1)),
                        dstOffset = IntOffset.Zero,
                        dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                    )
                    // Guía circular del token 2D
                    drawCircle(
                        color = colors.accent.copy(alpha = 0.85f),
                        radius = size.minDimension / 2f - 4f,
                        center = Offset(size.width / 2f, size.height / 2f),
                        style = Stroke(width = 2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(8f, 6f))),
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                YIconButton(Icons.Outlined.Remove, "Alejar", onClick = { zoom = (zoom - 0.25f).coerceIn(1f, 5f) })
                YText("Zoom: ${(zoom * 100).roundToInt()}%", style = Yg.type.label)
                YIconButton(Icons.Outlined.Add, "Acercar", onClick = { zoom = (zoom + 0.25f).coerceIn(1f, 5f) })
            }
        }
    }
}
