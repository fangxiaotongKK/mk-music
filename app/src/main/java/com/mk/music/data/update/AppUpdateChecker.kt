package com.mk.music.data.update

import android.content.Context
import com.mk.music.BuildConfig
import com.mk.music.data.model.UpdateCheckResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.TimeUnit

object AppUpdateChecker {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .build()

    private val downloadClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .retryOnConnectionFailure(true)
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
                    val rawTag = json.optString("tag_name")
                        .ifBlank { json.optString("version") }
                    // Ignore desktop-only releases if published to the same GitHub repository
                    if (rawTag.startsWith("desktop-", ignoreCase = true)) return@runCatching null
                    val remoteTag = rawTag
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

    /**
     * Streams the release APK directly into app cache (`apk_updates/`) with real-time 0..100% progress,
     * auto-falling back between gh-proxy mirror and direct GitHub URL, and validating APK ZIP magic bytes.
     */
    suspend fun downloadApk(
        context: Context,
        primaryUrl: String,
        version: String,
        onProgress: (Int) -> Unit
    ): File? = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, "apk_updates").apply { mkdirs() }
        // Clean up any stale APKs before downloading
        dir.listFiles()?.forEach { it.delete() }

        val candidates = buildList {
            add(primaryUrl)
            if (primaryUrl.startsWith("https://gh-proxy.org/https://")) {
                add(primaryUrl.removePrefix("https://gh-proxy.org/"))
            } else if (primaryUrl.startsWith("https://github.com/")) {
                add("https://gh-proxy.org/$primaryUrl")
            }
        }.distinct()

        val safeVer = version.filter { it.isLetterOrDigit() || it == '.' || it == '-' }.ifBlank { "latest" }
        val targetFile = File(dir, "MKMusic-v$safeVer-release.apk")
        val tmpFile = File(dir, "MKMusic-v$safeVer.tmp")

        for (url in candidates) {
            val ok = runCatching {
                val req = Request.Builder()
                    .url(url)
                    .header("User-Agent", "MKMusic/${BuildConfig.VERSION_NAME}")
                    .build()
                downloadClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@runCatching false
                    val body = resp.body ?: return@runCatching false
                    val total = body.contentLength()
                    onProgress(0)
                    var lastPct = 0
                    var downloaded = 0L
                    val buf = ByteArray(16 * 1024)
                    var firstTwoOk = false

                    FileOutputStream(tmpFile).use { out ->
                        body.byteStream().use { input ->
                            while (true) {
                                val read = input.read(buf)
                                if (read < 0) break
                                if (downloaded == 0L && read >= 2) {
                                    // APK files are ZIP archives starting with 'P' (0x50) 'K' (0x4B)
                                    firstTwoOk = (buf[0] == 0x50.toByte() && buf[1] == 0x4B.toByte())
                                }
                                out.write(buf, 0, read)
                                downloaded += read
                                if (total > 0L) {
                                    val pct = ((downloaded * 100L) / total).toInt().coerceIn(0, 99)
                                    if (pct != lastPct) {
                                        lastPct = pct
                                        onProgress(pct)
                                    }
                                }
                            }
                        }
                    }
                    if (!firstTwoOk || downloaded < 1_000_000L) {
                        tmpFile.delete()
                        return@runCatching false
                    }
                    if (targetFile.exists()) targetFile.delete()
                    tmpFile.renameTo(targetFile)
                    onProgress(100)
                    true
                }
            }.getOrDefault(false)
            if (ok && targetFile.exists()) return@withContext targetFile
            tmpFile.delete()
        }
        null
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
