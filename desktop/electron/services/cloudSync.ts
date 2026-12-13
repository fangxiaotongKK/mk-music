import fs from 'fs';
import path from 'path';
import { app } from 'electron';
import type {
  CloudAccountInfo,
  InstalledPlugin,
  PersistedStore,
  RadioStation,
  Track,
  UserPlaylist
} from '../../shared/types';
import { canonicalScriptUrl } from './pluginEngine';

const SUPABASE_URL = 'https://xixmetnnxdayxbfyncyk.supabase.co';
const SUPABASE_KEY = 'sb_publishable_dY2eLdX38Q57Snyx9tFZ8A_fOIH8_8-';

interface StoredCloudSession {
  userId: string;
  email: string;
  displayName: string;
  accessToken: string;
  refreshToken: string;
  expiresAtMs: number;
  lastSyncedAtMs: number;
}

interface CloudSyncPayload {
  favoriteIds: string[];
  favoriteRadioIds: string[];
  historyIds?: string[];
  playlists: UserPlaylist[];
  cachedTracks: Track[];
  plugins: InstalledPlugin[];
  customRadios: RadioStation[];
  activeOnlinePluginId: string | null;
}

function sessionFilePath(): string {
  return path.join(app.getPath('userData'), 'mk_cloud_session_v1.json');
}

function loadRawSession(): StoredCloudSession | null {
  try {
    const file = sessionFilePath();
    if (!fs.existsSync(file)) return null;
    const data = JSON.parse(fs.readFileSync(file, 'utf8'));
    if (!data?.userId || !data?.accessToken || !data?.refreshToken) return null;
    return data as StoredCloudSession;
  } catch {
    return null;
  }
}

function saveRawSession(session: StoredCloudSession | null): void {
  const file = sessionFilePath();
  if (!session) {
    try {
      if (fs.existsSync(file)) fs.unlinkSync(file);
    } catch {
      // ignore
    }
    return;
  }
  fs.mkdirSync(path.dirname(file), { recursive: true });
  const tmp = file + '.tmp';
  fs.writeFileSync(tmp, JSON.stringify(session), 'utf8');
  fs.renameSync(tmp, file);
}

function toPublicAccount(s: StoredCloudSession | null): CloudAccountInfo | null {
  if (!s) return null;
  return {
    userId: s.userId,
    email: s.email,
    displayName: s.displayName,
    lastSyncedAtMs: s.lastSyncedAtMs
  };
}

function normalizeEmail(raw: string): string {
  const trimmed = raw.trim().toLowerCase();
  if (!trimmed) return '';
  if (trimmed.includes('@')) return trimmed;
  // Allow clean username-only sign-up/sign-in without forcing an email domain!
  const safeUser = trimmed.replace(/[^a-z0-9._-]/g, '');
  return safeUser ? `${safeUser}@mk.music` : '';
}

function displayNameFromEmail(email: string): string {
  return email.endsWith('@mk.music') ? email.slice(0, -'@mk.music'.length) : email;
}

function translateAuthError(raw: string): string {
  const low = raw.toLowerCase();
  if (low.includes('invalid login credentials')) return '账号或密码错误';
  if (low.includes('user already registered') || low.includes('already been registered'))
    return '该账号已注册，请直接登录';
  if (low.includes('password should be at least')) return '密码至少需要 6 位';
  if (low.includes('unable to validate email') || low.includes('invalid format'))
    return '账号格式不正确（请输入字母数字用户名或邮箱）';
  if (low.includes('rate limit') || low.includes('too many requests'))
    return '操作过于频繁，请稍后再试';
  if (low.includes('email not confirmed')) return '该邮箱尚未验证';
  return raw || '请求失败，请检查网络';
}

async function fetchJson(
  url: string,
  init: RequestInit,
  timeoutMs = 12000
): Promise<{ status: number; data: any }> {
  const ctrl = new AbortController();
  const timer = setTimeout(() => ctrl.abort(), timeoutMs);
  try {
    const resp = await fetch(url, { ...init, signal: ctrl.signal });
    const text = await resp.text();
    let data: any = null;
    try {
      data = text ? JSON.parse(text) : null;
    } catch {
      data = text;
    }
    return { status: resp.status, data };
  } finally {
    clearTimeout(timer);
  }
}

export function getCloudAccount(): CloudAccountInfo | null {
  return toPublicAccount(loadRawSession());
}

