package app.odin.ui.notebook

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Lock
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import app.odin.core.Campaign
import app.odin.core.notebook.Block
import app.odin.core.notebook.Blocks
import app.odin.core.notebook.CalloutKind
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YIcon
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.Yg
import app.odin.ui.kit.cat

/** Carga una imagen de la campaña por su ruta relativa (`imagenes/recortes/x.png`); la pone la app. */
val LocalImageLoader = androidx.compose.runtime.staticCompositionLocalOf<(String) -> androidx.compose.ui.graphics.ImageBitmap?> { { null } }

private val clipImage = Regex("!\\[[^\\]]*]\\(([^)\\s]+)\\)")

/**
 * Cómo se ve un bloque. [book]: vista de libro, sin casilla ni botón (solo lectura). [onRoll] abre los dados.
 * [framed]: false cuando el contenedor padre (p. ej. MesaView) ya aporta fondo/borde y no se quiere doble recuadro.
 * La casilla "Leído" es solo visual: marcar bloques jugados es del modo Mesa.
 */
@Composable
fun BlockView(block: Block, raw: String, c: Campaign, onMention: (String) -> Unit, onRoll: () -> Unit, book: Boolean = false, modifier: Modifier = Modifier, framed: Boolean = true) {
    val colors = Yg.c
    if (block !is Block.Callout) {
        MdBody(raw.trim('\n'), c, onMention, modifier, book)
        return
    }
    val body: @Composable () -> Unit = { MdBody(block.content, c, onMention, book = book) }
    val cardMod = if (framed) modifier.fillMaxWidth().background(colors.surface, YShape).border(1.dp, colors.line, YShape).padding(12.dp)
        else modifier.fillMaxWidth().padding(4.dp)
    when (block.kind) {
        CalloutKind.READ -> Row(modifier.fillMaxWidth().height(IntrinsicSize.Min).let { if (framed) it.background(colors.surface, YShape) else it }) {
            Box(Modifier.width(4.dp).fillMaxHeight().background(colors.accent))
            Column(Modifier.weight(1f).padding(if (framed) 12.dp else 8.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (block.title.isNotBlank()) YText(block.title, style = Yg.type.label, color = colors.accent)
                body()
                if (!book) Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Box(Modifier.size(18.dp).border(1.dp, colors.muted, YShape))
                    YText("Leído", style = Yg.type.small, color = colors.muted)
                }
            }
        }
        CalloutKind.CHECK -> {
            val check = Blocks.check(block)
            Column(cardMod, verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    YText(if (check != null) "CD ${check.dc} · ${check.skill}" else block.tag, style = Yg.type.heading, modifier = Modifier.weight(1f))
                    if (!book) YButton("Tirar", onRoll)
                }
                body()
            }
        }
        CalloutKind.SECRET -> Row(
            modifier.fillMaxWidth().let { if (framed) it.dashedBorder(colors.muted).padding(12.dp) else it.padding(4.dp) },
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            YIcon(Icons.Outlined.Lock, "Secreto", tint = colors.muted, size = 18.dp)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                if (block.title.isNotBlank()) YText(block.title, style = Yg.type.label)
                body()
            }
        }
        CalloutKind.ENCOUNTER -> Column(cardMod, verticalArrangement = Arrangement.spacedBy(8.dp)) {
            YText(block.title.ifBlank { "Encuentro" }, style = Yg.type.heading)
            val crew = Blocks.encounterCreatures(block, c)
            if (crew.isNotEmpty()) Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                crew.forEach { (n, id) ->
                    val e = c.entries.firstOrNull { it.id == id } ?: return@forEach
                    Box(Modifier.border(1.dp, Yg.cat(e.category), YShape).clickable(role = Role.Button) { onMention(id) }.padding(horizontal = 8.dp, vertical = 4.dp)) {
                        YText("$n × ${e.name}", style = Yg.type.small, maxLines = 1)
                    }
                }
            }
            val notes = block.content.lines()
                .filterNot { Regex("^\\s*\\d+\\s*[×xX*]\\s*@\\[").containsMatchIn(it) }
                .joinToString("\n").trim()
            if (notes.isNotEmpty()) MdBody(notes, c, onMention, book = book)
        }
        CalloutKind.QUESTION -> if (!book) {
            Column(modifier.fillMaxWidth().padding(horizontal = 4.dp)) {
                BasicText(block.content.ifBlank { block.title }, style = Yg.type.body.copy(color = colors.muted, fontStyle = FontStyle.Italic))
            }
        }
        CalloutKind.CLIP -> Column(cardMod, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            YText(block.title.ifBlank { "Recorte" }, style = Yg.type.label, color = colors.accent)
            val path = clipImage.find(block.content)?.groupValues?.get(1)
            val img = path?.let { LocalImageLoader.current(it) }
            if (img != null) Image(img, block.title.ifBlank { "Recorte" }, Modifier.fillMaxWidth().heightIn(max = 360.dp), contentScale = ContentScale.Fit)
            MdBody(block.content.replace(clipImage, "").trim(), c, onMention, book = book)
        }
        else -> Column(cardMod, verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (block.title.isNotBlank() || block.kind == CalloutKind.OTHER) YText(block.title.ifBlank { block.tag }, style = Yg.type.label, color = colors.accent)
            body()
        }
    }
}

private fun Modifier.dashedBorder(color: androidx.compose.ui.graphics.Color): Modifier = drawBehind {
    drawRoundRect(color, cornerRadius = CornerRadius(4.dp.toPx()), style = Stroke(1.5.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(10f, 8f))))
}
