package io.github.amadeusssssss.hypertransit

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL

/** Checks GitHub Releases for newer Hyper Transit Island versions. */
object UpdateChecker {

    const val LATEST_RELEASE_API =
        "https://api.github.com/repos/Amadeusssssss/HyperTransitIsland/releases/latest"
    const val RELEASES_PAGE =
        "https://github.com/Amadeusssssss/HyperTransitIsland/releases"

    data class ReleaseInfo(
        val tagName: String,
        val version: String,
        val htmlUrl: String,
        val apkUrl: String?,
        val body: String,
    )

    sealed interface Result {
        data class UpdateAvailable(val release: ReleaseInfo) : Result
        data class UpToDate(val currentVersion: String) : Result
        data class Error(val message: String) : Result
    }

    internal fun isNewerVersion(remote: String, current: String): Boolean {
        val rClean = remote.trim().removePrefix("v").removePrefix("V")
        val cClean = current.trim().removePrefix("v").removePrefix("V")
        val (rCore, rPre) = rClean.split('-', limit = 2).let { it[0] to it.getOrElse(1) { "" } }
        val (cCore, cPre) = cClean.split('-', limit = 2).let { it[0] to it.getOrElse(1) { "" } }
        val rParts = rCore.split('.').map { it.toIntOrNull() ?: 0 }
        val cParts = cCore.split('.').map { it.toIntOrNull() ?: 0 }
        val len = maxOf(rParts.size, cParts.size)
        for (i in 0 until len) {
            val rv = rParts.getOrElse(i) { 0 }
            val cv = cParts.getOrElse(i) { 0 }
            if (rv != cv) return rv > cv
        }
        return rPre.isEmpty() && cPre.isNotEmpty()
    }

    internal fun parseReleaseJson(jsonText: String): ReleaseInfo? = runCatching {
        val obj = JSONObject(jsonText)
        val tagName = obj.optString("tag_name").trim()
        val version = tagName.removePrefix("v").removePrefix("V")
        if (tagName.isBlank() || version.isBlank()) return null
        val htmlUrl = obj.optString("html_url").trim().ifEmpty { RELEASES_PAGE }
        val body = obj.optString("body").trim()
        val assets = obj.optJSONArray("assets")
        var apkUrl: String? = null
        if (assets != null) {
            for (i in 0 until assets.length()) {
                val asset = assets.optJSONObject(i) ?: continue
                val name = asset.optString("name").trim()
                if (name.endsWith(".apk", ignoreCase = true)) {
                    apkUrl = asset.optString("browser_download_url").trim().ifEmpty { null }
                    if (apkUrl != null) break
                }
            }
        }
        ReleaseInfo(
            tagName = tagName,
            version = version,
            htmlUrl = htmlUrl,
            apkUrl = apkUrl,
            body = body,
        )
    }.getOrNull()

    suspend fun check(currentVersion: String): Result = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            conn = (URL(LATEST_RELEASE_API).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 8_000
                readTimeout = 8_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "HyperTransitIsland/$currentVersion")
            }
            val code = conn.responseCode
            if (code != HttpURLConnection.HTTP_OK) {
                return@withContext Result.Error("HTTP $code")
            }
            val text = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            val info = parseReleaseJson(text)
                ?: return@withContext Result.Error("invalid release payload")
            if (isNewerVersion(info.version, currentVersion)) {
                Result.UpdateAvailable(info)
            } else {
                Result.UpToDate(currentVersion)
            }
        } catch (t: Throwable) {
            val detail = t.message?.takeIf { it.isNotBlank() } ?: t.javaClass.simpleName
            Result.Error(detail)
        } finally {
            conn?.disconnect()
        }
    }
}