export async function cloudSignUp(
  account: string,
  password: string
): Promise<{ ok: boolean; account?: CloudAccountInfo; error?: string }> {
  const email = normalizeEmail(account);
  if (!email) return { ok: false, error: '请输入用户名（字母/数字）或邮箱' };
  if (password.length < 6) return { ok: false, error: '密码至少需要 6 位' };

  try {
    const { status, data } = await fetchJson(`${SUPABASE_URL}/auth/v1/signup`, {
      method: 'POST',
      headers: {
        apikey: SUPABASE_KEY,
        'Content-Type': 'application/json'
      },
      body: JSON.stringify({ email, password })
    });

    if (status >= 400 || !data?.access_token || !data?.user?.id) {
      const msg = data?.msg || data?.error_description || data?.message || `注册失败 (${status})`;
      return { ok: false, error: translateAuthError(String(msg)) };
    }

    const session: StoredCloudSession = {
      userId: String(data.user.id),
      email,
      displayName: displayNameFromEmail(email),
      accessToken: String(data.access_token),
      refreshToken: String(data.refresh_token),
      expiresAtMs: Date.now() + Number(data.expires_in || 3600) * 1000,
      lastSyncedAtMs: 0
    };
    saveRawSession(session);
    return { ok: true, account: toPublicAccount(session)! };
  } catch {
    return { ok: false, error: '无法连接云端服务，请检查网络' };
  }
}

export async function cloudSignIn(
  account: string,
  password: string
): Promise<{ ok: boolean; account?: CloudAccountInfo; error?: string }> {
  const email = normalizeEmail(account);
  if (!email) return { ok: false, error: '请输入用户名或邮箱' };
  if (!password) return { ok: false, error: '请输入密码' };

  try {
    const { status, data } = await fetchJson(`${SUPABASE_URL}/auth/v1/token?grant_type=password`, {
      method: 'POST',
      headers: {
        apikey: SUPABASE_KEY,
        'Content-Type': 'application/json'
      },
      body: JSON.stringify({ email, password })
    });

    if (status >= 400 || !data?.access_token || !data?.user?.id) {
      const msg = data?.msg || data?.error_description || data?.message || `登录失败 (${status})`;
      return { ok: false, error: translateAuthError(String(msg)) };
    }

    const session: StoredCloudSession = {
      userId: String(data.user.id),
      email,
      displayName: displayNameFromEmail(email),
      accessToken: String(data.access_token),
      refreshToken: String(data.refresh_token),
      expiresAtMs: Date.now() + Number(data.expires_in || 3600) * 1000,
      lastSyncedAtMs: 0
    };
    saveRawSession(session);
    return { ok: true, account: toPublicAccount(session)! };
  } catch {
    return { ok: false, error: '无法连接云端服务，请检查网络' };
  }
}

export function cloudSignOut(): void {
  saveRawSession(null);
}

async function ensureFreshSession(): Promise<StoredCloudSession | null> {
  const current = loadRawSession();
  if (!current) return null;
  // Refresh if token expires within 2 minutes
  if (Date.now() < current.expiresAtMs - 120_000) return current;

  try {
    const { status, data } = await fetchJson(`${SUPABASE_URL}/auth/v1/token?grant_type=refresh_token`, {
      method: 'POST',
      headers: {
        apikey: SUPABASE_KEY,
        'Content-Type': 'application/json'
      },
      body: JSON.stringify({ refresh_token: current.refreshToken })
    });
    if (status < 400 && data?.access_token && data?.refresh_token) {
      const updated: StoredCloudSession = {
        ...current,
        accessToken: String(data.access_token),
        refreshToken: String(data.refresh_token),
        expiresAtMs: Date.now() + Number(data.expires_in || 3600) * 1000
      };
      saveRawSession(updated);
      return updated;
    }
    // Refresh token revoked/expired
    if (status === 400 || status === 401) {
      saveRawSession(null);
      return null;
    }
  } catch {
    // Transient network error: keep existing session
  }
  return current;
}

function buildSyncPayload(store: PersistedStore): CloudSyncPayload {
  // Keep all tracks referenced by favorites, playlists, or recent play history + up to 150 extra metadata
  const neededIds = new Set<string>([...store.favoriteIds, ...store.historyIds.slice(0, 200)]);
  for (const pl of store.playlists) {
    for (const id of pl.trackIds) neededIds.add(id);
  }
  const essential: Track[] = [];
  const extras: Track[] = [];
  for (const t of store.cachedTracks) {
    if (t.sourceType === 'LOCAL') continue;
    if (neededIds.has(t.id)) essential.push(t);
    else if (extras.length < 150) extras.push(t);
  }

  return {
    favoriteIds: store.favoriteIds,
    favoriteRadioIds: store.favoriteRadioIds,
    historyIds: store.historyIds.slice(0, 200),
    playlists: store.playlists,
    cachedTracks: [...essential, ...extras],
    plugins: store.plugins,
    customRadios: store.customRadios,
    activeOnlinePluginId: store.settings.activeOnlinePluginId
  };
}

