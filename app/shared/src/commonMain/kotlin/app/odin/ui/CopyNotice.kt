@file:Suppress("DEPRECATION")

package app.odin.ui

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.Clipboard
import androidx.compose.ui.platform.ClipboardManager
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.text.AnnotatedString

private const val COPIED = "Copiado al portapapeles"

/** El portapapeles de toda la app, avisando al copiar: así ningún botón ni Ctrl+C se queda sin aviso. */
@Composable
internal fun rememberNotifyingClipboard(state: AppState): Clipboard {
    val base = LocalClipboard.current
    return remember(base, state) {
        object : Clipboard by base {
            override suspend fun setClipEntry(clipEntry: ClipEntry?) { base.setClipEntry(clipEntry); if (clipEntry != null) state.notify(COPIED) }
        }
    }
}

@Composable
internal fun rememberNotifyingClipboardManager(state: AppState): ClipboardManager {
    val base = LocalClipboardManager.current
    return remember(base, state) {
        object : ClipboardManager by base {
            override fun setText(annotatedString: AnnotatedString) { base.setText(annotatedString); state.notify(COPIED) }
        }
    }
}
