import {
  app,
  BrowserWindow,
  dialog,
  ipcMain,
  Menu,
  nativeImage,
  nativeTheme,
  protocol,
  screen,
  session,
  shell,
  Tray
} from 'electron';
import fs from 'fs';
import path from 'path';
import type { InstalledPlugin, LyricsSyncPayload, PersistedStore, RadioStation, Track } from '../shared/types';
import { loadStore, mergeBackupIntoStore, saveStore, serializeBackup } from './services/storage';
import {
  enrichPodcastLatestMeta,
  fetchDomesticCnFmDirectory,
  fetchPodcastEpisodes,
  searchOnlinePodcasts
} from './services/radioService';
import {
  cloudInspectConflict,
  cloudSignIn,
  cloudSignOut,
  cloudSignUp,
  cloudSyncStore,
  getCloudAccount
} from './services/cloudSync';
import {
  fetchAlbumTracks,
  fetchCategoryTags,
  fetchHotCharts,
  fetchOnlineLyrics,
  fetchPlaylistsByTag,
  fetchPlaylistTracks,
  fetchTrackCover,
  searchCatalog
} from './services/catalogClient';
import {
  canonicalScriptUrl,
  deduplicatePlugins,
  importPluginsFromUrl,
  inspectAndBuildPlugin,
  resolvePlayableUrl,
  testPluginAlive
} from './services/pluginEngine';
import { loadLocalSidecarLyrics, scanLocalFolders } from './services/localScanner';

// Register custom local-audio protocol with streaming + range support
protocol.registerSchemesAsPrivileged([
  {
    scheme: 'mkfile',
    privileges: { standard: true, secure: true, supportFetchAPI: true, stream: true }
  }
]);

let mainWin: BrowserWindow | null = null;
let lyricsWin: BrowserWindow | null = null;
let tray: Tray | null = null;
let isQuitting = false;
let currentStore: PersistedStore = loadStore();
let lastLyricsState: LyricsSyncPayload = {
  trackTitle: 'MK音乐',
  trackArtist: '',
  currentLine: '聆听此刻',
  nextLine: '',
  isPlaying: false,
  accentColor: '#7B93B0',
  locked: false,
  fontSize: 28
};

const isDev = Boolean(process.env.VITE_DEV_SERVER_URL);

function assetIconPath(file = 'icon.png'): string {
  const unpacked = path.join(process.resourcesPath || '', 'app.asar.unpacked', 'assets', file);
  if (fs.existsSync(unpacked)) return unpacked;
  return path.join(__dirname, '..', 'assets', file);
}

function loadAppIconImage(): Electron.NativeImage {
  // Load full high-DPI PNG via buffer so Electron/Windows NEVER picks a tiny 16x16 frame or fails inside app.asar!
  try {
    const pngBuf = fs.readFileSync(assetIconPath('icon.png'));
    const img = nativeImage.createFromBuffer(pngBuf);
    if (!img.isEmpty()) return img;
  } catch {
    // fallback below
  }
  return nativeImage.createFromPath(assetIconPath('icon.png'));
}

function getRendererEntryUrl(hashRoute = ''): string {
  if (isDev && process.env.VITE_DEV_SERVER_URL) {
    return `${process.env.VITE_DEV_SERVER_URL}${hashRoute}`;
  }
  const indexPath = path.join(__dirname, '..', 'dist', 'index.html');
  return `file://${indexPath.replace(/\\/g, '/')}${hashRoute}`;
}

