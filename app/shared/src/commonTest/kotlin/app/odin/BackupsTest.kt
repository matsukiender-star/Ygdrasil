package app.odin

import app.odin.core.BackupInfo
import app.odin.core.backupLabel
import app.odin.core.effectiveBackupFolder
import app.odin.core.isBackupStale
import app.odin.core.sortBackups
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BackupsTest {
    private val day = 86_400_000L

    @Test
    fun sortsNewestFirst() {
        val a = BackupInfo("a", "2026-12-01_10-00-00.ygd", 100)
        val b = BackupInfo("b", "2026-12-03_10-00-00.ygd", 300)
        val c = BackupInfo("c", "2026-12-02_10-00-00.ygd", 200)
        assertEquals(listOf("b", "c", "a"), sortBackups(listOf(a, b, c)).map { it.path })
    }

    @Test
    fun customFolderWinsOverDefault() {
        assertEquals("/drive/respaldos", effectiveBackupFolder("/drive/respaldos", "/datos/respaldos"))
        assertEquals("/datos/respaldos", effectiveBackupFolder(null, "/datos/respaldos"))
        assertEquals("/datos/respaldos", effectiveBackupFolder("  ", "/datos/respaldos"))
    }

    @Test
    fun staleWhenMissingOrOlderThanSevenDays() {
        val now = 100 * day
        assertTrue(isBackupStale(null, now))
        assertTrue(isBackupStale(now - 8 * day, now))
        assertFalse(isBackupStale(now - 7 * day, now))
        assertFalse(isBackupStale(now - day, now))
    }

    @Test
    fun labelIsReadable() {
        assertEquals("17/12/2026 14:30", backupLabel("2026-12-17_14-30-05.ygd"))
        assertEquals("raro", backupLabel("raro.ygd"))
    }
}
