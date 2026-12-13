import fs from 'fs';
import path from 'path';
import { app } from 'electron';
import { DEFAULT_SETTINGS, DEFAULT_STORE, type PersistedStore } from '../../shared/types';

function storeFilePath(): string {
  return path.join(app.getPath('userData'), 'mk_music_store_v1.json');
}

export function normalizeStore(raw: Partial<PersistedStore> | null | undefined): PersistedStore {
  if (!raw || typeof raw !== 'object') return structuredClone(DEFAULT_STORE);
  return {
    settings: { ...DEFAULT_SETTINGS, ...(raw.settings ?? {}) },
    favoriteIds: Array.isArray(raw.favoriteIds) ? raw.favoriteIds : [],
    favoriteRadioIds: Array.isArray(raw.favoriteRadioIds) ? raw.favoriteRadioIds : [],
    historyIds: Array.isArray(raw.historyIds) ? raw.historyIds : [],
    cachedTracks: Array.isArray(raw.cachedTracks) ? raw.cachedTracks : [],
    playlists: Array.isArray(raw.playlists) ? raw.playlists : [],
    plugins: Array.isArray(raw.plugins) ? raw.plugins : [],
    customRadios: Array.isArray(raw.customRadios) ? raw.customRadios : [],
    lastPlayback: {
      queue: Array.isArray(raw.lastPlayback?.queue) ? raw.lastPlayback.queue : [],
      currentIndex: typeof raw.lastPlayback?.currentIndex === 'number' ? raw.lastPlayback.currentIndex : -1,
      positionMs: typeof raw.lastPlayback?.positionMs === 'number' ? raw.lastPlayback.positionMs : 0,
      playMode: raw.lastPlayback?.playMode ?? 'LOOP_ALL'
    }
  };
}

export function loadStore(): PersistedStore {
  const file = storeFilePath();
  if (!fs.existsSync(file)) return structuredClone(DEFAULT_STORE);
  try {
    const text = fs.readFileSync(file, 'utf8');
    return normalizeStore(JSON.parse(text));
  } catch {
    return structuredClone(DEFAULT_STORE);
  }
}

export function saveStore(store: PersistedStore): void {
  const file = storeFilePath();
  const dir = path.dirname(file);
  fs.mkdirSync(dir, { recursive: true });
  const tmp = file + '.tmp';
  const payload = JSON.stringify(store);
  fs.writeFileSync(tmp, payload, 'utf8');
  fs.renameSync(tmp, file);

  // If user enabled an auto-sync backup file on disk, keep it mirrored atomically!
  const autoPath = store.settings.autoBackupUri;
  if (autoPath && !autoPath.startsWith('content://')) {
    try {
      const backupTmp = autoPath + '.tmp';
      fs.writeFileSync(backupTmp, serializeBackup(store), 'utf8');
      fs.renameSync(backupTmp, autoPath);
    } catch {
      // Non-fatal: disk path may be temporarily disconnected
    }
  }
}

/**
 * Produces 100% Android-compatible `PersistedStore` backup JSON
 * (Android's kotlinx.serialization `ignoreUnknownKeys = true` cleanly ignores extra desktop keys).
 */
export function serializeBackup(store: PersistedStore): string {
  return JSON.stringify(store, null, 2);
}

/**
 * Merges an Android or Desktop backup JSON cleanly into the current store without losing local items.
 */
export function mergeBackupIntoStore(
  current: PersistedStore,
  rawJson: string,
  canonicalPluginUrl: (url: string) => string
): { merged: PersistedStore; stats: { favs: number; playlists: number; plugins: number; radios: number } } {
  const parsed = normalizeStore(JSON.parse(rawJson));

  const favIds = Array.from(new Set([...parsed.favoriteIds, ...current.favoriteIds]));
  const favRadioIds = Array.from(new Set([...parsed.favoriteRadioIds, ...current.favoriteRadioIds]));
  const historyIds = Array.from(new Set([...parsed.historyIds, ...current.historyIds])).slice(0, 200);

  const trackMap = new Map(current.cachedTracks.map((t) => [t.id, t]));
  for (const t of parsed.cachedTracks) trackMap.set(t.id, t);

  const plMap = new Map(current.playlists.map((p) => [p.id, p]));
  for (const p of parsed.playlists) {
    const existing = plMap.get(p.id);
    if (existing) {
      plMap.set(p.id, {
        ...existing,
        trackIds: Array.from(new Set([...p.trackIds, ...existing.trackIds]))
      });
    } else {
      plMap.set(p.id, p);
    }
  }

  // Deduplicate plugins by canonical sourceUrl or name
  const seenPluginKeys = new Set<string>();
  const mergedPlugins = [...parsed.plugins, ...current.plugins].filter((p) => {
    const key = p.sourceUrl ? canonicalPluginUrl(p.sourceUrl) : `name:${p.name.trim().toLowerCase()}`;
    if (seenPluginKeys.has(key)) return false;
    seenPluginKeys.add(key);
    return true;
  });

  const seenRadioUrls = new Set<string>();
  const mergedRadios = [...parsed.customRadios, ...current.customRadios].filter((r) => {
    const k = r.streamUrl.trim().toLowerCase();
    if (seenRadioUrls.has(k)) return false;
    seenRadioUrls.add(k);
    return true;
  });

  const merged: PersistedStore = {
    ...current,
    favoriteIds: favIds,
    favoriteRadioIds: favRadioIds,
    historyIds,
    cachedTracks: Array.from(trackMap.values()),
    playlists: Array.from(plMap.values()),
    plugins: mergedPlugins,
    customRadios: mergedRadios,
    settings: {
      ...current.settings,
      activeOnlinePluginId:
        current.settings.activeOnlinePluginId ??
        parsed.settings.activeOnlinePluginId ??
        mergedPlugins.find((p) => p.enabled)?.id ??
        null
    }
  };

  return {
    merged,
    stats: {
      favs: parsed.favoriteIds.length,
      playlists: parsed.playlists.length,
      plugins: parsed.plugins.length,
      radios: parsed.customRadios.length
    }
  };
}
