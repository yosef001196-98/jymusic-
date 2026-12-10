package com.example.data.update

import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.util.concurrent.TimeUnit

/**
 * Asks GitHub for the repo's releases and says whether a newer build exists.
 *
 * Every failure path returns a [UpdateCheck.Failed] instead of throwing, so a dead connection or a
 * rate limit ends as one quiet sentence on screen rather than a crash.
 */
class UpdateChecker(
    private val client: OkHttpClient = defaultClient(),
    private val repoSlug: String = BuildConfig.GITHUB_REPO
) {

    suspend fun check(currentCode: Int, currentName: String): UpdateCheck =
        withContext(Dispatchers.IO) {
            val request = Request.Builder()
                .url("https://api.github.com/repos/$repoSlug/releases?per_page=30")
                .header("Accept", "application/vnd.github+json")
                .header("X-GitHub-Api-Version", "2022-11-28")
                .header("User-Agent", "JYMusic/$currentName")
                .build()

            val response = try {
                client.newCall(request).execute()
            } catch (e: IOException) {
                return@withContext UpdateCheck.Failed(UpdateFailure.NO_NETWORK)
            }

            response.use { res ->
                if (res.code == 403 || res.code == 429) {
                    return@use UpdateCheck.Failed(UpdateFailure.RATE_LIMITED)
                }
                if (!res.isSuccessful) {
                    return@use UpdateCheck.Failed(UpdateFailure.SERVER_ERROR, "HTTP ${res.code}")
                }
                val body = try {
                    res.body?.string()
                } catch (e: IOException) {
                    null
                } ?: return@use UpdateCheck.Failed(UpdateFailure.NO_NETWORK)

                val builds = try {
                    GitHubReleaseParser.parse(body)
                } catch (e: Exception) {
                    return@use UpdateCheck.Failed(UpdateFailure.BAD_RESPONSE)
                }
                if (builds.isEmpty()) return@use UpdateCheck.Failed(UpdateFailure.NO_RELEASES)

                val newest = UpdateVersion.newest(builds, currentCode, currentName)
                if (newest == null) UpdateCheck.UpToDate else UpdateCheck.Available(newest)
            }
        }

    companion object {
        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .callTimeout(60, TimeUnit.SECONDS)
            .build()
    }
}
