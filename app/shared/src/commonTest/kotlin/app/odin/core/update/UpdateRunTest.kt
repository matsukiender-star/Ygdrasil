package app.odin.core.update

import app.odin.core.sha256Hex
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class UpdateRunTest {
    private val abcHash = "ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad"

    @Test fun sha256OfAbcIsTheKnownValue() = assertEquals(abcHash, sha256Hex("abc".encodeToByteArray()))

    @Test fun verifyAcceptsMatchingHashAndRejectsOthers() {
        val sums = "$abcHash  Ygdrasil.AppImage\n${"0".repeat(64)}  otro.exe\n"
        assertTrue(UpdateRun.verify("abc".encodeToByteArray(), sums, "Ygdrasil.AppImage"))
        assertFalse(UpdateRun.verify("abd".encodeToByteArray(), sums, "Ygdrasil.AppImage"))
        assertFalse(UpdateRun.verify("abc".encodeToByteArray(), sums, "no-existe"))
    }
}
