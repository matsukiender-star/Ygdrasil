package app.odin

import app.odin.data.SettingsStore
import java.nio.file.Files
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class SettingsMigrationTest {
    private fun store(json: String?): SettingsStore {
        val f = Files.createTempDirectory("ygd-set").toFile().resolve("ajustes.json")
        if (json != null) f.writeText(json)
        return SettingsStore(f)
    }

    @Test fun oldSettingsMoveToNativeEditorOnce() {
        val s = store("""{"useNativeEditor": false, "updateCheck": true}""")
        val loaded = s.load()
        assertTrue(loaded.useNativeEditor)
        assertEquals(1, loaded.settingsVersion)
        // Si después elige el web, se respeta.
        s.save(loaded.copy(useNativeEditor = false))
        assertEquals(false, s.load().useNativeEditor)
    }

    @Test fun newInstallUsesNativeEditor() = assertTrue(store(null).load().useNativeEditor)
}
