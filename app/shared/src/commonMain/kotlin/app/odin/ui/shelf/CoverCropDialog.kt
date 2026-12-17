package app.odin.ui.shelf

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.input.pointer.PointerEventType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import app.odin.core.computeAspectCrop
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YButtonKind
import app.odin.ui.kit.YDialog
import app.odin.ui.kit.YIconButton
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.Yg
import kotlin.math.roundToInt

/** Proporción ancho/alto de las carátulas de libro en la repisa (2:3). */
internal const val COVER_RATIO = 2f / 3f

/** Ventana para encuadrar y hacer zoom a una carátula en proporción 2:3 antes de aplicarla. */
@Composable
internal fun CoverCropDialog(
    image: ImageBitmap,
    onDismiss: () -> Unit,
    onConfirm: (centerX: Float, centerY: Float, zoom: Float) -> Unit,
) {
    val colors = Yg.c
    var centerX by remember(image) { mutableStateOf(0.5f) }
    var centerY by remember(image) { mutableStateOf(0.5f) }
    var zoom by remember(image) { mutableStateOf(1f) }

    YDialog(
        title = "Recortar carátula",
        onDismiss = onDismiss,
        actions = {
            YButton("Restablecer", onClick = { centerX = 0.5f; centerY = 0.5f; zoom = 1f })
            YButton("Cancelar", onClick = onDismiss)
            YButton(
                "Usar carátula",
                onClick = { onConfirm(centerX, centerY, zoom) },
                kind = YButtonKind.FILLED,
            )
        },
    ) {
        YText(
            "Arrastra la imagen para encuadrarla y usa el zoom. El marco muestra cómo se verá el libro en la repisa (2:3).",
            style = Yg.type.small,
            color = colors.muted,
        )
        Column(
            Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                Modifier
                    .width(220.dp)
                    .height(330.dp)
                    .clip(YShape)
                    .background(colors.bg)
                    .border(2.dp, colors.accent, YShape),
            ) {
                Canvas(
                    Modifier
                        .width(220.dp)
                        .height(330.dp)
                        .pointerInput(image) {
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
                        .pointerInput(image) {
                            detectDragGestures { change, drag ->
                                change.consume()
                                val imgW = image.width.coerceAtLeast(1)
                                val imgH = image.height.coerceAtLeast(1)
                                val crop = computeAspectCrop(imgW, imgH, centerX, centerY, zoom, COVER_RATIO)
                                val scaleX = crop.width / size.width.coerceAtLeast(1)
                                val scaleY = crop.height / size.height.coerceAtLeast(1)
                                val halfX = (crop.width / 2f) / imgW
                                val halfY = (crop.height / 2f) / imgH
                                centerX = (centerX - (drag.x * scaleX) / imgW).coerceIn(halfX, 1f - halfX)
                                centerY = (centerY - (drag.y * scaleY) / imgH).coerceIn(halfY, 1f - halfY)
                            }
                        },
                ) {
                    val crop = computeAspectCrop(image.width, image.height, centerX, centerY, zoom, COVER_RATIO)
                    drawImage(
                        image = image,
                        srcOffset = IntOffset(crop.left.roundToInt(), crop.top.roundToInt()),
                        srcSize = IntSize(crop.width.roundToInt().coerceAtLeast(1), crop.height.roundToInt().coerceAtLeast(1)),
                        dstOffset = IntOffset.Zero,
                        dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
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
