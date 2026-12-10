package com.example.ui.viewmodel

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.update.ApkDownloader
import com.example.data.update.ApkInstaller
import com.example.data.update.UpdateCheck
import com.example.data.update.UpdateChecker
import com.example.data.update.UpdateFailure
import com.example.data.update.UpdatePhase
import com.example.data.update.UpdateUiState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File

/**
 * Drives the in-app update: one check on launch, one on demand, one download at a time.
 *
 * A check that fails on launch stays silent (nobody wants a network error on startup); the same
 * failure after the user asked for a check is shown with a plain sentence and a retry.
 */
class UpdateViewModel(application: Application) : AndroidViewModel(application) {

    private val context = application.applicationContext
    private val checker = UpdateChecker()
    private val downloader = ApkDownloader(context)

    private val _state = MutableStateFlow(
        UpdateUiState(
            currentVersionName = BuildConfig.VERSION_NAME,
            currentVersionCode = BuildConfig.VERSION_CODE
        )
    )
    val state: StateFlow<UpdateUiState> = _state.asStateFlow()

    private var checkJob: Job? = null
    private var downloadJob: Job? = null
    private var downloadedApk: File? = null
    private var checkedOnLaunch = false
    private var lastFailureWasDownload = false

    /** The quiet launch check: only a real newer build brings the sheet up. */
    fun checkOnLaunch() {
        if (checkedOnLaunch) return
        checkedOnLaunch = true
        check(announce = false)
    }

    /** The explicit "check for updates" action: always answers, even when there is nothing new. */
    fun checkManually() {
        if (_state.value.phase == UpdatePhase.READY && downloadedApk?.isFile == true) {
            // A finished download is more useful than a fresh check; just show it again.
            _state.value = _state.value.copy(sheetVisible = true)
            return
        }
        check(announce = true)
    }

    private fun check(announce: Boolean) {
        val phase = _state.value.phase
        if (phase == UpdatePhase.CHECKING || phase == UpdatePhase.DOWNLOADING) {
            if (announce) _state.value = _state.value.copy(sheetVisible = true)
            return
        }
        checkJob?.cancel()
        _state.value = _state.value.copy(
            phase = UpdatePhase.CHECKING,
            message = null,
            sheetVisible = _state.value.sheetVisible || announce
        )
        checkJob = viewModelScope.launch {
            val result = checker.check(BuildConfig.VERSION_CODE, BuildConfig.VERSION_NAME)
            lastFailureWasDownload = false
            _state.value = when (result) {
                is UpdateCheck.Available -> _state.value.copy(
                    phase = UpdatePhase.AVAILABLE,
                    build = result.build,
                    message = null,
                    sheetVisible = true
                )
                UpdateCheck.UpToDate -> _state.value.copy(
                    phase = UpdatePhase.UP_TO_DATE,
                    build = null,
                    message = null,
                    sheetVisible = announce
                )
                is UpdateCheck.Failed -> _state.value.copy(
                    phase = UpdatePhase.ERROR,
                    message = messageFor(result),
                    sheetVisible = announce
                )
            }
        }
    }

    fun download() {
        val build = _state.value.build ?: return
        if (downloadJob?.isActive == true) return
        _state.value = _state.value.copy(
            phase = UpdatePhase.DOWNLOADING,
            downloadedBytes = 0L,
            totalBytes = build.sizeBytes,
            message = null,
            sheetVisible = true
        )
        downloadJob = viewModelScope.launch {
            try {
                val file = downloader.download(
                    url = build.downloadUrl,
                    fileName = "JY-Music-${build.versionName}.apk"
                ) { done, total ->
                    _state.value = _state.value.copy(
                        downloadedBytes = done,
                        totalBytes = if (total > 0) total else _state.value.totalBytes
                    )
                }
                val problem = ApkInstaller.inspect(context, file)
                if (problem != null) {
                    downloadedApk = null
                    file.delete()
                    _state.value = _state.value.copy(
                        phase = if (problem == ApkInstaller.Problem.DIFFERENT_SIGNATURE) {
                            UpdatePhase.INCOMPATIBLE
                        } else {
                            UpdatePhase.ERROR
                        },
                        downloadedBytes = 0L,
                        message = messageFor(problem)
                    )
                    return@launch
                }
                downloadedApk = file
                _state.value = _state.value.copy(
                    phase = UpdatePhase.READY,
                    downloadedBytes = file.length(),
                    totalBytes = file.length(),
                    message = null
                )
                openInstaller()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                lastFailureWasDownload = true
                _state.value = _state.value.copy(
                    phase = UpdatePhase.ERROR,
                    message = "The download didn't finish. Check your connection and try again."
                )
            }
        }
    }

