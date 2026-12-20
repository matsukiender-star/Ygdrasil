package app.odin.ui.notebook

import androidx.compose.foundation.Image
import androidx.compose.foundation.border
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material.icons.outlined.ZoomIn
import androidx.compose.material.icons.outlined.ZoomOut
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import app.odin.core.notebook.PdfEngine
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YIconButton
import app.odin.ui.kit.YLargeOverlay
import app.odin.ui.kit.YText
import app.odin.ui.kit.Yg

/** Zoom del visor: 1 = la página a lo ancho de la ventana. */
private val zooms = listOf(0.5f, 0.75f, 1f, 1.25f, 1.5f, 2f, 3f)

/**
 * El PDF en grande para leerlo cómodo: página a lo ancho, acercar y alejar, cambiar de página y una X (o Esc) para cerrar.
 * El recorte se sigue haciendo en el panel.
 */
@Composable
internal fun PdfBigView(engine: PdfEngine, path: String, title: String, count: Int, page: Int, onPage: (Int) -> Unit, onDismiss: () -> Unit) {
    val colors = Yg.c
    var zoom by remember { mutableStateOf(1f) }
    var image by remember(path, page) { mutableStateOf<ImageBitmap?>(null) }
    var failed by remember(path, page) { mutableStateOf<String?>(null) }
    YLargeOverlay(onDismiss) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            YText(title, Modifier.weight(1f), style = Yg.type.heading, maxLines = 1)
            YButton("‹", { onPage(page - 1) }, enabled = page > 0)
            YText("Página ${page + 1} de $count", style = Yg.type.label, maxLines = 1)
            YButton("›", { onPage(page + 1) }, enabled = page < count - 1)
            YIconButton(Icons.Outlined.ZoomOut, "Alejar", { zoom = zooms.lastOrNull { it < zoom } ?: zoom })
            YText("${(zoom * 100).toInt()} %", style = Yg.type.small, color = colors.muted)
            YIconButton(Icons.Outlined.ZoomIn, "Acercar", { zoom = zooms.firstOrNull { it > zoom } ?: zoom })
            YButton("Ajustar al ancho", { zoom = 1f })
            YIconButton(Icons.Outlined.Close, "Cerrar (Esc)", onDismiss)
        }
        BoxWithConstraints(Modifier.fillMaxWidth().weight(1f).border(1.dp, colors.line)) {
            val density = LocalDensity.current
            val widthDp = maxWidth * zoom
            val px = with(density) { widthDp.roundToPx() }.coerceIn(400, 4000)
            LaunchedEffect(path, page, px) {
                runCatching { engine.render(path, page, px) }.onSuccess { image = it; failed = null }.onFailure { failed = "No se pudo dibujar la página: ${it.message}" }
            }
            val img = image
            if (img == null) Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                YText(failed ?: "Dibujando la página…", color = if (failed != null) colors.danger else colors.muted)
            } else Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                // Alejada, la página queda al centro; acercada, se recorre con las barras.
                Box(Modifier.verticalScroll(rememberScrollState()).horizontalScroll(rememberScrollState())) {
                    Image(img, "Página ${page + 1}", Modifier.width(widthDp), contentScale = ContentScale.FillWidth)
                }
            }
        }
        YText("Esc o la X para cerrar. Para recortar, arrastra sobre la página en el panel.", style = Yg.type.small, color = colors.muted)
    }
}
