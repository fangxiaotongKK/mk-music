package com.mk.music.data.plugin

import android.util.Base64
import com.dokar.quickjs.binding.define
import com.dokar.quickjs.quickJs
import com.mk.music.data.model.InstalledPlugin
import com.mk.music.data.model.OnlineChart
import com.mk.music.data.model.OnlineZoneTag
import com.mk.music.data.model.PluginType
import com.mk.music.data.model.Track
import com.mk.music.data.model.TrackSourceType
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.coroutines.coroutineContext
import okhttp3.Call
import okhttp3.ConnectionPool
import okhttp3.Dispatcher
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Collections
import java.util.UUID
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.zip.Deflater
import java.util.zip.Inflater
import javax.crypto.Cipher
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.SecretKeySpec

data class UrlResolveResult(
    val url: String? = null,
    val errorDetail: String? = null
)

/**
 * Hardened QuickJS sandbox runtime supporting BOTH LX Music custom sources and MusicFree plugins.
 *
 * Key stability guarantees:
 * 1) Uses untyped `Array<Any?>` native bindings (`function` / `asyncFunction`) so JS Double/Int/Null
 *    arguments never trigger `quickjs-kt` reflection `TypeConverters` crashes.
 * 2) Tracks active OkHttp `Call`s and JS `setTimeout` timers per sandbox: as soon as `__mkNative.finish`
 *    captures a valid URL (or `clearTimeout` is called), all slower losing `Promise.any` requests and
 *    timers are immediately cancelled so QuickJS returns in ~200ms instead of waiting 15s.
 * 3) Guards `evaluate()` against stray `setUnhandledPromiseRejection` exceptions from background update
 *    checks or losing mirror promises while preserving captured results.
 */
