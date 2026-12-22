package app.odin.desktop

import kotlin.test.Test
import kotlin.test.assertTrue

class ReleaseNotesTest {
    /** La nota de la versión (notas/vX.Y.Z.md) viaja dentro de la app para la ventana de novedades. */
    @Test fun notesOfThisVersionAreBundled() {
        assertTrue(!DesktopPlatform().releaseNotes().isNullOrBlank())
    }
}
