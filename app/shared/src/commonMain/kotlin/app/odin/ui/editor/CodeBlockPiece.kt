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
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.remember
import app.odin.core.editor.Segment
import app.odin.ui.kit.YShape
import app.odin.ui.kit.YText
import app.odin.ui.kit.Yg

/**
 * Pieza única para bloques de código (` ``` `).
 * Con `readOnly = true` omite los controles de edición y borrado y renderiza texto plano monoespaciado.
 */
@Composable
internal fun CodeBlockPiece(
    segment: Segment.CodeBlock,
    readOnly: Boolean = false,
    selected: Boolean = false,
    codeFocusRequester: FocusRequester? = null,
    onChange: (lang: String, code: String) -> Unit = { _, _ -> },
    onDelete: () -> Unit = {},
    onExitUp: (() -> Unit)? = null,
    onExitDown: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val colors = Yg.c
    val clipboard = LocalClipboardManager.current
    if (readOnly) {
        Column(
            modifier
                .fillMaxWidth()
                .background(colors.surface, YShape)
                .border(1.dp, colors.line, YShape)
                .padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                YText(segment.lang, Modifier.weight(1f), style = Yg.type.small, color = colors.muted)
                app.odin.ui.kit.YButton("Copiar", { clipboard.setText(AnnotatedString(segment.code)) })
            }
            BasicText(
                text = segment.code,
                style = Yg.type.body.copy(fontFamily = FontFamily.Monospace, color = colors.text),
            )
        }
        return
    }

    val langState = remember { TextFieldState(segment.lang) }
    val codeState = remember { TextFieldState(segment.code) }
    LaunchedEffect(segment.code) {
        if (codeState.text.toString() != segment.code) codeState.edit { replace(0, length, segment.code) }
    }
    LaunchedEffect(langState.text.toString(), codeState.text.toString()) {
        val l = langState.text.toString()
        val c = codeState.text.toString()
        if (l != segment.lang || c != segment.code) onChange(l, c)
    }
    Column(
        modifier
            .fillMaxWidth()
            .background(colors.surface, YShape)
            .border(if (selected) 2.dp else 1.dp, if (selected) colors.accent else colors.line, YShape)
            .padding(10.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Box(Modifier.weight(1f)) {
                if (langState.text.isEmpty()) YText("código", style = Yg.type.small, color = colors.muted)
                BasicTextField(
                    state = langState,
                    modifier = Modifier.fillMaxWidth(),
                    textStyle = Yg.type.small.copy(fontFamily = FontFamily.Monospace, color = colors.muted),
                    cursorBrush = SolidColor(colors.accent),
                )
            }
            Box(
                Modifier.focusProperties { canFocus = false }.border(1.dp, colors.line, YShape)
                    .clickable(role = Role.Button) { clipboard.setText(AnnotatedString(codeState.text.toString())) }
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            ) { YText("Copiar", style = Yg.type.small, color = colors.muted) }
            Box(
                Modifier.focusProperties { canFocus = false }.border(1.dp, colors.line, YShape)
                    .clickable(role = Role.Button, onClick = onDelete)
                    .padding(horizontal = 8.dp, vertical = 2.dp),
            ) { YText("×", style = Yg.type.small, color = colors.danger) }
        }
        BasicTextField(
            state = codeState,
            modifier = Modifier.fillMaxWidth().let { if (codeFocusRequester != null) it.focusRequester(codeFocusRequester) else it }
                .exitOnEdges(codeState, onExitUp, onExitDown),
            textStyle = Yg.type.body.copy(fontFamily = FontFamily.Monospace, color = colors.text),
            cursorBrush = SolidColor(colors.accent),
        )
    }
}
