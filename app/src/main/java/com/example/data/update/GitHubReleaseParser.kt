package com.example.data.update

import org.json.JSONArray
import org.json.JSONException

/**
 * Reads the GitHub `releases` JSON array into [ReleaseBuild]s.
 *
 * A release is only usable when it is published (not a draft, not a prerelease), its tag is a
 * version, and it carries an `.apk` asset. Everything else is skipped silently: an unreadable
 * release must never look like an update.
 */
object GitHubReleaseParser {

    private const val MAX_NOTES = 700

    @Throws(JSONException::class)
    fun parse(json: String): List<ReleaseBuild> {
        val array = JSONArray(json)
        val builds = ArrayList<ReleaseBuild>(array.length())
        for (i in 0 until array.length()) {
            val release = array.optJSONObject(i) ?: continue
            if (release.optBoolean("draft", false)) continue
            if (release.optBoolean("prerelease", false)) continue
            val tag = release.optString("tag_name", "")
            val tagged = UpdateVersion.parseTag(tag) ?: continue

            val assets = release.optJSONArray("assets") ?: JSONArray()
            var apkUrl = ""
            var apkSize = 0L
            for (j in 0 until assets.length()) {
                val asset = assets.optJSONObject(j) ?: continue
                val assetName = asset.optString("name", "")
                if (!assetName.endsWith(".apk", ignoreCase = true)) continue
                val url = asset.optString("browser_download_url", "")
                if (url.isBlank()) continue
                apkUrl = url
                apkSize = asset.optLong("size", 0L)
                break
            }
            if (apkUrl.isBlank()) continue

            builds += ReleaseBuild(
                versionName = tagged.versionName,
                versionCode = tagged.versionCode,
                notes = trimNotes(release.optString("body", "")),
                downloadUrl = apkUrl,
                sizeBytes = apkSize,
                tag = tag
            )
        }
        return builds
    }

    /** Release notes are shown in a small dialog: keep them short and free of stray carriage returns. */
    private fun trimNotes(body: String): String {
        val text = body.replace("\r\n", "\n").replace('\r', '\n').trim()
        return if (text.length <= MAX_NOTES) text else text.take(MAX_NOTES).trimEnd() + "..."
    }
}
