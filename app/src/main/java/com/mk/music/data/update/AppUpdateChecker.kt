package com.mk.music.data.update

import com.mk.music.BuildConfig
import com.mk.music.data.model.UpdateCheckResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

object AppUpdateChecker {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private const val FALLBACK_VERSION_JSON =
        "https://gh-proxy.org/raw.githubusercontent.com/fangxiaotongKK/mk-music/main/version.json"

    /**
     * Checks a GitHub Releases API endpoint with automatic domestic mirror fallback (`version.json`
     * via gh-proxy.org) so in-app updates work reliably even without VPN.
     */
    suspend fun checkForUpdates(endpointUrl: String): UpdateCheckResult = withContext(Dispatchers.IO) {
        val currentVersion = BuildConfig.VERSION_NAME
        val candidates = buildList {
            if (endpointUrl.isNotBlank()) add(endpointUrl)
            if (endpointUrl != FALLBACK_VERSION_JSON) add(FALLBACK_VERSION_JSON)
        }
        if (candidates.isEmpty()) {
            return@withContext UpdateCheckResult(
                hasUpdate = false,
                latestVersion = currentVersion,
                releaseNotes = "",
                message = "当前已是最新版本 v$currentVersion"
            )
        }

        for (url in candidates) {
            val parsed = runCatching {
                val req = Request.Builder()
                    .url(url)
                    .header("Accept", "application/vnd.github+json")
                    .header("User-Agent", "MKMusic/$currentVersion")
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@runCatching null
                    val body = resp.body?.string().orEmpty()
                    if (body.isBlank()) return@runCatching null
                    val json = JSONObject(body)
                    val remoteTag = json.optString("tag_name")
                        .ifBlank { json.optString("version") }
                        .removePrefix("v")
                        .ifBlank { return@runCatching null }
                    val notes = json.optString("body").ifBlank { json.optString("notes") }
                    var apkUrl = json.optString("download_url").ifBlank { json.optString("html_url") }
                    val assets = json.optJSONArray("assets")
                    if (assets != null) {
                        for (i in 0 until assets.length()) {
                            val a = assets.getJSONObject(i)
                            val u = a.optString("browser_download_url")
                            if (u.endsWith(".apk", ignoreCase = true)) {
                                // Accelerate GitHub Release APK downloads cleanly via gh-proxy
                                apkUrl = if (u.startsWith("https://github.com/")) "https://gh-proxy.org/$u" else u
                                break
                            }
                        }
                    }
                    val newer = compareSemVer(remoteTag, currentVersion) > 0
                    UpdateCheckResult(
                        hasUpdate = newer,
                        latestVersion = remoteTag,
                        releaseNotes = notes,
                        downloadUrl = apkUrl.takeIf { it.isNotBlank() },
                        message = if (newer) "发现新版本 v$remoteTag" else "当前已是最新版本 v$currentVersion"
                    )
                }
            }.getOrNull()
            if (parsed != null) return@withContext parsed
        }

        UpdateCheckResult(
            hasUpdate = false,
            latestVersion = currentVersion,
            releaseNotes = "",
            message = "当前已是最新版本 v$currentVersion"
        )
    }

    private fun compareSemVer(a: String, b: String): Int {
        val pa = a.split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val pb = b.split(".").map { it.filter(Char::isDigit).toIntOrNull() ?: 0 }
        val maxLen = maxOf(pa.size, pb.size)
        for (i in 0 until maxLen) {
            val va = pa.getOrElse(i) { 0 }
            val vb = pb.getOrElse(i) { 0 }
            if (va != vb) return va.compareTo(vb)
        }
        return 0
    }
}
