package app.odin.core.notebook

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class PageFileTest {
    // Ejemplo de la sección 5.1 del diseño (sin los comentarios `# ...` de las llaves: se descartan al leer).
    private val sample = """---
id: pg-7f3k2q
modo: bloques
sesion: ses-4a1b
rol: sesion
plantilla: lazy-dm
privada: true
---
# La llegada a Puerto Gris

Texto normal con un enlace a @[Ilse Montaraz](npc-91kd2).

> [!leer] La niebla
> El puerto huele a sal y a brea… ^b-a81

> [!secreto]
> Ilse trabaja para el Gremio de la Ceniza. ^b-a83
"""
    private fun parse(text: String, path: String = "Mundo/Puerto Gris.md") = PageFile.parse(path, text) { "pg-new" }

    @Test fun roundTripSample() {
        val p = parse(sample)
        assertEquals("Puerto Gris", p.title)
        assertEquals("pg-7f3k2q", p.id)
        assertEquals(PageMode.BLOCKS, p.mode)
        assertEquals("ses-4a1b", p.sessionId)
        assertEquals(SessionRole.SESSION, p.sessionRole)
        assertEquals("lazy-dm", p.template)
        assertTrue(p.private)
        assertEquals(sample, PageFile.write(p))
    }

    @Test fun noHeaderKeepsBodyByteForByte() {
        val body = "Uno\n\n  Dos con espacios  \n\n\nTres\n"
        val p = parse(body, "Nota.md")
        assertEquals("pg-new", p.id)
        assertEquals(PageMode.FREE, p.mode)
        assertEquals(body, p.body)
        val out = PageFile.write(p)
        assertTrue(out.startsWith("---\nid: pg-new\nmodo: libre\n---\n"))
        assertEquals(body, out.substringAfter("---\n").substringAfter("---\n"))
        assertEquals(body, parse(out).body)
    }

    @Test fun unknownHeaderIsKept() {
        val text = "---\nid: pg-1\naliases: [a, b]\nmodo: libre\ntags:\n  - x\n---\nHola\n"
        val p = parse(text)
        assertEquals("aliases: [a, b]\ntags:\n  - x", p.extraHeader)
        val out = PageFile.write(p)
        assertEquals("---\nid: pg-1\nmodo: libre\naliases: [a, b]\ntags:\n  - x\n---\nHola\n", out)
        assertEquals(out, PageFile.write(parse(out)))
    }

    @Test fun crlfReadsTheSame() {
        val p = parse(sample.replace("\n", "\r\n"))
        assertEquals(parse(sample), p)
        assertFalse('\r' in PageFile.write(p))
    }

    @Test fun emptyFile() {
        val p = parse("", "Vacía.md")
        assertEquals("", p.body)
        assertEquals("Vacía", p.title)
        assertEquals("pg-new", p.id)
        assertEquals("---\nid: pg-new\nmodo: libre\n---\n", PageFile.write(p))
    }

    @Test fun titleComesFromFileNameNotHeading() {
        assertEquals("Muelle", parse("# Otro\n", "a/b/Muelle.md").title)
    }

    @Test fun unterminatedHeaderIsBody() {
        val t = "---\nid: x\nHola"
        assertEquals(t, parse(t).body)
    }
}
