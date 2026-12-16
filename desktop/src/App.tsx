import React, { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import {
  Heart,
  ListMusic,
  ListPlus,
  Loader2,
  Maximize2,
  Minimize2,
  Minus,
  Pause,
  Pin,
  Play,
  Repeat,
  Repeat1,
  Search,
  Settings,
  Shuffle,
  SkipBack,
  SkipForward,
  Square,
  Volume2,
  VolumeX,
  X
} from 'lucide-react';
import {
  DEFAULT_STORE,
  type CloudAccountInfo,
  type InstalledPlugin,
  type LyricLine,
  type OnlineAlbum,
  type OnlineChart,
  type OnlinePlaylist,
  type OnlineZoneTag,
  type PersistedStore,
  type PlayMode,
  type PodcastSearchResult,
  type RadioCategory,
  type RadioEpisode,
  type RadioStation,
  type ThemeMode,
  type Track,
  type UserPlaylist
} from '../shared/types';
import { BUILT_IN_RADIOS } from '../shared/builtInRadios';
import {
  DesktopAudioDriver,
  extractCoverColors,
  findActiveLyricIndex,
  formatTime,
  parseLrcText
} from './utils/audioEngine';
import { CoverArt, getDefaultCoverArt, LuminousProgressBar, LyricBadgeIcon, MkBrandLockup, VolumeSlider } from './components/IconsAndArt';
import { DesktopLyricsView } from './components/DesktopLyricsView';
import { NowPlayingOverlay } from './components/NowPlayingOverlay';
import { LibrarySpace, MusicSpace, RadioSpace } from './components/SpaceViews';
import {
  AddToPlaylistDrawer,
  DrawerStackHost,
  MusicSearchDrawer,
  PodcastEpisodesDrawer,
  RadioSearchDrawer,
  SettingsDrawer,
  TrackListDrawer,
  type ActiveDrawer,
  type NonNullDrawer
} from './components/Drawers';

type SpaceTab = 0 | 1 | 2; // 0 = 音乐, 1 = 电台, 2 = 曲库

export function App() {
  // Route `#/lyrics` renders the transparent frameless desktop floating lyrics window
  if (window.location.hash === '#/lyrics') {
    return <DesktopLyricsView />;
  }
  return <MainDesktopApp />;
}

function MainDesktopApp() {
  const audioRef = useRef<DesktopAudioDriver | null>(null);
  if (!audioRef.current) audioRef.current = new DesktopAudioDriver();

  const [store, setStore] = useState<PersistedStore>(DEFAULT_STORE);
  const storeRef = useRef<PersistedStore>(DEFAULT_STORE);
  const [storeReady, setStoreReady] = useState(false);

  // Navigation & Window state
  const [activeTab, setActiveTab] = useState<SpaceTab>(0);
  const [isMaximized, setIsMaximized] = useState(false);
  const [isAlwaysOnTop, setIsAlwaysOnTop] = useState(false);
  const [nowPlayingOpen, setNowPlayingOpen] = useState(false);
  const [drawerStack, setDrawerStack] = useState<NonNullDrawer[]>([]);
  const [toast, setToast] = useState<string | null>(null);
  const [lastToast, setLastToast] = useState<string>('');
  const prevVolRef = useRef<number>(0.85);

  const openRootDrawer = useCallback((d: NonNullDrawer) => {
    setDrawerStack([d]);
  }, []);

  const pushDrawer = useCallback((d: NonNullDrawer) => {
    setDrawerStack((prev) => [...prev, d]);
  }, []);

  const popDrawer = useCallback(() => {
    setDrawerStack((prev) => prev.slice(0, -1));
  }, []);

  const closeAllDrawers = useCallback(() => {
    setDrawerStack([]);
  }, []);

  useEffect(() => {
    if (toast) setLastToast(toast);
  }, [toast]);

  // Online Music state
  const [zones, setZones] = useState<OnlineZoneTag[]>([]);
  const [activeZoneIdx, setActiveZoneIdx] = useState(0);
  const [charts, setCharts] = useState<OnlineChart[]>([]);
  const [onlinePlaylists, setOnlinePlaylists] = useState<OnlinePlaylist[]>([]);
  const [loadingOnline, setLoadingOnline] = useState(false);
  const [musicSearchQuery, setMusicSearchQuery] = useState('');
  const [musicSearchScope, setMusicSearchScope] = useState<'单曲' | '专辑' | '歌单'>('单曲');
  const [musicSearchTracks, setMusicSearchTracks] = useState<Track[]>([]);
  const [musicSearchAlbums, setMusicSearchAlbums] = useState<OnlineAlbum[]>([]);
  const [musicSearchPlaylists, setMusicSearchPlaylists] = useState<OnlinePlaylist[]>([]);
  const [searchingMusic, setSearchingMusic] = useState(false);

  // Radio & Podcast state
  const [radioCategory, setRadioCategory] = useState<RadioCategory>('DOMESTIC_FM');
  const [builtInRadios, setBuiltInRadios] = useState<RadioStation[]>(BUILT_IN_RADIOS);
  const [directoryRadios, setDirectoryRadios] = useState<RadioStation[]>([]);
  const [loadingRadios, setLoadingRadios] = useState(false);
  const [podcastSearchResults, setPodcastSearchResults] = useState<PodcastSearchResult[]>([]);
  const [searchingPodcasts, setSearchingPodcasts] = useState(false);

  // Local Music state
  const [localTracks, setLocalTracks] = useState<Track[]>([]);
  const [scanningLocal, setScanningLocal] = useState(false);

  // Plugin import & Cloud Sync status
  const [pluginStatus, setPluginStatus] = useState<string | null>(null);
  const [cloudAccount, setCloudAccount] = useState<CloudAccountInfo | null>(null);
  const [cloudSyncing, setCloudSyncing] = useState(false);
  const [syncChoicePrompt, setSyncChoicePrompt] = useState<{
    displayName: string;
    localStats: { favs: number; playlists: number; plugins: number; radios: number };
    cloudStats: { favs: number; playlists: number; plugins: number; radios: number };
  } | null>(null);
  const cloudAccountRef = useRef<CloudAccountInfo | null>(null);
  const cloudPushTimerRef = useRef<ReturnType<typeof setTimeout> | null>(null);
  cloudAccountRef.current = cloudAccount;

  // Playback state
  const [queue, setQueue] = useState<Track[]>([]);
  const [currentIndex, setCurrentIndex] = useState(-1);
  const [isPlaying, setIsPlaying] = useState(false);
  const [isBuffering, setIsBuffering] = useState(false);
  const [positionMs, setPositionMs] = useState(0);
  const [durationMs, setDurationMs] = useState(0);
  const [playMode, setPlayMode] = useState<PlayMode>('LOOP_ALL');
  const [volume, setVolume] = useState(0.85);
  const [lyrics, setLyrics] = useState<LyricLine[]>([]);
  const [accentColors, setAccentColors] = useState<[string, string]>(['#76A6E8', '#5270A2']);
  const [desktopLyricsEnabled, setDesktopLyricsEnabled] = useState(false);

  const queueRef = useRef<Track[]>([]);
  const indexRef = useRef(-1);
  const playModeRef = useRef<PlayMode>('LOOP_ALL');
  const resolveTokenRef = useRef(0);
  const posRef = useRef(0);
  // 10-minute in-memory playable URL cache + background next-track pre-fetch for 0ms instant skipping!
  const urlCacheRef = useRef<Map<string, { url: string; ts: number }>>(new Map());

  queueRef.current = queue;
  indexRef.current = currentIndex;
  playModeRef.current = playMode;
  posRef.current = positionMs;

  const currentTrack = currentIndex >= 0 && currentIndex < queue.length ? queue[currentIndex] : null;

  // Keep cover-extracted luminous accent colors synced even on cold-start restore or default curated covers!
  useEffect(() => {
    let alive = true;
    const uri = currentTrack?.artworkUri ?? null;
    if (!uri) {
      if (currentTrack) {
        const def = getDefaultCoverArt(currentTrack.id + currentTrack.title);
        setAccentColors([def.primary, def.secondary]);
      }
      return;
    }
    extractCoverColors(uri).then((pair) => {
      if (alive) setAccentColors(pair);
    });
    return () => {
      alive = false;
    };
  }, [currentTrack?.id, currentTrack?.title, currentTrack?.artworkUri]);
  const activeLyricIndex = useMemo(() => findActiveLyricIndex(lyrics, positionMs), [lyrics, positionMs]);
  const favoriteSet = useMemo(() => new Set(store.favoriteIds), [store.favoriteIds]);
  const favoriteRadioSet = useMemo(() => new Set(store.favoriteRadioIds), [store.favoriteRadioIds]);
  const enabledPlugins = useMemo(() => store.plugins.filter((p) => p.enabled), [store.plugins]);
  const activePlugin = useMemo(
    () =>
      enabledPlugins.find((p) => p.id === store.settings.activeOnlinePluginId) ??
      enabledPlugins[0] ??
      null,
    [enabledPlugins, store.settings.activeOnlinePluginId]
  );

  const showToast = useCallback((msg: string) => {
    setToast(msg);
  }, []);

  useEffect(() => {
    if (!toast) return;
    const t = setTimeout(() => setToast(null), 2600);
    return () => clearTimeout(t);
  }, [toast]);

  // Debounced silent cloud push when user edits favorites, playlists, plugins, or radios
  const scheduleSilentCloudPush = useCallback(() => {
    if (!cloudAccountRef.current) return;
    if (cloudPushTimerRef.current) clearTimeout(cloudPushTimerRef.current);
    cloudPushTimerRef.current = setTimeout(async () => {
      if (!cloudAccountRef.current) return;
      setCloudSyncing(true);
      const res = await window.mkApi.cloudSync(storeRef.current, 'push');
      if (res.account !== undefined) setCloudAccount(res.account);
      setCloudSyncing(false);
    }, 1800);
  }, []);

  // Automatic real-time cloud pull on window focus + lightweight 12s foreground polling (zero manual clicking!)
  useEffect(() => {
    if (!cloudAccount?.userId) return;
    let busy = false;
    const pullIfChanged = async () => {
      if (
        busy ||
        document.hidden ||
        !cloudAccountRef.current ||
        cloudAccountRef.current.lastSyncedAtMs === 0
      ) {
        return;
      }
      busy = true;
      try {
        const res = await window.mkApi.cloudSync(storeRef.current, 'pull');
        if (res.account !== undefined) setCloudAccount(res.account);
        if (res.ok && res.action === 'pulled' && res.store) {
          storeRef.current = res.store;
          setStore(res.store);
        }
      } finally {
        busy = false;
      }
    };
    const onFocus = () => { void pullIfChanged(); };
    const onVis = () => { if (!document.hidden) void pullIfChanged(); };
    window.addEventListener('focus', onFocus);
    document.addEventListener('visibilitychange', onVis);
    const timer = setInterval(() => { void pullIfChanged(); }, 12_000);
    return () => {
      window.removeEventListener('focus', onFocus);
      document.removeEventListener('visibilitychange', onVis);
      clearInterval(timer);
    };
  }, [cloudAccount?.userId]);

  // Persist helper (atomic + auto-backup + silent cloud sync for syncable data!)
  const updateStore = useCallback(
    (updater: (prev: PersistedStore) => PersistedStore) => {
      setStore((prev) => {
        const next = updater(prev);
        storeRef.current = next;
        window.mkApi.saveStore(next);
        const syncableChanged =
          prev.favoriteIds !== next.favoriteIds ||
          prev.favoriteRadioIds !== next.favoriteRadioIds ||
          prev.historyIds !== next.historyIds ||
          prev.playlists !== next.playlists ||
          prev.plugins !== next.plugins ||
          prev.customRadios !== next.customRadios ||
          prev.settings.activeOnlinePluginId !== next.settings.activeOnlinePluginId;
        if (syncableChanged) {
          scheduleSilentCloudPush();
        }
        return next;
      });
    },
    [scheduleSilentCloudPush]
  );

  // Theme application + reactive `isDarkTheme` state for theme-aware full-screen Now Playing
  const [isDarkTheme, setIsDarkTheme] = useState(false);
  useEffect(() => {
    const mode = store.settings.themeMode;
    const apply = () => {
      const prefersDark = window.matchMedia('(prefers-color-scheme: dark)').matches;
      const dark = mode === 'DARK' || (mode === 'SYSTEM' && prefersDark);
      setIsDarkTheme(dark);
      document.documentElement.setAttribute('data-theme', dark ? 'dark' : 'light');
    };
    apply();
    const mq = window.matchMedia('(prefers-color-scheme: dark)');
    mq.addEventListener('change', apply);
    return () => mq.removeEventListener('change', apply);
  }, [store.settings.themeMode]);

  // Initial load from disk & cold-start playback resume
  useEffect(() => {
    let alive = true;
    window.mkApi.loadStore().then((loaded) => {
      if (!alive) return;
      storeRef.current = loaded;
      setStore(loaded);
      setStoreReady(true);
      setDesktopLyricsEnabled(Boolean(loaded.settings.desktopLyricsEnabled));
      const vol = typeof loaded.settings.volume === 'number' ? loaded.settings.volume : 0.85;
      setVolume(vol);
      audioRef.current?.setVolume(vol);

      // Restore last playback queue & timestamp cleanly (paused until user clicks play!)
      if (loaded.lastPlayback.queue.length > 0 && loaded.lastPlayback.currentIndex >= 0) {
        const idx = Math.min(loaded.lastPlayback.currentIndex, loaded.lastPlayback.queue.length - 1);
        setQueue(loaded.lastPlayback.queue);
        setCurrentIndex(idx);
        setPlayMode(loaded.lastPlayback.playMode);
        setPositionMs(loaded.lastPlayback.positionMs);
        setDurationMs(loaded.lastPlayback.queue[idx]?.durationMs ?? 0);
      }

      // Scan local folders if configured
      const desktopFolders = loaded.settings.localFolderUris.filter((f) => f && !f.startsWith('content://'));
      if (desktopFolders.length > 0) {
        setScanningLocal(true);
        window.mkApi.scanLocalFolders(desktopFolders).then((tracks) => {
          if (alive) {
            setLocalTracks(tracks);
            setScanningLocal(false);
          }
        });
      }

      // Check cloud account & silently pull/sync latest cloud data on launch
      window.mkApi.getCloudAccount().then((acc) => {
        if (!alive || !acc) return;
        setCloudAccount(acc);
        setCloudSyncing(true);
        window.mkApi.cloudSync(loaded, 'auto').then((res) => {
          if (!alive) return;
          setCloudSyncing(false);
          if (res.account !== undefined) setCloudAccount(res.account);
          if (res.ok && res.store && (res.action === 'pulled' || res.action === 'merged')) {
            storeRef.current = res.store;
            setStore(res.store);
          }
        });
      });
    });

    const unsubMax = window.mkApi.onMaximized(setIsMaximized);
    const unsubPin = window.mkApi.onAlwaysOnTopChanged(setIsAlwaysOnTop);
    const unsubProg = window.mkApi.onPluginImportProgress((s) => setPluginStatus(s));
    const unsubLyrState = window.mkApi.onLyricsStateChanged((st) => {
      setDesktopLyricsEnabled(st.enabled);
    });

    return () => {
      alive = false;
      unsubMax();
      unsubPin();
      unsubProg();
      unsubLyrState();
    };
  }, []);

  // Load online catalog whenever active plugin changes
  useEffect(() => {
    if (!storeReady) return;
    const pid = activePlugin?.id ?? 'default_catalog';
    let cancelled = false;
    setLoadingOnline(true);
    Promise.all([
      window.mkApi.fetchTags(pid),
      window.mkApi.fetchHotCharts(pid),
      window.mkApi.fetchPlaylists('hot', pid)
    ]).then(([t, c, p]) => {
      if (cancelled) return;
      setZones(t);
      setActiveZoneIdx(0);
      setCharts(c);
      setOnlinePlaylists(p);
      setLoadingOnline(false);
    });
    return () => {
      cancelled = true;
    };
  }, [storeReady, activePlugin?.id]);

  // Refresh radios once when first switching to Radio tab
  const radioLoadedOnceRef = useRef(false);
  const refreshRadios = useCallback(async () => {
    setLoadingRadios(true);
    const allBase = [...storeRef.current.customRadios, ...BUILT_IN_RADIOS];
    const existingUrls = allBase.map((s) => s.streamUrl);
    const existingNames = allBase.map((s) => s.name);
    try {
      const [cnDir, enrichedBuiltIn, enrichedCustom] = await Promise.all([
        window.mkApi.fetchCnDirectory(existingUrls, existingNames),
        window.mkApi.enrichRadios(BUILT_IN_RADIOS),
        window.mkApi.enrichRadios(storeRef.current.customRadios)
      ]);
      setDirectoryRadios(cnDir);
      setBuiltInRadios(enrichedBuiltIn);
      if (enrichedCustom.length > 0) {
        updateStore((s) => ({ ...s, customRadios: enrichedCustom }));
      }
    } finally {
      setLoadingRadios(false);
    }
  }, [updateStore]);

  useEffect(() => {
    if (activeTab === 1 && !radioLoadedOnceRef.current) {
      radioLoadedOnceRef.current = true;
      refreshRadios();
    }
  }, [activeTab, refreshRadios]);

  // Resolve audio URL (local / direct stream / LX & MusicFree plugins with automatic failover!)
  const resolveTrackUrl = useCallback(async (track: Track): Promise<{ url: string | null; err: string | null }> => {
    if (track.sourceType === 'LOCAL' && track.localPath) {
      return { url: window.mkApi.localAudioUrl(track.localPath), err: null };
    }
    if (track.streamUri) {
      return { url: track.streamUri, err: null };
    }
    // Check 10-minute hot URL cache first (instant 0ms switch for prefetched / recently played tracks!)
    const cached = urlCacheRef.current.get(track.id);
    if (cached && Date.now() - cached.ts < 10 * 60 * 1000) {
      return { url: cached.url, err: null };
    }

    const enabled = storeRef.current.plugins.filter((p) => p.enabled);
    if (enabled.length === 0) {
      return { url: null, err: '尚未启用任何在线音源，请在「设置 → 音源」中导入' };
    }
    const key = track.pluginSourceKey?.toLowerCase();
    const supports = (p: InstalledPlugin) =>
      !key || p.supportedSources.length === 0 || p.supportedSources.some((s) => s.toLowerCase() === key);

    const primary =
      enabled.find((p) => p.id === storeRef.current.settings.activeOnlinePluginId && supports(p)) ??
      enabled.find((p) => p.id === track.pluginId && supports(p));

    const fallbacks = enabled.filter((p) => p.id !== primary?.id && supports(p)).slice(0, 3);

    let lastErr = '音源解析失败';
    // 1. Try primary active plugin first
    if (primary) {
      const res = await window.mkApi.resolvePlayableUrl(primary, track, false);
      if (res?.url) {
        urlCacheRef.current.set(track.id, { url: res.url, ts: Date.now() });
        return { url: res.url, err: null };
      }
      if (res?.errorDetail) lastErr = res.errorDetail;
    }

    // 2. If primary failed, race fallback plugins IN PARALLEL (first valid URL wins immediately!)
    if (fallbacks.length > 0) {
      try {
        const winnerUrl = await Promise.any(
          fallbacks.map(async (plugin) => {
            const res = await window.mkApi.resolvePlayableUrl(plugin, track, false);
            if (res?.url) return res.url;
            throw new Error(res?.errorDetail || 'failed');
          })
        );
        urlCacheRef.current.set(track.id, { url: winnerUrl, ts: Date.now() });
        return { url: winnerUrl, err: null };
      } catch {
        // all parallel fallbacks failed
      }
    }
    return { url: null, err: lastErr };
  }, []);

  const persistSessionNow = useCallback(
    (q: Track[], idx: number, posMs: number, mode: PlayMode) => {
      updateStore((prev) => ({
        ...prev,
        lastPlayback: {
          queue: q.slice(0, 1000),
          currentIndex: idx,
          positionMs: posMs,
          playMode: mode
        }
      }));
    },
    [updateStore]
  );

  // Core play-at-index engine
  const playAtIndex = useCallback(
    async (list: Track[], idx: number, startPosMs = 0) => {
      if (idx < 0 || idx >= list.length) return;
      const track = list[idx];
      const token = ++resolveTokenRef.current;

      // Immediately pause previous track so skipping feels 100% responsive on frame 1!
      audioRef.current?.pause();

      setQueue(list);
      setCurrentIndex(idx);
      setPositionMs(startPosMs);
      setDurationMs(track.durationMs || 0);
      setIsBuffering(true);
      setLyrics([]);
      persistSessionNow(list, idx, startPosMs, playModeRef.current);

      // Record non-live track into cloud-synced Play History (most recent first, max 200)
      if (track.sourceType !== 'RADIO_LIVE') {
        updateStore((prev) => {
          const nextHistory = [track.id, ...prev.historyIds.filter((id) => id !== track.id)].slice(0, 200);
          const hasCached = prev.cachedTracks.some((t) => t.id === track.id);
          const cachedTracks = hasCached
            ? prev.cachedTracks.map((t) => (t.id === track.id ? track : t))
            : [track, ...prev.cachedTracks];
          return { ...prev, historyIds: nextHistory, cachedTracks };
        });
      }

      // Also keep hdCover synced inside cachedTracks so Play History / Favorites always have art!
      if (track.artworkUri) {
        extractCoverColors(track.artworkUri).then((pair) => {
          if (resolveTokenRef.current === token) setAccentColors(pair);
        });
      } else {
        window.mkApi.fetchTrackCover(track).then((hdCover) => {
          if (!hdCover || resolveTokenRef.current !== token) return;
          setQueue((prev) =>
            prev.map((item) => (item.id === track.id ? { ...item, artworkUri: hdCover } : item))
          );
          updateStore((prev) => ({
            ...prev,
            cachedTracks: prev.cachedTracks.map((item) =>
              item.id === track.id ? { ...item, artworkUri: hdCover } : item
            )
          }));
          extractCoverColors(hdCover).then((pair) => {
            if (resolveTokenRef.current === token) setAccentColors(pair);
          });
        });
      }

      // Fetch synced lyrics in parallel
      if (track.sourceType === 'LOCAL') {
        window.mkApi.loadLocalLyrics(track.localPath).then((l) => {
          if (resolveTokenRef.current === token) setLyrics(l);
        });
      } else if (
        track.sourceType === 'PODCAST_RSS' &&
        track.streamUri &&
        track.streamUri.includes('/ai-daily-podcast/episodes/') &&
        /\.mp3$/i.test(track.streamUri)
      ) {
        const lrcUrl = track.streamUri.replace(/\.mp3$/i, '.lrc');
        fetch(lrcUrl)
          .then((r) => (r.ok ? r.text() : ''))
          .then((txt) => {
            if (txt && resolveTokenRef.current === token) {
              setLyrics(parseLrcText(txt));
            }
          })
          .catch(() => {});
      } else if (track.sourceType !== 'RADIO_LIVE' && track.sourceType !== 'PODCAST_RSS') {
        window.mkApi.fetchOnlineLyrics(track).then((l) => {
          if (resolveTokenRef.current === token) setLyrics(l);
        });
      }

      const { url, err } = await resolveTrackUrl(track);
      if (resolveTokenRef.current !== token) return;
      if (!url) {
        setIsBuffering(false);
        setIsPlaying(false);
        showToast(err || '无法解析当前歌曲');
        return;
      }

      audioRef.current?.loadAndPlay(url, startPosMs, true);

      // Silently pre-resolve the NEXT track's playable URL in background so Next is 0ms instant!
      if (list.length > 1 && track.sourceType !== 'RADIO_LIVE') {
        const nextTrack = list[(idx + 1) % list.length];
        if (
          nextTrack &&
          nextTrack.id !== track.id &&
          nextTrack.sourceType !== 'LOCAL' &&
          nextTrack.sourceType !== 'RADIO_LIVE' &&
          !nextTrack.streamUri
        ) {
          const cachedNext = urlCacheRef.current.get(nextTrack.id);
          if (!cachedNext || Date.now() - cachedNext.ts > 8 * 60 * 1000) {
            setTimeout(() => {
              if (resolveTokenRef.current === token) {
                resolveTrackUrl(nextTrack).catch(() => {});
              }
            }, 600);
          }
        }
      }
    },
    [persistSessionNow, resolveTrackUrl, showToast, updateStore]
  );

  const skipNext = useCallback(
    (auto = false) => {
      const list = queueRef.current;
      const idx = indexRef.current;
      if (list.length === 0) return;
      if (auto && playModeRef.current === 'LOOP_ONE') {
        playAtIndex(list, idx, 0);
        return;
      }
      if (playModeRef.current === 'SHUFFLE' && list.length > 1) {
        let next = Math.floor(Math.random() * list.length);
        if (next === idx) next = (idx + 1) % list.length;
        playAtIndex(list, next, 0);
        return;
      }
      playAtIndex(list, (idx + 1) % list.length, 0);
    },
    [playAtIndex]
  );

  const skipPrev = useCallback(() => {
    const list = queueRef.current;
    const idx = indexRef.current;
    if (list.length === 0) return;
    const prev = (idx - 1 + list.length) % list.length;
    playAtIndex(list, prev, 0);
  }, [playAtIndex]);

  const togglePlayPause = useCallback(() => {
    const driver = audioRef.current;
    if (!driver) return;
    if (!currentTrack || queueRef.current.length === 0 || indexRef.current < 0) return;
    if (!driver.audio.src) {
      playAtIndex(queueRef.current, indexRef.current, posRef.current);
      return;
    }
    if (driver.audio.paused) {
      driver.play().catch(() => {});
    } else {
      driver.pause();
    }
  }, [currentTrack, playAtIndex]);

  // Attach HTML5 audio element event listeners
  useEffect(() => {
    const audio = audioRef.current?.audio;
    if (!audio) return;

    const onPlay = () => {
      setIsPlaying(true);
      setIsBuffering(false);
    };
    const onPause = () => setIsPlaying(false);
    const onWaiting = () => {
      if (queueRef.current.length === 0 || indexRef.current < 0) {
        setIsBuffering(false);
        return;
      }
      setIsBuffering(true);
    };
    const onCanPlay = () => setIsBuffering(false);
    const onTime = () => {
      setPositionMs(Math.round(audio.currentTime * 1000));
      if (Number.isFinite(audio.duration) && audio.duration > 0) {
        setDurationMs(Math.round(audio.duration * 1000));
      }
    };
    const onEnded = () => {
      const cur = queueRef.current[indexRef.current];
      if (!cur?.isLiveStream) skipNext(true);
    };
    const onError = () => {
      setIsBuffering(false);
      setIsPlaying(false);
      const cur = queueRef.current[indexRef.current];
      if (cur && !cur.isLiveStream && queueRef.current.length > 1) {
        showToast(`播放失败，尝试切换下一首：${cur.title}`);
        setTimeout(() => skipNext(true), 700);
      } else if (cur) {
        showToast(`音频流暂不可用：${cur.title}`);
      }
    };

    audio.addEventListener('playing', onPlay);
    audio.addEventListener('play', onPlay);
    audio.addEventListener('pause', onPause);
    audio.addEventListener('waiting', onWaiting);
    audio.addEventListener('canplay', onCanPlay);
    audio.addEventListener('timeupdate', onTime);
    audio.addEventListener('ended', onEnded);
    audio.addEventListener('error', onError);
    return () => {
      audio.removeEventListener('playing', onPlay);
      audio.removeEventListener('play', onPlay);
      audio.removeEventListener('pause', onPause);
      audio.removeEventListener('waiting', onWaiting);
      audio.removeEventListener('canplay', onCanPlay);
      audio.removeEventListener('timeupdate', onTime);
      audio.removeEventListener('ended', onEnded);
      audio.removeEventListener('error', onError);
    };
  }, [showToast, skipNext]);

  // Periodic playback position save every 30s while playing
  useEffect(() => {
    if (!isPlaying || queue.length === 0) return;
    const t = setInterval(() => {
      persistSessionNow(queueRef.current, indexRef.current, posRef.current, playModeRef.current);
    }, 30000);
    return () => clearInterval(t);
  }, [isPlaying, queue.length, persistSessionNow]);

  // Real-time Desktop Floating Lyrics Sync!
  useEffect(() => {
    const curLine =
      activeLyricIndex >= 0
        ? lyrics[activeLyricIndex]?.text || ''
        : currentTrack?.isLiveStream
          ? `${currentTrack.title} · 直播中`
          : currentTrack?.title || 'MK音乐';
    const nextLine =
      activeLyricIndex >= 0 && activeLyricIndex + 1 < lyrics.length
        ? lyrics[activeLyricIndex + 1].text
        : currentTrack?.artist || '';

    window.mkApi.syncDesktopLyrics({
      trackTitle: currentTrack?.title || 'MK音乐',
      trackArtist: currentTrack?.artist || '',
      currentLine: curLine,
      nextLine,
      isPlaying,
      accentColor: accentColors[0],
      locked: Boolean(store.settings.desktopLyricsLocked),
      fontSize: store.settings.desktopLyricsFontSize ?? 28
    });
  }, [
    activeLyricIndex,
    lyrics,
    currentTrack?.title,
    currentTrack?.artist,
    currentTrack?.isLiveStream,
    isPlaying,
    accentColors,
    store.settings.desktopLyricsLocked,
    store.settings.desktopLyricsFontSize
  ]);

  // Tray & Floating Lyrics commands
  useEffect(() => {
    return window.mkApi.onTrayCommand((cmd) => {
      if (cmd === 'toggle-play') togglePlayPause();
      else if (cmd === 'prev') skipPrev();
      else if (cmd === 'next') skipNext(false);
    });
  }, [togglePlayPause, skipPrev, skipNext]);

  // Global keyboard shortcuts inside the app window (Space, Ctrl+K, Esc)
  useEffect(() => {
    const onKeyDown = (e: KeyboardEvent) => {
      const tag = (e.target as HTMLElement | null)?.tagName;
      const inInput = tag === 'INPUT' || tag === 'TEXTAREA';
      if ((e.ctrlKey || e.metaKey) && e.key.toLowerCase() === 'k') {
        e.preventDefault();
        openRootDrawer(activeTab === 1 ? { type: 'radio-search', initialTab: 'search' } : { type: 'music-search' });
        return;
      }
      if (e.key === 'Escape') {
        if (drawerStack.length > 0) popDrawer();
        else if (nowPlayingOpen) setNowPlayingOpen(false);
        return;
      }
      if (!inInput && e.code === 'Space') {
        e.preventDefault();
        togglePlayPause();
      }
    };
    window.addEventListener('keydown', onKeyDown);
    return () => window.removeEventListener('keydown', onKeyDown);
  }, [activeTab, drawerStack.length, nowPlayingOpen, openRootDrawer, popDrawer, togglePlayPause]);

  // Queue operations matching the user's exact playlist logic!
  const addToQueueAndPlay = useCallback(
    (track: Track) => {
      const existingIdx = queueRef.current.findIndex((t) => t.id === track.id);
      if (existingIdx >= 0) {
        playAtIndex(queueRef.current, existingIdx, 0);
      } else {
        const nextList = [...queueRef.current, track];
        playAtIndex(nextList, nextList.length - 1, 0);
      }
    },
    [playAtIndex]
  );

  const enqueueWithoutPlaying = useCallback(
    (track: Track) => {
      if (queueRef.current.some((t) => t.id === track.id)) {
        showToast('已在当前播放列表中');
        return;
      }
      const nextList = [...queueRef.current, track];
      setQueue(nextList);
      persistSessionNow(nextList, indexRef.current, posRef.current, playModeRef.current);
      showToast(`已加入播放列表：${track.title}`);
    },
    [persistSessionNow, showToast]
  );

  const replaceQueueAndPlay = useCallback(
    (tracks: Track[]) => {
      if (tracks.length === 0) return;
      playAtIndex(tracks, 0, 0);
    },
    [playAtIndex]
  );

  const removeTrackFromQueue = useCallback(
    (trackId: string) => {
      const list = queueRef.current;
      const removeIdx = list.findIndex((t) => t.id === trackId);
      if (removeIdx < 0) return;
      const nextList = list.filter((_, i) => i !== removeIdx);
      const curIdx = indexRef.current;

      if (nextList.length === 0) {
        audioRef.current?.stop();
        setQueue([]);
        setCurrentIndex(-1);
        setIsPlaying(false);
        setIsBuffering(false);
        setPositionMs(0);
        setDurationMs(0);
        setLyrics([]);
        persistSessionNow([], -1, 0, playModeRef.current);
        showToast('已从播放队列移除');
        return;
      }

      if (removeIdx < curIdx) {
        const nextIdx = curIdx - 1;
        setQueue(nextList);
        setCurrentIndex(nextIdx);
        persistSessionNow(nextList, nextIdx, posRef.current, playModeRef.current);
      } else if (removeIdx === curIdx) {
        const nextIdx = Math.min(removeIdx, nextList.length - 1);
        const wasPlaying = isPlaying;
        if (wasPlaying) {
          playAtIndex(nextList, nextIdx, 0);
        } else {
          audioRef.current?.stop();
          setQueue(nextList);
          setCurrentIndex(nextIdx);
          setPositionMs(0);
          setDurationMs(nextList[nextIdx]?.durationMs ?? 0);
          setLyrics([]);
          persistSessionNow(nextList, nextIdx, 0, playModeRef.current);
        }
      } else {
        setQueue(nextList);
        persistSessionNow(nextList, curIdx, posRef.current, playModeRef.current);
      }
      showToast('已从播放队列移除');
    },
    [isPlaying, persistSessionNow, playAtIndex, showToast]
  );

  const removeTrackFromUserPlaylist = useCallback(
    (playlistId: string, trackId: string) => {
      const pl = storeRef.current.playlists.find((p) => p.id === playlistId);
      updateStore((prev) => ({
        ...prev,
        playlists: prev.playlists.map((p) =>
          p.id === playlistId ? { ...p, trackIds: p.trackIds.filter((id) => id !== trackId) } : p
        )
      }));
      showToast(pl ? `已从「${pl.name}」移出` : '已从歌单移出');
    },
    [showToast, updateStore]
  );

  const removeTrackFromHistory = useCallback(
    (trackId: string) => {
      updateStore((prev) => ({
        ...prev,
        historyIds: prev.historyIds.filter((id) => id !== trackId)
      }));
      showToast('已删除该条播放记录');
    },
    [showToast, updateStore]
  );

  // Favorites & User Playlists
  const toggleFavoriteTrack = useCallback(
    (track: Track) => {
      const added = !storeRef.current.favoriteIds.includes(track.id);
      updateStore((prev) => {
        const favoriteIds = added
          ? [track.id, ...prev.favoriteIds]
          : prev.favoriteIds.filter((id) => id !== track.id);
        const hasCached = prev.cachedTracks.some((t) => t.id === track.id);
        const cachedTracks = hasCached ? prev.cachedTracks : [track, ...prev.cachedTracks];
        return { ...prev, favoriteIds, cachedTracks };
      });
      showToast(added ? '已加入红心收藏' : '已取消红心收藏');
    },
    [showToast, updateStore]
  );

  const toggleFavoriteRadio = useCallback(
    (stationId: string) => {
      const added = !storeRef.current.favoriteRadioIds.includes(stationId);
      updateStore((prev) => ({
        ...prev,
        favoriteRadioIds: added
          ? [stationId, ...prev.favoriteRadioIds]
          : prev.favoriteRadioIds.filter((id) => id !== stationId)
      }));
      showToast(added ? '已加入电台收藏' : '已取消电台收藏');
    },
    [showToast, updateStore]
  );

  const getTracksByIds = useCallback(
    (ids: string[]): Track[] => {
      const map = new Map<string, Track>();
      for (const t of localTracks) map.set(t.id, t);
      for (const t of store.cachedTracks) map.set(t.id, t);
      for (const t of queue) map.set(t.id, t);
      return ids.map((id) => map.get(id)).filter(Boolean) as Track[];
    },
    [localTracks, store.cachedTracks, queue]
  );

  // Play a Radio Station (live FM immediately plays; RSS podcast opens episodes drawer!)
  const playRadioStation = useCallback(
    async (st: RadioStation, pushOnStack = false) => {
      if (st.isRssPodcast) {
        const entry: Exclude<ActiveDrawer, null> = {
          type: 'podcast-episodes',
          station: st,
          episodes: [],
          loading: true
        };
        if (pushOnStack) pushDrawer(entry);
        else openRootDrawer(entry);
        const eps = await window.mkApi.fetchPodcastEpisodes(st);
        setDrawerStack((stack) =>
          stack.map((cur) =>
            cur.type === 'podcast-episodes' && cur.station.id === st.id
              ? { ...cur, episodes: eps, loading: false }
              : cur
          )
        );
        return;
      }
      const liveTrack: Track = {
        id: st.id,
        title: st.name,
        artist: st.subtitle,
        album: st.regionLabel,
        durationMs: 0,
        artworkUri: st.coverUrl,
        streamUri: st.streamUrl,
        localPath: null,
        sourceType: 'RADIO_LIVE',
        pluginId: null,
        pluginSourceKey: null,
        rawExtraJson: null,
        mimeType: null,
        qualityLabel: '实时直播',
        isLiveStream: true
      };
      replaceQueueAndPlay([liveTrack]);
    },
    [openRootDrawer, pushDrawer, replaceQueueAndPlay]
  );

  const playPodcastEpisode = useCallback(
    (ep: RadioEpisode, allEpisodes: RadioEpisode[]) => {
      const tracks: Track[] = allEpisodes.map((e) => ({
        id: e.id,
        title: e.title,
        artist: e.stationName,
        album: e.pubDate,
        durationMs: e.durationMs,
        artworkUri: e.coverUrl,
        streamUri: e.audioUrl,
        localPath: null,
        sourceType: 'PODCAST_RSS',
        pluginId: null,
        pluginSourceKey: null,
        rawExtraJson: null,
        mimeType: null,
        qualityLabel: 'RSS 播客',
        isLiveStream: false
      }));
      const idx = Math.max(0, tracks.findIndex((t) => t.id === ep.id));
      playAtIndex(tracks, idx, 0);
    },
    [playAtIndex]
  );

  const allStationsMerged = useMemo(() => {
    const seen = new Set<string>();
    return [...store.customRadios, ...builtInRadios, ...directoryRadios].filter((s) => {
      if (seen.has(s.id)) return false;
      seen.add(s.id);
      return true;
    });
  }, [store.customRadios, builtInRadios, directoryRadios]);

  const progressRatio = durationMs > 0 ? Math.min(1, positionMs / durationMs) : 0;
  const isCurrentFav = Boolean(currentTrack && favoriteSet.has(currentTrack.id));

  return (
    <div style={{ width: '100vw', height: '100vh', position: 'relative', overflow: 'hidden' }}>
      {/* Dynamic Cover-Extracted Ambient Aura Canvas */}
      <div
        style={{
          position: 'fixed',
          inset: 0,
          pointerEvents: 'none',
          zIndex: 0,
          background: `radial-gradient(circle at 18% 14%, ${accentColors[0]}26 0%, transparent 48%), radial-gradient(circle at 84% 82%, ${accentColors[1]}22 0%, transparent 52%)`,
          transition: 'background 700ms ease'
        }}
      />

      {/* ==================== TOP FRAMELESS FLOATING TITLE BAR ==================== */}
      <header
        className="drag-region"
        style={{
          position: 'relative',
          zIndex: 20,
          height: 68,
          padding: '10px 18px 4px 30px',
          display: 'grid',
          gridTemplateColumns: '1fr auto 1fr',
          alignItems: 'center'
        }}
      >
        {/* Left: Upgraded Iconic Emblem + Designed `MK音乐` Brand Wordmark */}
        <div style={{ display: 'flex', alignItems: 'center' }}>
          <MkBrandLockup />
        </div>

        {/* Center: Sliding Frosted `音乐 | 电台 | 曲库` Segmented Pill + Prominent Detached Search Button */}
        <div className="no-drag" style={{ display: 'inline-flex', alignItems: 'center', gap: 10 }}>
          <nav
            className="frosted"
            style={{
              position: 'relative',
              display: 'inline-flex',
              padding: 4,
              borderRadius: 999,
              background: 'var(--seg-track)'
            }}
          >
            {/* Silky gliding active capsule indicator */}
            <div
              style={{
                position: 'absolute',
                top: 4,
                left: 4,
                width: 78,
                height: 'calc(100% - 8px)',
                borderRadius: 999,
                background: 'var(--seg-active)',
                boxShadow: '0 2px 10px rgba(14, 18, 28, 0.08)',
                transform: `translate3d(${activeTab * 78}px, 0, 0)`,
                transition: 'transform 420ms cubic-bezier(0.34, 1.38, 0.64, 1)',
                pointerEvents: 'none'
              }}
            />
            {(['音乐', '电台', '曲库'] as const).map((label, idx) => {
              const active = activeTab === idx;
              return (
                <button
                  key={label}
                  onClick={() => setActiveTab(idx as SpaceTab)}
                  style={{
                    position: 'relative',
                    zIndex: 1,
                    border: 'none',
                    borderRadius: 999,
                    width: 78,
                    padding: '6px 0',
                    fontSize: 14,
                    fontWeight: active ? 500 : 400,
                    cursor: 'pointer',
                    background: 'transparent',
                    color: active ? 'var(--text-primary)' : 'var(--text-muted)',
                    transition: 'color 240ms ease'
                  }}
                >
                  {label}
                </button>
              );
            })}
          </nav>

          {/* Detached Prominent Frosted Search Circle right next to `曲库` */}
          <button
            className="icon-btn btn-search frosted"
            title={activeTab === 1 ? '搜电台与播客 (Ctrl+K)' : '搜索音乐 (Ctrl+K)'}
            onClick={() =>
              openRootDrawer(activeTab === 1 ? { type: 'radio-search', initialTab: 'search' } : { type: 'music-search' })
            }
            style={{
              width: 40,
              height: 40,
              background: 'var(--seg-active)',
              color: 'var(--text-primary)',
              boxShadow: '0 4px 14px rgba(14, 18, 28, 0.08)'
            }}
          >
            <Search size={19} strokeWidth={2.1} />
          </button>
        </div>

        {/* Right: Settings Icon + Clean Window Controls (`justifySelf: end` keeps the whole right blank space draggable!) */}
        <div
          className="no-drag"
          style={{
            display: 'inline-flex',
            alignItems: 'center',
            gap: 4,
            alignSelf: 'start',
            justifySelf: 'end',
            marginTop: 2
          }}
        >
          <button
            className="icon-btn btn-pin"
            title={isAlwaysOnTop ? '取消窗口置顶' : '窗口置顶'}
            onClick={() => void window.mkApi.toggleAlwaysOnTop()}
            style={{
              width: 34,
              height: 34,
              color: isAlwaysOnTop ? 'var(--text-primary)' : 'var(--text-muted)'
            }}
          >
            <Pin
              size={16}
              fill={isAlwaysOnTop ? 'currentColor' : 'none'}
              style={{
                transform: isAlwaysOnTop ? 'rotate(0deg) scale(1.06)' : 'rotate(36deg) scale(1)',
                transition: 'transform 280ms cubic-bezier(0.34, 1.48, 0.64, 1), fill 180ms ease'
              }}
            />
          </button>

          <button
            className="icon-btn btn-spin"
            title="设置、音源与备份"
            onClick={() => openRootDrawer({ type: 'settings', initialSection: 'general' })}
            style={{ width: 34, height: 34 }}
          >
            <Settings size={17} />
          </button>

          <span style={{ width: 1, height: 14, background: 'var(--hairline)', margin: '0 4px' }} />

          <button
            className="icon-btn"
            title="最小化"
            onClick={() => window.mkApi.minimize()}
            style={{ width: 32, height: 32, color: 'var(--text-muted)' }}
          >
            <Minus size={15} />
          </button>
          <button
            className="icon-btn"
            title={isMaximized ? '还原' : '最大化'}
            onClick={() => window.mkApi.toggleMaximize()}
            style={{ width: 32, height: 32, color: 'var(--text-muted)' }}
          >
            {isMaximized ? <Minimize2 size={13} /> : <Square size={12.5} />}
          </button>
          <button
            className="icon-btn"
            title={store.settings.closeToTray !== false ? '最小化到系统托盘' : '退出'}
            onClick={() => window.mkApi.closeWindow()}
            style={{ width: 32, height: 32, color: 'var(--text-muted)' }}
          >
            <X size={16} />
          </button>
        </div>
      </header>

      {/* ==================== MAIN VIEWPORT (Pinned Zone Header + Independent Scrollable Body) ==================== */}
      <main
        style={{
          position: 'relative',
          zIndex: 10,
          height: 'calc(100vh - 68px - 78px)',
          overflow: 'hidden',
          display: 'flex',
          flexDirection: 'column'
        }}
      >
        <div
          style={{
            flex: 1,
            minHeight: 0,
            width: '300%',
            display: 'flex',
            transform: `translate3d(-${(activeTab * 100) / 3}%, 0, 0)`,
            transition: 'transform 460ms cubic-bezier(0.24, 1.12, 0.36, 1)',
            willChange: 'transform'
          }}
        >
          <div style={{ width: '33.333333%', height: '100%', display: 'flex', flexDirection: 'column', minWidth: 0 }}>
            <MusicSpace
              activePlugin={activePlugin}
              enabledPlugins={enabledPlugins}
              zones={zones}
              activeZoneIndex={activeZoneIdx}
              charts={charts}
              playlists={onlinePlaylists}
              isLoading={loadingOnline}
              onSelectPlugin={(pid) => {
                urlCacheRef.current.clear();
                updateStore((s) => ({ ...s, settings: { ...s.settings, activeOnlinePluginId: pid } }));
              }}
              onSelectZone={async (idx) => {
                setActiveZoneIdx(idx);
                const tag = zones[idx];
                if (!tag) return;
                setLoadingOnline(true);
                const pls = await window.mkApi.fetchPlaylists(tag.id, activePlugin?.id ?? 'default_catalog');
                setOnlinePlaylists(pls);
                setLoadingOnline(false);
              }}
              onOpenChart={(chart) =>
                openRootDrawer({ type: 'track-list', title: chart.title, tracks: chart.previewTracks })
              }
              onOpenPlaylist={async (pl) => {
                openRootDrawer({ type: 'track-list', title: pl.title, tracks: [], loading: true });
                const list = await window.mkApi.fetchPlaylistTracks(
                  pl.id,
                  activePlugin?.id ?? pl.pluginId,
                  pl.sourceKey
                );
                setDrawerStack((stack) =>
                  stack.map((cur) =>
                    cur.type === 'track-list' && cur.title === pl.title
                      ? { ...cur, tracks: list, loading: false }
                      : cur
                  )
                );
              }}
              onReplaceQueue={replaceQueueAndPlay}
              onOpenPluginManager={() => openRootDrawer({ type: 'settings', initialSection: 'plugins' })}
            />
          </div>

          <div style={{ width: '33.333333%', height: '100%', display: 'flex', flexDirection: 'column', minWidth: 0 }}>
            <RadioSpace
              selectedCategory={radioCategory}
              builtInRadios={builtInRadios}
              customRadios={store.customRadios}
              directoryRadios={directoryRadios}
              favoriteRadioIds={favoriteRadioSet}
              currentPlayingId={currentTrack?.id ?? null}
              isLoading={loadingRadios}
              onSelectCategory={setRadioCategory}
              onRefresh={refreshRadios}
              onPlayStation={playRadioStation}
              onToggleFavorite={toggleFavoriteRadio}
              onOpenAddCustom={() => openRootDrawer({ type: 'radio-search', initialTab: 'manual' })}
            />
          </div>

          <div style={{ width: '33.333333%', height: '100%', display: 'flex', flexDirection: 'column', minWidth: 0 }}>
            <LibrarySpace
              favoriteCount={store.favoriteIds.length}
              historyCount={store.historyIds.length}
              playlists={store.playlists}
              localFolders={store.settings.localFolderUris.filter((f) => !f.startsWith('content://'))}
              localTracks={localTracks}
              isScanning={scanningLocal}
              currentPlayingId={currentTrack?.id ?? null}
              favoriteIds={favoriteSet}
              onOpenFavorites={() =>
                openRootDrawer({
                  type: 'track-list',
                  title: `红心收藏 · ${store.favoriteIds.length}`,
                  tracks: getTracksByIds(store.favoriteIds),
                  listKind: 'favorites'
                })
              }
              onOpenHistory={() =>
                openRootDrawer({
                  type: 'track-list',
                  title: `播放历史 · ${store.historyIds.length}`,
                  tracks: getTracksByIds(store.historyIds),
                  listKind: 'history'
                })
              }
              onOpenUserPlaylist={(pl) =>
                openRootDrawer({
                  type: 'track-list',
                  title: `${pl.name} · ${pl.trackIds.length}`,
                  tracks: getTracksByIds(pl.trackIds),
                  listKind: 'user-playlist',
                  playlistId: pl.id
                })
              }
              onCreatePlaylist={(name) => {
                const pl: UserPlaylist = {
                  id: `pl_${Date.now().toString(36)}`,
                  name,
                  trackIds: [],
                  createdAtMs: Date.now()
                };
                updateStore((s) => ({ ...s, playlists: [pl, ...s.playlists] }));
                showToast(`已创建歌单：${name}`);
              }}
              onDeletePlaylist={(id) => {
                updateStore((s) => ({ ...s, playlists: s.playlists.filter((p) => p.id !== id) }));
                showToast('已删除歌单');
              }}
              onPickLocalFolder={async () => {
                const dir = await window.mkApi.pickLocalFolder();
                if (!dir) return;
                if (store.settings.localFolderUris.includes(dir)) return;
                const nextFolders = [...store.settings.localFolderUris, dir];
                updateStore((s) => ({
                  ...s,
                  settings: { ...s.settings, localFolderUris: nextFolders }
                }));
                setScanningLocal(true);
                const scanned = await window.mkApi.scanLocalFolders(
                  nextFolders.filter((f) => !f.startsWith('content://'))
                );
                setLocalTracks(scanned);
                setScanningLocal(false);
                showToast(`已扫描 ${scanned.length} 首本地歌曲`);
              }}
              onRemoveLocalFolder={async (folder) => {
                const nextFolders = store.settings.localFolderUris.filter((f) => f !== folder);
                updateStore((s) => ({
                  ...s,
                  settings: { ...s.settings, localFolderUris: nextFolders }
                }));
                const scanned = await window.mkApi.scanLocalFolders(
                  nextFolders.filter((f) => !f.startsWith('content://'))
                );
                setLocalTracks(scanned);
              }}
              onRescanLocal={async () => {
                setScanningLocal(true);
                const scanned = await window.mkApi.scanLocalFolders(
                  store.settings.localFolderUris.filter((f) => !f.startsWith('content://'))
                );
                setLocalTracks(scanned);
                setScanningLocal(false);
                showToast(`扫描完成：共 ${scanned.length} 首`);
              }}
              onReplaceLocalQueue={replaceQueueAndPlay}
              onPlayTrack={addToQueueAndPlay}
              onToggleFavorite={toggleFavoriteTrack}
              onEnqueueTrack={enqueueWithoutPlaying}
              onAddTrackToPlaylist={(t) => openRootDrawer({ type: 'add-to-playlist', track: t })}
            />
          </div>
        </div>
      </main>

      {/* ==================== SEAMLESS EDGE-TO-EDGE DESKTOP PLAYER BAR ==================== */}
      <footer
        className="frosted-dock"
        style={{
          position: 'fixed',
          left: 0,
          right: 0,
          bottom: 0,
          height: 78,
          zIndex: 30,
          display: 'flex',
          flexDirection: 'column',
          justifyContent: 'center'
        }}
      >
        {/* Prominent Full-Width Luminous Cover-Adaptive Progress Bar along the top seam (symmetrical GPU swell, zero bleed!) */}
        <div style={{ position: 'absolute', left: 0, right: 0, top: -9, zIndex: 2 }}>
          <LuminousProgressBar
            progress={progressRatio}
            accentHex={accentColors[0]}
            height={5}
            isDark={isDarkTheme}
            dockFlush={true}
            isPlaying={isPlaying}
            isLive={Boolean(currentTrack?.isLiveStream)}
            onSeekRatio={(r) => {
              if (durationMs > 0) audioRef.current?.seekTo(r * durationMs);
            }}
          />
        </div>

        <div
          style={{
            display: 'grid',
            gridTemplateColumns: '1fr auto 1fr',
            alignItems: 'center',
            gap: 24,
            padding: '0 40px',
            maxWidth: 1440,
            width: '100%',
            margin: '0 auto'
          }}
        >
          {/* Left: Larger 50px Cover + Track Info + Heart + Add-to-Playlist */}
          <div style={{ display: 'flex', alignItems: 'center', gap: 14, minWidth: 0 }}>
            <div
              onClick={() => {
                if (currentTrack) setNowPlayingOpen(true);
              }}
              style={{
                display: 'flex',
                alignItems: 'center',
                gap: 13,
                minWidth: 0,
                cursor: currentTrack ? 'pointer' : 'default'
              }}
              title={currentTrack ? '展开沉浸播放页与歌词' : undefined}
            >
              <div style={{ position: 'relative', flexShrink: 0 }}>
                <CoverArt
                  src={currentTrack?.artworkUri}
                  seed={(currentTrack?.id ?? 'mk') + (currentTrack?.title ?? '')}
                  size={50}
                  radius={11}
                  minimal={!currentTrack}
                  kind={
                    currentTrack?.sourceType === 'RADIO_LIVE'
                      ? 'radio'
                      : currentTrack?.sourceType === 'PODCAST_RSS'
                        ? 'podcast'
                        : 'music'
                  }
                />
                {currentTrack && (
                  <span
                    style={{
                      position: 'absolute',
                      right: 4,
                      top: 4,
                      opacity: 0.78,
                      pointerEvents: 'none'
                    }}
                  >
                    <Maximize2 size={10} color="#fff" />
                  </span>
                )}
              </div>
              <div style={{ minWidth: 0 }}>
                <div className="line-clamp-1" style={{ fontSize: 14.5, fontWeight: 500, lineHeight: 1.4 }}>
                  {currentTrack?.title || 'MK音乐'}
                </div>
                <div className="line-clamp-1" style={{ fontSize: 12, fontWeight: 400, color: 'var(--text-muted)', marginTop: 2 }}>
                  {currentTrack ? currentTrack.artist : '点选歌曲开始聆听'}
                </div>
              </div>
            </div>

            {currentTrack && currentTrack.sourceType !== 'RADIO_LIVE' && (
              <div style={{ display: 'flex', alignItems: 'center', gap: 2, flexShrink: 0 }}>
                <button
                  className={`icon-btn btn-heart ${isCurrentFav ? 'is-fav' : ''}`}
                  title={isCurrentFav ? '取消收藏' : '红心收藏'}
                  onClick={() => toggleFavoriteTrack(currentTrack)}
                  style={{ width: 34, height: 34, color: isCurrentFav ? 'var(--heart)' : 'var(--text-muted)' }}
                >
                  <Heart size={17} fill={isCurrentFav ? 'var(--heart)' : 'none'} />
                </button>
                <button
                  className="icon-btn btn-lift"
                  title="添加到歌单"
                  onClick={() => openRootDrawer({ type: 'add-to-playlist', track: currentTrack })}
                  style={{ width: 34, height: 34, color: 'var(--text-muted)' }}
                >
                  <ListPlus size={17} />
                </button>
              </div>
            )}
          </div>

          {/* Center: Commanding Symmetrical 5-Control Transport Cluster (Mode · Prev · Play 46px · Next · 词) */}
          <div style={{ display: 'flex', alignItems: 'center', gap: 18 }}>
            <button
              className="icon-btn btn-mode"
              title={
                playMode === 'LOOP_ALL' ? '列表循环' : playMode === 'LOOP_ONE' ? '单曲循环' : '随机播放'
              }
              onClick={() => {
                const next: PlayMode =
                  playMode === 'LOOP_ALL' ? 'LOOP_ONE' : playMode === 'LOOP_ONE' ? 'SHUFFLE' : 'LOOP_ALL';
                setPlayMode(next);
                persistSessionNow(queueRef.current, indexRef.current, posRef.current, next);
              }}
              style={{ width: 36, height: 36, color: 'var(--text-muted)' }}
            >
              <span key={playMode} className="icon-pop" style={{ display: 'inline-flex' }}>
                {playMode === 'LOOP_ONE' ? (
                  <Repeat1 size={18} />
                ) : playMode === 'SHUFFLE' ? (
                  <Shuffle size={18} />
                ) : (
                  <Repeat size={18} />
                )}
              </span>
            </button>

            <button
              className="icon-btn btn-prev"
              title="上一首"
              disabled={!currentTrack}
              onClick={skipPrev}
              style={{
                width: 38,
                height: 38,
                opacity: currentTrack ? 1 : 0.4,
                cursor: currentTrack ? 'pointer' : 'default',
                pointerEvents: currentTrack ? 'auto' : 'none'
              }}
            >
              <SkipBack size={19} fill="currentColor" />
            </button>

            <button
              className="icon-btn btn-play-main"
              title={currentTrack ? (isPlaying ? '暂停 (Space)' : '播放 (Space)') : undefined}
              disabled={!currentTrack}
              onClick={togglePlayPause}
              style={{
                width: 46,
                height: 46,
                background: 'var(--play-bg)',
                color: 'var(--play-fg)',
                opacity: currentTrack ? 1 : 0.42,
                cursor: currentTrack ? 'pointer' : 'default',
                pointerEvents: currentTrack ? 'auto' : 'none',
                boxShadow: currentTrack ? '0 6px 18px rgba(14, 18, 28, 0.16)' : 'none'
              }}
            >
              {isBuffering && currentTrack ? (
                <Loader2 size={20} className="spin" />
              ) : isPlaying && currentTrack ? (
                <span key="pause" className="icon-pop" style={{ display: 'inline-flex' }}>
                  <Pause size={19} fill="currentColor" />
                </span>
              ) : (
                <span key="play" className="icon-pop" style={{ display: 'inline-flex' }}>
                  <Play size={19} fill="currentColor" style={{ marginLeft: 2 }} />
                </span>
              )}
            </button>

            <button
              className="icon-btn btn-next"
              title="下一首"
              disabled={!currentTrack}
              onClick={() => skipNext(false)}
              style={{
                width: 38,
                height: 38,
                opacity: currentTrack ? 1 : 0.4,
                cursor: currentTrack ? 'pointer' : 'default',
                pointerEvents: currentTrack ? 'auto' : 'none'
              }}
            >
              <SkipForward size={19} fill="currentColor" />
            </button>

            <button
              className="icon-btn btn-lyrics"
              title={desktopLyricsEnabled ? '关闭桌面悬浮歌词' : '开启桌面悬浮歌词'}
              onClick={() => window.mkApi.toggleDesktopLyrics(!desktopLyricsEnabled)}
              style={{
                width: 38,
                height: 38,
                color: desktopLyricsEnabled ? 'var(--text-primary)' : 'var(--text-muted)'
              }}
            >
              <span key={String(desktopLyricsEnabled)} className="icon-pop" style={{ display: 'inline-flex' }}>
                <LyricBadgeIcon active={desktopLyricsEnabled} size={23} />
              </span>
            </button>
          </div>

          {/* Right: Tabular Time + Direct Sleek Inline Volume Bar + Play Queue */}
          <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'flex-end', gap: 12 }}>
            <span
              style={{
                fontSize: 12,
                color: 'var(--text-soft)',
                fontVariantNumeric: 'tabular-nums',
                whiteSpace: 'nowrap'
              }}
            >
              {currentTrack?.isLiveStream
                ? 'LIVE'
                : `${formatTime(positionMs)} / ${formatTime(durationMs)}`}
            </span>

            {/* Direct Inline Volume Control (zero popup needed, balances the right dock!) */}
            <div style={{ display: 'flex', alignItems: 'center', gap: 7 }}>
              <button
                className="icon-btn btn-vol"
                title={volume === 0 ? '取消静音' : '静音'}
                onClick={() => {
                  const nextVol = volume === 0 ? Math.max(0.25, prevVolRef.current) : 0;
                  if (volume > 0) prevVolRef.current = volume;
                  setVolume(nextVol);
                  audioRef.current?.setVolume(nextVol);
                  updateStore((s) => ({ ...s, settings: { ...s.settings, volume: nextVol } }));
                }}
                style={{ width: 32, height: 32, color: 'var(--text-muted)' }}
              >
                <span key={volume === 0 ? 'muted' : 'on'} className="icon-pop" style={{ display: 'inline-flex' }}>
                  {volume === 0 ? <VolumeX size={18} /> : <Volume2 size={18} />}
                </span>
              </button>
              <VolumeSlider
                value={volume}
                accentHex={accentColors[0]}
                isDark={isDarkTheme}
                width={86}
                onChange={(v) => {
                  if (v > 0) prevVolRef.current = v;
                  setVolume(v);
                  audioRef.current?.setVolume(v);
                  updateStore((s) => ({ ...s, settings: { ...s.settings, volume: v } }));
                }}
              />
            </div>

            <button
              className="icon-btn btn-lift"
              title="播放队列"
              onClick={() =>
                setDrawerStack((stack) =>
                  stack.length > 0 && stack[stack.length - 1].type === 'queue' ? [] : [{ type: 'queue' }]
                )
              }
              style={{ width: 36, height: 36, color: 'var(--text-muted)' }}
            >
              <ListMusic size={19} />
            </button>
          </div>
        </div>
      </footer>

      {/* ==================== RIGHT FROSTED DRAWERS (Unified Multi-Layer Push/Pop Stack!) ==================== */}
      <DrawerStackHost
        stack={drawerStack}
        onCloseAll={closeAllDrawers}
        renderDrawer={(renderedDrawer, depth) => {
          const canGoBack = depth > 0;
          if (renderedDrawer.type === 'music-search') {
            return (
              <MusicSearchDrawer
                query={musicSearchQuery}
                scope={musicSearchScope}
                tracks={musicSearchTracks}
                albums={musicSearchAlbums}
                playlists={musicSearchPlaylists}
                loading={searchingMusic}
                favoriteIds={favoriteSet}
                onChangeScope={setMusicSearchScope}
                onSearch={async (q) => {
                  setMusicSearchQuery(q);
                  if (!q.trim()) return;
                  setSearchingMusic(true);
                  const res = await window.mkApi.searchCatalog(
                    q,
                    activePlugin?.id ?? 'default_catalog',
                    activePlugin?.supportedSources ?? []
                  );
                  setMusicSearchTracks(res.tracks);
                  setMusicSearchAlbums(res.albums);
                  setMusicSearchPlaylists(res.playlists);
                  setSearchingMusic(false);
                }}
                onPlayTrack={addToQueueAndPlay}
                onToggleFavorite={toggleFavoriteTrack}
                onEnqueueTrack={enqueueWithoutPlaying}
                onAddToPlaylist={(t) => pushDrawer({ type: 'add-to-playlist', track: t })}
                onOpenAlbum={async (a) => {
                  pushDrawer({ type: 'track-list', title: a.title, tracks: [], loading: true });
                  const list = await window.mkApi.fetchAlbumTracks(a.id, activePlugin?.id ?? a.pluginId, a.sourceKey);
                  setDrawerStack((stack) =>
                    stack.map((cur) =>
                      cur.type === 'track-list' && cur.title === a.title ? { ...cur, tracks: list, loading: false } : cur
                    )
                  );
                }}
                onOpenPlaylist={async (p) => {
                  pushDrawer({ type: 'track-list', title: p.title, tracks: [], loading: true });
                  const list = await window.mkApi.fetchPlaylistTracks(p.id, activePlugin?.id ?? p.pluginId, p.sourceKey);
                  setDrawerStack((stack) =>
                    stack.map((cur) =>
                      cur.type === 'track-list' && cur.title === p.title ? { ...cur, tracks: list, loading: false } : cur
                    )
                  );
                }}
                onClose={closeAllDrawers}
              />
            );
          }

          if (renderedDrawer.type === 'radio-search') {
            return (
              <RadioSearchDrawer
                initialTab={renderedDrawer.initialTab}
                allStations={allStationsMerged}
                builtInRadios={builtInRadios}
                customRadios={store.customRadios}
                podcastResults={podcastSearchResults}
                isSearchingPodcasts={searchingPodcasts}
                onSearchPodcasts={async (q) => {
                  if (!q.trim()) return;
                  setSearchingPodcasts(true);
                  const res = await window.mkApi.searchOnlinePodcasts(q);
                  setPodcastSearchResults(res);
                  setSearchingPodcasts(false);
                }}
                onPlayStation={(st) => {
                  if (!st.isRssPodcast) closeAllDrawers();
                  playRadioStation(st, st.isRssPodcast);
                }}
                onPreviewPodcast={(item) => {
                  const temp: RadioStation = {
                    id: `preview_${item.id}`,
                    name: item.name,
                    subtitle: [item.artist, item.genre].filter(Boolean).join(' · '),
                    category: item.suggestedCategory,
                    streamUrl: item.feedUrl,
                    isRssPodcast: true,
                    coverUrl: item.coverUrl,
                    accentHexStart: 0xff233044,
                    accentHexEnd: 0xff4c6a88,
                    isCustom: false,
                    regionLabel: '全国',
                    subCategory: '',
                    latestEpisodeTitle: null,
                    latestDateText: null,
                    latestTimestampMs: 0
                  };
                  playRadioStation(temp, true);
                }}
                onToggleSubscribePodcast={(item, overrideCat) => {
                  const norm = (u: string) => u.trim().toLowerCase().replace(/^https?:\/\//, '').split('?')[0];
                  const k = norm(item.feedUrl);
                  if (builtInRadios.some((r) => norm(r.streamUrl) === k)) {
                    showToast(`内置频道已收录：${item.name}`);
                    return;
                  }
                  const existing = store.customRadios.find((r) => norm(r.streamUrl) === k);
                  if (existing) {
                    updateStore((s) => ({
                      ...s,
                      customRadios: s.customRadios.filter((r) => r.id !== existing.id)
                    }));
                    showToast(`已取消订阅：${existing.name}`);
                    return;
                  }
                  const cat = overrideCat ?? item.suggestedCategory;
                  const st: RadioStation = {
                    id: `pod_${item.id}_${Date.now().toString(36).slice(-4)}`,
                    name: item.name,
                    subtitle: [item.artist, item.genre].filter(Boolean).join(' · ') || '在线订阅播客',
                    category: cat,
                    streamUrl: item.feedUrl,
                    isRssPodcast: true,
                    coverUrl: item.coverUrl,
                    accentHexStart: 0xff233044,
                    accentHexEnd: 0xff4c6a88,
                    isCustom: true,
                    regionLabel: '全国',
                    subCategory: '',
                    latestEpisodeTitle: null,
                    latestDateText: null,
                    latestTimestampMs: Date.now()
                  };
                  updateStore((s) => ({ ...s, customRadios: [st, ...s.customRadios] }));
                  showToast(`已订阅：${st.name}`);
                }}
                onAddCustomRadio={(name, rawUrl, cat, isRss) => {
                  const xmMatch = /^https?:\/\/(?:www\.|m\.)?ximalaya\.com\/album\/(\d+)\/?(?:\?.*)?$/i.exec(rawUrl);
                  const finalUrl = xmMatch ? `https://www.ximalaya.com/album/${xmMatch[1]}.xml` : rawUrl;
                  const finalRss = isRss || Boolean(xmMatch) || /\.(xml|rss)$/i.test(finalUrl) || /\/(rss|feed)$/i.test(finalUrl);
                  const st: RadioStation = {
                    id: `custom_${Date.now().toString(36)}`,
                    name,
                    subtitle: finalRss ? '自定义 RSS 播客源' : '自定义直播电台',
                    category: cat,
                    streamUrl: finalUrl,
                    isRssPodcast: finalRss,
                    coverUrl: null,
                    accentHexStart: 0xff233044,
                    accentHexEnd: 0xff4c6a88,
                    isCustom: true,
                    regionLabel: '国内',
                    subCategory: '',
                    latestEpisodeTitle: null,
                    latestDateText: null,
                    latestTimestampMs: Date.now()
                  };
                  updateStore((s) => ({ ...s, customRadios: [st, ...s.customRadios] }));
                  showToast(`已添加：${name}`);
                }}
                onClose={closeAllDrawers}
              />
            );
          }

          if (renderedDrawer.type === 'track-list') {
            const kind = renderedDrawer.listKind;
            const userPl =
              kind === 'user-playlist' && renderedDrawer.playlistId
                ? store.playlists.find((p) => p.id === renderedDrawer.playlistId) ?? null
                : null;
            const liveTracks =
              kind === 'favorites'
                ? getTracksByIds(store.favoriteIds)
                : kind === 'history'
                  ? getTracksByIds(store.historyIds)
                  : kind === 'user-playlist' && userPl
                    ? getTracksByIds(userPl.trackIds)
                    : renderedDrawer.tracks;
            const liveTitle =
              kind === 'favorites'
                ? `红心收藏 · ${liveTracks.length}`
                : kind === 'history'
                  ? `播放历史 · ${liveTracks.length}`
                  : kind === 'user-playlist' && userPl
                    ? `${userPl.name} · ${liveTracks.length}`
                    : renderedDrawer.title;
            return (
              <TrackListDrawer
                title={liveTitle}
                tracks={liveTracks}
                loading={renderedDrawer.loading}
                currentPlayingId={currentTrack?.id ?? null}
                favoriteIds={favoriteSet}
                isFavoritesList={kind === 'favorites'}
                removeLabel={
                  kind === 'user-playlist'
                    ? '从当前歌单移出'
                    : kind === 'history'
                      ? '删除此条记录'
                      : '移除歌曲'
                }
                onReplaceAll={() => replaceQueueAndPlay(liveTracks)}
                onClearAll={
                  kind === 'history'
                    ? () => {
                        updateStore((s) => ({ ...s, historyIds: [] }));
                        closeAllDrawers();
                        showToast('已清空播放历史');
                      }
                    : undefined
                }
                onPlayTrack={addToQueueAndPlay}
                onToggleFavorite={toggleFavoriteTrack}
                onEnqueueTrack={enqueueWithoutPlaying}
                onAddToPlaylist={(t) => pushDrawer({ type: 'add-to-playlist', track: t })}
                onRemoveTrack={
                  kind === 'user-playlist' && renderedDrawer.playlistId
                    ? (t) => removeTrackFromUserPlaylist(renderedDrawer.playlistId!, t.id)
                    : kind === 'history'
                      ? (t) => removeTrackFromHistory(t.id)
                      : undefined
                }
                onBack={canGoBack ? popDrawer : undefined}
                onClose={closeAllDrawers}
              />
            );
          }

          if (renderedDrawer.type === 'podcast-episodes') {
            return (
              <PodcastEpisodesDrawer
                station={renderedDrawer.station}
                episodes={renderedDrawer.episodes}
                loading={renderedDrawer.loading}
                onPlayEpisode={(ep) => {
                  playPodcastEpisode(ep, renderedDrawer.episodes);
                  closeAllDrawers();
                }}
                onUnsubscribe={
                  renderedDrawer.station.isCustom
                    ? () => {
                        const target = renderedDrawer.station;
                        updateStore((s) => ({
                          ...s,
                          customRadios: s.customRadios.filter((r) => r.id !== target.id),
                          favoriteRadioIds: s.favoriteRadioIds.filter((id) => id !== target.id)
                        }));
                        popDrawer();
                        showToast(`已取消订阅：${target.name}`);
                      }
                    : undefined
                }
                onBack={canGoBack ? popDrawer : undefined}
                onClose={closeAllDrawers}
              />
            );
          }

          if (renderedDrawer.type === 'queue') {
            return (
              <TrackListDrawer
                title={`播放队列 · ${queue.length}`}
                tracks={queue}
                currentPlayingId={currentTrack?.id ?? null}
                favoriteIds={favoriteSet}
                width={408}
                removeLabel="从播放队列移除"
                onClearAll={() => {
                  audioRef.current?.stop();
                  setQueue([]);
                  setCurrentIndex(-1);
                  setIsPlaying(false);
                  setIsBuffering(false);
                  setPositionMs(0);
                  setDurationMs(0);
                  setLyrics([]);
                  persistSessionNow([], -1, 0, playModeRef.current);
                }}
                onPlayTrack={(t) => {
                  const idx = queue.findIndex((x) => x.id === t.id);
                  if (idx >= 0) playAtIndex(queue, idx, 0);
                }}
                onToggleFavorite={toggleFavoriteTrack}
                onAddToPlaylist={(t) => pushDrawer({ type: 'add-to-playlist', track: t })}
                onRemoveTrack={(t) => removeTrackFromQueue(t.id)}
                onClose={closeAllDrawers}
              />
            );
          }

          if (renderedDrawer.type === 'add-to-playlist') {
            return (
              <AddToPlaylistDrawer
                track={renderedDrawer.track}
                playlists={store.playlists}
                onToggleInPlaylist={(plId, track) => {
                  updateStore((prev) => {
                    const hasCached = prev.cachedTracks.some((t) => t.id === track.id);
                    const playlists = prev.playlists.map((p) => {
                      if (p.id !== plId) return p;
                      const exists = p.trackIds.includes(track.id);
                      return {
                        ...p,
                        trackIds: exists ? p.trackIds.filter((id) => id !== track.id) : [track.id, ...p.trackIds]
                      };
                    });
                    return {
                      ...prev,
                      playlists,
                      cachedTracks: hasCached ? prev.cachedTracks : [track, ...prev.cachedTracks]
                    };
                  });
                  showToast('已更新歌单');
                }}
                onCreateAndAdd={(name, track) => {
                  const pl: UserPlaylist = {
                    id: `pl_${Date.now().toString(36)}`,
                    name,
                    trackIds: [track.id],
                    createdAtMs: Date.now()
                  };
                  updateStore((prev) => ({
                    ...prev,
                    playlists: [pl, ...prev.playlists],
                    cachedTracks: prev.cachedTracks.some((t) => t.id === track.id)
                      ? prev.cachedTracks
                      : [track, ...prev.cachedTracks]
                  }));
                  popDrawer();
                  showToast(`已创建「${name}」并加入歌曲`);
                }}
                onBack={popDrawer}
                onClose={closeAllDrawers}
              />
            );
          }

          return (
            <SettingsDrawer
              initialSection={renderedDrawer.initialSection}
              themeMode={store.settings.themeMode}
              closeToTray={store.settings.closeToTray !== false}
              autoBackupPath={store.settings.autoBackupUri}
              cloudAccount={cloudAccount}
              cloudSyncing={cloudSyncing}
              plugins={store.plugins}
              activePluginId={activePlugin?.id ?? null}
              pluginImportStatus={pluginStatus}
              onSetTheme={(m: ThemeMode) =>
                updateStore((s) => ({ ...s, settings: { ...s.settings, themeMode: m } }))
              }
              onSetCloseToTray={(v) =>
                updateStore((s) => ({ ...s, settings: { ...s.settings, closeToTray: v } }))
              }
              onCloudSignIn={async (acc, pwd) => {
                const res = await window.mkApi.cloudSignIn(acc, pwd);
                if (!res.ok || !res.account) return res.error || '登录失败';
                setCloudAccount(res.account);
                setCloudSyncing(true);
                const inspect = await window.mkApi.cloudInspect(storeRef.current);
                if (inspect.ok && inspect.hasCloudData && inspect.hasLocalData) {
                  setCloudSyncing(false);
                  setSyncChoicePrompt({
                    displayName: res.account.displayName,
                    localStats: inspect.localStats,
                    cloudStats: inspect.cloudStats
                  });
                  return null;
                }
                const syncMode = inspect.ok && inspect.hasCloudData ? 'overwrite' : 'push';
                const syncRes = await window.mkApi.cloudSync(storeRef.current, syncMode);
                setCloudSyncing(false);
                if (syncRes.account !== undefined) setCloudAccount(syncRes.account);
                if (syncRes.ok && syncRes.store) {
                  storeRef.current = syncRes.store;
                  setStore(syncRes.store);
                }
                showToast(
                  syncMode === 'overwrite'
                    ? `欢迎回来，${res.account.displayName}（已同步云端数据）`
                    : `欢迎回来，${res.account.displayName}（本地数据已同步至云端）`
                );
                return null;
              }}
              onCloudSignUp={async (acc, pwd) => {
                const res = await window.mkApi.cloudSignUp(acc, pwd);
                if (!res.ok || !res.account) return res.error || '注册失败';
                setCloudAccount(res.account);
                setCloudSyncing(true);
                const syncRes = await window.mkApi.cloudSync(storeRef.current, 'push');
                setCloudSyncing(false);
                if (syncRes.account !== undefined) setCloudAccount(syncRes.account);
                showToast(`注册成功，${res.account.displayName}（本地数据已同步至云端）`);
                return null;
              }}
              onCloudSignOut={async () => {
                await window.mkApi.cloudSignOut();
                setCloudAccount(null);
                showToast('已退出云账号');
              }}
              onCloudSyncNow={async () => {
                setCloudSyncing(true);
                const res = await window.mkApi.cloudSync(storeRef.current, 'auto');
                setCloudSyncing(false);
                if (res.account !== undefined) setCloudAccount(res.account);
                if (!res.ok) {
                  showToast(res.error || '同步失败');
                  return;
                }
                if (res.store && (res.action === 'pulled' || res.action === 'merged')) {
                  storeRef.current = res.store;
                  setStore(res.store);
                  showToast('已从云端同步最新数据');
                } else {
                  showToast('已同步至云端');
                }
              }}
              onExportBackup={async () => {
                const res = await window.mkApi.exportBackup(storeRef.current);
                if (res.ok && res.path) {
                  updateStore((s) => ({ ...s, settings: { ...s.settings, autoBackupUri: res.path } }));
                  showToast('备份已导出并开启自动同步（可直接导入手机版）');
                }
              }}
              onImportBackup={async () => {
                const res = await window.mkApi.importBackup();
                if (res.ok && res.store) {
                  storeRef.current = res.store;
                  setStore(res.store);
                  showToast(
                    `导入成功：${res.stats?.favs ?? 0} 首收藏 · ${res.stats?.playlists ?? 0} 个歌单 · ${res.stats?.plugins ?? 0} 个音源`
                  );
                } else if (res.error) {
                  showToast(`导入失败：${res.error}`);
                }
              }}
              onPickPluginFile={async () => {
                const p = await window.mkApi.pickPluginFile();
                if (!p) return;
                updateStore((s) => ({
                  ...s,
                  plugins: [p, ...s.plugins],
                  settings: { ...s.settings, activeOnlinePluginId: p.id }
                }));
                showToast(`已导入音源：${p.name}`);
              }}
              onImportPluginUrl={async (url) => {
                setPluginStatus('正在导入音源...');
                const imported = await window.mkApi.importPluginsFromUrl(url);
                setPluginStatus(null);
                if (imported.length === 0) {
                  showToast('未解析到有效音源脚本');
                  return;
                }
                updateStore((s) => {
                  const seenNameVer = new Set(
                    s.plugins.map((p) => `${p.name.trim().toLowerCase()}@${p.version.trim().toLowerCase()}`)
                  );
                  const seenContent = new Set(s.plugins.map((p) => p.scriptContent.trim()));
                  const fresh = imported.filter((p) => {
                    const nv = `${p.name.trim().toLowerCase()}@${p.version.trim().toLowerCase()}`;
                    const content = p.scriptContent.trim();
                    if (seenNameVer.has(nv) || seenContent.has(content)) return false;
                    seenNameVer.add(nv);
                    seenContent.add(content);
                    return true;
                  });
                  const merged = [...fresh, ...s.plugins];
                  return {
                    ...s,
                    plugins: merged,
                    settings: {
                      ...s.settings,
                      activeOnlinePluginId: s.settings.activeOnlinePluginId ?? merged[0]?.id ?? null
                    }
                  };
                });
                showToast(`导入并去重完成，新增 ${imported.length} 个音源`);
              }}
              onSelectPlugin={(id) => {
                updateStore((s) => ({ ...s, settings: { ...s.settings, activeOnlinePluginId: id } }));
                showToast('已切换当前音源');
              }}
              onTogglePlugin={(id) => {
                updateStore((s) => ({
                  ...s,
                  plugins: s.plugins.map((p) => (p.id === id ? { ...p, enabled: !p.enabled } : p))
                }));
              }}
              onDeletePlugin={(id) => {
                updateStore((s) => ({
                  ...s,
                  plugins: s.plugins.filter((p) => p.id !== id)
                }));
              }}
              onTestPlugin={async (p) => {
                setPluginStatus(`正在测试：${p.name}...`);
                const res = await window.mkApi.testPlugin(p);
                setPluginStatus(null);
                showToast(`${p.name}：${res.alive ? '可用 ✓' : res.detail}`);
              }}
              onBatchTestPlugins={async () => {
                const list = storeRef.current.plugins;
                if (list.length === 0) return;
                let done = 0;
                const aliveIds = new Set<string>();
                setPluginStatus(`测活中 (0/${list.length})...`);
                await Promise.all(
                  list.map(async (p) => {
                    const res = await window.mkApi.testPlugin(p);
                    if (res.alive) aliveIds.add(p.id);
                    done++;
                    setPluginStatus(`测活中 (${done}/${list.length})...`);
                  })
                );
                setPluginStatus(null);
                updateStore((s) => {
                  const aliveList = s.plugins
                    .filter((p) => aliveIds.has(p.id))
                    .map((p) => ({ ...p, enabled: true }));
                  const deadList = s.plugins
                    .filter((p) => !aliveIds.has(p.id))
                    .map((p) => ({ ...p, enabled: false }));
                  const next = [...aliveList, ...deadList];
                  urlCacheRef.current.clear();
                  return {
                    ...s,
                    plugins: next,
                    settings: {
                      ...s.settings,
                      activeOnlinePluginId: aliveList[0]?.id ?? s.settings.activeOnlinePluginId
                    }
                  };
                });
                showToast(`测活完成：${aliveIds.size} / ${list.length} 个音源可用`);
              }}
              onClose={closeAllDrawers}
            />
          );
        }}
      />
      <NowPlayingOverlay
        open={nowPlayingOpen}
        isDark={isDarkTheme}
        track={currentTrack}
        isPlaying={isPlaying}
        isBuffering={isBuffering}
        positionMs={positionMs}
        durationMs={durationMs}
        playMode={playMode}
        volume={volume}
        lyrics={lyrics}
        activeLyricIndex={activeLyricIndex}
        isFavorite={isCurrentFav}
        accentColors={accentColors}
        desktopLyricsEnabled={desktopLyricsEnabled}
        isMaximized={isMaximized}
        isAlwaysOnTop={isAlwaysOnTop}
        closeToTray={store.settings.closeToTray !== false}
        onClose={() => setNowPlayingOpen(false)}
        onToggleAlwaysOnTop={() => void window.mkApi.toggleAlwaysOnTop()}
        onMinimize={() => window.mkApi.minimize()}
        onToggleMaximize={() => window.mkApi.toggleMaximize()}
        onCloseWindow={() => window.mkApi.closeWindow()}
        onTogglePlay={togglePlayPause}
        onPrev={skipPrev}
        onNext={() => skipNext(false)}
        onSeekTo={(ms) => audioRef.current?.seekTo(ms)}
        onCyclePlayMode={() => {
          const next: PlayMode =
            playMode === 'LOOP_ALL' ? 'LOOP_ONE' : playMode === 'LOOP_ONE' ? 'SHUFFLE' : 'LOOP_ALL';
          setPlayMode(next);
          persistSessionNow(queueRef.current, indexRef.current, posRef.current, next);
        }}
        onSetVolume={(v) => {
          if (v > 0) prevVolRef.current = v;
          setVolume(v);
          audioRef.current?.setVolume(v);
          updateStore((s) => ({ ...s, settings: { ...s.settings, volume: v } }));
        }}
        onToggleMute={() => {
          const nextVol = volume === 0 ? Math.max(0.25, prevVolRef.current) : 0;
          if (volume > 0) prevVolRef.current = volume;
          setVolume(nextVol);
          audioRef.current?.setVolume(nextVol);
          updateStore((s) => ({ ...s, settings: { ...s.settings, volume: nextVol } }));
        }}
        onToggleFavorite={() => {
          if (currentTrack) toggleFavoriteTrack(currentTrack);
        }}
        onOpenAddToPlaylist={() => {
          if (currentTrack) openRootDrawer({ type: 'add-to-playlist', track: currentTrack });
        }}
        onToggleDesktopLyrics={() => window.mkApi.toggleDesktopLyrics(!desktopLyricsEnabled)}
        onOpenQueue={() => openRootDrawer({ type: 'queue' })}
      />

      {/* ==================== CLOUD LOGIN DATA CONFLICT CHOICE DIALOG ==================== */}
      {syncChoicePrompt && (
        <div
          className="no-drag"
          style={{
            position: 'fixed',
            inset: 0,
            zIndex: 88,
            background: 'rgba(10, 14, 22, 0.32)',
            backdropFilter: 'blur(6px)',
            WebkitBackdropFilter: 'blur(6px)',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center',
            padding: 24
          }}
        >
          <div
            className="frosted-sheet tab-pane-enter"
            style={{
              width: 396,
              maxWidth: '100%',
              borderRadius: 24,
              padding: '22px 24px',
              display: 'flex',
              flexDirection: 'column',
              gap: 14,
              border: '1px solid var(--popover-border)'
            }}
          >
            <div style={{ fontSize: 16.5, fontWeight: 600 }}>同步方式选择</div>
            <div style={{ fontSize: 13, color: 'var(--text-muted)', lineHeight: 1.6 }}>
              检测到本地与云端账号（{syncChoicePrompt.displayName}）均有数据，是否将本地收藏、歌单和音源与云端合并去重？
            </div>
            <div
              className="frosted"
              style={{
                borderRadius: 14,
                padding: '10px 14px',
                fontSize: 12,
                color: 'var(--text-muted)',
                display: 'flex',
                flexDirection: 'column',
                gap: 5
              }}
            >
              <div>
                本地：{syncChoicePrompt.localStats.favs} 首收藏 · {syncChoicePrompt.localStats.playlists} 个歌单 ·{' '}
                {syncChoicePrompt.localStats.plugins} 个音源
              </div>
              <div>
                云端：{syncChoicePrompt.cloudStats.favs} 首收藏 · {syncChoicePrompt.cloudStats.playlists} 个歌单 ·{' '}
                {syncChoicePrompt.cloudStats.plugins} 个音源
              </div>
            </div>
            <div style={{ display: 'flex', flexDirection: 'column', gap: 8, marginTop: 2 }}>
              <button
                className="chip active"
                onClick={async () => {
                  const name = syncChoicePrompt.displayName;
                  setSyncChoicePrompt(null);
                  setCloudSyncing(true);
                  const res = await window.mkApi.cloudSync(storeRef.current, 'merge');
                  setCloudSyncing(false);
                  if (res.account !== undefined) setCloudAccount(res.account);
                  if (res.ok && res.store) {
                    storeRef.current = res.store;
                    setStore(res.store);
                  }
                  showToast(`已将本地与云端合并去重并同步（${name}）`);
                }}
                style={{ justifyContent: 'center', padding: '10px 0', fontSize: 13.5 }}
              >
                合并去重并更新云端
              </button>
              <button
                className="chip"
                onClick={async () => {
                  const name = syncChoicePrompt.displayName;
                  setSyncChoicePrompt(null);
                  setCloudSyncing(true);
                  const res = await window.mkApi.cloudSync(storeRef.current, 'overwrite');
                  setCloudSyncing(false);
                  if (res.account !== undefined) setCloudAccount(res.account);
                  if (res.ok && res.store) {
                    storeRef.current = res.store;
                    setStore(res.store);
                  }
                  showToast(`已以云端数据覆盖本地（${name}）`);
                }}
                style={{ justifyContent: 'center', padding: '10px 0', fontSize: 13, color: 'var(--text-primary)' }}
              >
                仅以云端为准（覆盖本地）
              </button>
            </div>
          </div>
        </div>
      )}

      {/* ==================== FLOATING TOAST (Crisp Q-Bounce Physical Pop-Down!) ==================== */}
      <div
        className="frosted-sheet"
        style={{
          position: 'fixed',
          top: 66,
          left: '50%',
          transform: toast ? 'translate3d(-50%, 0, 0) scale(1)' : 'translate3d(-50%, -88px, 0) scale(0.9)',
          opacity: toast ? 1 : 0,
          zIndex: 90,
          padding: '8px 18px',
          borderRadius: 999,
          fontSize: 13,
          fontWeight: 500,
          pointerEvents: 'none',
          transition: toast
            ? 'transform 360ms cubic-bezier(0.34, 1.42, 0.64, 1), opacity 40ms linear'
            : 'transform 220ms cubic-bezier(0.45, 0, 0.8, 1), opacity 40ms linear 180ms'
        }}
      >
        {toast || lastToast}
      </div>
    </div>
  );
}
