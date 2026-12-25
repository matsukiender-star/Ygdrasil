package app.odin.core.update

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class UpdaterTest {
    private fun release(tag: String, pre: Boolean, vararg files: String) = Release(
        tag = tag,
        prerelease = pre,
        body = "Notas",
        assets = files.map { Asset(it, "https://ejemplo.test/$it", 1L) },
    )

    @Test fun newerPicksHighestStableAndSkipsPrereleaseByDefault() {
        val releases = listOf(
            release("v0.3.10", false),
            release("v0.3.4-pre", true),
        )
        assertEquals("v0.3.10", Updater.newer("0.3.3", releases, includePre = false)?.tag)
    }

    @Test fun githubPrereleaseFlagAloneIsNotATestBuild() {
        // El CI marca todo como prerelease; v0.3.4 sin guion es una versión normal.
        assertEquals("v0.3.4", Updater.newer("0.3.3", listOf(release("v0.3.4", true)), includePre = false)?.tag)
    }

    @Test fun includePreFindsPrereleaseWhenItIsTheOnlyNewer() {
        val releases = listOf(release("v0.3.4-pre", true), release("v0.3.2", false))
        assertEquals("v0.3.4-pre", Updater.newer("0.3.3", releases, includePre = true)?.tag)
        assertNull(Updater.newer("0.3.3", releases, includePre = false))
    }

    @Test fun aTestBuildIsOfferedTheFinalOfTheSameNumber() {
        val pre = release("v0.4.0-pre", true)
        val final = release("v0.4.0", true)
        assertNull(Updater.newer("0.4.0-pre", listOf(pre), includePre = true))
        assertEquals("v0.4.0", Updater.newer("0.4.0-pre", listOf(final, pre), includePre = false)?.tag)
        assertNull(Updater.newer("0.4.0", listOf(final, pre), includePre = true))
    }

    @Test fun noNewerReturnsNull() {
        assertNull(Updater.newer("0.3.10", listOf(release("v0.3.9", false)), includePre = true))
    }

    @Test fun pickFindsAppImageAndRejectsDebAndTarGz() {
        val r = release("v0.3.4", false, "Ygdrasil-0.3.4-x86_64.AppImage", "ygdrasil_0.3.4_amd64.deb", "SHA256SUMS")
        assertEquals("Ygdrasil-0.3.4-x86_64.AppImage", Updater.pick(r, PackageKind.APPIMAGE)?.name)
        assertNull(Updater.pick(r, PackageKind.DEB))
        assertNull(Updater.pick(r, PackageKind.TARGZ))
    }

    @Test fun sha256OfMatchesExactNameOnly() {
        val hashA = "a".repeat(64)
        val hashB = "b".repeat(64)
        val sums = "$hashB  x-Ygdrasil-0.3.4-x86_64.AppImage\n$hashA  Ygdrasil-0.3.4-x86_64.AppImage\n"
        assertEquals(hashA, Updater.sha256Of(sums, "Ygdrasil-0.3.4-x86_64.AppImage"))
        assertNull(Updater.sha256Of(sums, "Ygdrasil-0.3.4"))
    }

    @Test fun shouldCheckOnceEveryDay() {
        val day = 24L * 60 * 60 * 1000
        val now = 10 * day
        assertFalse(Updater.shouldCheck(now - 23L * 60 * 60 * 1000, now))
        assertTrue(Updater.shouldCheck(now - day, now))
        assertTrue(Updater.shouldCheck(0L, now))
    }

    @Test fun parseReleasesReadsGitHubJsonAndIgnoresExtraKeys() {
        val json = """
            [{"tag_name":"v0.3.4","prerelease":false,"body":null,"html_url":"x",
              "assets":[{"name":"Ygdrasil-0.3.4-x86_64.AppImage","browser_download_url":"https://github.com/a/b.AppImage","size":123,"id":9}]}]
        """.trimIndent()
        val parsed = Updater.parseReleases(json)
        assertEquals(1, parsed.size)
        assertEquals("v0.3.4", parsed[0].tag)
        assertEquals("", parsed[0].body)
        assertEquals("https://github.com/a/b.AppImage", parsed[0].assets[0].url)
        assertEquals(123L, parsed[0].assets[0].size)
    }

    @Test fun formatVersionAddsLowercasePrefix() {
        assertEquals("v0.3.5", Updater.formatVersion("0.3.5"))
        assertEquals("v0.3.5", Updater.formatVersion("v0.3.5"))
        assertEquals("v0.3.5", Updater.formatVersion("V0.3.5"))
    }
}