    fun cancelDownload() {
        if (downloadJob?.isActive != true) return
        downloadJob?.cancel()
        downloadJob = null
        _state.value = _state.value.copy(
            phase = if (_state.value.build != null) UpdatePhase.AVAILABLE else UpdatePhase.IDLE,
            downloadedBytes = 0L,
            message = null
        )
    }

    /** "Try again" on the sheet: repeat whichever step failed. */
    fun retry() {
        if (lastFailureWasDownload && _state.value.build != null) download() else checkManually()
    }

    /** Hands the finished file to the system installer again (the user may have cancelled it). */
    fun install() {
        openInstaller()
    }

    fun closeSheet() {
        _state.value = _state.value.copy(sheetVisible = false)
    }

    private fun openInstaller() {
        val file = downloadedApk
        if (file == null || !file.isFile) {
            downloadedApk = null
            _state.value = _state.value.copy(
                phase = UpdatePhase.AVAILABLE,
                message = "The downloaded file is gone. Download it again."
            )
            return
        }
        if (!ApkInstaller.canInstall(context)) {
            _state.value = _state.value.copy(
                phase = UpdatePhase.NEEDS_PERMISSION,
                message = "Android needs your permission before JY Music can install an app. " +
                    "Turn on \"Allow from this source\", come back and tap Install now.",
                sheetVisible = true
            )
            return
        }
        if (!ApkInstaller.open(context, file)) {
            _state.value = _state.value.copy(
                phase = UpdatePhase.READY,
                message = "This phone has no installer to open the file with."
            )
        }
    }

    /** Opens the per-app "install unknown apps" screen; the user flips the switch there. */
    fun openInstallPermission() {
        try {
            context.startActivity(ApkInstaller.unknownSourcesSettings(context))
        } catch (e: Exception) {
            _state.value = _state.value.copy(
                phase = UpdatePhase.NEEDS_PERMISSION,
                message = "Couldn't open that screen. Go to Settings > Apps > JY Music > " +
                    "Install unknown apps and allow it there."
            )
        }
    }

    private fun messageFor(problem: ApkInstaller.Problem): String = when (problem) {
        ApkInstaller.Problem.DIFFERENT_SIGNATURE ->
            "This build is signed with a different key from the copy on this phone, so Android " +
                "won't install it over the old one. Uninstall JY Music and install the new " +
                "version from the release page once; updates install here from then on."
        ApkInstaller.Problem.WRONG_APP, ApkInstaller.Problem.NOT_AN_APK ->
            "The file that downloaded isn't a JY Music update. Try again."
        ApkInstaller.Problem.NOT_NEWER ->
            "That build isn't newer than the one on this phone. Nothing to install."
    }

    private fun messageFor(failure: UpdateCheck.Failed): String = when (failure.reason) {
        UpdateFailure.NO_NETWORK ->
            "No internet connection. Check your connection and try again."
        UpdateFailure.RATE_LIMITED ->
            "GitHub is limiting update checks right now. Try again in a little while."
        UpdateFailure.NO_RELEASES ->
            "No published builds to compare against yet."
        UpdateFailure.SERVER_ERROR ->
            "GitHub didn't answer properly${failure.detail?.let { " ($it)" } ?: ""}. Try again later."
        UpdateFailure.BAD_RESPONSE ->
            "Couldn't read the release information from GitHub."
    }
}
