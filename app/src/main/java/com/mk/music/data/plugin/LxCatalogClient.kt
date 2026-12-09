package com.mk.music.data.plugin

import com.mk.music.data.model.OnlineAlbum
import com.mk.music.data.model.OnlineChart
import com.mk.music.data.model.OnlinePlaylist
import com.mk.music.data.model.OnlineZoneTag
import com.mk.music.data.model.Track
import com.mk.music.data.model.TrackSourceType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

/**
 * Live catalog metadata provider for LX Music (洛雪音乐) custom source scripts.
 *
 * LX `.js` custom source scripts only provide `action: "musicUrl"` (audio stream URL resolution).
 * This client provides live Search (Songs, Albums, Playlists), Dynamic Categories/Tags, Curated
 * Playlists, Hot Charts, and Synced LRC Lyrics metadata in standard LX `musicInfo` format
 * (`kw` / `wy` / `kg`), so that tapping any track immediately delegates stream URL resolution
 * to the user's imported LX `.js` script.
 */
class LxCatalogClient(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .callTimeout(7, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()
) {
    /**
     * Fetches dynamic playlist category tags (e.g. 经典, 情歌, 伤感, 解压, 轻音乐, 欧美...).
     */
    suspend fun fetchCategoryTags(pluginId: String): List<OnlineZoneTag> = withContext(Dispatchers.IO) {
        val defaults = listOf(
            OnlineZoneTag(id = "hot", name = "精选", pluginId = pluginId),
            OnlineZoneTag(id = "1265", name = "经典", pluginId = pluginId),
            OnlineZoneTag(id = "2200", name = "情歌", pluginId = pluginId),
            OnlineZoneTag(id = "146", name = "伤感", pluginId = pluginId),
            OnlineZoneTag(id = "62", name = "解压", pluginId = pluginId),
            OnlineZoneTag(id = "58", name = "励志", pluginId = pluginId),
            OnlineZoneTag(id = "1", name = "DJ", pluginId = pluginId)
        )
        runCatching {
            val body = httpGet(
                "http://wapi.kuwo.cn/api/pc/classify/playlist/getTagList?cmd=rcm_keyword_playlist&user=0&prod=kwplayer_pc_9.0.5.0&vipver=9.0.5.0&source=kwplayer_pc_9.0.5.0&loginUid=0&loginSid=0&appUid=76039576"
            )
            val root = JSONObject(body)
            val groups = root.optJSONArray("data") ?: return@withContext defaults
            val result = mutableListOf(OnlineZoneTag(id = "hot", name = "精选", pluginId = pluginId))
            val seen = mutableSetOf("精选")
            for (gIdx in 0 until groups.length()) {
                val g = groups.getJSONObject(gIdx)
                val items = g.optJSONArray("data") ?: continue
                for (i in 0 until items.length()) {
                    val item = items.getJSONObject(i)
                    // ONLY include digest=="10000" tags — those are guaranteed to return playlists in getTagPlayList!
                    if (item.optString("digest") != "10000") continue
                    val id = item.optString("id").trim()
                    val name = item.optString("name").trim()
                    if (id.isNotBlank() && name.isNotBlank() && seen.add(name)) {
                        result.add(OnlineZoneTag(id = id, name = name, pluginId = pluginId))
                    }
                    if (result.size >= 16) break
                }
                if (result.size >= 16) break
            }
            if (result.size > 1) result else defaults
        }.getOrDefault(defaults)
    }

    /**
     * Fetches curated playlists with HD covers for a selected category tag.
     */
    suspend fun fetchPlaylistsByTag(tagId: String, pluginId: String, limit: Int = 10): List<OnlinePlaylist> =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = if (tagId == "hot" || tagId.isBlank()) {
                    "http://wapi.kuwo.cn/api/pc/classify/playlist/getRcmPlayList?loginUid=0&loginSid=0&appUid=76039576&pn=1&rn=$limit&order=hot"
                } else {
                    "http://wapi.kuwo.cn/api/pc/classify/playlist/getTagPlayList?loginUid=0&loginSid=0&appUid=76039576&pn=1&rn=$limit&id=$tagId"
                }
                val body = httpGet(url)
                val dataArr = JSONObject(body).optJSONObject("data")?.optJSONArray("data") ?: return@withContext emptyList()
                buildList {
                    for (i in 0 until dataArr.length()) {
                        val o = dataArr.getJSONObject(i)
                        val id = o.optString("id")
                        val name = o.optString("name").trim()
                        if (id.isBlank() || name.isBlank()) continue
                        val cover = upgradeCoverUrl(o.optString("img"))
                        val desc = o.optString("uname").ifBlank { "${o.optString("total", "30")} 首精选" }
                        add(
                            OnlinePlaylist(
                                id = id,
                                title = name,
                                subtitle = desc,
                                coverUrl = cover,
                                pluginId = pluginId
                            )
                        )
                    }
                }
            }.getOrDefault(emptyList())
        }

    /**
     * Fetches the full tracklist of a curated/searched online playlist (`kw` or `wy`),
     * automatically paginating / batch-fetching up to [limit] tracks (default 1000).
     */
    suspend fun fetchPlaylistTracks(
        playlistId: String,
        pluginId: String,
        sourceKey: String = "kw",
        limit: Int = 1000
    ): List<Track> = withContext(Dispatchers.IO) {
        if (sourceKey.equals("wy", ignoreCase = true)) {
            return@withContext runCatching {
                val body = httpGet(
                    "https://music.163.com/api/v6/playlist/detail?id=$playlistId&n=$limit",
                    headers = mapOf("Referer" to "https://music.163.com/")
                )
                val plObj = JSONObject(body).optJSONObject("playlist") ?: return@withContext emptyList()
                val initialTracks = plObj.optJSONArray("tracks")
                    ?.let { parseWySongsArray(it, pluginId) }
                    .orEmpty()

                val trackIdsArr = plObj.optJSONArray("trackIds")
                val allIds = buildList {
                    if (trackIdsArr != null) {
                        val cap = minOf(trackIdsArr.length(), limit)
                        for (i in 0 until cap) {
                            val id = trackIdsArr.optJSONObject(i)?.optLong("id", 0L) ?: 0L
                            if (id > 0L) add(id)
                        }
                    }
                }
                if (allIds.size <= initialTracks.size) {
                    return@withContext initialTracks.take(limit)
                }

                // Batch-fetch remaining songs via NetEase v3/song/detail in concurrent chunks of 300
                val trackById = LinkedHashMap<Long, Track>(allIds.size)
                initialTracks.forEach { t ->
                    t.id.removePrefix("wy_").toLongOrNull()?.let { trackById[it] = t }
                }
                val missingIds = allIds.filter { it !in trackById }
                if (missingIds.isNotEmpty()) {
                    val fetchedBatches = coroutineScope {
                        missingIds.chunked(300).map { chunk ->
                            async(Dispatchers.IO) {
                                withTimeoutOrNull(7_000L) {
                                    runCatching {
                                        val cPayload = chunk.joinToString(prefix = "[", postfix = "]") { "{\"id\":$it}" }
                                        val detailBody = httpPostForm(
                                            url = "https://music.163.com/api/v3/song/detail",
                                            form = mapOf("c" to cPayload),
                                            headers = mapOf("Referer" to "https://music.163.com/")
                                        )
                                        val songsArr = JSONObject(detailBody).optJSONArray("songs")
                                            ?: return@runCatching emptyList()
                                        parseWySongsArray(songsArr, pluginId)
                                    }.getOrDefault(emptyList())
                                }.orEmpty()
                            }
                        }.awaitAll()
                    }
                    fetchedBatches.flatten().forEach { t ->
                        t.id.removePrefix("wy_").toLongOrNull()?.let { trackById[it] = t }
                    }
                }
                allIds.mapNotNull { trackById[it] }.ifEmpty { initialTracks }
            }.getOrDefault(emptyList())
        }

        // Kuwo (`kw`) full paginated playlist fetch (100 per page, concurrent pages up to [limit])
        runCatching {
            val pageSize = 100
            val firstBody = httpGet(
                "http://nplserver.kuwo.cn/pl.svc?op=getlistinfo&pid=$playlistId&pn=0&rn=$pageSize&encode=utf8&keyset=pl2012&identity=kuwo&pcmp4=1&vipver=MUSIC_9.0.5.0_W1&newver=1"
            )
            val root = JSONObject(firstBody)
            val total = root.optString("total").toIntOrNull() ?: root.optInt("total", 0)
            val firstList = root.optJSONArray("musiclist")?.let { parseKwMusicList(it, pluginId) }.orEmpty()
            val targetCount = minOf(total.coerceAtLeast(firstList.size), limit)
            if (firstList.size >= targetCount || firstList.size < pageSize) {
                return@withContext firstList.take(limit)
            }
            val totalPages = ((targetCount + pageSize - 1) / pageSize).coerceAtMost(10)
            val extraPages = coroutineScope {
                (1 until totalPages).map { page ->
                    async(Dispatchers.IO) {
                        withTimeoutOrNull(6_000L) {
                            runCatching {
                                val pageBody = httpGet(
                                    "http://nplserver.kuwo.cn/pl.svc?op=getlistinfo&pid=$playlistId&pn=$page&rn=$pageSize&encode=utf8&keyset=pl2012&identity=kuwo&pcmp4=1&vipver=MUSIC_9.0.5.0_W1&newver=1"
                                )
                                JSONObject(pageBody).optJSONArray("musiclist")
                                    ?.let { parseKwMusicList(it, pluginId) }
                                    .orEmpty()
                            }.getOrDefault(emptyList())
                        }.orEmpty()
                    }
                }.awaitAll()
            }
            (firstList + extraPages.flatten()).distinctBy { it.id }.take(limit)
        }.getOrDefault(emptyList())
    }

    /**
     * Fetches the full tracklist of a searched album (`wy` or `kw`).
     */
    suspend fun fetchAlbumTracks(
        albumId: String,
        pluginId: String,
        sourceKey: String = "wy",
        limit: Int = 200
    ): List<Track> = withContext(Dispatchers.IO) {
        if (sourceKey.equals("wy", ignoreCase = true)) {
            return@withContext runCatching {
                val body = httpGet(
                    "https://music.163.com/api/v1/album/$albumId",
                    headers = mapOf("Referer" to "https://music.163.com/")
                )
                val songs = JSONObject(body).optJSONArray("songs") ?: return@withContext emptyList()
                parseWySongsArray(songs, pluginId)
            }.getOrDefault(emptyList())
        }
        runCatching {
            val body = httpGet(
                "http://search.kuwo.cn/r.s?pn=0&rn=$limit&stype=albuminfo&albumid=$albumId&show_copyright_off=0&encoding=utf8&rformat=json&mobi=1&vipver=1"
            )
            val list = JSONObject(body).optJSONArray("musiclist") ?: return@withContext emptyList()
            parseKwMusicList(list, pluginId)
        }.getOrDefault(emptyList())
    }

    /**
     * Fetches live Hot Charts (热歌榜 / 飙升榜 / 新歌榜 / 欧美榜) with live Top 3 previews!
     */
    suspend fun fetchHotCharts(pluginId: String): List<OnlineChart> = coroutineScope {
        val specs = listOf(
            Triple("16", "热歌榜", 0xFF2C2538L to 0xFF5B3749L),
            Triple("93", "飙升榜", 0xFF162B3AL to 0xFF2D5C70L),
            Triple("17", "新歌榜", 0xFF1E3028L to 0xFF3E6856L),
            Triple("22", "欧美榜", 0xFF3A2A1EL to 0xFF7A563BL),
            Triple("158", "流行趋势", 0xFF22243AL to 0xFF4F5482L)
        )
        specs.map { (bangId, title, colors) ->
            async(Dispatchers.IO) {
                val tracks = fetchChartTracks(bangId, pluginId, limit = 100)
                OnlineChart(
                    id = bangId,
                    title = title,
                    subtitle = "实时更新 · ${tracks.size} 首",
                    coverUrl = tracks.firstOrNull()?.artworkUri,
                    pluginId = pluginId,
                    previewTracks = tracks,
                    gradientStart = colors.first,
                    gradientEnd = colors.second
                )
            }
        }.mapNotNull { runCatching { it.await() }.getOrNull() }
            .filter { it.previewTracks.isNotEmpty() }
    }

    suspend fun fetchChartTracks(bangId: String, pluginId: String, limit: Int = 100): List<Track> =
        withContext(Dispatchers.IO) {
            runCatching {
                val body = httpGet(
                    "http://kbangserver.kuwo.cn/ksong.s?from=pc&fmt=json&pn=0&rn=$limit&type=bang&data=content&id=$bangId&show_copyright_off=0&pcmp4=1&isbang=1"
                )
                val list = JSONObject(body).optJSONArray("musiclist") ?: return@withContext emptyList()
                parseKwMusicList(list, pluginId)
            }.getOrDefault(emptyList())
        }

    /**
     * Multi-platform live search (`wy` + `kw` + `kg`) producing LX-compatible Track objects.
     * Runs platforms concurrently with a tight per-platform timeout so slow CDNs never freeze UI.
     */
    suspend fun searchTracks(
        query: String,
        pluginId: String,
        supportedSources: List<String>
    ): List<Track> = coroutineScope {
        if (query.isBlank()) return@coroutineScope emptyList()
        val lower = supportedSources.map { it.lowercase() }.toSet()
        val searchWy = lower.isEmpty() || "wy" in lower
        val searchKw = lower.isEmpty() || "kw" in lower
        val searchKg = "kg" in lower && (!searchWy || !searchKw)

        val wyJob = if (searchWy) async(Dispatchers.IO) { withTimeoutOrNull(4500L) { runCatching { searchWy(query, pluginId) }.getOrDefault(emptyList()) }.orEmpty() } else null
        val kwJob = if (searchKw) async(Dispatchers.IO) { withTimeoutOrNull(4500L) { runCatching { searchKw(query, pluginId) }.getOrDefault(emptyList()) }.orEmpty() } else null
        val kgJob = if (searchKg) async(Dispatchers.IO) { withTimeoutOrNull(4500L) { runCatching { searchKg(query, pluginId) }.getOrDefault(emptyList()) }.orEmpty() } else null

        val merged = mutableListOf<Track>()
        kwJob?.let { merged += it.await() }
        wyJob?.let { merged += it.await() }
        kgJob?.let { merged += it.await() }
        merged
    }

    /**
     * Live multi-platform album search (`wy` + `kw`), returning albums whose tracklists play via LX sources.
     */
    suspend fun searchAlbums(
        query: String,
        pluginId: String,
        supportedSources: List<String>
    ): List<OnlineAlbum> = coroutineScope {
        if (query.isBlank()) return@coroutineScope emptyList()
        val lower = supportedSources.map { it.lowercase() }.toSet()
        val searchWy = lower.isEmpty() || "wy" in lower
        val searchKw = lower.isEmpty() || "kw" in lower

        val wyJob = if (searchWy) async(Dispatchers.IO) { withTimeoutOrNull(4500L) { runCatching { searchWyAlbums(query, pluginId) }.getOrDefault(emptyList()) }.orEmpty() } else null
        val kwJob = if (searchKw) async(Dispatchers.IO) { withTimeoutOrNull(4500L) { runCatching { searchKwAlbums(query, pluginId) }.getOrDefault(emptyList()) }.orEmpty() } else null

        val merged = mutableListOf<OnlineAlbum>()
        wyJob?.let { merged += it.await() }
        kwJob?.let { merged += it.await() }
        merged.distinctBy { "${it.sourceKey}_${it.id}" }
    }

    /**
     * Live multi-platform playlist search (`kw` + `wy`), returning playlists whose tracklists play via LX sources.
     */
    suspend fun searchPlaylists(
        query: String,
        pluginId: String,
        supportedSources: List<String>
    ): List<OnlinePlaylist> = coroutineScope {
        if (query.isBlank()) return@coroutineScope emptyList()
        val lower = supportedSources.map { it.lowercase() }.toSet()
        val searchKw = lower.isEmpty() || "kw" in lower
        val searchWy = lower.isEmpty() || "wy" in lower

        val kwJob = if (searchKw) async(Dispatchers.IO) { withTimeoutOrNull(4500L) { runCatching { searchKwPlaylists(query, pluginId) }.getOrDefault(emptyList()) }.orEmpty() } else null
        val wyJob = if (searchWy) async(Dispatchers.IO) { withTimeoutOrNull(4500L) { runCatching { searchWyPlaylists(query, pluginId) }.getOrDefault(emptyList()) }.orEmpty() } else null

        val merged = mutableListOf<OnlinePlaylist>()
        kwJob?.let { merged += it.await() }
        wyJob?.let { merged += it.await() }
        merged.distinctBy { "${it.sourceKey}_${it.id}" }
    }

    private fun searchWyAlbums(query: String, pluginId: String): List<OnlineAlbum> {
        val q = URLEncoder.encode(query, "UTF-8")
        val body = httpGet(
            "https://music.163.com/api/cloudsearch/pc?s=$q&type=10&offset=0&limit=12",
            headers = mapOf("Referer" to "https://music.163.com/")
        )
        val albums = JSONObject(body).optJSONObject("result")?.optJSONArray("albums") ?: return emptyList()
        val df = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        return buildList {
            for (i in 0 until albums.length()) {
                val a = albums.getJSONObject(i)
                val id = a.optLong("id", 0L)
                val name = a.optString("name").trim()
                if (id <= 0L || name.isBlank()) continue
                val artist = a.optJSONObject("artist")?.optString("name")
                    ?.takeIf { it.isNotBlank() }
                    ?: a.optJSONArray("artists")?.optJSONObject(0)?.optString("name")
                    ?: "未知歌手"
                val cover = a.optString("picUrl").ifBlank { a.optString("blurPicUrl") }
                    .replace("http://", "https://")
                    .takeIf { it.startsWith("http") }
                    ?.let { "$it?param=400y400" }
                val count = a.optInt("size", 0)
                val pubMs = a.optLong("publishTime", 0L)
                val pubDate = if (pubMs > 0L) df.format(Date(pubMs)) else ""
                add(
                    OnlineAlbum(
                        id = id.toString(),
                        title = name,
                        artist = artist,
                        coverUrl = cover,
                        trackCount = count,
                        publishDate = pubDate,
                        pluginId = pluginId,
                        sourceKey = "wy"
                    )
                )
            }
        }
    }

    private fun searchKwAlbums(query: String, pluginId: String): List<OnlineAlbum> {
        val q = URLEncoder.encode(query, "UTF-8")
        val body = httpGet(
            "http://search.kuwo.cn/r.s?client=kt&all=$q&pn=0&rn=12&ft=album&encoding=utf8&rformat=json&mobi=1&vipver=1"
        )
        val arr = JSONObject(body).optJSONArray("albumlist") ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val a = arr.getJSONObject(i)
                val id = a.optString("albumid").ifBlank { a.optString("id") }.trim()
                val name = cleanHtmlEntities(a.optString("name"))
                if (id.isBlank() || name.isBlank()) continue
                val artist = cleanHtmlEntities(a.optString("artist")).replace("&", " / ").ifBlank { "未知歌手" }
                val cover = a.optString("hts_img").ifBlank { a.optString("img") }
                    .replace("http://", "https://")
                    .takeIf { it.startsWith("http") }
                val count = a.optString("musiccnt").toIntOrNull() ?: 0
                val pub = a.optString("pub").trim()
                add(
                    OnlineAlbum(
                        id = id,
                        title = name,
                        artist = artist,
                        coverUrl = cover,
                        trackCount = count,
                        publishDate = pub,
                        pluginId = pluginId,
                        sourceKey = "kw"
                    )
                )
            }
        }
    }

    private fun searchKwPlaylists(query: String, pluginId: String): List<OnlinePlaylist> {
        val q = URLEncoder.encode(query, "UTF-8")
        val body = httpGet(
            "http://search.kuwo.cn/r.s?client=kt&all=$q&pn=0&rn=12&ft=playlist&encoding=utf8&rformat=json&mobi=1&vipver=1"
        )
        val arr = JSONObject(body).optJSONArray("abslist") ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val p = arr.getJSONObject(i)
                val id = p.optString("playlistid").ifBlank { p.optString("DC_TARGETID") }.trim()
                val name = cleanHtmlEntities(p.optString("name"))
                if (id.isBlank() || name.isBlank()) continue
                val creator = cleanHtmlEntities(p.optString("nickname"))
                val count = p.optString("songnum").trim()
                val sub = listOfNotNull(
                    creator.takeIf { it.isNotBlank() },
                    count.takeIf { it.isNotBlank() }?.let { "${it}首" }
                ).joinToString(" · ").ifBlank { "酷我歌单" }
                val cover = p.optString("hts_pic").ifBlank { p.optString("pic") }
                    .replace("http://", "https://")
                    .takeIf { it.startsWith("http") }
                add(
                    OnlinePlaylist(
                        id = id,
                        title = name,
                        subtitle = sub,
                        coverUrl = cover,
                        pluginId = pluginId,
                        sourceKey = "kw"
                    )
                )
            }
        }
    }

    private fun searchWyPlaylists(query: String, pluginId: String): List<OnlinePlaylist> {
        val q = URLEncoder.encode(query, "UTF-8")
        val body = httpGet(
            "https://music.163.com/api/cloudsearch/pc?s=$q&type=1000&offset=0&limit=12",
            headers = mapOf("Referer" to "https://music.163.com/")
        )
        val arr = JSONObject(body).optJSONObject("result")?.optJSONArray("playlists") ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val p = arr.getJSONObject(i)
                val id = p.optLong("id", 0L)
                val name = p.optString("name").trim()
                if (id <= 0L || name.isBlank()) continue
                val creator = p.optJSONObject("creator")?.optString("nickname").orEmpty()
                val count = p.optInt("trackCount", 0)
                val sub = listOfNotNull(
                    creator.takeIf { it.isNotBlank() },
                    count.takeIf { it > 0 }?.let { "${it}首" }
                ).joinToString(" · ").ifBlank { "网易歌单" }
                val cover = p.optString("coverImgUrl")
                    .replace("http://", "https://")
                    .takeIf { it.startsWith("http") }
                add(
                    OnlinePlaylist(
                        id = id.toString(),
                        title = name,
                        subtitle = sub,
                        coverUrl = cover,
                        pluginId = pluginId,
                        sourceKey = "wy"
                    )
                )
            }
        }
    }

    private fun searchKw(query: String, pluginId: String): List<Track> {
        val q = URLEncoder.encode(query, "UTF-8")
        val body = httpGet(
            "http://search.kuwo.cn/r.s?client=kt&all=$q&pn=0&rn=20&uid=794762570&ver=kwplayer_ar_9.2.2.1&vipver=1&show_copyright_off=1&newver=1&ft=music&cluster=0&strategy=2012&encoding=utf8&rformat=json&vermerge=1&mobi=1&issubtitle=1"
        )
        val arr = JSONObject(body).optJSONArray("abslist") ?: return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val rawRid = o.optString("MUSICRID").removePrefix("MUSIC_")
                val name = cleanHtmlEntities(o.optString("NAME").ifBlank { o.optString("SONGNAME") })
                if (rawRid.isBlank() || name.isBlank()) continue
                val artist = cleanHtmlEntities(o.optString("ARTIST")).replace("&", " / ").ifBlank { "未知歌手" }
                val album = cleanHtmlEntities(o.optString("ALBUM"))
                val durSec = o.optLong("DURATION", 0L)
                val picShort = o.optString("web_albumpic_short")
                val cover = if (picShort.isNotBlank()) {
                    val fixed = picShort.replace(Regex("^(70|100|120|150|240|300)/"), "700/")
                    "https://img4.kuwo.cn/star/albumcover/$fixed"
                } else null

                val lxMusicInfo = buildLxMusicInfoJson(
                    source = "kw",
                    songmid = rawRid,
                    name = name,
                    singer = artist,
                    album = album,
                    durationSec = durSec
                )
                add(
                    Track(
                        id = "kw_$rawRid",
                        title = name,
                        artist = artist,
                        album = album,
                        durationMs = durSec * 1000L,
                        artworkUri = cover,
                        sourceType = TrackSourceType.PLUGIN_LX,
                        pluginId = pluginId,
                        pluginSourceKey = "kw",
                        rawExtraJson = lxMusicInfo,
                        qualityLabel = "在线 · KW"
                    )
                )
            }
        }
    }

    private fun searchWy(query: String, pluginId: String): List<Track> {
        val q = URLEncoder.encode(query, "UTF-8")
        val body = httpGet(
            "https://music.163.com/api/cloudsearch/pc?s=$q&type=1&offset=0&limit=16",
            headers = mapOf("Referer" to "https://music.163.com/")
        )
        val songs = JSONObject(body).optJSONObject("result")?.optJSONArray("songs") ?: return emptyList()
        return parseWySongsArray(songs, pluginId)
    }

    private fun parseWySongsArray(songs: org.json.JSONArray, pluginId: String): List<Track> {
        return buildList {
            for (i in 0 until songs.length()) {
                val s = songs.getJSONObject(i)
                val id = s.optLong("id", 0L)
                val name = s.optString("name").trim()
                if (id <= 0L || name.isBlank()) continue
                val arArr = s.optJSONArray("ar")
                val artists = buildList {
                    if (arArr != null) {
                        for (a in 0 until arArr.length()) {
                            arArr.getJSONObject(a).optString("name").takeIf { it.isNotBlank() }?.let(::add)
                        }
                    }
                }.joinToString(" / ").ifBlank { "未知歌手" }
                val alObj = s.optJSONObject("al")
                val album = alObj?.optString("name").orEmpty()
                val cover = upgradeCoverUrl(alObj?.optString("picUrl"))
                val durMs = s.optLong("dt", 0L)

                val lxMusicInfo = buildLxMusicInfoJson(
                    source = "wy",
                    songmid = id.toString(),
                    name = name,
                    singer = artists,
                    album = album,
                    durationSec = durMs / 1000L
                )
                add(
                    Track(
                        id = "wy_$id",
                        title = name,
                        artist = artists,
                        album = album,
                        durationMs = durMs,
                        artworkUri = cover,
                        sourceType = TrackSourceType.PLUGIN_LX,
                        pluginId = pluginId,
                        pluginSourceKey = "wy",
                        rawExtraJson = lxMusicInfo,
                        qualityLabel = "在线 · WY"
                    )
                )
            }
        }
    }

    private fun searchKg(query: String, pluginId: String): List<Track> {
        val q = URLEncoder.encode(query, "UTF-8")
        val body = httpGet(
            "http://songsearch.kugou.com/song_search_v2?keyword=$q&page=1&pagesize=15&userid=0&clientver=&platform=WebFilter&filter=2&iscorrection=1&privilege_filter=0"
        )
        val lists = JSONObject(body).optJSONObject("data")?.optJSONArray("lists") ?: return emptyList()
        return buildList {
            for (i in 0 until lists.length()) {
                val o = lists.getJSONObject(i)
                val hash = o.optString("FileHash").ifBlank { o.optString("SQFileHash") }
                val name = cleanHtmlEntities(o.optString("SongName"))
                if (hash.isBlank() || name.isBlank()) continue
                val singer = cleanHtmlEntities(o.optString("SingerName")).ifBlank { "未知歌手" }
                val album = cleanHtmlEntities(o.optString("AlbumName"))
                val durSec = o.optLong("Duration", 0L)
                val albumId = o.optString("AlbumID")

                val lxMusicInfo = JSONObject().apply {
                    put("hash", hash)
                    put("songmid", hash)
                    put("id", hash)
                    put("albumId", albumId)
                    put("name", name)
                    put("singer", singer)
                    put("albumName", album)
                    put("source", "kg")
                    put("interval", formatMinSec(durSec))
                    put("_types", defaultLxTypesObj())
                    put("types", defaultLxTypesArr())
                }.toString()

                add(
                    Track(
                        id = "kg_$hash",
                        title = name,
                        artist = singer,
                        album = album,
                        durationMs = durSec * 1000L,
                        sourceType = TrackSourceType.PLUGIN_LX,
                        pluginId = pluginId,
                        pluginSourceKey = "kg",
                        rawExtraJson = lxMusicInfo,
                        qualityLabel = "在线 · KG"
                    )
                )
            }
        }
    }

    /**
     * Fetches synced LRC lyrics for online tracks (NetEase direct ID or smart search fallback).
     */
    suspend fun fetchOnlineLrc(track: Track): String? = withContext(Dispatchers.IO) {
        runCatching {
            val wyId = if (track.pluginSourceKey == "wy") {
                track.id.removePrefix("wy_").toLongOrNull()
            } else {
                // Quick lookup on WY by title + artist to get accurate synced LRC
                val q = URLEncoder.encode("${track.title} ${track.artist.substringBefore("/")}", "UTF-8")
                val searchBody = httpGet(
                    "https://music.163.com/api/cloudsearch/pc?s=$q&type=1&offset=0&limit=1",
                    headers = mapOf("Referer" to "https://music.163.com/")
                )
                JSONObject(searchBody).optJSONObject("result")?.optJSONArray("songs")
                    ?.optJSONObject(0)?.optLong("id", 0L)?.takeIf { it > 0L }
            }
            if (wyId != null && wyId > 0L) {
                val lrcBody = httpGet(
                    "https://music.163.com/api/song/lyric?id=$wyId&lv=1&kv=1&tv=-1",
                    headers = mapOf("Referer" to "https://music.163.com/")
                )
                val lrc = JSONObject(lrcBody).optJSONObject("lrc")?.optString("lyric").orEmpty()
                if (lrc.isNotBlank()) return@withContext lrc
            }
            null
        }.getOrNull()
    }

    private fun parseKwMusicList(list: org.json.JSONArray, pluginId: String): List<Track> {
        return buildList {
            for (i in 0 until list.length()) {
                val o = list.getJSONObject(i)
                val id = o.optString("id").removePrefix("MUSIC_")
                val name = cleanHtmlEntities(o.optString("name"))
                if (id.isBlank() || name.isBlank()) continue
                val artist = cleanHtmlEntities(o.optString("artist")).replace("&", " / ").ifBlank { "未知歌手" }
                val album = cleanHtmlEntities(o.optString("album"))
                val durSec = o.optLong("duration", 0L)
                val pic = upgradeCoverUrl(
                    o.optString("pic")
                        .ifBlank { o.optString("albumpic") }
                        .ifBlank { o.optString("web_albumpic_short").takeIf { it.isNotBlank() }?.let { "https://img4.kuwo.cn/star/albumcover/$it" }.orEmpty() }
                )

                val lxMusicInfo = buildLxMusicInfoJson(
                    source = "kw",
                    songmid = id,
                    name = name,
                    singer = artist,
                    album = album,
                    durationSec = durSec
                )
                add(
                    Track(
                        id = "kw_$id",
                        title = name,
                        artist = artist,
                        album = album,
                        durationMs = durSec * 1000L,
                        artworkUri = pic,
                        sourceType = TrackSourceType.PLUGIN_LX,
                        pluginId = pluginId,
                        pluginSourceKey = "kw",
                        rawExtraJson = lxMusicInfo,
                        qualityLabel = "在线 · KW"
                    )
                )
            }
        }
    }

    private fun buildLxMusicInfoJson(
        source: String,
        songmid: String,
        name: String,
        singer: String,
        album: String,
        durationSec: Long
    ): String {
        // Official LX Music contract: songmid / id / hash MUST be String so scripts calling string methods never throw!
        return JSONObject().apply {
            put("songmid", songmid)
            put("id", "${source}_$songmid")
            put("musicrid", "MUSIC_$songmid")
            put("hash", songmid)
            put("copyrightId", songmid)
            put("name", name)
            put("title", name)
            put("singer", singer)
            put("artist", singer)
            put("albumName", album)
            put("album", album)
            put("albumId", "")
            put("source", source)
            put("interval", formatMinSec(durationSec))
            put("_types", defaultLxTypesObj())
            put("types", defaultLxTypesArr())
        }.toString()
    }

    private fun defaultLxTypesObj(): JSONObject = JSONObject().apply {
        put("128k", JSONObject().put("size", "4MB"))
        put("320k", JSONObject().put("size", "10MB"))
        put("flac", JSONObject().put("size", "30MB"))
    }

    private fun defaultLxTypesArr(): org.json.JSONArray = org.json.JSONArray().apply {
        put(JSONObject().put("type", "128k").put("size", "4MB"))
        put(JSONObject().put("type", "320k").put("size", "10MB"))
        put(JSONObject().put("type", "flac").put("size", "30MB"))
    }

    private fun formatMinSec(sec: Long): String {
        if (sec <= 0L) return "03:30"
        return "%02d:%02d".format(sec / 60, sec % 60)
    }

    private fun cleanHtmlEntities(raw: String): String {
        return raw
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&apos;", "'")
            .replace("&quot;", "\"")
            .replace("<em>", "")
            .replace("</em>", "")
            .trim()
    }

    /**
     * Upgrades thumbnail cover URLs (such as Kuwo 120x120 or NetEase small covers) to crisp HD
     * (Kuwo 700x700 / NetEase 800x800) so full-bleed Now Playing never looks jagged/pixelated.
     */
    fun upgradeCoverUrl(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (!trimmed.startsWith("http")) return null
        val https = trimmed.replaceFirst("http://", "https://")
        return when {
            https.contains("kuwo.cn/star/albumcover/", ignoreCase = true) -> {
                https.replace(Regex("/(70|100|120|150|240|300)/"), "/700/")
            }
            https.contains("kuwo.cn/star/userpl", ignoreCase = true) -> {
                https.replace("_150.jpg", "_500.jpg").replace("_240.jpg", "_500.jpg")
            }
            https.contains("music.126.net/", ignoreCase = true) -> {
                val base = https.substringBefore("?")
                "$base?param=800y800"
            }
            else -> https
        }
    }

    /**
     * Fetches a high-resolution (700x700 / 800x800) cover image for a track that has no cover
     * (e.g. Kuwo Hot Charts or Kugou tracks) or needs HD upgrade.
     */
    suspend fun fetchHdArtworkUrl(track: Track): String? = withContext(Dispatchers.IO) {
        val upgradedExisting = upgradeCoverUrl(track.artworkUri)
        if (!upgradedExisting.isNullOrBlank()) return@withContext upgradedExisting

        runCatching {
            if (track.pluginSourceKey.equals("kw", ignoreCase = true) || track.id.startsWith("kw_")) {
                val rid = track.id.removePrefix("kw_").removePrefix("MUSIC_")
                if (rid.isNotBlank()) {
                    for (sz in listOf("700", "500")) {
                        val u = httpGet(
                            "http://artistpicserver.kuwo.cn/pic.web?corp=kuwo&type=rid_pic&pictype=url&content=list&size=$sz&rid=$rid"
                        ).trim()
                        if (u.startsWith("http")) {
                            return@withContext upgradeCoverUrl(u)
                        }
                    }
                }
            }
            // Fallback: NetEase search for crisp 800x800 official album cover
            val q = URLEncoder.encode("${track.title} ${track.artist.substringBefore("/")}", "UTF-8")
            val body = httpGet(
                "https://music.163.com/api/cloudsearch/pc?s=$q&type=1&offset=0&limit=1",
                headers = mapOf("Referer" to "https://music.163.com/")
            )
            val pic = JSONObject(body).optJSONObject("result")?.optJSONArray("songs")
                ?.optJSONObject(0)?.optJSONObject("al")?.optString("picUrl")
            upgradeCoverUrl(pic)
        }.getOrNull()
    }

    private fun httpGet(url: String, headers: Map<String, String> = emptyMap()): String {
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/126.0 Safari/537.36")
        headers.forEach { (k, v) -> builder.header(k, v) }
        return client.newCall(builder.build()).execute().use { resp ->
            if (!resp.isSuccessful) "" else resp.body?.string().orEmpty()
        }
    }

    private fun httpPostForm(
        url: String,
        form: Map<String, String>,
        headers: Map<String, String> = emptyMap()
    ): String {
        val formBody = FormBody.Builder().apply {
            form.forEach { (k, v) -> add(k, v) }
        }.build()
        val builder = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 Chrome/126.0 Safari/537.36")
            .post(formBody)
        headers.forEach { (k, v) -> builder.header(k, v) }
        return client.newCall(builder.build()).execute().use { resp ->
            if (!resp.isSuccessful) "" else resp.body?.string().orEmpty()
        }
    }
}
