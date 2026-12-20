package app.odin.ui.editor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.odin.core.editor.Segment
import app.odin.core.notebook.CalloutKind
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.Yg

/**
 * Tarjeta editable para callouts / cajas de rol.
 * El id `^b-xxxx` nunca se muestra y se conserva al editar título o cuerpo.
 * En cajas `cd` muestra el botón «Tirar».
 */
@Composable
internal fun CalloutPiece(
    segment: Segment.Callout,
    selected: Boolean,
    onChange: (title: String, body: String) -> Unit,
    onRoll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val colors = Yg.c
    val accent = when (segment.kind) {
        CalloutKind.READ -> colors.accent
        CalloutKind.CHECK -> colors.ok
        CalloutKind.ENCOUNTER -> colors.danger
        else -> colors.muted
    }
    val label = when (segment.kind) {
        CalloutKind.READ -> "Leer en voz alta"
        CalloutKind.CHECK -> "Prueba (CD)"
        CalloutKind.SECRET -> "Secreto"
        CalloutKind.ENCOUNTER -> "Encuentro"
        CalloutKind.QUESTION -> "Pregunta"
        CalloutKind.NOTE -> "Nota"
        CalloutKind.CLIP -> "Recorte"
        CalloutKind.OTHER -> segment.tag
    }
    val titleState = remember(segment.blockId) { TextFieldState(segment.title) }
    val bodyState = remember(segment.blockId) { TextFieldState(segment.body) }

    LaunchedEffect(segment.title) {
        if (titleState.text.toString() != segment.title) {
            titleState.edit { replace(0, length, segment.title) }
        }
    }
    LaunchedEffect(segment.body) {
        if (bodyState.text.toString() != segment.body) {
            bodyState.edit { replace(0, length, segment.body) }
        }
    }
    LaunchedEffect(titleState.text.toString(), bodyState.text.toString()) {
        val t = titleState.text.toString()
        val b = bodyState.text.toString()
        if (t != segment.title || b != segment.body) onChange(t, b)
    }

    Column(
        modifier
            .fillMaxWidth()
            .background(colors.surface, YShape)
            .border(if (selected) 2.dp else 1.dp, if (selected) colors.accent else accent, YShape)
            .padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            YText(label.uppercase(), style = Yg.type.small, color = accent)
            BasicTextField(
                state = titleState,
                modifier = Modifier.weight(1f),
                textStyle = Yg.type.heading.copy(color = colors.text),
                cursorBrush = SolidColor(colors.accent),
            )
            if (segment.kind == CalloutKind.CHECK) {
                Box(
                    Modifier
                        .focusProperties { canFocus = false }
                        .border(1.dp, accent, YShape)
                        .clickable(role = Role.Button, onClick = onRoll)
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                ) {
                    YText("Tirar", style = Yg.type.small, color = accent)
                }
            }
        }
        BasicTextField(
            state = bodyState,
            modifier = Modifier.fillMaxWidth(),
            textStyle = Yg.type.body.copy(color = colors.text),
            cursorBrush = SolidColor(colors.accent),
        )
    }
}
