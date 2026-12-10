package com.mk.music.player

import android.app.PendingIntent
import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.TransferListener
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.LeastRecentlyUsedCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.mk.music.MainActivity
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import java.io.File
import java.util.concurrent.TimeUnit

/**
 * Battery-optimized Media3 MediaSessionService with smart cache routing:
 * - On-demand songs use SimpleCache ("边听边存") for instant replay & battery savings
 * - Live HLS (.m3u8 / .ts) & live radio streams BYPASS SimpleCache directly to OkHttp so
 *   live manifests are NEVER cached stale (fixes live radio stopping after ~15–20 seconds!)
 */
class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null

    companion object {
        @Volatile
        private var sharedCache: SimpleCache? = null
    }

    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()

        val cache = sharedCache ?: synchronized(PlaybackService::class.java) {
            sharedCache ?: SimpleCache(
                File(cacheDir, "mk_audio_cache").apply { mkdirs() },
                LeastRecentlyUsedCacheEvictor(1024L * 1024L * 1024L),
                StandaloneDatabaseProvider(this)
            ).also { sharedCache = it }
        }

        val podcastHostMarkers = listOf(
            "xmcdn.com", "ximalaya.com", "wavpub.com", "lizhi.fm", "typlog.com",
            "fireside.fm", "xyzcdn.net", "vistopia.com.cn", "transistor.fm",
            "beehiiv.com", "podtrac.com", "chrt.fm", "buzzsprout.com", "anchor.fm",
            "libsyn.com", "simplecast.com", "megaphone.fm", "omny.fm", "acast.com",
            "podbean.com", "firstory.me", "soundon.fm"
        )

        val okHttp = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .connectionPool(ConnectionPool(5, 25, TimeUnit.SECONDS))
            .retryOnConnectionFailure(true)
            .followRedirects(true)
            .followSslRedirects(true)
            // Network interceptor runs on EVERY redirect hop so redirected podcast CDNs
            // (e.g. tk.wavpub.com / jt.ximalaya.com -> podcast.xmcdn.com) always receive
            // a standard podcast player User-Agent instead of a browser UA that triggers 403!
            .addNetworkInterceptor { chain ->
                val req = chain.request()
                val host = req.url.host.lowercase()
                val isPodcastCdn = podcastHostMarkers.any { host.contains(it) }
                if (isPodcastCdn) {
                    chain.proceed(
                        req.newBuilder()
                            .header("User-Agent", "Podcasts/1690.10")
                            .removeHeader("Referer")
                            .build()
                    )
                } else {
                    chain.proceed(req)
                }
            }
            .build()

        val upstreamFactory = DefaultDataSource.Factory(
            this,
            OkHttpDataSource.Factory(okHttp)
                .setUserAgent("Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 Chrome/126.0 Mobile Safari/537.36")
        )

        val cacheDataSourceFactory = CacheDataSource.Factory()
            .setCache(cache)
            .setUpstreamDataSourceFactory(upstreamFactory)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)

        // Smart router: bypass SimpleCache for live HLS (.m3u8 / .ts) and infinite radio streams!
        val smartDataSourceFactory = DataSource.Factory {
            SmartLiveBypassDataSource(
                directDataSource = upstreamFactory.createDataSource(),
                cachedDataSource = cacheDataSourceFactory.createDataSource()
            )
        }

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        // Buffer up to 3 minutes ahead so typical songs finish caching to SimpleCache in the first
        // few seconds while signed CDN URLs are fresh -> eliminates mid-song background network drops!
        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                /* minBufferMs = */ 30_000,
                /* maxBufferMs = */ 180_000,
                /* bufferForPlaybackMs = */ 1_500,
                /* bufferForPlaybackAfterRebufferMs = */ 3_000
            )
            .build()

        val player = ExoPlayer.Builder(this)
            .setLoadControl(loadControl)
            .setMediaSourceFactory(DefaultMediaSourceFactory(smartDataSourceFactory))
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()

        val launchIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(launchIntent)
            .build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val player = mediaSession?.player
        if (player == null || !player.playWhenReady || player.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        super.onDestroy()
    }
}

@OptIn(UnstableApi::class)
private class SmartLiveBypassDataSource(
    private val directDataSource: DataSource,
    private val cachedDataSource: DataSource
) : DataSource {

    private var active: DataSource = directDataSource

    override fun addTransferListener(transferListener: TransferListener) {
        directDataSource.addTransferListener(transferListener)
        cachedDataSource.addTransferListener(transferListener)
    }

    override fun open(dataSpec: DataSpec): Long {
        val u = dataSpec.uri.toString().lowercase()
        val isLiveOrHls = u.contains(".m3u8") ||
            u.contains(".ts") ||
            u.contains("chunklist") ||
            u.contains("/live/") ||
            u.contains("ice1.") ||
            u.contains("stream.") ||
            u.contains("zeno.fm") ||
            u.contains("qtfm.cn") ||
            u.contains("qingting.fm") ||
            u.contains("cnr.cn") ||
            u.contains("cri.cn") ||
            u.contains("hndt.com") ||
            u.contains("ajmide.com") ||
            u.contains("rbc.cn") ||
            u.contains("vojs.cn") ||
            u.contains("rthk.hk") ||
            u.contains("asiafm.net") ||
            u.contains("myalicdn.com/audio") ||
            u.contains("ifeng.com/live") ||
            u.contains("xmcdn.com/live") ||
            u.contains("ximalaya.com/radio") ||
            u.contains("tyradio") ||
            u.contains("fm891") ||
            u.contains("bbcmedia") ||
            u.contains("streamguys") ||
            u.contains("infomaniak") ||
            u.startsWith("content://") ||
            u.startsWith("file://")

        active = if (isLiveOrHls) directDataSource else cachedDataSource
        return active.open(dataSpec)
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int =
        active.read(buffer, offset, length)

    override fun getUri() = active.uri

    override fun getResponseHeaders() = active.responseHeaders

    override fun close() = active.close()
}
