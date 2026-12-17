package app.odin.android

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import app.odin.data.FolderCampaignStore
import app.odin.data.SettingsStore
import app.odin.ui.App
import app.odin.ui.AppState
import java.io.File

/**
 * La interfaz está pensada para pantallas de computadora. En Android se reduce la escala para que quepa
 * en pantallas de menos de [DESIGN_WIDTH_DP] de ancho, mientras se hace la versión de celular (concepto 05).
 */
private const val DESIGN_WIDTH_DP = 1100f

class MainActivity : ComponentActivity() {
    private var state: AppState? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val platform = AndroidPlatform(this)
        val store = FolderCampaignStore(File(filesDir, "campanas"))
        val settingsStore = SettingsStore(File(filesDir, "ajustes.json"))
        setContent {
            val scope = rememberCoroutineScope()
            val appState = remember { AppState(store, platform, scope, settingsStore.load(), settingsStore::save).also { state = it } }
            val density = LocalDensity.current
            val widthDp = LocalConfiguration.current.screenWidthDp.toFloat()
            val factor = (widthDp / DESIGN_WIDTH_DP).coerceAtMost(1f)
            CompositionLocalProvider(LocalDensity provides Density(density.density * factor, density.fontScale)) {
                App(appState)
            }
        }
    }

    // Android puede cerrar la app en cualquier momento después de onStop: se guarda ahí.
    override fun onStop() {
        state?.flush()
        super.onStop()
    }
}