function setupLocalFileProtocol(): void {
  protocol.handle('mkfile', async (request) => {
    try {
      const urlObj = new URL(request.url);
      const encoded = urlObj.searchParams.get('path') || '';
      const filePath = decodeURIComponent(encoded);
      if (!filePath || !fs.existsSync(filePath)) {
        return new Response('Not found', { status: 404 });
      }
      const stat = fs.statSync(filePath);
      const ext = path.extname(filePath).toLowerCase();
      const mimeMap: Record<string, string> = {
        '.mp3': 'audio/mpeg',
        '.flac': 'audio/flac',
        '.m4a': 'audio/mp4',
        '.wav': 'audio/wav',
        '.ogg': 'audio/ogg',
        '.aac': 'audio/aac',
        '.opus': 'audio/opus'
      };
      const contentType = mimeMap[ext] || 'application/octet-stream';
      const rangeHeader = request.headers.get('range');
      if (rangeHeader) {
        const m = /bytes=(\d+)-(\d*)/.exec(rangeHeader);
        if (m) {
          const start = Number(m[1]);
          const end = m[2] ? Math.min(Number(m[2]), stat.size - 1) : stat.size - 1;
          const chunkSize = end - start + 1;
          const stream = fs.createReadStream(filePath, { start, end });
          return new Response(stream as any, {
            status: 206,
            headers: {
              'Content-Type': contentType,
              'Content-Length': String(chunkSize),
              'Content-Range': `bytes ${start}-${end}/${stat.size}`,
              'Accept-Ranges': 'bytes'
            }
          });
        }
      }
      const stream = fs.createReadStream(filePath);
      return new Response(stream as any, {
        status: 200,
        headers: {
          'Content-Type': contentType,
          'Content-Length': String(stat.size),
          'Accept-Ranges': 'bytes'
        }
      });
    } catch {
      return new Response('Error reading file', { status: 500 });
    }
  });
}

function setupNetworkHeaders(): void {
  const podcastHosts = [
    'xmcdn.com',
    'ximalaya.com',
    'wavpub.com',
    'lizhi.fm',
    'typlog.com',
    'fireside.fm',
    'xyzcdn.net',
    'vistopia.com.cn',
    'transistor.fm',
    'beehiiv.com',
    'podtrac.com',
    'chrt.fm',
    'firstory.me',
    'soundon.fm'
  ];

  // Fix 403 on Ximalaya / Wavpub podcast CDNs (including after 301/302 redirects!)
  session.defaultSession.webRequest.onBeforeSendHeaders((details, callback) => {
    const headers = { ...details.requestHeaders };
    try {
      const u = new URL(details.url);
      const host = u.host.toLowerCase();
      if (podcastHosts.some((h) => host.includes(h))) {
        headers['User-Agent'] = 'Podcasts/1690.10';
        delete headers['Referer'];
        delete headers['Origin'];
      } else if (host.includes('music.126.net') || host.includes('kuwo.cn') || host.includes('qtfm.cn') || host.includes('qingting.fm')) {
        delete headers['Origin'];
      }
    } catch {
      // ignore invalid url
    }
    callback({ requestHeaders: headers });
  });

  // Enable clean CORS for HLS (.m3u8/.ts) live Chinese FM & Canvas cover palette extraction
  session.defaultSession.webRequest.onHeadersReceived((details, callback) => {
    if (details.url.startsWith('http://') || details.url.startsWith('https://')) {
      const responseHeaders = { ...details.responseHeaders };
      delete responseHeaders['access-control-allow-origin'];
      delete responseHeaders['Access-Control-Allow-Origin'];
      responseHeaders['Access-Control-Allow-Origin'] = ['*'];
      callback({ responseHeaders });
      return;
    }
    callback({ responseHeaders: details.responseHeaders });
  });
}

function createMainWindow(): void {
  const appIcon = loadAppIconImage();
  mainWin = new BrowserWindow({
    width: 1080,
    height: 720,
    minWidth: 920,
    minHeight: 620,
    frame: false,
    titleBarStyle: 'hidden',
    backgroundColor: nativeTheme.shouldUseDarkColors ? '#0C0D10' : '#E4E7EC',
    icon: appIcon,
    show: false,
    webPreferences: {
      preload: path.join(__dirname, 'preload.cjs'),
      contextIsolation: true,
      nodeIntegration: false,
      webSecurity: true
    }
  });
  if (process.platform === 'win32' && !appIcon.isEmpty()) {
    mainWin.setIcon(appIcon);
  }

  mainWin.loadURL(getRendererEntryUrl(''));
  mainWin.once('ready-to-show', () => {
    if (process.platform === 'win32' && !appIcon.isEmpty()) {
      mainWin?.setIcon(appIcon);
    }
    mainWin?.show();
  });

  mainWin.on('close', (e) => {
    if (!isQuitting && currentStore.settings.closeToTray !== false) {
      e.preventDefault();
      mainWin?.hide();
    }
  });

  mainWin.on('maximize', () => mainWin?.webContents.send('window:maximized', true));
  mainWin.on('unmaximize', () => mainWin?.webContents.send('window:maximized', false));

  mainWin.on('closed', () => {
    mainWin = null;
  });
}