function unionMergeWithCloud(local: PersistedStore, cloud: Partial<CloudSyncPayload>): PersistedStore {
  const cFavs = Array.isArray(cloud.favoriteIds) ? cloud.favoriteIds : [];
  const cFavRadios = Array.isArray(cloud.favoriteRadioIds) ? cloud.favoriteRadioIds : [];
  const cHistory = Array.isArray(cloud.historyIds) ? cloud.historyIds : [];
  const cPlaylists = Array.isArray(cloud.playlists) ? cloud.playlists : [];
  const cTracks = Array.isArray(cloud.cachedTracks) ? cloud.cachedTracks : [];
  const cPlugins = Array.isArray(cloud.plugins) ? cloud.plugins : [];
  const cRadios = Array.isArray(cloud.customRadios) ? cloud.customRadios : [];

  const favoriteIds = Array.from(new Set([...cFavs, ...local.favoriteIds]));
  const favoriteRadioIds = Array.from(new Set([...cFavRadios, ...local.favoriteRadioIds]));
  const historyIds = Array.from(new Set([...cHistory, ...local.historyIds])).slice(0, 200);

  const trackMap = new Map(local.cachedTracks.map((t) => [t.id, t]));
  for (const t of cTracks) trackMap.set(t.id, t);

  const plMap = new Map(local.playlists.map((p) => [p.id, p]));
  for (const p of cPlaylists) {
    const existing = plMap.get(p.id);
    if (existing) {
      plMap.set(p.id, {
        ...existing,
        name: p.name || existing.name,
        trackIds: Array.from(new Set([...p.trackIds, ...existing.trackIds]))
      });
    } else {
      plMap.set(p.id, p);
    }
  }

  const seenPluginKeys = new Set<string>();
  const plugins = [...cPlugins, ...local.plugins].filter((p) => {
    const key = p.sourceUrl ? canonicalScriptUrl(p.sourceUrl) : `name:${p.name.trim().toLowerCase()}`;
    if (seenPluginKeys.has(key)) return false;
    seenPluginKeys.add(key);
    return true;
  });

  const seenRadioUrls = new Set<string>();
  const customRadios = [...cRadios, ...local.customRadios].filter((r) => {
    const k = r.streamUrl.trim().toLowerCase();
    if (seenRadioUrls.has(k)) return false;
    seenRadioUrls.add(k);
    return true;
  });

  return {
    ...local,
    favoriteIds,
    favoriteRadioIds,
    historyIds,
    cachedTracks: Array.from(trackMap.values()),
    playlists: Array.from(plMap.values()),
    plugins,
    customRadios,
    settings: {
      ...local.settings,
      activeOnlinePluginId:
        local.settings.activeOnlinePluginId ??
        cloud.activeOnlinePluginId ??
        plugins.find((p) => p.enabled)?.id ??
        null
    }
  };
}

function applyCloudSnapshot(local: PersistedStore, cloud: Partial<CloudSyncPayload>): PersistedStore {
  const cTracks = Array.isArray(cloud.cachedTracks) ? cloud.cachedTracks : [];
  const trackMap = new Map(local.cachedTracks.map((t) => [t.id, t]));
  for (const t of cTracks) trackMap.set(t.id, t);

  const plugins = Array.isArray(cloud.plugins) ? cloud.plugins : local.plugins;

  return {
    ...local,
    favoriteIds: Array.isArray(cloud.favoriteIds) ? cloud.favoriteIds : local.favoriteIds,
    favoriteRadioIds: Array.isArray(cloud.favoriteRadioIds) ? cloud.favoriteRadioIds : local.favoriteRadioIds,
    historyIds: Array.isArray(cloud.historyIds) ? cloud.historyIds.slice(0, 200) : local.historyIds,
    playlists: Array.isArray(cloud.playlists) ? cloud.playlists : local.playlists,
    cachedTracks: Array.from(trackMap.values()),
    plugins,
    customRadios: Array.isArray(cloud.customRadios) ? cloud.customRadios : local.customRadios,
    settings: {
      ...local.settings,
      activeOnlinePluginId:
        cloud.activeOnlinePluginId ??
        local.settings.activeOnlinePluginId ??
        plugins.find((p) => p.enabled)?.id ??
        null
    }
  };
}

