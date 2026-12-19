package app.odin

import app.odin.ui.settings.APP_VERSION
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals

/** El actualizador compara contra APP_VERSION: si no coincide con gradle.properties, ofrecería actualizar siempre. */
class AppVersionTest {
    @Test fun appVersionMatchesGradleProperties() {
        val props = generateSequence(File("").absoluteFile) { it.parentFile }
            .map { File(it, "gradle.properties") }
            .first { it.isFile && it.readText().contains("app.version=") }
        val version = props.readLines().first { it.startsWith("app.version=") }.substringAfter('=').trim()
        assertEquals(version, APP_VERSION)
    }
}
