package com.example.data.update

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException

/**
 * Downloads a published APK into the app cache and reports progress.
 *
 * The file is written to a `.part` name first and only renamed once the byte count matches what
 * GitHub said, so a half-downloaded file can never be offered to the installer. A partial file is
 * also checked to be a real APK (a zip), because a captive-portal HTML page saved as `.apk` would
 * otherwise look like a finished download.
 */
class ApkDownloader(
    private val context: Context,
    private val client: OkHttpClient = UpdateChecker.defaultClient()
) {

    suspend fun download(
        url: String,
        fileName: String,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): File = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "updates").apply { mkdirs() }
        dir.listFiles()?.forEach { it.delete() }

        val partial = File(dir, "$fileName.part")
        val target = File(dir, fileName)

        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/octet-stream")
            .header("User-Agent", "JYMusic")
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("HTTP ${response.code}")
            val body = response.body ?: throw IOException("Empty response")
            val total = body.contentLength()
            var downloaded = 0L
            var lastReport = 0L

            partial.outputStream().use { output ->
                body.byteStream().use { input ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        currentCoroutineContext().ensureActive()
                        val read = input.read(buffer)
                        if (read < 0) break
                        output.write(buffer, 0, read)
                        downloaded += read
                        val now = System.currentTimeMillis()
                        if (now - lastReport >= 120L) {
                            lastReport = now
                            onProgress(downloaded, total)
                        }
                    }
                }
            }

            if (total > 0 && downloaded != total) throw IOException("Incomplete download")
            onProgress(downloaded, if (total > 0) total else downloaded)
        }

        if (!looksLikeApk(partial)) {
            partial.delete()
            throw IOException("The downloaded file is not an APK")
        }
        if (target.exists()) target.delete()
        if (!partial.renameTo(target)) throw IOException("Could not keep the downloaded file")
        target
    }

    /** An APK is a zip, so it starts with "PK". Anything else is an error page or a short file. */
    private fun looksLikeApk(file: File): Boolean {
        if (!file.isFile || file.length() < 1024L) return false
        return file.inputStream().use { input ->
            val header = ByteArray(2)
            input.read(header) == 2 && header[0] == 'P'.code.toByte() && header[1] == 'K'.code.toByte()
        }
    }
}
