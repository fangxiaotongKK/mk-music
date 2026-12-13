import { contextBridge, ipcRenderer } from 'electron';
import type {
  CloudAccountInfo,
  InstalledPlugin,
  LyricsSyncPayload,
  PersistedStore,
  RadioStation,
  Track
} from '../shared/types';

export const mkApi = {
  // Window
  minimize: () => ipcRenderer.send('window:minimize'),
  toggleMaximize: () => ipcRenderer.send('window:toggle-maximize'),
  closeWindow: () => ipcRenderer.send('window:close'),
  toggleAlwaysOnTop: (): Promise<boolean> => ipcRenderer.invoke('window:toggle-always-on-top'),
  onAlwaysOnTopChanged: (cb: (val: boolean) => void): (() => void) => {
    const handler = (_e: any, v: boolean) => cb(v);
    ipcRenderer.on('window:always-on-top', handler);
    return () => { ipcRenderer.removeListener('window:always-on-top', handler); };
  },
  onMaximized: (cb: (val: boolean) => void): (() => void) => {
    const handler = (_e: any, v: boolean) => cb(v);
    ipcRenderer.on('window:maximized', handler);
    return () => { ipcRenderer.removeListener('window:maximized', handler); };
  },

  // Tray & Floating Lyrics
  onTrayCommand: (cb: (cmd: string) => void): (() => void) => {
    const handler = (_e: any, cmd: string) => cb(cmd);
    ipcRenderer.on('tray:command', handler);
    return () => { ipcRenderer.removeListener('tray:command', handler); };
  },
  toggleDesktopLyrics: (show: boolean) => ipcRenderer.send('lyrics:toggle', show),
  setDesktopLyricsLock: (locked: boolean) => ipcRenderer.send('lyrics:set-lock', locked),
  setDesktopLyricsFontSize: (size: number) => ipcRenderer.send('lyrics:set-font-size', size),
  syncDesktopLyrics: (payload: LyricsSyncPayload) => ipcRenderer.send('lyrics:sync', payload),
  sendLyricsCommand: (cmd: string) => ipcRenderer.send('lyrics:command', cmd),
  getLyricsState: () => ipcRenderer.invoke('lyrics:get-state'),
  onLyricsUpdate: (cb: (payload: LyricsSyncPayload) => void): (() => void) => {
    const handler = (_e: any, p: LyricsSyncPayload) => cb(p);
    ipcRenderer.on('lyrics:update', handler);
    return () => { ipcRenderer.removeListener('lyrics:update', handler); };
  },
  onLyricsStateChanged: (cb: (st: { enabled: boolean; locked: boolean }) => void): (() => void) => {
    const handler = (_e: any, st: { enabled: boolean; locked: boolean }) => cb(st);
    ipcRenderer.on('lyrics:state-changed', handler);
    return () => { ipcRenderer.removeListener('lyrics:state-changed', handler); };
  },

  // Storage & Android-compatible Backup
  loadStore: (): Promise<PersistedStore> => ipcRenderer.invoke('store:load'),
  saveStore: (store: PersistedStore): Promise<boolean> => ipcRenderer.invoke('store:save', store),
  exportBackup: (store: PersistedStore): Promise<{ ok: boolean; path: string | null }> =>
    ipcRenderer.invoke('backup:export', store),
  importBackup: (): Promise<{
    ok: boolean;
    store?: PersistedStore;
    stats?: { favs: number; playlists: number; plugins: number; radios: number };
    error?: string;
  }> => ipcRenderer.invoke('backup:import'),

  // Local Music
  pickLocalFolder: (): Promise<string | null> => ipcRenderer.invoke('local:pick-folder'),
  scanLocalFolders: (folders: string[]): Promise<Track[]> => ipcRenderer.invoke('local:scan', folders),
  loadLocalLyrics: (localPath: string | null) => ipcRenderer.invoke('local:lyrics', localPath),
  localAudioUrl: (filePath: string) => `mkfile://audio/?path=${encodeURIComponent(filePath)}`,

  // Catalog
  fetchTags: (pluginId: string) => ipcRenderer.invoke('catalog:tags', pluginId),
  fetchPlaylists: (tagId: string, pluginId: string) => ipcRenderer.invoke('catalog:playlists', tagId, pluginId),
  fetchPlaylistTracks: (playlistId: string, pluginId: string, sourceKey: string) =>
    ipcRenderer.invoke('catalog:playlist-tracks', playlistId, pluginId, sourceKey),
  fetchAlbumTracks: (albumId: string, pluginId: string, sourceKey: string) =>
    ipcRenderer.invoke('catalog:album-tracks', albumId, pluginId, sourceKey),
  fetchHotCharts: (pluginId: string) => ipcRenderer.invoke('catalog:charts', pluginId),
  searchCatalog: (query: string, pluginId: string, sources: string[]) =>
    ipcRenderer.invoke('catalog:search', query, pluginId, sources),
  fetchOnlineLyrics: (track: Track) => ipcRenderer.invoke('catalog:lyrics', track),
  fetchTrackCover: (track: Track): Promise<string | null> => ipcRenderer.invoke('catalog:cover', track),

  // Plugins
  pickPluginFile: (): Promise<InstalledPlugin | null> => ipcRenderer.invoke('plugin:pick-file'),
  importPluginsFromUrl: (url: string): Promise<InstalledPlugin[]> => ipcRenderer.invoke('plugin:import-url', url),
  onPluginImportProgress: (cb: (status: string) => void): (() => void) => {
    const handler = (_e: any, s: string) => cb(s);
    ipcRenderer.on('plugin:import-progress', handler);
    return () => { ipcRenderer.removeListener('plugin:import-progress', handler); };
  },
  testPlugin: (plugin: InstalledPlugin): Promise<{ alive: boolean; detail: string }> =>
    ipcRenderer.invoke('plugin:test', plugin),
  resolvePlayableUrl: (plugin: InstalledPlugin, track: Track, verify = false) =>
    ipcRenderer.invoke('plugin:resolve', plugin, track, verify),

  // Radios & Podcasts
  enrichRadios: (stations: RadioStation[]): Promise<RadioStation[]> => ipcRenderer.invoke('radio:enrich', stations),
  fetchPodcastEpisodes: (station: RadioStation) => ipcRenderer.invoke('radio:episodes', station),
  fetchCnDirectory: (existingUrls: string[], existingNames: string[]): Promise<RadioStation[]> =>
    ipcRenderer.invoke('radio:cn-dir', existingUrls, existingNames),
  searchOnlinePodcasts: (query: string) => ipcRenderer.invoke('radio:search-podcasts', query),

  // Cloud Account & Sync
  getCloudAccount: (): Promise<CloudAccountInfo | null> => ipcRenderer.invoke('cloud:get-account'),
  cloudSignUp: (
    account: string,
    password: string
  ): Promise<{ ok: boolean; account?: CloudAccountInfo; error?: string }> =>
    ipcRenderer.invoke('cloud:sign-up', account, password),
  cloudSignIn: (
    account: string,
    password: string
  ): Promise<{ ok: boolean; account?: CloudAccountInfo; error?: string }> =>
    ipcRenderer.invoke('cloud:sign-in', account, password),
  cloudSignOut: (): Promise<boolean> => ipcRenderer.invoke('cloud:sign-out'),
  cloudInspect: (
    store: PersistedStore
  ): Promise<{
    ok: boolean;
    hasCloudData: boolean;
    hasLocalData: boolean;
    cloudStats: { favs: number; playlists: number; plugins: number; radios: number };
    localStats: { favs: number; playlists: number; plugins: number; radios: number };
    error?: string;
  }> => ipcRenderer.invoke('cloud:inspect', store),
  cloudSync: (
    store: PersistedStore,
    mode?: 'auto' | 'push' | 'merge' | 'pull' | 'overwrite'
  ): Promise<{
    ok: boolean;
    action?: 'pushed' | 'pulled' | 'merged' | 'noop';
    store?: PersistedStore;
    account?: CloudAccountInfo | null;
    error?: string;
  }> => ipcRenderer.invoke('cloud:sync', store, mode ?? 'auto'),

  openExternal: (url: string) => ipcRenderer.send('shell:open-external', url),

  // Manual In-App Update
  checkUpdate: (): Promise<{
    status: 'up-to-date' | 'available' | 'error';
    currentVersion: string;
    latestVersion?: string;
    releaseNotes?: string;
    downloadUrl?: string;
    assetName?: string;
    error?: string;
  }> => ipcRenderer.invoke('app:check-update'),
  downloadAndInstallUpdate: (
    downloadUrl: string,
    assetName: string
  ): Promise<{ ok: boolean; filePath?: string; error?: string }> =>
    ipcRenderer.invoke('app:download-update', downloadUrl, assetName),
  onUpdateProgress: (
    cb: (p: { percent: number; receivedMB: string; totalMB: string }) => void
  ): (() => void) => {
    const handler = (_e: any, p: { percent: number; receivedMB: string; totalMB: string }) => cb(p);
    ipcRenderer.on('update:progress', handler);
    return () => { ipcRenderer.removeListener('update:progress', handler); };
  }
};

contextBridge.exposeInMainWorld('mkApi', mkApi);
