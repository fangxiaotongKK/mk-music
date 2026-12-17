// 100% field-for-field compatible with Android Models.kt (`PersistedStore`)
// so backup JSON files exported from MK音乐 Android <-> Desktop sync losslessly!

export type TrackSourceType =
  | 'LOCAL'
  | 'PLUGIN_MUSICFREE'
  | 'PLUGIN_LX'
  | 'RADIO_LIVE'
  | 'PODCAST_RSS';

export interface Track {
  id: string;
  title: string;
  artist: string;
  album: string;
  durationMs: number;
  artworkUri: string | null;
  streamUri: string | null;
  localPath: string | null;
  sourceType: TrackSourceType;
  pluginId: string | null;
  pluginSourceKey: string | null;
  rawExtraJson: string | null;
  mimeType: string | null;
  qualityLabel: string;
  isLiveStream: boolean;
}

export interface LyricLine {
  timeMs: number;
  text: string;
  translation?: string | null;
}

export type RadioCategory =
  | 'DOMESTIC_FM'
  | 'FAVORITES'
  | 'AI_TECH'
  | 'CN_MUSIC'
  | 'NEWS'
  | 'CULTURE'
  | 'COMEDY'
  | 'SLEEP'
  | 'GLOBAL';

export const RADIO_CATEGORIES: { key: RadioCategory; label: string }[] = [
  { key: 'DOMESTIC_FM', label: '交通综合' },
  { key: 'FAVORITES', label: '收藏' },
  { key: 'AI_TECH', label: 'AI科技' },
  { key: 'CN_MUSIC', label: '音乐电台' },
  { key: 'NEWS', label: '新闻财经' },
  { key: 'CULTURE', label: '人文故事' },
  { key: 'COMEDY', label: '相声闲聊' },
  { key: 'SLEEP', label: '助眠轻音' },
  { key: 'GLOBAL', label: '国际精选' }
];

export function radioCategoryLabel(cat: RadioCategory): string {
  return RADIO_CATEGORIES.find((c) => c.key === cat)?.label ?? cat;
}

export interface RadioStation {
  id: string;
  name: string;
  subtitle: string;
  category: RadioCategory;
  streamUrl: string;
  isRssPodcast: boolean;
  coverUrl: string | null;
  accentHexStart: number;
  accentHexEnd: number;
  isCustom: boolean;
  regionLabel: string;
  subCategory: string;
  latestEpisodeTitle: string | null;
  latestDateText: string | null;
  latestTimestampMs: number;
}

export interface RadioEpisode {
  id: string;
  stationId: string;
  stationName: string;
  title: string;
  pubDate: string;
  publishedAtMs: number;
  audioUrl: string;
  coverUrl: string | null;
  durationMs: number;
  channelDescription?: string | null;
}

export interface PodcastSearchResult {
  id: string;
  name: string;
  artist: string;
  feedUrl: string;
  coverUrl: string | null;
  genre: string;
  episodeCount: number;
  suggestedCategory: RadioCategory;
}

export type PluginType = 'LX_SOURCE' | 'MUSICFREE';

export interface InstalledPlugin {
  id: string;
  name: string;
  version: string;
  author: string;
  description: string;
  type: PluginType;
  scriptContent: string;
  sourceUrl: string | null;
  enabled: boolean;
  supportedSources: string[];
  addedAtMs: number;
}

export interface OnlineZoneTag {
  id: string;
  name: string;
  pluginId: string;
}

export interface OnlineChart {
  id: string;
  title: string;
  subtitle: string;
  coverUrl: string | null;
  pluginId: string;
  previewTracks: Track[];
  gradientStart: number;
  gradientEnd: number;
}

export interface OnlinePlaylist {
  id: string;
  title: string;
  subtitle: string;
  coverUrl: string | null;
  pluginId: string;
  sourceKey: string;
}

export interface OnlineAlbum {
  id: string;
  title: string;
  artist: string;
  coverUrl: string | null;
  trackCount: number;
  publishDate: string;
  pluginId: string;
  sourceKey: string;
}

export interface UserPlaylist {
  id: string;
  name: string;
  trackIds: string[];
  createdAtMs: number;
}

export type ThemeMode = 'SYSTEM' | 'LIGHT' | 'DARK';
export type PlayMode = 'LOOP_ALL' | 'LOOP_ONE' | 'SHUFFLE';

export interface AppSettings {
  themeMode: ThemeMode;
  maxCacheMb: number;
  cacheWhileStreaming: boolean;
  eqPreset: string;
  activeOnlinePluginId: string | null;
  updateCheckUrl: string;
  localFolderFilter: string[];
  localFolderUris: string[];
  autoBackupUri: string | null;
  // Desktop-only optional extensions (safely ignored by Android `ignoreUnknownKeys = true`!)
  closeToTray?: boolean;
  desktopLyricsEnabled?: boolean;
  desktopLyricsLocked?: boolean;
  desktopLyricsFontSize?: number;
  volume?: number;
}

export interface SavedPlaybackSession {
  queue: Track[];
  currentIndex: number;
  positionMs: number;
  playMode: PlayMode;
}

export interface PersistedStore {
  settings: AppSettings;
  favoriteIds: string[];
  favoriteRadioIds: string[];
  historyIds: string[];
  cachedTracks: Track[];
  playlists: UserPlaylist[];
  plugins: InstalledPlugin[];
  customRadios: RadioStation[];
  lastPlayback: SavedPlaybackSession;
}

export interface UrlResolveResult {
  url: string | null;
  errorDetail: string | null;
}

export interface LyricsSyncPayload {
  trackTitle: string;
  trackArtist: string;
  currentLine: string;
  nextLine: string;
  isPlaying: boolean;
  accentColor: string;
  locked: boolean;
  fontSize: number;
}

export interface CloudAccountInfo {
  userId: string;
  email: string;
  displayName: string;
  lastSyncedAtMs: number;
}

export const DEFAULT_SETTINGS: AppSettings = {
  themeMode: 'SYSTEM',
  maxCacheMb: 1024,
  cacheWhileStreaming: true,
  eqPreset: 'PURE',
  activeOnlinePluginId: null,
  updateCheckUrl: 'https://api.github.com/repos/fangxiaotongKK/mk-music/releases/latest',
  localFolderFilter: [],
  localFolderUris: [],
  autoBackupUri: null,
  closeToTray: true,
  desktopLyricsEnabled: false,
  desktopLyricsLocked: false,
  desktopLyricsFontSize: 28,
  volume: 0.85
};

export const DEFAULT_STORE: PersistedStore = {
  settings: DEFAULT_SETTINGS,
  favoriteIds: [],
  favoriteRadioIds: [],
  historyIds: [],
  cachedTracks: [],
  playlists: [],
  plugins: [],
  customRadios: [],
  lastPlayback: {
    queue: [],
    currentIndex: -1,
    positionMs: 0,
    playMode: 'LOOP_ALL'
  }
};
