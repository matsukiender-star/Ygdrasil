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
import app.odin.core.minSquareZoom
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
    // Se puede alejar hasta ver la imagen completa (zoom < 1 en imágenes que no son cuadradas).
    val minZoom = remember(draft) { minSquareZoom(draft.image.width, draft.image.height) }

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
                                        zoom = (zoom - dy * 0.15f).coerceIn(minZoom, 5f)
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
                                val k = crop.size / size.width.coerceAtLeast(1) // píxeles de imagen por píxel de pantalla
                                // Se arrastra la imagen: el cuadro va al revés. El cálculo del recorte pone los límites.
                                val moved = computeSquareCrop(imgW, imgH, centerX - drag.x * k / imgW, centerY - drag.y * k / imgH, zoom)
                                centerX = (moved.left + moved.size / 2f) / imgW
                                centerY = (moved.top + moved.size / 2f) / imgH
                            }
                        },
                ) {
                    val crop = computeSquareCrop(draft.image.width, draft.image.height, centerX, centerY, zoom)
                    // La imagen completa, escalada y movida según el cuadro; lo que queda fuera de ella se ve vacío.
                    val k = size.width / crop.size.coerceAtLeast(1f)
                    drawImage(
                        image = draft.image,
                        dstOffset = IntOffset((-crop.left * k).roundToInt(), (-crop.top * k).roundToInt()),
                        dstSize = IntSize((draft.image.width * k).roundToInt(), (draft.image.height * k).roundToInt()),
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
                YIconButton(Icons.Outlined.Remove, "Alejar", onClick = { zoom = (zoom - 0.25f).coerceIn(minZoom, 5f) })
                YText("Zoom: ${(zoom * 100).roundToInt()}%", style = Yg.type.label)
                YIconButton(Icons.Outlined.Add, "Acercar", onClick = { zoom = (zoom + 0.25f).coerceIn(minZoom, 5f) })
            }
        }
    }
}
