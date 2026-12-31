package com.samfoundsus.splitbuddy.data

import com.samfoundsus.splitbuddy.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

sealed interface UpdateCheckResult {
    data object UpToDate : UpdateCheckResult
    data class Available(
        val version: String,
        val downloadUrl: String
    ) : UpdateCheckResult
    data object Error : UpdateCheckResult
}

/**
 * Checks GitHub Releases for a newer APK using java.net only (zero extra dependencies).
 */
object UpdateChecker {

    private const val TIMEOUT_MS = 10_000
    const val ONE_DAY_MILLIS = 24L * 60L * 60L * 1000L

    fun isConfigured(repo: String = BuildConfig.GITHUB_REPO): Boolean = repo.isNotBlank()

    suspend fun checkForUpdates(
        repo: String = BuildConfig.GITHUB_REPO,
        currentVersion: String = BuildConfig.VERSION_NAME
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        if (repo.isBlank()) return@withContext UpdateCheckResult.UpToDate

        var connection: HttpURLConnection? = null
        try {
            val url = URL("https://api.github.com/repos/$repo/releases/latest")
            connection = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = TIMEOUT_MS
                readTimeout = TIMEOUT_MS
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "SplitBuddy-Android/$currentVersion")
            }

            if (connection.responseCode !in 200..299) {
                return@withContext UpdateCheckResult.Error
            }

            val body = connection.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            parseLatestRelease(body, currentVersion)
        } catch (_: Exception) {
            UpdateCheckResult.Error
        } finally {
            connection?.disconnect()
        }
    }

    internal fun parseLatestRelease(
        jsonBody: String,
        currentVersion: String
    ): UpdateCheckResult {
        return try {
            val root = JSONObject(jsonBody)
            val rawTag = root.optString("tag_name", "").trim()
            if (rawTag.isEmpty()) return UpdateCheckResult.Error

            val cleanTag = rawTag.removePrefix("v").removePrefix("V")
            if (!isNewerVersion(cleanTag, currentVersion)) {
                return UpdateCheckResult.UpToDate
            }

            val assets = root.optJSONArray("assets") ?: return UpdateCheckResult.UpToDate
            var apkUrl: String? = null
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name", "")
                val downloadUrl = asset.optString("browser_download_url", "")
                if (name.endsWith(".apk", ignoreCase = true) && downloadUrl.isNotBlank()) {
                    apkUrl = downloadUrl
                    break
                }
            }

            if (apkUrl.isNullOrBlank()) {
                UpdateCheckResult.UpToDate
            } else {
                UpdateCheckResult.Available(version = cleanTag, downloadUrl = apkUrl)
            }
        } catch (_: Exception) {
            UpdateCheckResult.Error
        }
    }

    /**
     * Compares two semantic version strings as major.minor.patch integers.
     */
    internal fun isNewerVersion(latestTag: String, currentVersion: String): Boolean {
        val latestParts = parseSemVer(latestTag) ?: return false
        val currentParts = parseSemVer(currentVersion) ?: return false
        for (i in 0..2) {
            if (latestParts[i] != currentParts[i]) {
                return latestParts[i] > currentParts[i]
            }
        }
        return false
    }

    private fun parseSemVer(raw: String): IntArray? {
        val clean = raw.trim().removePrefix("v").removePrefix("V").substringBefore('-').substringBefore('+')
        val pieces = clean.split('.')
        if (pieces.isEmpty() || pieces.size > 3) return null
        val out = intArrayOf(0, 0, 0)
        for (i in pieces.indices) {
            out[i] = pieces[i].toIntOrNull()?.takeIf { it >= 0 } ?: return null
        }
        return out
    }
}
