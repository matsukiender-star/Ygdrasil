package app.odin.ui.settings

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class WhatsNewTest {
    @Test fun showsOnlyAfterAnUpdate() {
        assertTrue(whatsNewPending("0.0.1", "notas"))
        assertTrue(whatsNewPending("previa", "notas"))
        assertFalse(whatsNewPending(APP_VERSION, "notas")) // ya las vio
        assertFalse(whatsNewPending("", "notas")) // ajustes de fábrica (instalación nueva o pruebas)
        assertFalse(whatsNewPending("0.0.1", null)) // la app no trae notas
    }

    @Test fun sectionLinesBecomeHeadings() {
        assertEquals("intro\n### Editor\n- usa @ y 2d6", forDialog("intro\nEditor:\n- usa `@` y 2d6"))
    }
}
