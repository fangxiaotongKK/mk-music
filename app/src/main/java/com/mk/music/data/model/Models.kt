package com.mk.music.data.model

import kotlinx.serialization.Serializable

@Serializable
enum class TrackSourceType {
    LOCAL,
    PLUGIN_MUSICFREE,
    PLUGIN_LX,
    RADIO_LIVE,
    PODCAST_RSS
}

@Serializable
data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val durationMs: Long = 0L,
    val artworkUri: String? = null,
    val streamUri: String? = null,
    val localPath: String? = null,
    val sourceType: TrackSourceType = TrackSourceType.LOCAL,
    val pluginId: String? = null,
    val pluginSourceKey: String? = null, // e.g., "kw", "kg", "tx", "wy", "mg" for LX
    val rawExtraJson: String? = null,    // preserves plugin track payload for URL resolution
    val mimeType: String? = null,
    val qualityLabel: String = "",
    val isLiveStream: Boolean = false
)

@Serializable
data class LyricLine(
    val timeMs: Long,
    val text: String,
    val translation: String? = null
)

@Serializable
enum class RadioCategory(val label: String) {
    DOMESTIC_FM("交通综合"),
    FAVORITES("收藏"),
    AI_TECH("AI科技"),
    CN_MUSIC("音乐电台"),
    NEWS("新闻财经"),
    CULTURE("人文故事"),
    COMEDY("相声闲聊"),
    SLEEP("助眠轻音"),
    GLOBAL("国际精选")
}

@Serializable
data class RadioStation(
    val id: String,
    val name: String,
    val subtitle: String,
    val category: RadioCategory,
    val streamUrl: String,
    val isRssPodcast: Boolean = false,
    val coverUrl: String? = null,
    val accentHexStart: Long = 0xFF233044,
    val accentHexEnd: Long = 0xFF4C6A88,
    val isCustom: Boolean = false,
    val regionLabel: String = "国内",
    val subCategory: String = "",
    val latestEpisodeTitle: String? = null,
    val latestDateText: String? = null,
    val latestTimestampMs: Long = 0L
)

@Serializable
data class RadioEpisode(
    val id: String,
    val stationId: String,
    val stationName: String,
    val title: String,
    val pubDate: String,
    val publishedAtMs: Long = 0L,
    val audioUrl: String,
    val coverUrl: String?,
    val durationMs: Long = 0L,
    val channelDescription: String? = null
)

data class PodcastSearchResult(
    val id: String,
    val name: String,
    val artist: String,
    val feedUrl: String,
    val coverUrl: String? = null,
    val genre: String = "",
    val episodeCount: Int = 0,
    val suggestedCategory: RadioCategory = RadioCategory.CULTURE
)

@Serializable
enum class PluginType {
    LX_SOURCE,
    MUSICFREE
}

@Serializable
data class InstalledPlugin(
    val id: String,
    val name: String,
    val version: String = "1.0.0",
    val author: String = "",
    val description: String = "",
    val type: PluginType,
    val scriptContent: String,
    val sourceUrl: String? = null,
    val enabled: Boolean = true,
    val supportedSources: List<String> = emptyList(),
    val addedAtMs: Long = System.currentTimeMillis()
)

@Serializable
data class OnlineZoneTag(
    val id: String,
    val name: String,
    val pluginId: String
)

@Serializable
data class OnlineChart(
    val id: String,
    val title: String,
    val subtitle: String = "",
    val coverUrl: String? = null,
    val pluginId: String,
    val previewTracks: List<Track> = emptyList(),
    val gradientStart: Long = 0xFF2C2538,
    val gradientEnd: Long = 0xFF5B3749
)

@Serializable
data class OnlinePlaylist(
    val id: String,
    val title: String,
    val subtitle: String = "",
    val coverUrl: String? = null,
    val pluginId: String,
    val sourceKey: String = "kw"
)

@Serializable
data class OnlineAlbum(
    val id: String,
    val title: String,
    val artist: String = "",
    val coverUrl: String? = null,
    val trackCount: Int = 0,
    val publishDate: String = "",
    val pluginId: String,
    val sourceKey: String = "wy"
)

@Serializable
data class UserPlaylist(
    val id: String,
    val name: String,
    val trackIds: List<String> = emptyList(),
    val createdAtMs: Long = System.currentTimeMillis()
)

@Serializable
enum class ThemeMode(val label: String) {
    SYSTEM("跟随系统"),
    LIGHT("浅色云雾"),
    DARK("深色烟熏")
}

@Serializable
enum class PlayMode {
    LOOP_ALL,
    LOOP_ONE,
    SHUFFLE
}

@Serializable
enum class EqPreset(val label: String, val bandLevelsMb: List<Short>) {
    PURE("原音直出", listOf(0, 0, 0, 0, 0)),
    WARM_BASS("温润低频", listOf(350, 200, 0, 50, 100)),
    VOCAL("人声清透", listOf(-100, 50, 300, 250, 100)),
    ACOUSTIC("木质原声", listOf(150, 100, 150, 200, 150)),
    LATE_NIGHT("深夜柔听", listOf(200, 100, -50, -150, -250))
}

@Serializable
data class AppSettings(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val maxCacheMb: Int = 1024,
    val cacheWhileStreaming: Boolean = true,
    val eqPreset: EqPreset = EqPreset.PURE,
    val activeOnlinePluginId: String? = null,
    val updateCheckUrl: String = "https://api.github.com/repos/fangxiaotongKK/mk-music/releases/latest",
    val localFolderFilter: List<String> = emptyList(),
    /** User-picked local music folders (SAF tree URIs). Local Music ONLY scans these folders. */
    val localFolderUris: List<String> = emptyList(),
    /** Persisted SAF URI for event-driven auto-sync backup file (zero background polling/battery impact). */
    val autoBackupUri: String? = null
)

@Serializable
data class SavedPlaybackSession(
    val queue: List<Track> = emptyList(),
    val currentIndex: Int = -1,
    val positionMs: Long = 0L,
    val playMode: PlayMode = PlayMode.LOOP_ALL
)

@Serializable
data class PersistedStore(
    val settings: AppSettings = AppSettings(),
    val favoriteIds: List<String> = emptyList(),
    val favoriteRadioIds: List<String> = emptyList(),
    val historyIds: List<String> = emptyList(),
    val cachedTracks: List<Track> = emptyList(),
    val playlists: List<UserPlaylist> = emptyList(),
    val plugins: List<InstalledPlugin> = emptyList(),
    val customRadios: List<RadioStation> = emptyList(),
    val lastPlayback: SavedPlaybackSession = SavedPlaybackSession()
)

data class UpdateCheckResult(
    val hasUpdate: Boolean,
    val latestVersion: String,
    val releaseNotes: String,
    val downloadUrl: String? = null,
    val message: String
)
