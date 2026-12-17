package com.mk.music.data.radio

import com.mk.music.data.model.PodcastSearchResult
import com.mk.music.data.model.RadioCategory
import com.mk.music.data.model.RadioEpisode
import com.mk.music.data.model.RadioStation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.StringReader
import java.net.URLEncoder
import java.time.Instant
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit

class RadioRepository(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(7, TimeUnit.SECONDS)
        .readTimeout(10, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()
) {
    private val quickClient: OkHttpClient = client.newBuilder()
        .connectTimeout(5, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .build()

    private val chinaZone: ZoneId = ZoneId.of("Asia/Shanghai")
    private val cnDateTimeFmt = DateTimeFormatter.ofPattern("yyyy年M月d日 HH:mm", Locale.CHINA)
    private val cnDateOnlyFmt = DateTimeFormatter.ofPattern("yyyy年M月d日", Locale.CHINA)

    fun currentLiveDateTimeLabel(): String {
        return ZonedDateTime.now(chinaZone).format(cnDateTimeFmt)
    }

    /**
     * Canonicalizes a radio stream URL so `http://` vs `https://` and Qingting mirror subdomains
     * (`lhttp.qingting.fm` / `lhttp.qtfm.cn` / `lhttp-hw.qtfm.cn`) deduplicate cleanly.
     */
    fun canonicalStreamKey(url: String): String {
        return url.trim()
            .lowercase()
            .removePrefix("https://")
            .removePrefix("http://")
            .replace("lhttp.qingting.fm/live/", "qtfm/live/")
            .replace("lhttp-hw.qtfm.cn/live/", "qtfm/live/")
            .replace("lhttp.qtfm.cn/live/", "qtfm/live/")
            .replace("ls-hw.qtfm.cn/live/", "qtfm/live/")
            .substringBefore("?")
    }

    /**
     * Concurrently probes the latest 1 episode for each RSS podcast station (bounded concurrency = 6)
     * so cards display exact Chinese date & time (e.g. `2026年12月1日 07:30`) and latest episode title!
     */
    suspend fun enrichPodcastLatestMeta(stations: List<RadioStation>): List<RadioStation> = coroutineScope {
        val gate = Semaphore(6)
        stations.map { st ->
            if (!st.isRssPodcast) {
                async {
                    st.copy(
                        latestDateText = st.latestDateText ?: currentLiveDateTimeLabel(),
                        latestTimestampMs = if (st.latestTimestampMs > 0L) st.latestTimestampMs else System.currentTimeMillis()
                    )
                }
            } else if (st.id.startsWith("cn_pod_")) {
                // Bulk curated Chinese podcasts already bundle verified covers & descriptions; load full episodes on tap!
                async { st }
            } else {
                async(Dispatchers.IO) {
                    gate.withPermit {
                        val first = fetchPodcastEpisodes(st, limit = 1, fast = true).firstOrNull()
                        if (first != null) {
                            st.copy(
                                latestEpisodeTitle = first.title,
                                latestDateText = first.pubDate,
                                latestTimestampMs = first.publishedAtMs,
                                coverUrl = first.coverUrl ?: st.coverUrl
                            )
                        } else {
                            st
                        }
                    }
                }
            }
        }.awaitAll()
    }

    /**
     * Fetches and parses latest audio episodes from any standard Podcast RSS 2.0 feed,
     * formatting every date into Beijing time `yyyy年M月d日 HH:mm`.
     */
    suspend fun fetchPodcastEpisodes(
        station: RadioStation,
        limit: Int = 20,
        fast: Boolean = false
    ): List<RadioEpisode> =
        withContext(Dispatchers.IO) {
            val req = Request.Builder()
                .url(station.streamUrl)
                .header("User-Agent", "MKMusic/1.0 Android")
                .build()
            val http = if (fast) quickClient else client
            val xml = runCatching {
                http.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@withContext emptyList()
                    resp.body?.string().orEmpty()
                }
            }.getOrNull().orEmpty()
            if (xml.isBlank()) return@withContext emptyList()

            val episodes = mutableListOf<RadioEpisode>()
            runCatching {
                val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = false }
                val parser = factory.newPullParser()
                parser.setInput(StringReader(xml))

                var insideItem = false
                var channelImage: String? = station.coverUrl
                var channelDescription: String? = null
                var title = ""
                var pubDateRaw = ""
                var audioUrl = ""
                var itemImage: String? = null
                var durationMs = 0L

                var eventType = parser.eventType
                while (eventType != XmlPullParser.END_DOCUMENT && episodes.size < limit) {
                    when (eventType) {
                        XmlPullParser.START_TAG -> {
                            val tag = parser.name.lowercase()
                            when {
                                tag == "item" -> {
                                    insideItem = true
                                    title = ""
                                    pubDateRaw = ""
                                    audioUrl = ""
                                    itemImage = null
                                    durationMs = 0L
                                }
                                !insideItem && tag == "itunes:image" -> {
                                    val href = parser.getAttributeValue(null, "href")
                                    if (!href.isNullOrBlank()) channelImage = href
                                }
                                !insideItem && tag == "description" -> {
                                    val rawDesc = parser.nextText().replace(Regex("<[^>]+>"), " ").replace(Regex("\\s+"), " ").trim()
                                    if (rawDesc.isNotBlank() && channelDescription.isNullOrBlank()) {
                                        channelDescription = rawDesc
                                    }
                                }
                                insideItem && tag == "title" -> {
                                    title = parser.nextText().trim()
                                }
                                insideItem && tag == "pubdate" -> {
                                    pubDateRaw = parser.nextText().trim()
                                }
                                insideItem && tag == "enclosure" -> {
                                    val u = parser.getAttributeValue(null, "url").orEmpty()
                                    if (u.isNotBlank()) audioUrl = u
                                }
                                insideItem && tag == "itunes:image" -> {
                                    val href = parser.getAttributeValue(null, "href")
                                    if (!href.isNullOrBlank()) itemImage = href
                                }
                                insideItem && tag == "itunes:duration" -> {
                                    durationMs = parseDurationMs(parser.nextText().trim())
                                }
                            }
                        }
                        XmlPullParser.END_TAG -> {
                            if (parser.name.equals("item", ignoreCase = true) && insideItem) {
                                insideItem = false
                                if (title.isNotBlank() && audioUrl.isNotBlank()) {
                                    val (formattedDate, tsMs) = parseChineseDateTime(pubDateRaw)
                                    episodes.add(
                                        RadioEpisode(
                                            id = "${station.id}_ep_${episodes.size}",
                                            stationId = station.id,
                                            stationName = station.name,
                                            title = title,
                                            pubDate = formattedDate,
                                            publishedAtMs = tsMs,
                                            audioUrl = audioUrl,
                                            coverUrl = itemImage ?: channelImage,
                                            durationMs = durationMs,
                                            channelDescription = channelDescription
                                        )
                                    )
                                }
                            }
                        }
                    }
                    eventType = parser.next()
                }
            }
            episodes
        }

    /**
     * Fetches up to [limit] live-checked domestic Chinese FM stations from Radio Browser CN
     * with multi-mirror automatic failover (`de1` -> `fi1` -> `at1`), deduplicating strictly
     * against built-in streams (both canonical URL and station name).
     */
    suspend fun fetchDomesticCnFmDirectory(
        existingUrls: Set<String> = emptySet(),
        existingNames: Set<String> = emptySet(),
        limit: Int = 100
    ): List<RadioStation> = withContext(Dispatchers.IO) {
        val mirrors = listOf(
            "https://de1.api.radio-browser.info",
            "https://fi1.api.radio-browser.info",
            "https://at1.api.radio-browser.info"
        )
        var body = ""
        for (host in mirrors) {
            val url = "$host/json/stations/bycountrycodeexact/CN?limit=$limit&order=clickcount&reverse=true&hidebroken=true"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "MKMusic/1.0 Android")
                .build()
            val fetched = runCatching {
                quickClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) "" else resp.body?.string().orEmpty()
                }
            }.getOrNull().orEmpty()
            if (fetched.startsWith("[")) {
                body = fetched
                break
            }
        }
        if (body.isBlank()) return@withContext emptyList()

        val palettePairs = listOf(
            0xFF213140L to 0xFF456682L,
            0xFF332436L to 0xFF6B486EL,
            0xFF21362EL to 0xFF487362L,
            0xFF382C22L to 0xFF735A43L,
            0xFF22283DL to 0xFF4E5B85L
        )
        val seenKeys = existingUrls.map { canonicalStreamKey(it) }.toMutableSet()
        val seenNames = existingNames.map { it.trim().lowercase() }.toMutableSet()
        val result = mutableListOf<RadioStation>()
        runCatching {
            val arr = JSONArray(body)
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                if (obj.optInt("lastcheckok", 0) != 1) continue
                val stream = obj.optString("url_resolved").ifBlank { obj.optString("url") }
                val name = obj.optString("name").trim()
                if (stream.isBlank() || name.isBlank()) continue
                if (!stream.startsWith("http://") && !stream.startsWith("https://")) continue
                val key = canonicalStreamKey(stream)
                if (!seenKeys.add(key) || !seenNames.add(name.lowercase())) continue

                val state = obj.optString("state").trim()
                val tagsRaw = obj.optString("tags").split(",").map { it.trim() }.filter { it.isNotBlank() }.take(2).joinToString(" · ")
                val subtitle = listOf(state, tagsRaw).filter { it.isNotBlank() }.joinToString(" · ").ifBlank { "国内实时直播电台" }
                val favicon = obj.optString("favicon").takeIf { it.startsWith("https://") }
                val checkIso = obj.optString("lastcheckoktime_iso8601")
                val (checkDateStr, checkTs) = parseChineseDateTime(checkIso)
                val colors = palettePairs[i % palettePairs.size]

                result.add(
                    RadioStation(
                        id = "cn_rb_${obj.optString("stationuuid", i.toString())}",
                        name = name,
                        subtitle = subtitle,
                        category = RadioCategory.DOMESTIC_FM,
                        streamUrl = stream,
                        isRssPodcast = false,
                        coverUrl = favicon,
                        accentHexStart = colors.first,
                        accentHexEnd = colors.second,
                        regionLabel = state.ifBlank { "国内" },
                        subCategory = "在线扩展",
                        latestDateText = checkDateStr.ifBlank { currentLiveDateTimeLabel() },
                        latestTimestampMs = if (checkTs > 0L) checkTs else System.currentTimeMillis()
                    )
                )
            }
        }
        result
    }

    /**
     * Searches public Chinese/global podcasts via Apple's official iTunes Podcast Search API
     * and returns verified RSS feed URLs ready for 1-tap subscription or instant episode preview.
     */
    suspend fun searchOnlinePodcasts(
        query: String,
        limit: Int = 25
    ): List<PodcastSearchResult> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return@withContext emptyList()
        val encoded = URLEncoder.encode(trimmed, "UTF-8")

        fun fetchByCountry(country: String): List<PodcastSearchResult> {
            val url = "https://itunes.apple.com/search?media=podcast&country=$country&limit=$limit&term=$encoded"
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", "MKMusic/1.0 Android")
                .build()
            val body = runCatching {
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) "" else resp.body?.string().orEmpty()
                }
            }.getOrNull().orEmpty()
            if (body.isBlank()) return emptyList()

            val out = mutableListOf<PodcastSearchResult>()
            val seenFeeds = mutableSetOf<String>()
            runCatching {
                val arr = JSONObject(body).optJSONArray("results") ?: return@runCatching
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    val feed = o.optString("feedUrl").trim()
                    val name = o.optString("collectionName").trim()
                    if (feed.isBlank() || name.isBlank()) continue
                    if (!feed.startsWith("http://") && !feed.startsWith("https://")) continue
                    if (!seenFeeds.add(canonicalStreamKey(feed))) continue

                    val artist = o.optString("artistName").trim()
                    val genre = o.optString("primaryGenreName").trim()
                    val cover = o.optString("artworkUrl600")
                        .ifBlank { o.optString("artworkUrl100") }
                        .takeIf { it.startsWith("http") }
                    val count = o.optInt("trackCount", 0)
                    val id = o.optString("collectionId", "pod_$i")

                    out.add(
                        PodcastSearchResult(
                            id = id,
                            name = name,
                            artist = artist,
                            feedUrl = feed,
                            coverUrl = cover,
                            genre = genre,
                            episodeCount = count,
                            suggestedCategory = inferPodcastCategory(name, genre)
                        )
                    )
                }
            }
            return out
        }

        val cn = fetchByCountry("cn")
        if (cn.isNotEmpty()) cn else fetchByCountry("us")
    }

    private fun inferPodcastCategory(name: String, genre: String): RadioCategory {
        val text = "$name $genre".lowercase()
        return when {
            text.contains("科技") || text.contains("tech") || text.contains("ai") ||
                text.contains("编程") || text.contains("开发") || text.contains("极客") ||
                text.contains("人工智能") || text.contains("游戏") || text.contains("硅谷") -> RadioCategory.AI_TECH
            text.contains("新闻") || text.contains("news") || text.contains("商业") ||
                text.contains("business") || text.contains("财经") || text.contains("投资") ||
                text.contains("经济") || text.contains("理财") -> RadioCategory.NEWS
            text.contains("喜剧") || text.contains("comedy") || text.contains("相声") ||
                text.contains("脱口秀") || text.contains("闲聊") || text.contains("电影") ||
                text.contains("吐槽") -> RadioCategory.COMEDY
            text.contains("助眠") || text.contains("睡眠") || text.contains("sleep") ||
                text.contains("冥想") || text.contains("白噪音") || text.contains("晚安") ||
                text.contains("情感") || text.contains("治愈") || text.contains("深夜") -> RadioCategory.SLEEP
            text.contains("音乐") || text.contains("music") -> RadioCategory.CN_MUSIC
            else -> RadioCategory.CULTURE
        }
    }

    /**
     * Parses RFC-1123 / RFC-2822 / ISO-8601 dates into Beijing time:
     * `2026年1月26日 08:30` (or `2026年1月26日` when time is unavailable).
     */
    fun parseChineseDateTime(raw: String): Pair<String, Long> {
        if (raw.isBlank()) return "" to 0L
        val zdt: ZonedDateTime? = runCatching {
            ZonedDateTime.parse(raw, DateTimeFormatter.RFC_1123_DATE_TIME).withZoneSameInstant(chinaZone)
        }.recoverCatching {
            OffsetDateTime.parse(raw).atZoneSameInstant(chinaZone)
        }.recoverCatching {
            Instant.parse(raw).atZone(chinaZone)
        }.recoverCatching {
            // Fallback for slightly non-standard RFC dates with 2-digit year or extra spaces
            val clean = raw.replace("UTC", "GMT").replace("  ", " ").trim()
            ZonedDateTime.parse(clean, DateTimeFormatter.RFC_1123_DATE_TIME).withZoneSameInstant(chinaZone)
        }.getOrNull()

        if (zdt != null) {
            val formatted = if (zdt.hour == 0 && zdt.minute == 0 && !raw.contains(":")) {
                zdt.format(cnDateOnlyFmt)
            } else {
                zdt.format(cnDateTimeFmt)
            }
            return formatted to zdt.toInstant().toEpochMilli()
        }
        return raw.take(16) to 0L
    }

    private fun parseDurationMs(raw: String): Long {
        if (raw.isBlank()) return 0L
        val pureSec = raw.toLongOrNull()
        if (pureSec != null) return pureSec * 1000L
        val parts = raw.split(":").mapNotNull { it.toLongOrNull() }
        return when (parts.size) {
            3 -> (parts[0] * 3600 + parts[1] * 60 + parts[2]) * 1000L
            2 -> (parts[0] * 60 + parts[1]) * 1000L
            else -> 0L
        }
    }

    suspend fun fetchRawText(url: String): String? = withContext(Dispatchers.IO) {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "MKMusic/1.1 Android")
            .build()
        runCatching {
            quickClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@withContext null
                resp.body?.string()
            }
        }.getOrNull()
    }
}