async function pushPayload(session: StoredCloudSession, store: PersistedStore): Promise<number> {
  const now = Date.now();
  const payload = buildSyncPayload(store);
  const { status, data } = await fetchJson(`${SUPABASE_URL}/rest/v1/user_sync_data?on_conflict=user_id`, {
    method: 'POST',
    headers: {
      apikey: SUPABASE_KEY,
      Authorization: `Bearer ${session.accessToken}`,
      'Content-Type': 'application/json',
      Prefer: 'resolution=merge-duplicates,return=minimal'
    },
    body: JSON.stringify({
      user_id: session.userId,
      payload,
      updated_at: now
    })
  });
  if (status >= 400) {
    throw new Error(data?.message || `同步上传失败 (${status})`);
  }
  const updated: StoredCloudSession = { ...session, lastSyncedAtMs: now };
  saveRawSession(updated);
  return now;
}

export interface CloudSyncSummaryStats {
  favs: number;
  playlists: number;
  plugins: number;
  radios: number;
}

export async function cloudInspectConflict(currentStore: PersistedStore): Promise<{
  ok: boolean;
  hasCloudData: boolean;
  hasLocalData: boolean;
  cloudStats: CloudSyncSummaryStats;
  localStats: CloudSyncSummaryStats;
  error?: string;
}> {
  const localStats: CloudSyncSummaryStats = {
    favs: currentStore.favoriteIds.length,
    playlists: currentStore.playlists.length,
    plugins: currentStore.plugins.length,
    radios: currentStore.customRadios.length + currentStore.favoriteRadioIds.length
  };
  const hasLocalData =
    localStats.favs > 0 || localStats.playlists > 0 || localStats.plugins > 0 || localStats.radios > 0;
  const emptyStats: CloudSyncSummaryStats = { favs: 0, playlists: 0, plugins: 0, radios: 0 };

  const session = await ensureFreshSession();
  if (!session) {
    return { ok: false, hasCloudData: false, hasLocalData, cloudStats: emptyStats, localStats, error: '未登录' };
  }

  try {
    const { status, data } = await fetchJson(
      `${SUPABASE_URL}/rest/v1/user_sync_data?user_id=eq.${encodeURIComponent(session.userId)}&select=payload,updated_at`,
      {
        method: 'GET',
        headers: {
          apikey: SUPABASE_KEY,
          Authorization: `Bearer ${session.accessToken}`
        }
      }
    );
    if (status >= 400) {
      return { ok: false, hasCloudData: false, hasLocalData, cloudStats: emptyStats, localStats, error: `检查云端数据失败 (${status})` };
    }
    const row = Array.isArray(data) && data.length > 0 ? data[0] : null;
    const p = (row?.payload || {}) as Partial<CloudSyncPayload>;
    const cloudStats: CloudSyncSummaryStats = {
      favs: Array.isArray(p.favoriteIds) ? p.favoriteIds.length : 0,
      playlists: Array.isArray(p.playlists) ? p.playlists.length : 0,
      plugins: Array.isArray(p.plugins) ? p.plugins.length : 0,
      radios:
        (Array.isArray(p.customRadios) ? p.customRadios.length : 0) +
        (Array.isArray(p.favoriteRadioIds) ? p.favoriteRadioIds.length : 0)
    };
    const hasCloudData =
      cloudStats.favs > 0 || cloudStats.playlists > 0 || cloudStats.plugins > 0 || cloudStats.radios > 0;
    return { ok: true, hasCloudData, hasLocalData, cloudStats, localStats };
  } catch (e: any) {
    return { ok: false, hasCloudData: false, hasLocalData, cloudStats: emptyStats, localStats, error: e?.message || '网络异常' };
  }
}

