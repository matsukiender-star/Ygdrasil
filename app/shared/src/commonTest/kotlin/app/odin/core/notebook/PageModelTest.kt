package app.odin.core.notebook

import app.odin.core.Campaign
import app.odin.core.SessionLog
import kotlinx.serialization.json.Json
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse

class PageModelTest {
    private val json = Json { encodeDefaults = true }

    @Test fun bodyAndPathAreNotSerialized() {
        val p = Page(id = "pg-1", path = "a/b.md", title = "T", body = "SECRETO-CUERPO")
        val s = json.encodeToString(Page.serializer(), p)
        assertFalse("SECRETO-CUERPO" in s)
        assertFalse("a/b.md" in s)
        assertEquals("pg-1", json.decodeFromString(Page.serializer(), s).id)
    }

    @Test fun oldSessionJsonStillReads() {
        val s = json.decodeFromString(SessionLog.serializer(), """{"id":"s","number":1}""")
        assertEquals(SessionStatus.PREPARING, s.status)
        assertEquals(emptyList(), s.pageIds)
    }

    @Test fun campaignDefaults() {
        val c = Campaign(id = "c", name = "C")
        assertEquals(6, c.version)
        assertEquals(emptyList(), c.pages)
    }
}