function createOrToggleLyricsWindow(show: boolean): void {
  if (!show) {
    if (lyricsWin && !lyricsWin.isDestroyed()) {
      lyricsWin.hide();
    }
    currentStore.settings.desktopLyricsEnabled = false;
    saveStore(currentStore);
    rebuildTrayMenu();
    mainWin?.webContents.send('lyrics:state-changed', {
      enabled: false,
      locked: Boolean(currentStore.settings.desktopLyricsLocked)
    });
    return;
  }

  currentStore.settings.desktopLyricsEnabled = true;
  saveStore(currentStore);

  if (lyricsWin && !lyricsWin.isDestroyed()) {
    lyricsWin.showInactive();
    lyricsWin.webContents.send('lyrics:update', lastLyricsState);
    rebuildTrayMenu();
    mainWin?.webContents.send('lyrics:state-changed', {
      enabled: true,
      locked: Boolean(currentStore.settings.desktopLyricsLocked)
    });
    return;
  }

  const display = screen.getPrimaryDisplay().workArea;
  const winW = 780;
  const winH = 128;
  const x = Math.round(display.x + (display.width - winW) / 2);
  const y = Math.round(display.y + display.height - winH - 28);

  lyricsWin = new BrowserWindow({
    width: winW,
    height: winH,
    minWidth: 420,
    minHeight: 88,
    x,
    y,
    frame: false,
    transparent: true,
    hasShadow: false,
    alwaysOnTop: true,
    skipTaskbar: true,
    resizable: true,
    focusable: true,
    webPreferences: {
      preload: path.join(__dirname, 'preload.cjs'),
      contextIsolation: true,
      nodeIntegration: false
    }
  });

  lyricsWin.setAlwaysOnTop(true, 'screen-saver');
  lyricsWin.loadURL(getRendererEntryUrl('#/lyrics'));
  lyricsWin.once('ready-to-show', () => {
    if (!lyricsWin || lyricsWin.isDestroyed()) return;
    if (currentStore.settings.desktopLyricsLocked) {
      lyricsWin.setIgnoreMouseEvents(true, { forward: true });
    }
    lyricsWin.showInactive();
    lyricsWin.webContents.send('lyrics:update', lastLyricsState);
  });

  lyricsWin.on('closed', () => {
    lyricsWin = null;
  });

  rebuildTrayMenu();
  mainWin?.webContents.send('lyrics:state-changed', {
    enabled: true,
    locked: Boolean(currentStore.settings.desktopLyricsLocked)
  });
}

function setLyricsLocked(locked: boolean): void {
  currentStore.settings.desktopLyricsLocked = locked;
  lastLyricsState = { ...lastLyricsState, locked };
  saveStore(currentStore);
  if (lyricsWin && !lyricsWin.isDestroyed()) {
    lyricsWin.setIgnoreMouseEvents(locked, { forward: true });
    lyricsWin.webContents.send('lyrics:update', lastLyricsState);
  }
  mainWin?.webContents.send('lyrics:state-changed', {
    enabled: Boolean(currentStore.settings.desktopLyricsEnabled),
    locked
  });
  rebuildTrayMenu();
}

