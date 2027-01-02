package app.odin.ui.kit

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Check
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp

/** Campo de texto plano. El texto de ejemplo usa el color tenue del tema, que siempre se lee. */
@Composable
fun YTextField(
    value: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: String? = null,
    placeholder: String? = null,
    singleLine: Boolean = true,
    /** Para llaves y contraseñas: se ven puntos. */
    hidden: Boolean = false,
) {
    val c = Yg.c
    val src = remember { MutableInteractionSource() }
    val focused by src.collectIsFocusedAsState()
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (label != null) YText(label, style = Yg.type.small, color = c.muted)
        BasicTextField(
            value,
            onChange,
            Modifier.fillMaxWidth(),
            textStyle = Yg.type.body.copy(color = c.text),
            singleLine = singleLine,
            minLines = if (singleLine) 1 else 3,
            visualTransformation = if (hidden) androidx.compose.ui.text.input.PasswordVisualTransformation() else androidx.compose.ui.text.input.VisualTransformation.None,
            cursorBrush = SolidColor(c.accent),
            interactionSource = src,
            decorationBox = { inner ->
                Box(
                    Modifier.fillMaxWidth().background(c.bg, YShape)
                        .border(1.dp, if (focused) c.accent else c.line, YShape)
                        .padding(horizontal = 10.dp, vertical = 8.dp),
                ) {
                    if (value.isEmpty() && placeholder != null) YText(placeholder, color = c.muted, maxLines = if (singleLine) 1 else 4)
                    inner()
                }
            },
        )
    }
}

/** Casilla con su etiqueta; toda la fila se puede tocar. */
@Composable
fun YCheckbox(checked: Boolean, onChange: (Boolean) -> Unit, label: String) {
    val c = Yg.c
    Row(
        Modifier.toggleable(checked, role = Role.Checkbox, onValueChange = onChange).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            Modifier.size(18.dp).background(if (checked) c.accent else c.bg, YShape)
                .border(1.dp, if (checked) c.accent else c.muted, YShape),
            contentAlignment = Alignment.Center,
        ) {
            if (checked) YIcon(Icons.Outlined.Check, null, tint = c.onAccent, size = 14.dp)
        }
        YText(label)
    }
}
