import type {
  LyricLine,
  OnlineAlbum,
  OnlineChart,
  OnlinePlaylist,
  OnlineZoneTag,
  Track
} from '../../shared/types';

const UA =
  'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36';

async function httpGet(url: string, headers: Record<string, string> = {}, timeoutMs = 7000): Promise<string> {
  const ctrl = new AbortController();
  const timer = setTimeout(() => ctrl.abort(), timeoutMs);
  try {
    const resp = await fetch(url, {
      signal: ctrl.signal,
      redirect: 'follow',
      headers: { 'User-Agent': UA, ...headers }
    });
    if (!resp.ok) return '';
    return await resp.text();
  } catch {
    return '';
  } finally {
    clearTimeout(timer);
  }
}

async function httpPostForm(
  url: string,
  form: Record<string, string>,
  headers: Record<string, string> = {},
  timeoutMs = 7000
): Promise<string> {
  const ctrl = new AbortController();
  const timer = setTimeout(() => ctrl.abort(), timeoutMs);
  try {
    const body = new URLSearchParams(form);
    const resp = await fetch(url, {
      method: 'POST',
      signal: ctrl.signal,
      redirect: 'follow',
      headers: {
        'User-Agent': UA,
        'Content-Type': 'application/x-www-form-urlencoded',
        ...headers
      },
      body
    });
    if (!resp.ok) return '';
    return await resp.text();
  } catch {
    return '';
  } finally {
    clearTimeout(timer);
  }
}