function rebuildTrayMenu(): void {
  if (!tray) return;
  const titleLabel = lastLyricsState.trackTitle
    ? `${lastLyricsState.trackTitle}${lastLyricsState.trackArtist ? ` · ${lastLyricsState.trackArtist}` : ''}`
    : 'MK音乐';
  const lyricsOn = Boolean(currentStore.settings.desktopLyricsEnabled);
  const lyricsLocked = Boolean(currentStore.settings.desktopLyricsLocked);

  const menu = Menu.buildFromTemplate([
    { label: titleLabel.slice(0, 32), enabled: false },
    { type: 'separator' },
    {
      label: lastLyricsState.isPlaying ? '暂停播放' : '继续播放',
      click: () => mainWin?.webContents.send('tray:command', 'toggle-play')
    },
    { label: '上一首', click: () => mainWin?.webContents.send('tray:command', 'prev') },
    { label: '下一首', click: () => mainWin?.webContents.send('tray:command', 'next') },
    { type: 'separator' },
    {
      label: lyricsOn ? '关闭桌面歌词' : '开启桌面歌词',
      click: () => createOrToggleLyricsWindow(!lyricsOn)
    },
    ...(lyricsOn
      ? [
          {
            label: lyricsLocked ? '解锁桌面歌词' : '锁定桌面歌词（穿透）',
            click: () => setLyricsLocked(!lyricsLocked)
          }
        ]
      : []),
    { type: 'separator' },
    {
      label: '显示主界面',
      click: () => {
        if (!mainWin) createMainWindow();
        mainWin?.show();
        mainWin?.focus();
      }
    },
    {
      label: '退出 MK音乐',
      click: () => {
        isQuitting = true;
        lyricsWin?.destroy();
        app.quit();
      }
    }
  ]);

  tray.setToolTip(`MK音乐 · ${titleLabel}`);
  tray.setContextMenu(menu);
}

function createTray(): void {
  const img = loadAppIconImage().resize({ width: 18, height: 18 });
  tray = new Tray(img);
  tray.on('click', () => {
    if (!mainWin) {
      createMainWindow();
      return;
    }
    if (mainWin.isVisible()) {
      mainWin.focus();
    } else {
      mainWin.show();
      mainWin.focus();
    }
  });
  rebuildTrayMenu();
}

