package app.odin

import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.odin.core.AppSettings
import app.odin.core.UiScale
import app.odin.data.SettingsStore
import app.odin.ui.kit.BaseTheme
import app.odin.ui.kit.scaledDensity
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals

class SettingsTest {
    private fun tempFile() = Files.createTempDirectory("aj").resolve("ajustes.json").toFile()

    @Test
    fun settingsRoundTrip() {
        val f = tempFile()
        val saved = AppSettings(BaseTheme.LIGHT, UiScale.LARGE, lastSeenVersion = "0.3.5")
        SettingsStore(f).save(saved)
        assertEquals(saved.migrated(), SettingsStore(f).load())
    }

    @Test
    fun scaleMultipliesDpAndSpEqually() {
        for (s in UiScale.entries) {
            val d = scaledDensity(Density(2f, 1.1f), s)
            assertEquals(2f * 1.1f * s.factor, with(d) { 1.sp.toPx() }, 0.001f)
            assertEquals(2f * s.factor, with(d) { 1.dp.toPx() }, 0.001f)
        }
    }

    @Test
    fun missingOrBrokenSettingsGiveDefaults() {
        val f = tempFile()
        // Sin archivo (o roto) es como una instalación nueva: de fábrica y sin ventana de novedades.
        val fresh = AppSettings(lastSeenVersion = app.odin.ui.settings.APP_VERSION).migrated()
        assertEquals(fresh, SettingsStore(f).load())
        f.writeText("{ esto no es json")
        assertEquals(fresh, SettingsStore(f).load())
    }

    @Test
    fun settingsFromBeforeWhatsNewCountAsAnUpdate() {
        val f = tempFile()
        f.writeText("{}")
        assertEquals("previa", SettingsStore(f).load().lastSeenVersion)
    }
}
