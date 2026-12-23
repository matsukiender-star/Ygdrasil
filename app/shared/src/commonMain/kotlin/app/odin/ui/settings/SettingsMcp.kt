package app.odin.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import app.odin.ui.AppState
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YCheckbox
import app.odin.ui.kit.YText
import app.odin.ui.kit.YTextField
import app.odin.ui.kit.Yg
import app.odin.ui.setMcp

/** Conexión con IA (MCP): prender el servidor local, el permiso y cómo conectar a Claude Code u otro cliente. */
@Composable
internal fun McpConnectionSettings(state: AppState) {
    val s = state.settings.mcp
    val clipboard = LocalClipboardManager.current
    var copied by remember { mutableStateOf<String?>(null) }
    if (state.platform.isMobile) {
        YText("La conexión con IA solo está en la app de escritorio.", style = Yg.type.body)
        return
    }
    val url = "http://127.0.0.1:${s.port}/mcp"
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        YText(
            "Funciones en prueba: pueden cambiar o fallar. Viene todo apagado; úsalas sabiendo que todavía no están terminadas.",
            style = Yg.type.small,
            color = Yg.c.muted,
        )
        YText("Conexión con IA", style = Yg.type.label)
        YText(
            "Deja que una IA (Claude Code, Gemini u otra con MCP) lea y edite la campaña abierta mientras la ves. " +
                "Solo escucha en esta computadora y pide un token. Cada cambio sale en un aviso y se deshace con Ctrl+Z.",
            style = Yg.type.body,
        )
        YCheckbox(s.enabled, { state.setMcp(s.copy(enabled = it)) }, "Prender la conexión con IA")
        YText(state.mcp.status, style = Yg.type.small, color = if (state.mcp.status.startsWith("No ")) Yg.c.danger else Yg.c.muted)
        YCheckbox(s.canWrite, { state.setMcp(s.copy(canWrite = it)) }, "Dejar que la IA haga cambios (si no, solo lee)")
        YCheckbox(s.mesaView, { state.setMcp(s.copy(mesaView = it)) }, "La IA ve la campaña como la mesa (sin secretos)")
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            var portText by remember(s.port) { mutableStateOf(s.port.toString()) }
            YTextField(portText, { t ->
                portText = t.filter { it.isDigit() }.take(5)
                portText.toIntOrNull()?.takeIf { it in 1024..65535 }?.let { if (it != s.port) state.setMcp(s.copy(port = it)) }
            }, Modifier.width(120.dp), label = "Puerto")
            YButton("Generar token nuevo", { state.setMcp(s, newToken = true); copied = "Token nuevo: vuelve a conectar la IA." }, enabled = s.token.isNotBlank())
        }
        if (s.enabled && s.token.isNotBlank()) {
            YText("Para conectar Claude Code, copia este comando y pégalo en una terminal:", style = Yg.type.label)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                YButton("Copiar comando para Claude Code", {
                    clipboard.setText(AnnotatedString("claude mcp add --transport http ygdrasil $url --header \"Authorization: Bearer ${s.token}\""))
                    copied = "Comando copiado."
                })
                YButton("Copiar JSON (otros clientes)", {
                    clipboard.setText(AnnotatedString("{\"mcpServers\":{\"ygdrasil\":{\"type\":\"http\",\"url\":\"$url\",\"headers\":{\"Authorization\":\"Bearer ${s.token}\"}}}}"))
                    copied = "JSON copiado."
                })
            }
            YText("El token es como una llave: no lo compartas ni lo pegues en chats.", style = Yg.type.small, color = Yg.c.muted)
        }
        copied?.let { YText(it, style = Yg.type.small, color = Yg.c.accent) }
    }
}
