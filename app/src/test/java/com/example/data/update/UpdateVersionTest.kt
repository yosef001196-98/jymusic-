package com.example.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The comparison rules behind the update check. Plain JVM: no Android, no network. */
class UpdateVersionTest {

    private fun build(name: String, code: Int, tag: String = "v$name+$code") = ReleaseBuild(
        versionName = name,
        versionCode = code,
        notes = "",
        downloadUrl = "https://example.invalid/app.apk",
        sizeBytes = 0L,
        tag = tag
    )

    @Test
    fun `tag carries both version name and code`() {
        val parsed = UpdateVersion.parseTag("v1.1+2")
        assertEquals("1.1", parsed?.versionName)
        assertEquals(2, parsed?.versionCode)
    }

    @Test
    fun `tag without a code keeps only the name`() {
        val parsed = UpdateVersion.parseTag("v1.0.0")
        assertEquals("1.0.0", parsed?.versionName)
        assertEquals(-1, parsed?.versionCode)
    }

    @Test
    fun `non version tags are ignored`() {
        assertNull(UpdateVersion.parseTag("jy-music-library-scan"))
        assertNull(UpdateVersion.parseTag("v1.1+abc"))
        assertNull(UpdateVersion.parseTag(""))
        assertNull(UpdateVersion.parseTag("v1."))
    }

    @Test
    fun `version names compare by number not by text`() {
        assertTrue(UpdateVersion.compareNames("1.10", "1.9") > 0)
        assertTrue(UpdateVersion.compareNames("2", "1.9.9") > 0)
        assertEquals(0, UpdateVersion.compareNames("1.1", "1.1.0"))
        assertTrue(UpdateVersion.compareNames("1.0.1", "1.0") > 0)
    }

    @Test
    fun `published code decides when the release publishes one`() {
        assertTrue(UpdateVersion.isNewer(build("1.1", 2), currentCode = 1, currentName = "1.0"))
        assertFalse(UpdateVersion.isNewer(build("9.9", 1), currentCode = 1, currentName = "1.0"))
    }

    @Test
    fun `version name decides when the release has no code`() {
        val noCode = ReleaseBuild("1.2", -1, "", "https://example.invalid/a.apk", 0L, "v1.2")
        assertTrue(UpdateVersion.isNewer(noCode, currentCode = 7, currentName = "1.1"))
        assertFalse(UpdateVersion.isNewer(noCode, currentCode = 7, currentName = "1.2"))
    }

    @Test
    fun `newest picks the highest published build regardless of list order`() {
        val releases = listOf(build("1.1", 2), build("1.3", 4), build("1.2", 3))
        assertEquals("1.3", UpdateVersion.newest(releases, currentCode = 1, currentName = "1.0")?.versionName)
    }

    @Test
    fun `nothing newer means no update`() {
        val releases = listOf(build("1.1", 2), build("1.0", 1))
        assertNull(UpdateVersion.newest(releases, currentCode = 2, currentName = "1.1"))
    }
}