class JsPluginEngine(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .dispatcher(Dispatcher().apply {
            maxRequests = 64
            maxRequestsPerHost = 16
        })
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .callTimeout(12, TimeUnit.SECONDS)
        .connectionPool(ConnectionPool(12, 25, TimeUnit.SECONDS))
        .retryOnConnectionFailure(true)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()
) {
    private val noRedirectClient: OkHttpClient = httpClient.newBuilder()
        .followRedirects(false)
        .followSslRedirects(false)
        .build()

    private val probeClient: OkHttpClient = httpClient.newBuilder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(4, TimeUnit.SECONDS)
        .callTimeout(5, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
        .build()

    /**
     * Verifies that a resolved audio URL actually returns HTTP 200/206 playable audio
     * (catches dead LX servers returning HTTP 522 / 403 / 404 / HTML error pages before ExoPlayer fails).
     */
    private fun probeAudioUrl(url: String): Pair<Boolean, String?> {
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/126.0 Mobile Safari/537.36")
                .header("Range", "bytes=0-127")
                .get()
                .build()
            probeClient.newCall(req).execute().use { resp ->
                val code = resp.code
                val ct = resp.header("Content-Type").orEmpty().lowercase()
                when {
                    code !in 200..299 && code != 416 -> false to "音频地址失效 (HTTP $code)"
                    ct.contains("text/html") || ct.contains("application/json") -> false to "返回的不是有效音频流"
                    else -> true to null
                }
            }
        }.getOrElse { ex ->
            false to "音频服务器超时或不可达 (${ex.javaClass.simpleName})"
        }
    }

    /**
     * Accurately classifies whether a JS script is an LX Music custom source vs a MusicFree plugin,
     * including heavily obfuscated LX scripts (such as fish / sixyin / yuningxi / flower / grass)
     * that hide `globalThis.lx` inside encoded string tables.
     */
    fun isLikelyLxScript(scriptContent: String): Boolean {
        val headerMeta = parseHeaderComments(scriptContent)
        val hasMusicFreeExports = scriptContent.contains("module.exports") && (
            scriptContent.contains("getMediaSource") ||
                scriptContent.contains("getTopLists") ||
                scriptContent.contains("getRecommendSheetTags") ||
                scriptContent.contains("platform:") ||
                scriptContent.contains("platform =")
            )
        if (hasMusicFreeExports) return false

        val hasLxMarkers = scriptContent.contains("globalThis.lx") ||
            scriptContent.contains("lx.EVENT_NAMES") ||
            scriptContent.contains("lx.send(") ||
            scriptContent.contains("lx.on(") ||
            headerMeta.containsKey("name") ||
            !scriptContent.contains("module.exports")
        return hasLxMarkers
    }

    suspend fun inspectAndBuildPlugin(
        scriptContent: String,
        sourceUrl: String? = null,
        fallbackName: String = "自定义音源"
    ): InstalledPlugin = withContext(Dispatchers.IO) {
        val headerMeta = parseHeaderComments(scriptContent)
        var isLx = isLikelyLxScript(scriptContent)

        var name = headerMeta["name"] ?: fallbackName
        var version = headerMeta["version"] ?: "1.0.0"
        val author = headerMeta["author"] ?: ""
        var supportedSources = emptyList<String>()

        if (isLx) {
            runCatching {
                val initJson = runAsyncInSandbox(
                    script = scriptContent,
                    asyncBody = """
                        if (!globalThis.__mkLxInit) {
                          await Promise.race([globalThis.__mkLxInitedPromise, __mkNative.sleep(1500)]);
                        }
                        return JSON.stringify(globalThis.__mkLxInit || {});
                    """.trimIndent()
                )
                val obj = JSONObject(initJson.ifBlank { "{}" })
                val sourcesObj = obj.optJSONObject("sources")
                if (sourcesObj != null) {
                    val keys = mutableListOf<String>()
                    val it = sourcesObj.keys()
                    while (it.hasNext()) keys.add(it.next())
                    supportedSources = keys
                }
            }
            if (supportedSources.isEmpty()) {
                supportedSources = listOf("kw", "wy", "kg", "tx", "mg")
            }
        } else {
            runCatching {
                val metaJson = runAsyncInSandbox(
                    script = scriptContent,
                    asyncBody = """
                        const p = module.exports || {};
                        const hasMf = typeof p.getMediaSource === 'function' || typeof p.search === 'function';
                        return JSON.stringify({
                          hasMf: hasMf,
                          hasLxInit: Boolean(globalThis.__mkLxInit),
                          platform: p.platform || '',
                          version: p.version || '',
                          author: p.author || ''
                        });
                    """.trimIndent()
                )
                val obj = JSONObject(metaJson.ifBlank { "{}" })
                if (!obj.optBoolean("hasMf", false) && obj.optBoolean("hasLxInit", false)) {
                    isLx = true
                    supportedSources = listOf("kw", "wy", "kg", "tx", "mg")
                } else {
                    obj.optString("platform").takeIf { it.isNotBlank() }?.let { name = it }
                    obj.optString("version").takeIf { it.isNotBlank() }?.let { version = it }
                }
            }
        }

        val description = headerMeta["description"] ?: if (isLx) "洛雪自定义音源脚本" else "MusicFree 音源插件"

        InstalledPlugin(
            id = "plugin_${UUID.randomUUID().toString().take(8)}",
            name = name,
            version = version,
            author = author,
            description = description,
            type = if (isLx) PluginType.LX_SOURCE else PluginType.MUSICFREE,
            scriptContent = scriptContent,
            sourceUrl = sourceUrl,
            enabled = true,
            supportedSources = supportedSources
        )
    }

    suspend fun downloadScriptFromUrl(url: String): String = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url(url.trim())
            .header("User-Agent", "MKMusic/1.0")
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) error("下载失败 HTTP ${resp.code}")
            resp.body?.string().orEmpty()
        }
    }

    /**
     * Universal batch URL extractor supporting:
     * 1) Multiple pasted `.js` URLs (newline/space separated or raw Markdown text)
     * 2) A GitHub repository URL (`https://github.com/owner/repo`) -> auto-fetches README via gh-proxy/raw
     * 3) A JSON plugin subscription URL (`plugins.json` with `plugins[].url`)
     * 4) A single `.js` URL
     *
     * Smartly deduplicates identical scripts mirrored across raw.githubusercontent.com & gh-proxy.org,
     * preferring the faster `gh-proxy.org` mirror when both are present.
     */
    suspend fun resolveBatchScriptUrls(rawInput: String): List<String> = withContext(Dispatchers.IO) {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank()) return@withContext emptyList()

        val jsRegex = Regex("""https?://[^\s\)\"<>`'\]]+\.js(?:\?[^\s\)\"<>`'\]]*)?""", RegexOption.IGNORE_CASE)

        // Case 1: Multiple .js URLs directly pasted in the input
        val directJs = jsRegex.findAll(trimmed).map { it.value.trimEnd('.', ',', ';') }.toList()
        if (directJs.size > 1) {
            return@withContext dedupeMirrorJsUrls(directJs)
        }
        if (directJs.size == 1 && !trimmed.contains("github.com/", ignoreCase = true)) {
            return@withContext directJs
        }

        // Case 2: Single non-.js URL -> could be GitHub repo page, README URL, or JSON subscription
        val firstUrl = Regex("""https?://[^\s\)\"<>`']+""").find(trimmed)?.value ?: return@withContext directJs

        // GitHub repo page: https://github.com/{owner}/{repo}
        val ghRepoMatch = Regex("""https?://github\.com/([^/\s]+)/([^/\s#?]+)""").find(firstUrl)
        if (ghRepoMatch != null && !firstUrl.endsWith(".js", ignoreCase = true)) {
            val owner = ghRepoMatch.groupValues[1]
            val repo = ghRepoMatch.groupValues[2].removeSuffix(".git")
            val readmeCandidates = listOf(
                "https://gh-proxy.org/raw.githubusercontent.com/$owner/$repo/main/README.md",
                "https://gh-proxy.org/raw.githubusercontent.com/$owner/$repo/master/README.md",
                "https://raw.githubusercontent.com/$owner/$repo/main/README.md",
                "https://raw.githubusercontent.com/$owner/$repo/master/README.md"
            )
            for (readmeUrl in readmeCandidates) {
                val md = runCatching { downloadScriptFromUrl(readmeUrl) }.getOrNull()
                if (!md.isNullOrBlank()) {
                    val found = jsRegex.findAll(md).map { it.value.trimEnd('.', ',', ';') }.toList()
                    if (found.isNotEmpty()) {
                        return@withContext dedupeMirrorJsUrls(found)
                    }
                }
            }
            return@withContext emptyList()
        }

        // JSON subscription URL (e.g. MusicFree plugins.json) or webpage containing .js links
        if (!firstUrl.endsWith(".js", ignoreCase = true)) {
            val body = runCatching { downloadScriptFromUrl(firstUrl) }.getOrNull().orEmpty()
            if (body.isNotBlank()) {
                // Try JSON plugins array first
                val fromJson = runCatching {
                    val obj = JSONObject(body)
                    val arr = obj.optJSONArray("plugins") ?: obj.optJSONArray("data")
                    buildList {
                        if (arr != null) {
                            for (i in 0 until arr.length()) {
                                val u = arr.optJSONObject(i)?.optString("url").orEmpty()
                                if (u.startsWith("http")) add(u)
                            }
                        }
                    }
                }.getOrDefault(emptyList())
                if (fromJson.isNotEmpty()) return@withContext dedupeMirrorJsUrls(fromJson)

                val found = jsRegex.findAll(body).map { it.value.trimEnd('.', ',', ';') }.toList()
                if (found.isNotEmpty()) return@withContext dedupeMirrorJsUrls(found)
            }
        }

        directJs
    }

    /**
     * Normalizes GitHub / proxy mirror URLs to a canonical key so two mirrors of the exact same
     * `.js` script are always recognized as duplicates.
     */
    fun canonicalScriptUrl(url: String): String {
        var s = url.trim().lowercase()
        val prefixes = listOf(
            "https://gh-proxy.org/",
            "http://gh-proxy.org/",
            "https://ghproxy.com/",
            "https://mirror.ghproxy.com/",
            "https://gh.llkk.cc/",
            "https://github.moeyy.xyz/",
            "https://ghproxy.cn/",
            "https://gh.api.99988866.xyz/",
            "https://ghp.ci/",
            "https://ghproxy.net/"
        )
        for (p in prefixes) {
            if (s.startsWith(p)) {
                s = s.removePrefix(p)
                break
            }
        }
        return s.removePrefix("https://").removePrefix("http://").substringBefore('?')
    }

    /**
     * Deduplicates mirror pairs (e.g. raw.githubusercontent.com/x vs gh-proxy.org/raw.githubusercontent.com/x),
     * keeping the faster gh-proxy mirror when both exist.
     */
    private fun dedupeMirrorJsUrls(urls: List<String>): List<String> {
        val byKey = LinkedHashMap<String, String>()
        for (u in urls) {
            val canonical = canonicalScriptUrl(u)
            val existing = byKey[canonical]
            if (existing == null || (u.contains("gh-proxy.org") && !existing.contains("gh-proxy.org"))) {
                byKey[canonical] = u
            }
        }
        return byKey.values.toList()
    }

    /**
     * Single source of truth used by BOTH 「一键测活」 AND manual 「测试」 button so their results
     * are 100% consistent (both verify actual HTTP audio playability via `verifyPlayable = true`).
     */
    suspend fun isPluginAliveDetailed(
        plugin: InstalledPlugin,
        kwTimeoutMs: Long = 9_500L,
        wyTimeoutMs: Long = 7_500L
    ): Pair<Boolean, String?> {
        val supportsKw = plugin.supportedSources.isEmpty() ||
            plugin.supportedSources.any { it.equals("kw", ignoreCase = true) }
        val supportsWy = plugin.supportedSources.any { it.equals("wy", ignoreCase = true) }

        var lastError: String? = null
        var kwTimedOut = false

        if (supportsKw) {
            val kwTrack = Track(
                id = "kw_118990",
                title = "发如雪",
                artist = "周杰伦",
                album = "十一月的萧邦",
                durationMs = 299_000L,
                sourceType = TrackSourceType.PLUGIN_LX,
                pluginId = plugin.id,
                pluginSourceKey = "kw",
                rawExtraJson = JSONObject().apply {
                    put("songmid", "118990")
                    put("id", "kw_118990")
                    put("musicrid", "MUSIC_118990")
                    put("hash", "118990")
                    put("name", "发如雪")
                    put("singer", "周杰伦")
                    put("albumName", "十一月的萧邦")
                    put("source", "kw")
                    put("interval", "04:59")
                }.toString()
            )
            val kwRes = withTimeoutOrNull(kwTimeoutMs) {
                resolvePlayableUrlDetailed(
                    plugin = plugin,
                    track = kwTrack,
                    preferredQualities = listOf("320k", "128k"),
                    verifyPlayable = true
                )
            }
            if (kwRes == null) {
                kwTimedOut = true
                lastError = "${plugin.name}：连接超时"
            } else if (!kwRes.url.isNullOrBlank()) {
                return true to null
            } else {
                lastError = kwRes.errorDetail
            }
        }

        // Fallback probe on WY if WY is supported and the server didn't already completely time out
        if (supportsWy && (!supportsKw || !kwTimedOut)) {
            val wyTrack = Track(
                id = "wy_186016",
                title = "晴天",
                artist = "周杰伦",
                album = "叶惠美",
                durationMs = 269_000L,
                sourceType = TrackSourceType.PLUGIN_LX,
                pluginId = plugin.id,
                pluginSourceKey = "wy",
                rawExtraJson = JSONObject().apply {
                    put("songmid", "186016")
                    put("id", "wy_186016")
                    put("hash", "186016")
                    put("name", "晴天")
                    put("singer", "周杰伦")
                    put("albumName", "叶惠美")
                    put("source", "wy")
                    put("interval", "04:29")
                }.toString()
            )
            val wyRes = withTimeoutOrNull(wyTimeoutMs) {
                resolvePlayableUrlDetailed(
                    plugin = plugin,
                    track = wyTrack,
                    preferredQualities = listOf("320k", "128k"),
                    verifyPlayable = true
                )
            }
            if (!wyRes?.url.isNullOrBlank()) return true to null
            if (lastError == null) lastError = wyRes?.errorDetail ?: "${plugin.name}：连接超时"
        }

        return false to (lastError ?: "${plugin.name}：暂不可用")
    }

    suspend fun isPluginAlive(plugin: InstalledPlugin): Boolean = isPluginAliveDetailed(plugin).first

    suspend fun fetchDynamicZones(plugin: InstalledPlugin): List<OnlineZoneTag> = withContext(Dispatchers.IO) {
        if (plugin.type != PluginType.MUSICFREE) return@withContext emptyList()
        runCatching {
            val raw = runAsyncInSandbox(
                script = plugin.scriptContent,
                asyncBody = """
                    const p = module.exports || {};
                    if (typeof p.getRecommendSheetTags !== 'function') return '[]';
                    const res = await p.getRecommendSheetTags();
                    const tags = [];
                    if (Array.isArray(res?.pinned)) {
                      for (const t of res.pinned) tags.push({ id: String(t.id ?? t.title ?? ''), name: String(t.title ?? t.name ?? '') });
                    }
                    if (Array.isArray(res?.data)) {
                      for (const group of res.data) {
                        for (const t of (group.data || [])) {
                          tags.push({ id: String(t.id ?? t.title ?? ''), name: String(t.title ?? t.name ?? '') });
                        }
                      }
                    }
                    return JSON.stringify(tags.slice(0, 14));
                """.trimIndent()
            )
            val arr = JSONArray(raw.ifBlank { "[]" })
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val title = o.optString("name").trim()
                    if (title.isNotBlank()) {
                        add(OnlineZoneTag(id = o.optString("id").ifBlank { title }, name = title, pluginId = plugin.id))
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    suspend fun fetchTopCharts(plugin: InstalledPlugin): List<OnlineChart> = withContext(Dispatchers.IO) {
        if (plugin.type != PluginType.MUSICFREE) return@withContext emptyList()
        val palette = listOf(
            0xFF2C2538L to 0xFF5B3749L,
            0xFF162B3AL to 0xFF2D5C70L,
            0xFF1E3028L to 0xFF3E6856L,
            0xFF3A2A1EL to 0xFF7A563BL
        )
        runCatching {
            val raw = runAsyncInSandbox(
                script = plugin.scriptContent,
                asyncBody = """
                    const p = module.exports || {};
                    if (typeof p.getTopLists !== 'function') return '[]';
                    const groups = await p.getTopLists();
                    const out = [];
                    for (const g of (groups || [])) {
                      for (const item of (g.data || [])) {
                        out.push({
                          id: String(item.id ?? ''),
                          title: String(item.title ?? ''),
                          subtitle: String(item.description ?? g.title ?? ''),
                          cover: item.coverImg || ''
                        });
                      }
                    }
                    return JSON.stringify(out.slice(0, 8));
                """.trimIndent()
            )
            val arr = JSONArray(raw.ifBlank { "[]" })
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val title = o.optString("title").trim()
                    if (title.isBlank()) continue
                    val colors = palette[i % palette.size]
                    add(
                        OnlineChart(
                            id = o.optString("id"),
                            title = title,
                            subtitle = o.optString("subtitle"),
                            coverUrl = o.optString("cover").takeIf { it.startsWith("http") },
                            pluginId = plugin.id,
                            gradientStart = colors.first,
                            gradientEnd = colors.second
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    suspend fun searchTracks(plugin: InstalledPlugin, query: String, page: Int = 1): List<Track> =
        withContext(Dispatchers.IO) {
            if (plugin.type != PluginType.MUSICFREE || query.isBlank()) return@withContext emptyList()
            val safeQ = JSONObject.quote(query)
            runCatching {
                val raw = runAsyncInSandbox(
                    script = plugin.scriptContent,
                    asyncBody = """
                        const p = module.exports || {};
                        if (typeof p.search !== 'function') return '[]';
                        const res = await p.search($safeQ, $page, 'music');
                        const list = Array.isArray(res?.data) ? res.data : (Array.isArray(res) ? res : []);
                        return JSON.stringify(list.slice(0, 25));
                    """.trimIndent()
                )
                val arr = JSONArray(raw.ifBlank { "[]" })
                buildList {
                    for (i in 0 until arr.length()) {
                        val o = arr.getJSONObject(i)
                        val title = o.optString("title").ifBlank { o.optString("name") }
                        if (title.isBlank()) continue
                        val artist = o.optString("artist").ifBlank { o.optString("singer") }.ifBlank { "未知歌手" }
                        val id = o.optString("id").ifBlank { "${plugin.id}_$i" }
                        val dur = o.optLong("duration", 0L).let { if (it in 1..3600) it * 1000L else it }
                        add(
                            Track(
                                id = "${plugin.id}_$id",
                                title = title,
                                artist = artist,
                                album = o.optString("album"),
                                durationMs = dur,
                                artworkUri = o.optString("artwork").ifBlank { o.optString("pic") }.takeIf { it.startsWith("http") },
                                streamUri = o.optString("url").takeIf { it.startsWith("http") },
                                sourceType = TrackSourceType.PLUGIN_MUSICFREE,
                                pluginId = plugin.id,
                                rawExtraJson = o.toString(),
                                qualityLabel = plugin.name
                            )
                        )
                    }
                }
            }.getOrDefault(emptyList())
        }

    suspend fun resolvePlayableUrlDetailed(
        plugin: InstalledPlugin,
        track: Track,
        preferredQualities: List<String> = listOf("320k", "128k", "flac"),
        verifyPlayable: Boolean = false
    ): UrlResolveResult = withContext(Dispatchers.IO) {
        if (!track.streamUri.isNullOrBlank() && track.sourceType == TrackSourceType.LOCAL) {
            return@withContext UrlResolveResult(url = track.streamUri)
        }
        val cleanId = track.id.substringAfter("_")
        val sourceKey = track.pluginSourceKey
            ?: plugin.supportedSources.firstOrNull()
            ?: "kw"

        val extraPayload = track.rawExtraJson ?: JSONObject().apply {
            put("id", "${sourceKey}_$cleanId")
            put("songmid", cleanId)
            put("musicrid", "MUSIC_$cleanId")
            put("hash", cleanId)
            put("copyrightId", cleanId)
            put("name", track.title)
            put("title", track.title)
            put("singer", track.artist)
            put("artist", track.artist)
            put("albumName", track.album)
            put("album", track.album)
            put("source", sourceKey)
            put("interval", "03:30")
        }.toString()

        if (plugin.type == PluginType.LX_SOURCE) {
            return@withContext runCatching {
                val qualitiesJson = JSONArray(preferredQualities).toString()
                val resultJson = runAsyncInSandbox(
                    script = plugin.scriptContent,
                    asyncBody = """
                        if (!globalThis.__mkLxInit && typeof globalThis.__mkLxRequestHandler !== 'function') {
                          await Promise.race([globalThis.__mkLxInitedPromise, __mkNative.sleep(1500)]);
                        }
                        if (typeof globalThis.__mkLxRequestHandler !== 'function') {
                          return JSON.stringify({ url: '', err: '脚本未注册 lx.on(request) 监听' });
                        }
                        const musicInfo = $extraPayload;
                        const qualities = $qualitiesJson;
                        let lastErr = '';
                        for (const q of qualities) {
                          try {
                            const res = await globalThis.__mkLxRequestHandler({
                              source: ${JSONObject.quote(sourceKey)},
                              action: 'musicUrl',
                              info: { type: q, musicInfo }
                            });
                            const u = typeof res === 'string'
                              ? res
                              : (res?.url || res?.data?.url || (typeof res?.data === 'string' ? res.data : '') || '');
                            if (typeof u === 'string' && u.startsWith('http')) {
                              return JSON.stringify({ url: u, err: '' });
                            }
                            lastErr = '音源返回空链接(' + q + ')';
                          } catch (e) {
                            lastErr = String(e?.message || e || '未知异常');
                          }
                        }
                        return JSON.stringify({ url: '', err: lastErr || '未返回有效音频链接' });
                    """.trimIndent()
                )
                val o = JSONObject(resultJson.ifBlank { """{"url":"","err":"脚本无返回"}""" })
                val u = o.optString("url").takeIf { it.startsWith("http") }
                val err = o.optString("err").takeIf { it.isNotBlank() }
                if (u != null) {
                    if (verifyPlayable) {
                        val (ok, probeErr) = probeAudioUrl(u)
                        if (ok) UrlResolveResult(url = u)
                        else UrlResolveResult(url = null, errorDetail = "${plugin.name}：$probeErr")
                    } else {
                        UrlResolveResult(url = u)
                    }
                } else {
                    UrlResolveResult(url = null, errorDetail = "${plugin.name}：$err")
                }
            }.getOrElse { ex ->
                UrlResolveResult(url = null, errorDetail = "${plugin.name} 执行出错：${ex.message?.take(60)}")
            }
        } else {
            return@withContext runCatching {
                val resultJson = runAsyncInSandbox(
                    script = plugin.scriptContent,
                    asyncBody = """
                        const p = module.exports || {};
                        if (typeof p.getMediaSource !== 'function') {
                          return JSON.stringify({ url: '', err: '插件未实现 getMediaSource' });
                        }
                        let lastErr = '';
                        for (const q of ['high', 'standard', 'low', 'super']) {
                          try {
                            const res = await p.getMediaSource($extraPayload, q);
                            const u = typeof res === 'string' ? res : (res?.url || '');
                            if (typeof u === 'string' && u.startsWith('http')) {
                              return JSON.stringify({ url: u, err: '' });
                            }
                          } catch (e) {
                            lastErr = String(e?.message || e || '');
                          }
                        }
                        return JSON.stringify({ url: '', err: lastErr || '未返回有效音频链接' });
                    """.trimIndent()
                )
                val o = JSONObject(resultJson.ifBlank { """{"url":"","err":"插件无返回"}""" })
                val u = o.optString("url").takeIf { it.startsWith("http") }
                val err = o.optString("err").takeIf { it.isNotBlank() }
                UrlResolveResult(url = u, errorDetail = if (u == null) "${plugin.name}：$err" else null)
            }.getOrElse { ex ->
                UrlResolveResult(url = null, errorDetail = "${plugin.name} 执行出错：${ex.message?.take(60)}")
            }
        }
    }

    suspend fun testPluginSource(plugin: InstalledPlugin): String {
        val (alive, err) = isPluginAliveDetailed(plugin)
        return if (alive) {
            "${plugin.name} 测试通过，可正常播放！"
        } else {
            err ?: "${plugin.name} 暂不可用"
        }
    }

    suspend fun fetchPluginLyric(plugin: InstalledPlugin, track: Track): String? = withContext(Dispatchers.IO) {
        if (plugin.type != PluginType.MUSICFREE) return@withContext null
        val payload = track.rawExtraJson ?: return@withContext null
        runCatching {
            val lrc = runAsyncInSandbox(
                script = plugin.scriptContent,
                asyncBody = """
                    const p = module.exports || {};
                    if (typeof p.getLyric !== 'function') return '';
                    const res = await p.getLyric($payload);
                    return res?.rawLrc || (typeof res === 'string' ? res : '');
                """.trimIndent()
            )
            lrc.takeIf { it.isNotBlank() }
        }.getOrNull()
    }

    /**
     * Evaluates an async JS block inside QuickJS using safe untyped native bindings and deterministic
     * cancellation of losing `Promise.any` network calls / `setTimeout` timers as soon as a result arrives.
     */
    private suspend fun runAsyncInSandbox(script: String, asyncBody: String): String {
        var captured = ""
        val activeCalls = Collections.synchronizedList(mutableListOf<Call>())
        val activeTimers = ConcurrentHashMap<Int, CompletableDeferred<String>>()
        val finishedFlag = java.util.concurrent.atomic.AtomicBoolean(false)

        fun abortPendingWork() {
            finishedFlag.set(true)
            synchronized(activeCalls) {
                activeCalls.forEach { runCatching { it.cancel() } }
                activeCalls.clear()
            }
            activeTimers.values.forEach { it.complete("cancelled") }
            activeTimers.clear()
        }

        // Cooperatively cancel OkHttp/timers when caller times out or switches tracks,
        // while keeping QuickJs.close() inside NonCancellable so JNI NEVER frees JSContext mid-callback!
        val parentCancelHandle = coroutineContext.job.invokeOnCompletion {
            abortPendingWork()
        }

        try {
            withContext(NonCancellable + Dispatchers.IO) {
                quickJs(Dispatchers.IO) {
                    // Safely stay inside Android's 1 MB worker thread C stack to prevent stack-guard SIGSEGV!
                    maxStackSize = 512L * 1024L
                    memoryLimit = 32L * 1024L * 1024L

                define("__mkNative") {
                    function("finish") { args ->
                        val out = args.firstOrNull()?.toString().orEmpty()
                        if (captured.isBlank() && out.isNotBlank()) {
                            captured = out
                        }
                        abortPendingWork()
                        Unit
                    }
                    asyncFunction("http") { args ->
                        val reqJson = args.firstOrNull()?.toString().orEmpty()
                        if (finishedFlag.get()) {
                            """{"statusCode":0,"error":"cancelled","body":""}"""
                        } else {
                            withContext(Dispatchers.IO) {
                                performBridgeHttp(reqJson, activeCalls)
                            }
                        }
                    }
                    asyncFunction("sleep") { args ->
                        val ms = ((args.firstOrNull() as? Number)?.toLong() ?: 0L).coerceIn(0L, 6000L)
                        val timerId = (args.getOrNull(1) as? Number)?.toInt() ?: -1
                        if (finishedFlag.get()) return@asyncFunction "cancelled"
                        if (timerId > 0) {
                            val deferred = CompletableDeferred<String>()
                            activeTimers[timerId] = deferred
                            val res = withTimeoutOrNull(ms) { deferred.await() } ?: "ok"
                            activeTimers.remove(timerId)
                            res
                        } else {
                            delay(ms)
                            if (finishedFlag.get()) "cancelled" else "ok"
                        }
                    }
                    function("cancelTimer") { args ->
                        val timerId = (args.firstOrNull() as? Number)?.toInt() ?: -1
                        if (timerId > 0) {
                            activeTimers.remove(timerId)?.complete("cancelled")
                        }
                        Unit
                    }
                    function("md5") { args ->
                        val input = args.firstOrNull()?.toString().orEmpty()
                        val digest = MessageDigest.getInstance("MD5").digest(input.toByteArray(Charsets.UTF_8))
                        digest.joinToString("") { "%02x".format(it) }
                    }
                    function("base64Encode") { args ->
                        val input = args.firstOrNull()?.toString().orEmpty()
                        Base64.encodeToString(input.toByteArray(Charsets.UTF_8), Base64.NO_WRAP)
                    }
                    function("base64Decode") { args ->
                        val input = args.firstOrNull()?.toString().orEmpty()
                        runCatching {
                            String(Base64.decode(input, Base64.DEFAULT), Charsets.UTF_8)
                        }.getOrDefault(input)
                    }
                    function("randomHex") { args ->
                        val size = ((args.firstOrNull() as? Number)?.toInt() ?: 16).coerceIn(1, 64)
                        val bytes = ByteArray(size)
                        SecureRandom().nextBytes(bytes)
                        bytes.joinToString("") { "%02x".format(it) }
                    }
                    function("aesEncrypt") { args ->
                        val jsonArgs = args.firstOrNull()?.toString().orEmpty()
                        runCatching {
                            val o = JSONObject(jsonArgs)
                            val plain = o.optString("data").toByteArray(Charsets.UTF_8)
                            val mode = o.optString("mode", "aes-128-cbc").lowercase()
                            val keyBytes = o.optString("key").toByteArray(Charsets.UTF_8)
                            val ivBytes = o.optString("iv").toByteArray(Charsets.UTF_8)
                            val transformation = if (mode.contains("ecb")) "AES/ECB/PKCS5Padding" else "AES/CBC/PKCS5Padding"
                            val cipher = Cipher.getInstance(transformation)
                            val keySpec = SecretKeySpec(keyBytes, "AES")
                            if (mode.contains("ecb")) {
                                cipher.init(Cipher.ENCRYPT_MODE, keySpec)
                            } else {
                                cipher.init(Cipher.ENCRYPT_MODE, keySpec, IvParameterSpec(ivBytes))
                            }
                            Base64.encodeToString(cipher.doFinal(plain), Base64.NO_WRAP)
                        }.getOrDefault("")
                    }
                    function("zlibInflate") { args ->
                        val b64 = args.firstOrNull()?.toString().orEmpty()
                        runCatching {
                            val compressed = Base64.decode(b64, Base64.DEFAULT)
                            val inflater = Inflater()
                            inflater.setInput(compressed)
                            val out = ByteArrayOutputStream()
                            val buf = ByteArray(1024)
                            while (!inflater.finished()) {
                                val count = inflater.inflate(buf)
                                if (count <= 0) break
                                out.write(buf, 0, count)
                            }
                            inflater.end()
                            out.toString("UTF-8")
                        }.getOrDefault("")
                    }
                    function("zlibDeflate") { args ->
                        val text = args.firstOrNull()?.toString().orEmpty()
                        runCatching {
                            val input = text.toByteArray(Charsets.UTF_8)
                            val deflater = Deflater()
                            deflater.setInput(input)
                            deflater.finish()
                            val out = ByteArrayOutputStream()
                            val buf = ByteArray(1024)
                            while (!deflater.finished()) {
                                val count = deflater.deflate(buf)
                                if (count <= 0) break
                                out.write(buf, 0, count)
                            }
                            deflater.end()
                            Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                        }.getOrDefault("")
                    }
                }

                evaluate<Any?>(buildJsPrelude(script))
                // Swallow stray background update-check rejections during script init so the request handler still runs
                val scriptErr = runCatching { evaluate<Any?>(script) }.exceptionOrNull()
                val runner = """
                    (async () => {
                      try {
                        const __res = await (async () => {
                          $asyncBody
                        })();
                        const __str = (__res === undefined || __res === null) ? '' : String(__res);
                        globalThis.__mkOut = __str;
                        __mkNative.finish(__str);
                      } catch (__err) {
                        const __errJson = JSON.stringify({ url: '', err: String(__err?.message || __err || 'JS异常') });
                        globalThis.__mkOut = __errJson;
                        __mkNative.finish(__errJson);
                      }
                    })();
                """.trimIndent()
                val runnerErr = runCatching { evaluate<Any?>(runner) }.exceptionOrNull()
                if (captured.isBlank()) {
                    captured = runCatching { evaluate<String>("globalThis.__mkOut || ''") }.getOrDefault("")
                }
                    if (captured.isBlank()) {
                        val err = runnerErr ?: scriptErr
                        if (err != null) {
                            captured = JSONObject().apply {
                                put("url", "")
                                put("err", err.message?.take(100) ?: err.javaClass.simpleName)
                            }.toString()
                        }
                    }
                }
            }
        } finally {
            parentCancelHandle.dispose()
            abortPendingWork()
        }
        return captured
    }

    private fun performBridgeHttp(reqJson: String, activeCalls: MutableList<Call>): String {
        var callRef: Call? = null
        return runCatching {
            val obj = JSONObject(reqJson)
            val url = obj.optString("url")
            val method = obj.optString("method", "GET").uppercase()
            val headersObj = obj.optJSONObject("headers")
            val bodyStr = obj.optString("body", "")
            val formObj = obj.optJSONObject("form")

            val builder = Request.Builder().url(url)
            var hasUa = false
            if (headersObj != null) {
                val it = headersObj.keys()
                while (it.hasNext()) {
                    val k = it.next()
                    val v = headersObj.optString(k)
                    if (k.equals("user-agent", ignoreCase = true)) hasUa = true
                    if (v.isNotEmpty()) builder.header(k, v)
                }
            }
            if (!hasUa) {
                builder.header("User-Agent", "lx-music-request/2.0.0")
            }

            if (method == "POST" || method == "PUT") {
                if (formObj != null) {
                    val fb = FormBody.Builder()
                    val it = formObj.keys()
                    while (it.hasNext()) {
                        val k = it.next()
                        fb.add(k, formObj.optString(k))
                    }
                    builder.method(method, fb.build())
                } else {
                    val contentType = headersObj?.optString("Content-Type")
                        ?.ifBlank { headersObj.optString("content-type") }
                        ?.ifBlank { "application/json; charset=utf-8" }
                        ?: "application/json; charset=utf-8"
                    builder.method(method, bodyStr.toRequestBody(contentType.toMediaTypeOrNull()))
                }
            } else {
                builder.get()
            }

            val noRedirect = obj.optBoolean("noRedirect", false)
            val chosenClient = if (noRedirect) noRedirectClient else httpClient

            val call = chosenClient.newCall(builder.build())
            callRef = call
            activeCalls.add(call)
            call.execute().use { resp ->
                val finalUrl = resp.request.url.toString()
                val ct = resp.header("Content-Type").orEmpty().lowercase()
                val respHeaders = JSONObject()
                resp.headers.names().forEach { name ->
                    respHeaders.put(name.lowercase(), resp.header(name))
                }

                // Short-circuit binary audio streams (302 -> audio/mpeg) to return the resolved direct URL instantly!
                val isBinaryAudio = ct.startsWith("audio/") ||
                    ct.startsWith("video/") ||
                    ct.contains("octet-stream")

                val text = if (isBinaryAudio) {
                    respHeaders.put("location", finalUrl)
                    JSONObject().apply {
                        put("code", 200)
                        put("url", finalUrl)
                        put("data", JSONObject().put("url", finalUrl))
                    }.toString()
                } else {
                    val src = resp.body?.source()
                    if (src != null) {
                        src.request(512L * 1024L)
                        src.buffer.clone().readUtf8()
                    } else ""
                }

                JSONObject().apply {
                    put("statusCode", resp.code)
                    put("finalUrl", finalUrl)
                    put("headers", respHeaders)
                    put("body", text)
                }.toString()
            }
        }.getOrElse { err ->
            JSONObject().apply {
                put("statusCode", 0)
                put("error", err.message ?: "network error")
                put("body", "")
            }.toString()
        }.also {
            callRef?.let { activeCalls.remove(it) }
        }
    }

    private fun buildJsPrelude(script: String): String {
        val meta = parseHeaderComments(script)
        val scriptInfoJson = JSONObject().apply {
            put("name", meta["name"] ?: "")
            put("description", meta["description"] ?: "")
            put("version", meta["version"] ?: "1.0.0")
            put("author", meta["author"] ?: "")
            put("homepage", meta["homepage"] ?: "")
            put("rawScript", script.take(16_384))
        }.toString()

        return """
        var window = globalThis;
        var self = globalThis;
        var global = globalThis;
        var module = { exports: {} };
        var exports = module.exports;
        var console = { log: function(){}, warn: function(){}, error: function(){}, info: function(){} };
        globalThis.__mkOut = '';

        let __mkTimerSeq = 1;
        function setTimeout(fn, ms) {
          const id = __mkTimerSeq++;
          const args = Array.prototype.slice.call(arguments, 2);
          __mkNative.sleep(Number(ms) || 0, id).then(res => {
            if (res === 'ok' && typeof fn === 'function') {
              try { fn.apply(null, args); } catch (_) {}
            }
          }).catch(() => {});
          return id;
        }
        function clearTimeout(id) {
          if (id) { try { __mkNative.cancelTimer(Number(id) || 0); } catch (_) {} }
        }
        function setInterval(fn, ms) { return setTimeout(fn, ms); }
        function clearInterval(id) { clearTimeout(id); }

        function __mkHexEncode(str) {
          let hex = '';
          for (let i = 0; i < str.length; i++) hex += str.charCodeAt(i).toString(16).padStart(2, '0');
          return hex;
        }

        globalThis.btoa = (s) => __mkNative.base64Encode(String(s));
        globalThis.atob = (s) => __mkNative.base64Decode(String(s));

        if (typeof Promise.any !== 'function') {
          Promise.any = function(iterable) {
            return new Promise((resolve, reject) => {
              const items = Array.from(iterable || []);
              if (items.length === 0) return reject(new Error('All promises were rejected'));
              let rejectedCount = 0;
              const errors = [];
              items.forEach((p, idx) => {
                Promise.resolve(p).then(resolve, err => {
                  errors[idx] = err;
                  rejectedCount++;
                  if (rejectedCount === items.length) reject(new Error(String(errors[0]?.message || 'All promises were rejected')));
                });
              });
            });
          };
        }

        globalThis.AbortController = class {
          constructor() { this.signal = { aborted: false, addEventListener() {}, removeEventListener() {} }; }
          abort() { this.signal.aborted = true; }
        };

        globalThis.URLSearchParams = class {
          constructor(init) {
            this._pairs = [];
            if (typeof init === 'string') {
              init.replace(/^\?/, '').split('&').filter(Boolean).forEach(p => {
                const idx = p.indexOf('=');
                if (idx >= 0) this._pairs.push([decodeURIComponent(p.slice(0, idx)), decodeURIComponent(p.slice(idx + 1))]);
              });
            } else if (init && typeof init === 'object') {
              Object.keys(init).forEach(k => this._pairs.push([k, String(init[k])]));
            }
          }
          append(k, v) { this._pairs.push([String(k), String(v)]); }
          set(k, v) { this._pairs = this._pairs.filter(p => p[0] !== k); this.append(k, v); }
          get(k) { const f = this._pairs.find(p => p[0] === k); return f ? f[1] : null; }
          toString() { return this._pairs.map(([k, v]) => encodeURIComponent(k) + '=' + encodeURIComponent(v)).join('&'); }
        };

        globalThis.URL = class {
          constructor(href, base) {
            let full = String(href || '');
            if (base && !/^https?:\/\//i.test(full)) {
              const b = String(base).replace(/\/+$/, '');
              full = full.startsWith('/') ? (b.match(/^https?:\/\/[^\/]+/i)?.[0] || b) + full : b + '/' + full;
            }
            const m = full.match(/^(https?:)\/\/([^\/?#]+)([^?#]*)(\?[^#]*)?(#.*)?$/i);
            this.protocol = m ? m[1] : 'https:';
            this.host = m ? m[2] : '';
            this.hostname = this.host.split(':')[0];
            this.port = this.host.includes(':') ? this.host.split(':')[1] : '';
            this.origin = this.protocol + '//' + this.host;
            this.pathname = (m && m[3]) ? m[3] : '/';
            this.searchParams = new URLSearchParams(m && m[4] ? m[4] : '');
            this.hash = (m && m[5]) ? m[5] : '';
          }
          get search() { const s = this.searchParams.toString(); return s ? '?' + s : ''; }
          get href() { return this.origin + this.pathname + this.search + this.hash; }
          toString() { return this.href; }
        };

        globalThis.Buffer = {
          from(input, encoding) {
            const str = encoding === 'base64' ? __mkNative.base64Decode(String(input)) : String(input);
            return {
              __raw: str,
              toString(fmt) {
                if (fmt === 'base64') return __mkNative.base64Encode(str);
                if (fmt === 'hex') return __mkHexEncode(str);
                return str;
              }
            };
          }
        };

        async function __mkFetch(url, opts) {
          const o = opts || {};
          let finalUrl = String(url || '');
          if (o.params && typeof o.params === 'object') {
            const qs = Object.keys(o.params)
              .map(k => encodeURIComponent(k) + '=' + encodeURIComponent(o.params[k]))
              .join('&');
            if (qs) finalUrl += (finalUrl.includes('?') ? '&' : '?') + qs;
          }
          let bodyVal = '';
          if (typeof o.body === 'string') bodyVal = o.body;
          else if (o.body && typeof o.body === 'object') bodyVal = JSON.stringify(o.body);
          else if (typeof o.data === 'string') bodyVal = o.data;
          else if (o.data && typeof o.data === 'object') bodyVal = JSON.stringify(o.data);

          const payload = JSON.stringify({
            url: finalUrl,
            method: (o.method || 'GET').toUpperCase(),
            headers: o.headers || {},
            body: bodyVal,
            form: o.form || o.formData || null,
            noRedirect: o.follow_max === 0 || o.followRedirect === false
          });
          const raw = await __mkNative.http(payload);
          const parsed = JSON.parse(raw);
          let parsedBody = parsed.body;
          try { parsedBody = JSON.parse(parsed.body); } catch (_) {}
          return {
            status: parsed.statusCode,
            statusCode: parsed.statusCode,
            headers: parsed.headers || {},
            data: parsedBody,
            body: parsedBody,
            raw: parsed.body,
            rawBody: parsed.body,
            error: parsed.error || null
          };
        }

        globalThis.fetch = async function(url, opts) {
          const r = await __mkFetch(url, opts);
          return {
            ok: r.status >= 200 && r.status < 300,
            status: r.status,
            headers: r.headers,
            text: async () => r.rawBody || '',
            json: async () => r.body
          };
        };

        function __mkAxios(cfg) { return __mkFetch(cfg.url, cfg); }
        __mkAxios.get = (url, cfg) => __mkFetch(url, Object.assign({ method: 'GET' }, cfg || {}));
        __mkAxios.post = (url, data, cfg) => __mkFetch(url, Object.assign({ method: 'POST', data }, cfg || {}));
        __mkAxios.default = __mkAxios;

        const __mkCryptoJs = {
          MD5: (s) => ({ toString: () => __mkNative.md5(String(s)) }),
          enc: {
            Utf8: { parse: (s) => String(s), stringify: (s) => String(s) },
            Base64: { parse: (s) => __mkNative.base64Decode(String(s)), stringify: (s) => __mkNative.base64Encode(String(s)) }
          }
        };

        function require(name) {
          if (name === 'axios') return __mkAxios;
          if (name === 'crypto-js') return __mkCryptoJs;
          return {};
        }

        globalThis.__mkLxInit = null;
        globalThis.__mkLxRequestHandler = null;
        let __resolveLxInited = null;
        globalThis.__mkLxInitedPromise = new Promise(resolve => { __resolveLxInited = resolve; });

        globalThis.lx = {
          version: '2.0.0',
          env: 'mobile',
          currentScriptInfo: $scriptInfoJson,
          EVENT_NAMES: {
            request: 'request',
            inited: 'inited',
            updateAlert: 'updateAlert'
          },
          on(eventName, handler) {
            if (eventName === 'request') globalThis.__mkLxRequestHandler = handler;
          },
          send(eventName, data) {
            if (eventName === 'inited') {
              globalThis.__mkLxInit = data;
              if (__resolveLxInited) __resolveLxInited(data);
            }
            return Promise.resolve();
          },
          request(url, options, callback) {
            const cb = typeof options === 'function' ? options : callback;
            const opts = typeof options === 'function' ? {} : (options || {});
            __mkFetch(url, opts).then(resp => {
              if (resp.error) {
                cb && cb(new Error(resp.error), resp, resp.body);
              } else {
                cb && cb(null, resp, resp.body);
              }
            }).catch(err => cb && cb(err, null, null));
            return () => {};
          },
          utils: {
            buffer: {
              from(input, encoding) {
                return globalThis.Buffer.from(input, encoding);
              },
              bufToString(buf, format) {
                if (buf && typeof buf.toString === 'function' && buf.__raw !== undefined) {
                  return buf.toString(format);
                }
                const str = String(buf);
                if (format === 'base64') return __mkNative.base64Encode(str);
                if (format === 'hex') return __mkHexEncode(str);
                return str;
              }
            },
            crypto: {
              md5(str) { return __mkNative.md5(String(str)); },
              randomBytes(size) { return __mkNative.randomHex(Number(size) || 16); },
              aesEncrypt(buf, mode, key, iv) {
                const raw = (buf && buf.__raw !== undefined) ? buf.__raw : String(buf);
                return __mkNative.aesEncrypt(JSON.stringify({ data: raw, mode: mode || 'aes-128-cbc', key: String(key || ''), iv: String(iv || '') }));
              },
              rsaEncrypt(buf) { return String(buf); }
            },
            zlib: {
              inflate(buf) {
                const b64 = (buf && typeof buf.toString === 'function') ? buf.toString('base64') : String(buf);
                return Promise.resolve(__mkNative.zlibInflate(b64));
              },
              deflate(buf) {
                const raw = (buf && buf.__raw !== undefined) ? buf.__raw : String(buf);
                return Promise.resolve(__mkNative.zlibDeflate(raw));
              }
            }
          }
        };
        """.trimIndent()
    }

    private fun parseHeaderComments(script: String): Map<String, String> {
        val map = mutableMapOf<String, String>()
        val regex = Regex("""@(name|description|version|author|homepage)\s+(.+)""")
        script.take(2500).lineSequence().forEach { line ->
            val m = regex.find(line)
            if (m != null) {
                map[m.groupValues[1].trim()] = m.groupValues[2].trim()
            }
        }
        return map
    }
}
