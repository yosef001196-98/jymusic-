package com.example.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Reads a real shaped GitHub releases response. Robolectric gives the JVM the same org.json the
 * phone has, so this exercises the parser the app actually runs.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class GitHubReleaseParserTest {

    private val releasesJson = """
        [
          {
            "tag_name": "jy-music-library-scan",
            "name": "JY Music - full library scan",
            "draft": false,
            "prerelease": false,
            "body": "Older release without a version tag.",
            "assets": [{"name": "app-debug.apk", "size": 26913668, "browser_download_url": "https://github.com/o/r/releases/download/jy-music-library-scan/app-debug.apk"}]
          },
          {
            "tag_name": "v1.2+3",
            "name": "JY Music 1.2",
            "draft": true,
            "prerelease": false,
            "body": "Draft: not published yet.",
            "assets": [{"name": "JY-Music-1.2.apk", "size": 27000000, "browser_download_url": "https://github.com/o/r/releases/download/v1.2+3/JY-Music-1.2.apk"}]
          },
          {
            "tag_name": "v1.1+2",
            "name": "JY Music 1.1",
            "draft": false,
            "prerelease": false,
            "body": "In-app updates.",
            "assets": [
              {"name": "checksums.txt", "size": 64, "browser_download_url": "https://github.com/o/r/releases/download/v1.1+2/checksums.txt"},
              {"name": "JY-Music-1.1.apk", "size": 26920000, "browser_download_url": "https://github.com/o/r/releases/download/v1.1+2/JY-Music-1.1.apk"}
            ]
          },
          {
            "tag_name": "v2.0+9",
            "name": "Beta",
            "draft": false,
            "prerelease": true,
            "body": "Prerelease: skipped.",
            "assets": [{"name": "JY-Music-2.0.apk", "size": 1, "browser_download_url": "https://github.com/o/r/releases/download/v2.0+9/JY-Music-2.0.apk"}]
          }
        ]
    """.trimIndent()

    @Test
    fun `only published versioned releases with an apk survive`() {
        val builds = GitHubReleaseParser.parse(releasesJson)
        assertEquals(1, builds.size)
        val build = builds.first()
        assertEquals("1.1", build.versionName)
        assertEquals(2, build.versionCode)
        assertEquals(26920000L, build.sizeBytes)
        assertTrue(build.downloadUrl.endsWith("JY-Music-1.1.apk"))
        assertEquals("In-app updates.", build.notes)
    }

    @Test
    fun `parsed release drives the update decision`() {
        val builds = GitHubReleaseParser.parse(releasesJson)
        assertEquals("1.1", UpdateVersion.newest(builds, currentCode = 1, currentName = "1.0")?.versionName)
        assertEquals(null, UpdateVersion.newest(builds, currentCode = 2, currentName = "1.1"))
    }

    @Test
    fun `empty releases list parses to nothing`() {
        assertTrue(GitHubReleaseParser.parse("[]").isEmpty())
    }
}
