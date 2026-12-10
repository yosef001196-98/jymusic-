package com.example.data.update

/**
 * Version rules for the in-app updater.
 *
 * A published build is described by its release tag: `v1.1+2` means versionName `1.1` and
 * versionCode `2`. The `+code` part is optional; without it only the version name is compared.
 * Plain Kotlin on purpose: no Android classes, so the rules can be unit tested on the JVM.
 */
object UpdateVersion {

    /** A release tag split into the two things the app compares. */
    data class TaggedVersion(val versionName: String, val versionCode: Int)

    /**
     * Reads `v1.1+2`, `1.1`, `V1.1` into a [TaggedVersion]. Returns null for tags that are not
     * versions at all, such as the older `jy-music-library-scan` release.
     */
    fun parseTag(tag: String): TaggedVersion? {
        val trimmed = tag.trim().removePrefix("v").removePrefix("V")
        if (trimmed.isEmpty()) return null
        val plus = trimmed.indexOf('+')
        val name = if (plus >= 0) trimmed.substring(0, plus) else trimmed
        val codeText = if (plus >= 0) trimmed.substring(plus + 1) else null
        if (!isVersionName(name)) return null
        if (codeText == null) return TaggedVersion(name, -1)
        val code = codeText.toIntOrNull() ?: return null
        if (code < 0) return null
        return TaggedVersion(name, code)
    }

    /** True for `1`, `1.2`, `1.2.3`: digits and dots only, and no empty segment. */
    fun isVersionName(name: String): Boolean =
        name.isNotEmpty() && name.split('.').all { part ->
            part.isNotEmpty() && part.all { it.isDigit() }
        }

    /**
     * Compares two version names number by number, so `1.10` is newer than `1.9` (string order
     * would get that backwards). Missing segments count as zero: `1.1` equals `1.1.0`.
     */
    fun compareNames(a: String, b: String): Int {
        val left = a.split('.').map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        val right = b.split('.').map { it.takeWhile(Char::isDigit).toIntOrNull() ?: 0 }
        val size = maxOf(left.size, right.size)
        for (i in 0 until size) {
            val l = left.getOrElse(i) { 0 }
            val r = right.getOrElse(i) { 0 }
            if (l != r) return if (l > r) 1 else -1
        }
        return 0
    }

    /**
     * True when [published] is a build the phone does not have yet. A published versionCode wins
     * when there is one; otherwise the version names decide.
     */
    fun isNewer(published: ReleaseBuild, currentCode: Int, currentName: String): Boolean {
        if (published.versionCode > 0) return published.versionCode > currentCode
        return compareNames(published.versionName, currentName) > 0
    }

    /** The newest published build that is newer than the running app, or null when there is none. */
    fun newest(published: List<ReleaseBuild>, currentCode: Int, currentName: String): ReleaseBuild? =
        published.filter { isNewer(it, currentCode, currentName) }.maxWithOrNull(newestFirst)

    /** Ordering for [newest]: versionCode when both releases have one, version name otherwise. */
    val newestFirst: Comparator<ReleaseBuild> = Comparator { a, b ->
        if (a.versionCode > 0 && b.versionCode > 0) {
            a.versionCode.compareTo(b.versionCode)
        } else {
            compareNames(a.versionName, b.versionName)
        }
    }
}