export async function cloudSyncStore(
  currentStore: PersistedStore,
  mode: 'auto' | 'push' | 'merge' | 'pull' | 'overwrite' = 'auto'
): Promise<{
  ok: boolean;
  action?: 'pushed' | 'pulled' | 'merged' | 'noop';
  store?: PersistedStore;
  account?: CloudAccountInfo | null;
  error?: string;
}> {
  const session = await ensureFreshSession();
  if (!session) {
    return { ok: false, account: null, error: '未登录或登录已过期' };
  }

  try {
    if (mode === 'push') {
      await pushPayload(session, currentStore);
      return { ok: true, action: 'pushed', store: currentStore, account: getCloudAccount() };
    }

    // Ultra-lightweight `pull` mode: checks ONLY `updated_at` (~30 bytes) first, pulls payload ONLY if cloud is newer!
    if (mode === 'pull') {
      const { status: stCheck, data: dCheck } = await fetchJson(
        `${SUPABASE_URL}/rest/v1/user_sync_data?user_id=eq.${encodeURIComponent(session.userId)}&select=updated_at`,
        {
          method: 'GET',
          headers: {
            apikey: SUPABASE_KEY,
            Authorization: `Bearer ${session.accessToken}`
          }
        },
        8000
      );
      if (stCheck >= 400) return { ok: false, account: getCloudAccount() };
      const checkRow = Array.isArray(dCheck) && dCheck.length > 0 ? dCheck[0] : null;
      const cloudTs = Number(checkRow?.updated_at || 0);
      if (!checkRow || cloudTs <= session.lastSyncedAtMs) {
        return { ok: true, action: 'noop', account: getCloudAccount() };
      }
      // Cloud is newer -> fetch full payload now!
      const { status: stFull, data: dFull } = await fetchJson(
        `${SUPABASE_URL}/rest/v1/user_sync_data?user_id=eq.${encodeURIComponent(session.userId)}&select=payload,updated_at`,
        {
          method: 'GET',
          headers: {
            apikey: SUPABASE_KEY,
            Authorization: `Bearer ${session.accessToken}`
          }
        }
      );
      if (stFull >= 400) return { ok: false, account: getCloudAccount() };
      const fullRow = Array.isArray(dFull) && dFull.length > 0 ? dFull[0] : null;
      if (!fullRow?.payload) return { ok: true, action: 'noop', account: getCloudAccount() };
      const next = applyCloudSnapshot(currentStore, fullRow.payload as Partial<CloudSyncPayload>);
      saveRawSession({ ...session, lastSyncedAtMs: Number(fullRow.updated_at || cloudTs) });
      return { ok: true, action: 'pulled', store: next, account: getCloudAccount() };
    }

    // Fetch latest cloud row
    const { status, data } = await fetchJson(
      `${SUPABASE_URL}/rest/v1/user_sync_data?user_id=eq.${encodeURIComponent(session.userId)}&select=payload,updated_at`,
      {
        method: 'GET',
        headers: {
          apikey: SUPABASE_KEY,
          Authorization: `Bearer ${session.accessToken}`
        }
      }
    );

    if (status >= 400) {
      return { ok: false, account: getCloudAccount(), error: data?.message || `拉取云端数据失败 (${status})` };
    }

    const row = Array.isArray(data) && data.length > 0 ? data[0] : null;
    if (!row || !row.payload || Object.keys(row.payload).length === 0) {
      await pushPayload(session, currentStore);
      return { ok: true, action: 'pushed', store: currentStore, account: getCloudAccount() };
    }

    const cloudUpdatedAt = Number(row.updated_at || 0);
    const cloudPayload = row.payload as Partial<CloudSyncPayload>;

    if (mode === 'overwrite') {
      const overwritten = applyCloudSnapshot(currentStore, cloudPayload);
      saveRawSession({ ...session, lastSyncedAtMs: cloudUpdatedAt || Date.now() });
      return { ok: true, action: 'pulled', store: overwritten, account: getCloudAccount() };
    }

    if (mode === 'merge' || session.lastSyncedAtMs === 0) {
      // First sync on this device: union-merge local & cloud so ZERO user data is lost, then upload merged state
      const merged = unionMergeWithCloud(currentStore, cloudPayload);
      await pushPayload(session, merged);
      return { ok: true, action: 'merged', store: merged, account: getCloudAccount() };
    }

    if (cloudUpdatedAt > session.lastSyncedAtMs) {
      const next = applyCloudSnapshot(currentStore, cloudPayload);
      saveRawSession({ ...session, lastSyncedAtMs: cloudUpdatedAt });
      return { ok: true, action: 'pulled', store: next, account: getCloudAccount() };
    }

    // Local is newer or equal -> push local
    await pushPayload(session, currentStore);
    return { ok: true, action: 'pushed', store: currentStore, account: getCloudAccount() };
  } catch (e: any) {
    return { ok: false, account: getCloudAccount(), error: e?.message || '云同步失败，请稍后重试' };
  }
}