function cleanHtml(s: unknown): string {
  return String(s ?? '')
    .replace(/&nbsp;/g, ' ')
    .replace(/&amp;/g, '&')
    .replace(/&lt;/g, '<')
    .replace(/&gt;/g, '>')
    .replace(/&quot;/g, '"')
    .replace(/&#39;/g, "'")
    .trim();
}

function upgradeCoverUrl(raw: unknown): string | null {
  let s = String(raw ?? '').trim();
  if (!/^https?:\/\//i.test(s)) return null;
  // IMPORTANT: `kwcdn.kuwo.cn` / `sycdn.kuwo.cn` do NOT support HTTPS (SSL handshake fails)!
  // Only upgrade `music.126.net` and `img4.kuwo.cn` to HTTPS.
  if (s.includes('music.126.net')) {
    s = s.replace(/^http:\/\//i, 'https://');
    if (!s.includes('param=')) return `${s}?param=500y500`;
    return s;
  }
  if (s.includes('img4.kuwo.cn')) {
    s = s.replace(/^http:\/\//i, 'https://');
    if (/\/(70|100|120|150|240|300)\//.test(s)) {
      return s.replace(/\/(70|100|120|150|240|300)\//, '/500/');
    }
  }
  return s;
}

function formatMinSec(sec: number): string {
  const s = Math.max(0, Math.floor(sec));
  const m = Math.floor(s / 60);
  const r = s % 60;
  return `${String(m).padStart(2, '0')}:${String(r).padStart(2, '0')}`;
}

function buildLxMusicInfoJson(
  source: string,
  songmid: string,
  name: string,
  singer: string,
  album: string,
  durationSec: number
): string {
  return JSON.stringify({
    songmid,
    id: `${source}_${songmid}`,
    musicrid: `MUSIC_${songmid}`,
    hash: songmid,
    copyrightId: songmid,
    name,
    title: name,
    singer,
    artist: singer,
    albumName: album,
    album,
    albumId: '',
    source,
    interval: formatMinSec(durationSec),
    _types: { '128k': { size: '' }, '320k': { size: '' }, flac: { size: '' } },
    types: [
      { type: '128k', size: '' },
      { type: '320k', size: '' },
      { type: 'flac', size: '' }
    ]
  });
}

function parseKwMusicList(list: any[], pluginId: string): Track[] {
  const out: Track[] = [];
  for (const o of list) {
    const id = String(o?.id ?? '').replace(/^MUSIC_/, '').trim();
    const name = cleanHtml(o?.name);
    if (!id || !name) continue;
    const artist = cleanHtml(o?.artist).replace(/&/g, ' / ') || '未知歌手';
    const album = cleanHtml(o?.album);
    const durSec = Number(o?.song_duration || o?.duration || 0);
    const picRaw =
      o?.pic ||
      o?.albumpic ||
      (o?.web_albumpic_short ? `https://img4.kuwo.cn/star/albumcover/${o.web_albumpic_short}` : '');
    const artworkUri = upgradeCoverUrl(picRaw);

    out.push({
      id: `kw_${id}`,
      title: name,
      artist,
      album,
      durationMs: durSec * 1000,
      artworkUri,
      streamUri: null,
      localPath: null,
      sourceType: 'PLUGIN_LX',
      pluginId,
      pluginSourceKey: 'kw',
      rawExtraJson: buildLxMusicInfoJson('kw', id, name, artist, album, durSec),
      mimeType: null,
      qualityLabel: '在线 · KW',
      isLiveStream: false
    });
  }
  return out;
}

function parseWySongsArray(songs: any[], pluginId: string): Track[] {
  const out: Track[] = [];
  for (const s of songs) {
    const id = Number(s?.id || 0);
    const name = String(s?.name || '').trim();
    if (!id || !name) continue;
    const artists =
      Array.isArray(s?.ar)
        ? s.ar
            .map((a: any) => String(a?.name || '').trim())
            .filter(Boolean)
            .join(' / ') || '未知歌手'
        : '未知歌手';
    const album = String(s?.al?.name || '');
    const artworkUri = upgradeCoverUrl(s?.al?.picUrl);
    const durMs = Number(s?.dt || 0);

    out.push({
      id: `wy_${id}`,
      title: name,
      artist: artists,
      album,
      durationMs: durMs,
      artworkUri,
      streamUri: null,
      localPath: null,
      sourceType: 'PLUGIN_LX',
      pluginId,
      pluginSourceKey: 'wy',
      rawExtraJson: buildLxMusicInfoJson('wy', String(id), name, artists, album, durMs / 1000),
      mimeType: null,
      qualityLabel: '在线 · WY',
      isLiveStream: false
    });
  }
  return out;
}

export async function fetchCategoryTags(pluginId: string): Promise<OnlineZoneTag[]> {
  const defaults: OnlineZoneTag[] = [
    { id: 'hot', name: '精选', pluginId },
    { id: '1265', name: '经典', pluginId },
    { id: '2200', name: '情歌', pluginId },
    { id: '146', name: '伤感', pluginId },
    { id: '62', name: '解压', pluginId },
    { id: '58', name: '励志', pluginId },
    { id: '1', name: 'DJ', pluginId }
  ];
  try {
    const body = await httpGet(
      'http://wapi.kuwo.cn/api/pc/classify/playlist/getTagList?cmd=rcm_keyword_playlist&user=0&prod=kwplayer_pc_9.0.5.0&vipver=9.0.5.0&source=kwplayer_pc_9.0.5.0&loginUid=0&loginSid=0&appUid=76039576'
    );
    const groups = JSON.parse(body)?.data;
    if (!Array.isArray(groups)) return defaults;
    const res: OnlineZoneTag[] = [{ id: 'hot', name: '精选', pluginId }];
    const seen = new Set(['精选']);
    for (const g of groups) {
      const items = g?.data;
      if (!Array.isArray(items)) continue;
      for (const item of items) {
        if (String(item?.digest) !== '10000') continue;
        const id = String(item?.id || '').trim();
        const name = String(item?.name || '').trim();
        if (id && name && !seen.has(name)) {
          seen.add(name);
          res.push({ id, name, pluginId });
        }
        if (res.length >= 16) break;
      }
      if (res.length >= 16) break;
    }
    return res.length > 1 ? res : defaults;
  } catch {
    return defaults;
  }
}

export async function fetchPlaylistsByTag(
  tagId: string,
  pluginId: string,
  limit = 16
): Promise<OnlinePlaylist[]> {
  try {
    const url =
      !tagId || tagId === 'hot'
        ? `http://wapi.kuwo.cn/api/pc/classify/playlist/getRcmPlayList?loginUid=0&loginSid=0&appUid=76039576&pn=1&rn=${limit}&order=hot`
        : `http://wapi.kuwo.cn/api/pc/classify/playlist/getTagPlayList?loginUid=0&loginSid=0&appUid=76039576&pn=1&rn=${limit}&id=${tagId}`;
    const body = await httpGet(url);
    const dataArr = JSON.parse(body)?.data?.data;
    if (!Array.isArray(dataArr)) return [];
    const out: OnlinePlaylist[] = [];
    for (const o of dataArr) {
      const id = String(o?.id || '').trim();
      const title = String(o?.name || '').trim();
      if (!id || !title) continue;
      out.push({
        id,
        title,
        subtitle: String(o?.uname || `${o?.total || '30'} 首精选`),
        coverUrl: upgradeCoverUrl(o?.img),
        pluginId,
        sourceKey: 'kw'
      });
    }
    return out;
  } catch {
    return [];
  }
}

export async function fetchPlaylistTracks(
  playlistId: string,
  pluginId: string,
  sourceKey = 'kw',
  limit = 1000
): Promise<Track[]> {
  if (sourceKey.toLowerCase() === 'wy') {
    try {
      const body = await httpGet(`https://music.163.com/api/v6/playlist/detail?id=${playlistId}&n=${limit}`, {
        Referer: 'https://music.163.com/'
      });
      const pl = JSON.parse(body)?.playlist;
      if (!pl) return [];
      const initial = Array.isArray(pl.tracks) ? parseWySongsArray(pl.tracks, pluginId) : [];
      const trackIds: number[] = Array.isArray(pl.trackIds)
        ? pl.trackIds
            .slice(0, limit)
            .map((x: any) => Number(x?.id || 0))
            .filter((n: number) => n > 0)
        : [];
      if (trackIds.length <= initial.length) return initial.slice(0, limit);

      const byId = new Map<number, Track>();
      for (const t of initial) {
        const nid = Number(t.id.replace(/^wy_/, ''));
        if (nid) byId.set(nid, t);
      }
      const missing = trackIds.filter((id) => !byId.has(id));
      const chunks: number[][] = [];
      for (let i = 0; i < missing.length; i += 300) chunks.push(missing.slice(i, i + 300));

      const batches = await Promise.all(
        chunks.map(async (chunk) => {
          try {
            const c = JSON.stringify(chunk.map((id) => ({ id })));
            const res = await httpPostForm(
              'https://music.163.com/api/v3/song/detail',
              { c },
              { Referer: 'https://music.163.com/' }
            );
            const songs = JSON.parse(res)?.songs;
            return Array.isArray(songs) ? parseWySongsArray(songs, pluginId) : [];
          } catch {
            return [];
          }
        })
      );
      for (const t of batches.flat()) {
        const nid = Number(t.id.replace(/^wy_/, ''));
        if (nid) byId.set(nid, t);
      }
      const ordered = trackIds.map((id) => byId.get(id)).filter(Boolean) as Track[];
      return ordered.length > 0 ? ordered : initial;
    } catch {
      return [];
    }
  }

  // Kuwo full paginated playlist fetch (100 per page up to 10 pages = 1,000 tracks)
  try {
    const pageSize = 100;
    const firstBody = await httpGet(
      `http://nplserver.kuwo.cn/pl.svc?op=getlistinfo&pid=${playlistId}&pn=0&rn=${pageSize}&encode=utf8&keyset=pl2012&identity=kuwo&pcmp4=1&vipver=MUSIC_9.0.5.0_W1&newver=1`
    );
    const root = JSON.parse(firstBody);
    const total = Number(root?.total || 0);
    const firstList = Array.isArray(root?.musiclist) ? parseKwMusicList(root.musiclist, pluginId) : [];
    const target = Math.min(Math.max(total, firstList.length), limit);
    if (firstList.length >= target || firstList.length < pageSize) {
      return firstList.slice(0, limit);
    }
    const pages = Math.min(Math.ceil(target / pageSize), 10);
    const extras = await Promise.all(
      Array.from({ length: pages - 1 }, (_, i) => i + 1).map(async (pn) => {
        try {
          const b = await httpGet(
            `http://nplserver.kuwo.cn/pl.svc?op=getlistinfo&pid=${playlistId}&pn=${pn}&rn=${pageSize}&encode=utf8&keyset=pl2012&identity=kuwo&pcmp4=1&vipver=MUSIC_9.0.5.0_W1&newver=1`
          );
          const list = JSON.parse(b)?.musiclist;
          return Array.isArray(list) ? parseKwMusicList(list, pluginId) : [];
        } catch {
          return [];
        }
      })
    );
    const seen = new Set<string>();
    return [...firstList, ...extras.flat()]
      .filter((t) => {
        if (seen.has(t.id)) return false;
        seen.add(t.id);
        return true;
      })
      .slice(0, limit);
  } catch {
    return [];
  }
}

export async function fetchAlbumTracks(
  albumId: string,
  pluginId: string,
  sourceKey = 'wy',
  limit = 200
): Promise<Track[]> {
  if (sourceKey.toLowerCase() === 'wy') {
    try {
      const body = await httpGet(`https://music.163.com/api/v1/album/${albumId}`, {
        Referer: 'https://music.163.com/'
      });
      const songs = JSON.parse(body)?.songs;
      return Array.isArray(songs) ? parseWySongsArray(songs, pluginId) : [];
    } catch {
      return [];
    }
  }
  try {
    const body = await httpGet(
      `http://search.kuwo.cn/r.s?pn=0&rn=${limit}&stype=albuminfo&albumid=${albumId}&show_copyright_off=0&encoding=utf8&rformat=json&mobi=1&vipver=1`
    );
    const list = JSON.parse(body)?.musiclist;
    return Array.isArray(list) ? parseKwMusicList(list, pluginId) : [];
  } catch {
    return [];
  }
}

export async function fetchHotCharts(pluginId: string): Promise<OnlineChart[]> {
  const specs: [string, string, number, number][] = [
    ['16', '热歌榜', 0xff2c2538, 0xff5b3749],
    ['93', '飙升榜', 0xff162b3a, 0xff2d5c70],
    ['17', '新歌榜', 0xff1e3028, 0xff3e6856],
    ['22', '欧美榜', 0xff3a2a1e, 0xff7a563b],
    ['158', '流行趋势', 0xff22243a, 0xff4f5482]
  ];
  const charts = await Promise.all(
    specs.map(async ([id, title, gs, ge]) => {
      try {
        const body = await httpGet(
          `http://kbangserver.kuwo.cn/ksong.s?from=pc&fmt=json&pn=0&rn=100&type=bang&data=content&id=${id}&show_copyright_off=0&pcmp4=1&isbang=1`
        );
        const list = JSON.parse(body)?.musiclist;
        const tracks = Array.isArray(list) ? parseKwMusicList(list, pluginId) : [];
        return {
          id,
          title,
          subtitle: `实时更新 · ${tracks.length} 首`,
          coverUrl: tracks[0]?.artworkUri ?? null,
          pluginId,
          previewTracks: tracks,
          gradientStart: gs,
          gradientEnd: ge
        } as OnlineChart;
      } catch {
        return null;
      }
    })
  );
  return charts.filter((c): c is OnlineChart => Boolean(c && c.previewTracks.length > 0));
}

export async function searchCatalog(
  query: string,
  pluginId: string,
  supportedSources: string[]
): Promise<{ tracks: Track[]; albums: OnlineAlbum[]; playlists: OnlinePlaylist[] }> {
  if (!query.trim()) return { tracks: [], albums: [], playlists: [] };
  const q = encodeURIComponent(query.trim());
  const lower = new Set(supportedSources.map((s) => s.toLowerCase()));
  const useKw = lower.size === 0 || lower.has('kw');
  const useWy = lower.size === 0 || lower.has('wy');

  const [kwTracks, wyTracks, wyAlbums, kwAlbums, kwPlaylists, wyPlaylists] = await Promise.all([
    useKw
      ? httpGet(
          `http://search.kuwo.cn/r.s?client=kt&all=${q}&pn=0&rn=20&uid=794762570&ver=kwplayer_ar_9.2.2.1&vipver=1&show_copyright_off=1&newver=1&ft=music&cluster=0&strategy=2012&encoding=utf8&rformat=json&vermerge=1&mobi=1&issubtitle=1`,
          {},
          5000
        )
          .then((b) => {
            const arr = JSON.parse(b)?.abslist;
            if (!Array.isArray(arr)) return [] as Track[];
            return arr
              .map((o: any): Track | null => {
                const rid = String(o?.MUSICRID || '').replace(/^MUSIC_/, '');
                const name = cleanHtml(o?.NAME || o?.SONGNAME);
                if (!rid || !name) return null;
                const artist = cleanHtml(o?.ARTIST).replace(/&/g, ' / ') || '未知歌手';
                const album = cleanHtml(o?.ALBUM);
                const durSec = Number(o?.DURATION || 0);
                const picShort = String(o?.web_albumpic_short || '');
                const artworkUri = picShort
                  ? upgradeCoverUrl(`https://img4.kuwo.cn/star/albumcover/${picShort}`)
                  : null;
                return {
                  id: `kw_${rid}`,
                  title: name,
                  artist,
                  album,
                  durationMs: durSec * 1000,
                  artworkUri,
                  streamUri: null,
                  localPath: null,
                  sourceType: 'PLUGIN_LX',
                  pluginId,
                  pluginSourceKey: 'kw',
                  rawExtraJson: buildLxMusicInfoJson('kw', rid, name, artist, album, durSec),
                  mimeType: null,
                  qualityLabel: '在线 · KW',
                  isLiveStream: false
                };
              })
              .filter(Boolean) as Track[];
          })
          .catch(() => [] as Track[])
      : Promise.resolve([] as Track[]),

    useWy
      ? httpGet(
          `https://music.163.com/api/cloudsearch/pc?s=${q}&type=1&offset=0&limit=18`,
          { Referer: 'https://music.163.com/' },
          5000
        )
          .then((b) => {
            const songs = JSON.parse(b)?.result?.songs;
            return Array.isArray(songs) ? parseWySongsArray(songs, pluginId) : [];
          })
          .catch(() => [] as Track[])
      : Promise.resolve([] as Track[]),

    useWy
      ? httpGet(
          `https://music.163.com/api/cloudsearch/pc?s=${q}&type=10&offset=0&limit=12`,
          { Referer: 'https://music.163.com/' },
          5000
        )
          .then((b) => {
            const albums = JSON.parse(b)?.result?.albums;
            if (!Array.isArray(albums)) return [] as OnlineAlbum[];
            return albums
              .map((a: any): OnlineAlbum | null => {
                const id = Number(a?.id || 0);
                const title = String(a?.name || '').trim();
                if (!id || !title) return null;
                const artist = String(a?.artist?.name || a?.artists?.[0]?.name || '未知歌手');
                const pubDate = a?.publishTime ? new Date(a.publishTime).toISOString().slice(0, 10) : '';
                return {
                  id: String(id),
                  title,
                  artist,
                  coverUrl: upgradeCoverUrl(a?.picUrl || a?.blurPicUrl),
                  trackCount: Number(a?.size || 0),
                  publishDate: pubDate,
                  pluginId,
                  sourceKey: 'wy'
                };
              })
              .filter(Boolean) as OnlineAlbum[];
          })
          .catch(() => [] as OnlineAlbum[])
      : Promise.resolve([] as OnlineAlbum[]),

    useKw
      ? httpGet(
          `http://search.kuwo.cn/r.s?client=kt&all=${q}&pn=0&rn=12&ft=album&encoding=utf8&rformat=json&mobi=1&vipver=1`,
          {},
          5000
        )
          .then((b) => {
            const arr = JSON.parse(b)?.albumlist;
            if (!Array.isArray(arr)) return [] as OnlineAlbum[];
            return arr
              .map((a: any): OnlineAlbum | null => {
                const id = String(a?.albumid || a?.id || '').trim();
                const title = cleanHtml(a?.name);
                if (!id || !title) return null;
                return {
                  id,
                  title,
                  artist: cleanHtml(a?.artist).replace(/&/g, ' / ') || '未知歌手',
                  coverUrl: upgradeCoverUrl(a?.hts_img || a?.img),
                  trackCount: Number(a?.musiccnt || 0),
                  publishDate: String(a?.pub || '').trim(),
                  pluginId,
                  sourceKey: 'kw'
                };
              })
              .filter(Boolean) as OnlineAlbum[];
          })
          .catch(() => [] as OnlineAlbum[])
      : Promise.resolve([] as OnlineAlbum[]),

    useKw
      ? httpGet(
          `http://search.kuwo.cn/r.s?client=kt&all=${q}&pn=0&rn=12&ft=playlist&encoding=utf8&rformat=json&mobi=1&vipver=1`,
          {},
          5000
        )
          .then((b) => {
            const arr = JSON.parse(b)?.abslist;
            if (!Array.isArray(arr)) return [] as OnlinePlaylist[];
            return arr
              .map((p: any): OnlinePlaylist | null => {
                const id = String(p?.playlistid || p?.id || '').trim();
                const title = cleanHtml(p?.name);
                if (!id || !title) return null;
                return {
                  id,
                  title,
                  subtitle: cleanHtml(p?.nickname) || `${p?.songnum || 30} 首`,
                  coverUrl: upgradeCoverUrl(p?.pic),
                  pluginId,
                  sourceKey: 'kw'
                };
              })
              .filter(Boolean) as OnlinePlaylist[];
          })
          .catch(() => [] as OnlinePlaylist[])
      : Promise.resolve([] as OnlinePlaylist[]),

    useWy
      ? httpGet(
          `https://music.163.com/api/cloudsearch/pc?s=${q}&type=1000&offset=0&limit=12`,
          { Referer: 'https://music.163.com/' },
          5000
        )
          .then((b) => {
            const arr = JSON.parse(b)?.result?.playlists;
            if (!Array.isArray(arr)) return [] as OnlinePlaylist[];
            return arr
              .map((p: any): OnlinePlaylist | null => {
                const id = Number(p?.id || 0);
                const title = String(p?.name || '').trim();
                if (!id || !title) return null;
                return {
                  id: String(id),
                  title,
                  subtitle: `${p?.trackCount || 0} 首 · ${p?.creator?.nickname || ''}`.trim(),
                  coverUrl: upgradeCoverUrl(p?.coverImgUrl),
                  pluginId,
                  sourceKey: 'wy'
                };
              })
              .filter(Boolean) as OnlinePlaylist[];
          })
          .catch(() => [] as OnlinePlaylist[])
      : Promise.resolve([] as OnlinePlaylist[])
  ]);

  return {
    tracks: [...kwTracks, ...wyTracks],
    albums: [...wyAlbums, ...kwAlbums],
    playlists: [...kwPlaylists, ...wyPlaylists]
  };
}

export function parseLrc(raw: string): LyricLine[] {
  if (!raw) return [];
  const lines: LyricLine[] = [];
  const tagRegex = /\[(\d{1,3}):(\d{1,2})(?:\.(\d{1,3}))?\]/g;
  for (const rawLine of raw.split(/\r?\n/)) {
    const times: number[] = [];
    let match: RegExpExecArray | null;
    tagRegex.lastIndex = 0;
    while ((match = tagRegex.exec(rawLine)) !== null) {
      const m = Number(match[1]);
      const s = Number(match[2]);
      const frac = match[3] ? match[3].padEnd(3, '0').slice(0, 3) : '0';
      times.push(m * 60000 + s * 1000 + Number(frac));
    }
    const text = rawLine.replace(tagRegex, '').trim();
    if (times.length > 0 && text) {
      for (const t of times) lines.push({ timeMs: t, text });
    }
  }
  lines.sort((a, b) => a.timeMs - b.timeMs);
  return lines;
}

export async function fetchOnlineLyrics(track: Track): Promise<LyricLine[]> {
  if (track.sourceType === 'RADIO_LIVE' || track.sourceType === 'PODCAST_RSS') return [];
  try {
    let wyId = track.pluginSourceKey === 'wy' ? Number(track.id.replace(/^wy_/, '')) : 0;
    if (!wyId) {
      const cleanTitle = track.title.replace(/\(.*?\)|（.*?）/g, '').trim() || track.title;
      const primaryArtist = track.artist.split('/')[0].trim();
      const q = encodeURIComponent(`${cleanTitle} ${primaryArtist}`);
      const sBody = await httpGet(
        `https://music.163.com/api/cloudsearch/pc?s=${q}&type=1&offset=0&limit=10`,
        { Referer: 'https://music.163.com/' },
        5000
      );
      const songs: any[] = JSON.parse(sBody)?.result?.songs ?? [];
      if (songs.length > 0) {
        const targetDur = track.durationMs > 30000 ? track.durationMs : 0;
        const targetTitleLower = cleanTitle.toLowerCase();
        const targetArtistLower = primaryArtist.toLowerCase();

        // Score candidates by exact title, artist match, and closest full-length duration
        // (avoids grabbing 45s Douyin short clips or DJ edits that stop lyrics halfway!)
        let bestId = 0;
        let bestScore = -1e9;
        for (const s of songs) {
          const id = Number(s?.id || 0);
          if (!id) continue;
          const sName = String(s?.name || '').toLowerCase();
          const sArtists = Array.isArray(s?.ar)
            ? s.ar.map((a: any) => String(a?.name || '').toLowerCase()).join(' ')
            : '';
          const dt = Number(s?.dt || 0);

          let score = 0;
          if (sName === targetTitleLower) score += 45;
          else if (sName.includes(targetTitleLower)) score += 25;
          else score -= 40;

          if (targetArtistLower && sArtists.includes(targetArtistLower)) score += 40;
          if (/dj|remix|live|伴奏|纯音乐/.test(sName) && !/dj|remix|live/.test(targetTitleLower)) {
            score -= 35;
          }
          if (targetDur > 90000 && dt > 0 && dt < 95000) {
            score -= 90; // Strongly reject short clips!
          }
          if (targetDur > 0 && dt > 0) {
            const diffSec = Math.abs(dt - targetDur) / 1000;
            score -= Math.min(diffSec * 0.9, 60);
            if (diffSec <= 6) score += 35;
          }

          if (score > bestScore) {
            bestScore = score;
            bestId = id;
          }
        }
        wyId = bestId || Number(songs[0]?.id || 0);
      }
    }
    if (!wyId) return [];
    const lBody = await httpGet(
      `https://music.163.com/api/song/lyric?id=${wyId}&lv=1&kv=1&tv=-1`,
      { Referer: 'https://music.163.com/' },
      5000
    );
    const json = JSON.parse(lBody);
    const orig = parseLrc(json?.lrc?.lyric || '');
    const trans = parseLrc(json?.tlyric?.lyric || '');
    if (trans.length > 0 && orig.length > 0) {
      const transMap = new Map(trans.map((l) => [l.timeMs, l.text]));
      for (const line of orig) {
        const hit = transMap.get(line.timeMs);
        if (hit) line.translation = hit;
      }
    }
    return orig;
  } catch {
    return [];
  }
}

/**
 * Fetches an HD 500x500 album cover for tracks that lack one in chart/list payloads
 * (Kuwo `rid_pic` direct HD lookup first, then NetEase search fallback).
 */
export async function fetchTrackCover(track: Track): Promise<string | null> {
  if (track.artworkUri) return track.artworkUri;
  if (track.sourceType === 'RADIO_LIVE' || track.sourceType === 'LOCAL') return null;

  try {
    if (track.pluginSourceKey === 'kw' || track.id.startsWith('kw_')) {
      const rid = track.id.replace(/^kw_/, '').trim();
      if (rid) {
        const pic = (
          await httpGet(
            `http://artistpicserver.kuwo.cn/pic.web?corp=kuwo&type=rid_pic&pictype=500&size=500&rid=${encodeURIComponent(rid)}`,
            {},
            4000
          )
        ).trim();
        if (/^https?:\/\//i.test(pic) && !pic.includes('NO_PIC')) {
          return upgradeCoverUrl(pic);
        }
      }
    }

    const q = encodeURIComponent(`${track.title} ${track.artist.split('/')[0]}`);
    const sBody = await httpGet(
      `https://music.163.com/api/cloudsearch/pc?s=${q}&type=1&offset=0&limit=1`,
      { Referer: 'https://music.163.com/' },
      4500
    );
    const picUrl = JSON.parse(sBody)?.result?.songs?.[0]?.al?.picUrl;
    return upgradeCoverUrl(picUrl);
  } catch {
    return null;
  }
}
