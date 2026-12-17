package app.odin.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.People
import androidx.compose.material.icons.outlined.Search
import androidx.compose.runtime.Composable
import androidx.compose.ui.ImageComposeScene
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.use
import app.odin.core.AppSettings
import app.odin.core.UiScale
import app.odin.ui.kit.BaseTheme
import app.odin.ui.kit.Yg
import app.odin.ui.kit.FanItem
import app.odin.ui.kit.YButton
import app.odin.ui.kit.YFab
import app.odin.ui.kit.YFanMenu
import app.odin.ui.kit.YButtonKind
import app.odin.ui.kit.YCheckbox
import app.odin.ui.kit.YDialog
import app.odin.ui.kit.YIconButton
import app.odin.ui.kit.YMenu
import app.odin.ui.kit.YMenuItem
import app.odin.ui.kit.YPicker
import app.odin.ui.kit.YTab
import app.odin.ui.kit.YText
import app.odin.ui.kit.YTextField
import app.odin.ui.kit.YToast
import app.odin.ui.kit.YgTheme
import org.jetbrains.skia.EncodedImageFormat
import java.io.File

/** Captura todos los componentes del kit, en negro y en blanco, para revisarlos de un vistazo. */
fun renderKitGallery(out: File) {
    for (base in BaseTheme.entries) {
        for (scale in listOf(UiScale.NORMAL, UiScale.XLARGE)) {
            val suffix = "${if (base == BaseTheme.DARK) "negro" else "blanco"}-${if (scale == UiScale.NORMAL) "normal" else "muygrande"}"
            render(File(out, "00-kit-$suffix.png")) { YgTheme(AppSettings(base, scale)) { Gallery(dialog = false) } }
            render(File(out, "00-kit-ventana-$suffix.png")) { YgTheme(AppSettings(base, scale)) { Gallery(dialog = true) } }
        }
    }
}

private fun render(file: File, content: @Composable () -> Unit) {
    ImageComposeScene(1200, 760).use { scene ->
        scene.setContent(content)
        repeat(5) { scene.render(it * 16_000_000L) }
        val data = scene.render(100_000_000L).encodeToData(EncodedImageFormat.PNG) ?: error("No se pudo codificar ${file.name}")
        file.writeBytes(data.bytes)
        println("Imagen: ${file.absolutePath}")
    }
}

@Composable
private fun Gallery(dialog: Boolean) {
    Box(Modifier.fillMaxSize().background(Yg.c.bg)) {
        Column(Modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            YText("COMPONENTES DEL KIT", style = Yg.type.title)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                YTab("Tablero", Icons.Outlined.AccountTree, selected = true) {}
                YTab("NPC", Icons.Outlined.People, selected = false) {}
            }
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                YButton("Contorno", {})
                YButton("Nuevo NPC", {}, kind = YButtonKind.FILLED, icon = Icons.Outlined.Add)
                YButton("Borrar", {}, kind = YButtonKind.DANGER, icon = Icons.Outlined.Delete)
                YButton("Desactivado", {}, enabled = false)
                YIconButton(Icons.Outlined.Search, "Buscar (Ctrl+K)", {})
            }
            Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                YTextField("", {}, Modifier.width(260.dp), label = "Nombre", placeholder = "Rol de Lord Varn (por ejemplo, Mentor)")
                YTextField("Lord Varn", {}, Modifier.width(220.dp), label = "Con texto")
                YPicker("Tipo", "Aliado", listOf("Aliado", "Enemigo"), { it }, {})
            }
            YCheckbox(false, {}, "Llenarla con la campaña de ejemplo")
            YCheckbox(true, {}, "Secreta: solo la ve el DM")
            YText("Texto tenue para notas y ejemplos", color = Yg.c.muted)
            Box {
                YButton("Menú abierto", {})
                YMenu(!dialog, {}) {
                    YMenuItem("Volver a la repisa", {})
                    YMenuItem("Negro", {}, selected = true)
                    YMenuItem("Blanco", {})
                }
            }
        }
        if (dialog) {
            YDialog("Nueva campaña", {}, actions = {
                YButton("Cancelar", {})
                YButton("Crear", {}, kind = YButtonKind.FILLED)
            }) {
                YTextField("", {}, label = "Nombre", placeholder = "Bruma sobre Puerto Gris")
                YCheckbox(false, {}, "Llenarla con la campaña de ejemplo")
            }
        }
        if (!dialog) {
            Box(Modifier.align(androidx.compose.ui.Alignment.BottomCenter).padding(bottom = 24.dp)) {
                YFab(true, "Crear") {}
                YFanMenu(true, {}, listOf("NPC", "Facción", "Lugar", "Trama", "Familia", "Criatura", "Objeto", "Misión", "Nota").map {
                    FanItem(it, Icons.Outlined.Add, Yg.c.accent) {}
                })
            }
        } else {
            YToast("Campaña exportada")
        }
    }
}