function registerIpcHandlers(): void {
  // Window controls
  ipcMain.on('window:minimize', () => mainWin?.minimize());
  ipcMain.on('window:toggle-maximize', () => {
    if (!mainWin) return;
    if (mainWin.isMaximized()) mainWin.unmaximize();
    else mainWin.maximize();
  });
  ipcMain.on('window:close', () => {
    if (currentStore.settings.closeToTray !== false) {
      mainWin?.hide();
    } else {
      isQuitting = true;
      lyricsWin?.destroy();
      app.quit();
    }
  });

  // Window Always-on-Top Toggle IPC
  ipcMain.handle('window:toggle-always-on-top', () => {
    if (!mainWin) return false;
    const next = !mainWin.isAlwaysOnTop();
    mainWin.setAlwaysOnTop(next, 'normal');
    mainWin.webContents.send('window:always-on-top', next);
    return next;
  });

  // Desktop Lyrics IPC
  ipcMain.on('lyrics:toggle', (_e, show: boolean) => createOrToggleLyricsWindow(show));
  ipcMain.on('lyrics:set-lock', (_e, locked: boolean) => setLyricsLocked(locked));
  ipcMain.on('lyrics:sync', (_e, payload: LyricsSyncPayload) => {
    const titleChanged =
      payload.trackTitle !== lastLyricsState.trackTitle ||
      payload.isPlaying !== lastLyricsState.isPlaying;
    lastLyricsState = {
      ...payload,
      locked: Boolean(currentStore.settings.desktopLyricsLocked),
      fontSize: currentStore.settings.desktopLyricsFontSize ?? 28
    };
    if (lyricsWin && !lyricsWin.isDestroyed() && lyricsWin.isVisible()) {
      lyricsWin.webContents.send('lyrics:update', lastLyricsState);
    }
    if (titleChanged) rebuildTrayMenu();
  });
  ipcMain.on('lyrics:set-font-size', (_e, size: number) => {
    const clamped = Math.max(18, Math.min(44, Math.round(size)));
    currentStore.settings.desktopLyricsFontSize = clamped;
    lastLyricsState = { ...lastLyricsState, fontSize: clamped };
    saveStore(currentStore);
    if (lyricsWin && !lyricsWin.isDestroyed()) {
      lyricsWin.webContents.send('lyrics:update', lastLyricsState);
    }
  });
  ipcMain.on('lyrics:command', (_e, cmd: string) => {
    if (cmd === 'close') {
      createOrToggleLyricsWindow(false);
    } else if (cmd === 'lock') {
      setLyricsLocked(true);
    } else {
      mainWin?.webContents.send('tray:command', cmd);
    }
  });
  ipcMain.handle('lyrics:get-state', () => lastLyricsState);

  // Store & Backup (100% Android-compatible, auto-deduplicates plugins on load!)
  ipcMain.handle('store:load', () => {
    currentStore = loadStore();
    const cleaned = deduplicatePlugins(currentStore.plugins);
    if (cleaned.length !== currentStore.plugins.length) {
      currentStore = { ...currentStore, plugins: cleaned };
      saveStore(currentStore);
    }
    return currentStore;
  });
  ipcMain.handle('store:save', (_e, store: PersistedStore) => {
    currentStore = store;
    saveStore(store);
    return true;
  });
  ipcMain.handle('backup:export', async (_e, store: PersistedStore) => {
    if (!mainWin) return { ok: false, path: null };
    const dateStr = new Date().toISOString().slice(0, 10);
    const res = await dialog.showSaveDialog(mainWin, {
      title: '导出 MK音乐备份（手机与桌面端互通）',
      defaultPath: `MKMusic_Backup_${dateStr}.json`,
      filters: [{ name: 'MK音乐备份文件', extensions: ['json'] }]
    });
    if (res.canceled || !res.filePath) return { ok: false, path: null };
    fs.writeFileSync(res.filePath, serializeBackup(store), 'utf8');
    currentStore = {
      ...store,
      settings: { ...store.settings, autoBackupUri: res.filePath }
    };
    saveStore(currentStore);
    return { ok: true, path: res.filePath };
  });
  ipcMain.handle('backup:import', async () => {
    if (!mainWin) return { ok: false };
    const res = await dialog.showOpenDialog(mainWin, {
      title: '导入 MK音乐备份（兼容手机端导出的 JSON）',
      properties: ['openFile'],
      filters: [{ name: 'MK音乐备份文件', extensions: ['json'] }]
    });
    if (res.canceled || !res.filePaths[0]) return { ok: false };
    try {
      const raw = fs.readFileSync(res.filePaths[0], 'utf8');
      const { merged, stats } = mergeBackupIntoStore(currentStore, raw, canonicalScriptUrl);
      currentStore = merged;
      saveStore(currentStore);
      return { ok: true, store: currentStore, stats };
    } catch (err: any) {
      return { ok: false, error: err?.message || '备份文件格式无效' };
    }
  });

  // Local Music Folder Picker & Scanner
  ipcMain.handle('local:pick-folder', async () => {
    if (!mainWin) return null;
    const res = await dialog.showOpenDialog(mainWin, {
      title: '选择本地音乐文件夹',
      properties: ['openDirectory']
    });
    return res.canceled ? null : res.filePaths[0] ?? null;
  });
  ipcMain.handle('local:scan', async (_e, folders: string[]) => scanLocalFolders(folders));
  ipcMain.handle('local:lyrics', (_e, localPath: string | null) => loadLocalSidecarLyrics(localPath));

  // Online Catalog
  ipcMain.handle('catalog:tags', (_e, pluginId: string) => fetchCategoryTags(pluginId));
  ipcMain.handle('catalog:playlists', (_e, tagId: string, pluginId: string) => fetchPlaylistsByTag(tagId, pluginId, 16));
  ipcMain.handle('catalog:playlist-tracks', (_e, playlistId: string, pluginId: string, sourceKey: string) =>
    fetchPlaylistTracks(playlistId, pluginId, sourceKey, 1000)
  );
  ipcMain.handle('catalog:album-tracks', (_e, albumId: string, pluginId: string, sourceKey: string) =>
    fetchAlbumTracks(albumId, pluginId, sourceKey, 200)
  );
  ipcMain.handle('catalog:charts', (_e, pluginId: string) => fetchHotCharts(pluginId));
  ipcMain.handle('catalog:search', (_e, query: string, pluginId: string, sources: string[]) =>
    searchCatalog(query, pluginId, sources)
  );
  ipcMain.handle('catalog:lyrics', (_e, track: Track) => fetchOnlineLyrics(track));
  ipcMain.handle('catalog:cover', (_e, track: Track) => fetchTrackCover(track));

  // Plugin Engine
  ipcMain.handle('plugin:pick-file', async () => {
    if (!mainWin) return null;
    const res = await dialog.showOpenDialog(mainWin, {
      title: '导入本地音源脚本 (.js)',
      properties: ['openFile'],
      filters: [{ name: 'JavaScript 音源插件', extensions: ['js'] }]
    });
    if (res.canceled || !res.filePaths[0]) return null;
    const filePath = res.filePaths[0];
    const content = fs.readFileSync(filePath, 'utf8');
    return inspectAndBuildPlugin(content, path.basename(filePath), null);
  });
  ipcMain.handle('plugin:import-url', async (_e, url: string) => {
    return importPluginsFromUrl(url, (status) => {
      mainWin?.webContents.send('plugin:import-progress', status);
    });
  });
  ipcMain.handle('plugin:test', (_e, plugin: InstalledPlugin) => testPluginAlive(plugin));
  ipcMain.handle('plugin:resolve', (_e, plugin: InstalledPlugin, track: Track, verify = false) =>
    resolvePlayableUrl(plugin, track, verify)
  );

  // Radio & Podcasts
  ipcMain.handle('radio:enrich', (_e, stations: RadioStation[]) => enrichPodcastLatestMeta(stations));
  ipcMain.handle('radio:episodes', (_e, station: RadioStation) => fetchPodcastEpisodes(station, 25, false));
  ipcMain.handle('radio:cn-dir', (_e, existingUrls: string[], existingNames: string[]) =>
    fetchDomesticCnFmDirectory(existingUrls, existingNames, 100)
  );
  ipcMain.handle('radio:search-podcasts', (_e, query: string) => searchOnlinePodcasts(query, 25));

  // Cloud Account & Bidirectional Sync (Supabase)
  ipcMain.handle('cloud:get-account', () => getCloudAccount());
  ipcMain.handle('cloud:sign-up', (_e, account: string, password: string) => cloudSignUp(account, password));
  ipcMain.handle('cloud:sign-in', (_e, account: string, password: string) => cloudSignIn(account, password));
  ipcMain.handle('cloud:sign-out', () => {
    cloudSignOut();
    return true;
  });
  ipcMain.handle('cloud:inspect', (_e, store: PersistedStore) => cloudInspectConflict(store));
  ipcMain.handle('cloud:sync', async (_e, store: PersistedStore, mode: 'auto' | 'push' | 'merge' | 'pull' | 'overwrite' = 'auto') => {
    const res = await cloudSyncStore(store, mode);
    if (res.ok && res.store && res.action !== 'noop') {
      currentStore = res.store;
      saveStore(res.store);
    }
    return res;
  });

  // External link helper
  ipcMain.on('shell:open-external', (_e, url: string) => {
    if (/^https?:\/\//i.test(url)) shell.openExternal(url);
  });

  // Manual In-App Desktop Updater (checks GitHub Releases for Windows Desktop .exe only!)
  const compareSemver = (a: string, b: string): number => {
    const pa = a.split('.').map((n) => parseInt(n, 10) || 0);
    const pb = b.split('.').map((n) => parseInt(n, 10) || 0);
    for (let i = 0; i < Math.max(pa.length, pb.length); i++) {
      const diff = (pa[i] || 0) - (pb[i] || 0);
      if (diff !== 0) return diff;
    }
    return 0;
  };

  ipcMain.handle('app:check-update', async () => {
    const currentVersion = app.getVersion();
    const ctrl = new AbortController();
    const timer = setTimeout(() => ctrl.abort(), 10000);
    try {
      const resp = await fetch(
        'https://api.github.com/repos/fangxiaotongKK/mk-music/releases?per_page=15',
        {
          headers: {
            Accept: 'application/vnd.github+json',
            'User-Agent': 'MK-Music-Desktop'
          },
          signal: ctrl.signal
        }
      );
      if (!resp.ok) {
        return { status: 'error', currentVersion, error: `检查失败 (HTTP ${resp.status})` };
      }
      const releases = (await resp.json()) as any[];
      const desktopRel = (releases || []).find(
        (r) =>
          !r.draft &&
          (String(r.tag_name || '').toLowerCase().startsWith('desktop-v') ||
            (Array.isArray(r.assets) &&
              r.assets.some((a: any) => /MKMusic-Desktop.*\.exe$/i.test(String(a?.name || '')))))
      );
      if (!desktopRel) {
        return { status: 'up-to-date', currentVersion, latestVersion: currentVersion };
      }
      const exeAsset = (desktopRel.assets || []).find((a: any) =>
        /MKMusic-Desktop.*\.exe$/i.test(String(a?.name || ''))
      );
      const rawTag = String(desktopRel.tag_name || '').replace(/^desktop-v?/i, '').replace(/^v/i, '').trim();
      const latestVersion = rawTag || currentVersion;
      if (compareSemver(latestVersion, currentVersion) > 0 && exeAsset?.browser_download_url) {
        return {
          status: 'available',
          currentVersion,
          latestVersion,
          releaseNotes: String(desktopRel.body || '').trim(),
          downloadUrl: String(exeAsset.browser_download_url),
          assetName: String(exeAsset.name || `MKMusic-Desktop-v${latestVersion}-Setup.exe`)
        };
      }
      return { status: 'up-to-date', currentVersion, latestVersion };
    } catch {
      return { status: 'error', currentVersion, error: '连接更新服务失败，请稍后再试' };
    } finally {
      clearTimeout(timer);
    }
  });

  ipcMain.handle('app:download-update', async (_e, downloadUrl: string, assetName: string) => {
    const safeName = path.basename(assetName || 'MKMusic-Desktop-Setup.exe');
    const destPath = path.join(app.getPath('temp'), safeName);
    const candidates = [
      downloadUrl.startsWith('https://github.com/') ? `https://gh-proxy.org/${downloadUrl}` : downloadUrl,
      downloadUrl
    ];

    for (const url of candidates) {
      try {
        const resp = await fetch(url, {
          headers: { 'User-Agent': 'MK-Music-Desktop' },
          redirect: 'follow'
        });
        if (!resp.ok || !resp.body) continue;
        const total = Number(resp.headers.get('content-length') || 0);
        const reader = resp.body.getReader();
        const ws = fs.createWriteStream(destPath);
        let received = 0;
        let lastEmit = 0;

        while (true) {
          const { done, value } = await reader.read();
          if (done) break;
          if (value) {
            ws.write(Buffer.from(value));
            received += value.byteLength;
            const now = Date.now();
            if (now - lastEmit > 120 || (total > 0 && received >= total)) {
              lastEmit = now;
              const percent = total > 0 ? Math.min(99, Math.round((received / total) * 100)) : 0;
              mainWin?.webContents.send('update:progress', {
                percent,
                receivedMB: (received / 1048576).toFixed(1),
                totalMB: total > 0 ? (total / 1048576).toFixed(1) : ''
              });
            }
          }
        }
        await new Promise<void>((resolve, reject) => {
          ws.end(() => resolve());
          ws.on('error', reject);
        });
        mainWin?.webContents.send('update:progress', {
          percent: 100,
          receivedMB: (received / 1048576).toFixed(1),
          totalMB: (received / 1048576).toFixed(1)
        });
        await shell.openPath(destPath);
        return { ok: true, filePath: destPath };
      } catch {
        // try next mirror
      }
    }
    return { ok: false, error: '下载更新失败，请检查网络连接' };
  });
}

if (process.platform === 'win32') {
  // Only bind the installed AUMID when running outside a portable `win-unpacked` build so Windows Taskbar
  // never overrides a fresh portable exe's icon with an older installed Start Menu shortcut's cached icon!
  const exeLower = process.execPath.toLowerCase();
  if (!exeLower.includes('win-unpacked')) {
    app.setAppUserModelId('com.mk.music.desktop');
  }
}

const gotLock = app.requestSingleInstanceLock();
if (!gotLock) {
  app.quit();
} else {
  app.on('second-instance', () => {
    if (mainWin) {
      if (mainWin.isMinimized()) mainWin.restore();
      mainWin.show();
      mainWin.focus();
    }
  });

  app.whenReady().then(() => {
    setupLocalFileProtocol();
    setupNetworkHeaders();
    registerIpcHandlers();
    createMainWindow();
    createTray();
    if (currentStore.settings.desktopLyricsEnabled) {
      createOrToggleLyricsWindow(true);
    }
  });

  app.on('before-quit', () => {
    isQuitting = true;
  });

  app.on('window-all-closed', () => {
    if (process.platform !== 'darwin' && isQuitting) {
      app.quit();
    }
  });
}
