package com.example.data.update

/**
 * A build published on GitHub, as far as the updater cares about it.
 *
 * [versionCode] comes from the release tag (`v1.1+2` -> 2). It is -1 when the release does not
 * publish a code, and then [versionName] is the only thing to compare.
 */
data class ReleaseBuild(
    val versionName: String,
    val versionCode: Int,
    val notes: String,
    val downloadUrl: String,
    val sizeBytes: Long,
    val tag: String
)

/** The outcome of one check against GitHub. */
sealed class UpdateCheck {
    data class Available(val build: ReleaseBuild) : UpdateCheck()
    object UpToDate : UpdateCheck()
    data class Failed(val reason: UpdateFailure, val detail: String? = null) : UpdateCheck()
}

/** Why a check did not produce a version to compare. Each one ends in a plain sentence on screen. */
enum class UpdateFailure {
    /** The phone could not reach GitHub at all. */
    NO_NETWORK,

    /** GitHub refused the request because this IP has asked too often. */
    RATE_LIMITED,

    /** The repo has no release the app can compare itself against. */
    NO_RELEASES,

    /** GitHub answered, but not with a usable releases list. */
    SERVER_ERROR,

    /** GitHub answered with something the app could not read. */
    BAD_RESPONSE
}

/** Where the update sheet is in its short life. */
enum class UpdatePhase {
    IDLE,
    CHECKING,
    AVAILABLE,
    DOWNLOADING,
    READY,

    /** The file is downloaded, but Android needs the "install unknown apps" switch turned on. */
    NEEDS_PERMISSION,

    /** The file is fine, but it cannot replace the copy on this phone (a different signing key). */
    INCOMPATIBLE,
    UP_TO_DATE,
    ERROR
}

/**
 * Everything the update sheet draws. Held in a StateFlow so the screen and the downloader never
 * disagree about what is happening.
 */
data class UpdateUiState(
    val phase: UpdatePhase = UpdatePhase.IDLE,
    val build: ReleaseBuild? = null,
    val currentVersionName: String = "",
    val currentVersionCode: Int = 0,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val message: String? = null,
    val sheetVisible: Boolean = false
) {
    /** 0..1 while the total size is known, null when it is not (spinner instead of a bar). */
    val progress: Float?
        get() = if (totalBytes > 0) (downloadedBytes.toFloat() / totalBytes).coerceIn(0f, 1f) else null

    /** True once a newer build is known and waiting for the user. */
    val hasUpdate: Boolean
        get() = build != null && phase == UpdatePhase.AVAILABLE
}
