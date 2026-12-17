import { XMLParser } from 'fast-xml-parser';
import type { PodcastSearchResult, RadioCategory, RadioEpisode, RadioStation } from '../../shared/types';

const xmlParser = new XMLParser({
  ignoreAttributes: false,
  attributeNamePrefix: '@_',
  textNodeName: '#text',
  trimValues: true
});

export function canonicalStreamKey(url: string): string {
  return url
    .trim()
    .toLowerCase()
    .replace(/^https?:\/\//, '')
    .replace('lhttp.qingting.fm/live/', 'qtfm/live/')
    .replace('lhttp-hw.qtfm.cn/live/', 'qtfm/live/')
    .replace('lhttp.qtfm.cn/live/', 'qtfm/live/')
    .replace('ls-hw.qtfm.cn/live/', 'qtfm/live/')
    .split('?')[0];
}

export function formatBeijingDateTime(date: Date): string {
  const fmt = new Intl.DateTimeFormat('zh-CN', {
    timeZone: 'Asia/Shanghai',
    year: 'numeric',
    month: 'numeric',
    day: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
    hour12: false
  });
  const parts = fmt.formatToParts(date);
  const get = (type: string) => parts.find((p) => p.type === type)?.value ?? '';
  return `${get('year')}年${get('month')}月${get('day')}日 ${get('hour')}:${get('minute')}`;
}

export function parseChineseDateTime(raw: string): { formatted: string; tsMs: number } {
  if (!raw || !raw.trim()) return { formatted: '', tsMs: 0 };
  const clean = raw.replace('UTC', 'GMT').replace(/\s+/g, ' ').trim();
  const parsed = Date.parse(clean);
  if (!Number.isNaN(parsed) && parsed > 0) {
    return { formatted: formatBeijingDateTime(new Date(parsed)), tsMs: parsed };
  }
  return { formatted: raw.slice(0, 16), tsMs: 0 };
}

function parseDurationMs(raw: unknown): number {
  if (raw == null) return 0;
  const s = String(raw).trim();
  if (!s) return 0;
  if (/^\d+$/.test(s)) return Number(s) * 1000;
  const parts = s.split(':').map((p) => Number(p));
  if (parts.some((n) => Number.isNaN(n))) return 0;
  if (parts.length === 3) return (parts[0] * 3600 + parts[1] * 60 + parts[2]) * 1000;
  if (parts.length === 2) return (parts[0] * 60 + parts[1]) * 1000;
  return 0;
}

async function fetchText(url: string, timeoutMs = 8000): Promise<string> {
  const ctrl = new AbortController();
  const timer = setTimeout(() => ctrl.abort(), timeoutMs);
  try {
    const resp = await fetch(url, {
      signal: ctrl.signal,
      redirect: 'follow',
      headers: { 'User-Agent': 'MKMusic/1.0 Desktop' }
    });
    if (!resp.ok) return '';
    return await resp.text();
  } catch {
    return '';
  } finally {
    clearTimeout(timer);
  }
}

export async function fetchPodcastEpisodes(
  station: RadioStation,
  limit = 20,
  fast = false
): Promise<RadioEpisode[]> {
  const xml = await fetchText(station.streamUrl, fast ? 6000 : 12000);
  if (!xml) return [];

  try {
    const doc = xmlParser.parse(xml);
    const channel = doc?.rss?.channel ?? doc?.feed;
    if (!channel) return [];

    const channelImg =
      channel?.['itunes:image']?.['@_href'] ??
      channel?.image?.url ??
      station.coverUrl ??
      null;
    const rawChannelDesc = String(channel?.description?.['#text'] ?? channel?.description ?? '')
      .replace(/<[^>]+>/g, ' ')
      .replace(/\s+/g, ' ')
      .trim();
    const channelDescription = rawChannelDesc || null;

    const rawItems = channel.item ?? channel.entry ?? [];
    const items = Array.isArray(rawItems) ? rawItems : [rawItems];
    const episodes: RadioEpisode[] = [];

    for (const item of items) {
      if (episodes.length >= limit) break;
      const title = String(item?.title?.['#text'] ?? item?.title ?? '').trim();
      const enc = item?.enclosure;
      const audioUrl = String(
        (Array.isArray(enc) ? enc[0]?.['@_url'] : enc?.['@_url']) ?? ''
      ).trim();
      if (!title || !audioUrl) continue;

      const pubRaw = String(item?.pubDate ?? item?.published ?? '');
      const { formatted, tsMs } = parseChineseDateTime(pubRaw);
      const itemImg = item?.['itunes:image']?.['@_href'] ?? channelImg;
      const durationMs = parseDurationMs(item?.['itunes:duration']);

      episodes.push({
        id: `${station.id}_ep_${episodes.length}`,
        stationId: station.id,
        stationName: station.name,
        title,
        pubDate: formatted,
        publishedAtMs: tsMs,
        audioUrl,
        coverUrl: itemImg || null,
        durationMs,
        channelDescription
      });
    }
    return episodes;
  } catch {
    return [];
  }
}

export async function enrichPodcastLatestMeta(stations: RadioStation[]): Promise<RadioStation[]> {
  const nowStr = formatBeijingDateTime(new Date());
  const nowMs = Date.now();
  const out = [...stations];
  const rssIndices: number[] = [];

  for (let i = 0; i < out.length; i++) {
    const st = out[i];
    if (!st.isRssPodcast) {
      out[i] = {
        ...st,
        latestDateText: st.latestDateText || nowStr,
        latestTimestampMs: st.latestTimestampMs > 0 ? st.latestTimestampMs : nowMs
      };
    } else if (!st.id.startsWith('cn_pod_')) {
      rssIndices.push(i);
    }
  }

  // Bounded 6-way concurrency for RSS feeds
  let cursor = 0;
  const workers = Array.from({ length: Math.min(6, rssIndices.length) }, async () => {
    while (cursor < rssIndices.length) {
      const idx = rssIndices[cursor++];
      const st = out[idx];
      const first = (await fetchPodcastEpisodes(st, 1, true))[0];
      if (first) {
        out[idx] = {
          ...st,
          latestEpisodeTitle: first.title,
          latestDateText: first.pubDate,
          latestTimestampMs: first.publishedAtMs,
          coverUrl: first.coverUrl ?? st.coverUrl
        };
      }
    }
  });
  await Promise.all(workers);
  return out;
}

export async function fetchDomesticCnFmDirectory(
  existingUrls: string[],
  existingNames: string[],
  limit = 100
): Promise<RadioStation[]> {
  const mirrors = [
    'https://de1.api.radio-browser.info',
    'https://fi1.api.radio-browser.info',
    'https://at1.api.radio-browser.info'
  ];
  let body = '';
  for (const host of mirrors) {
    const text = await fetchText(
      `${host}/json/stations/bycountrycodeexact/CN?limit=${limit}&order=clickcount&reverse=true&hidebroken=true`,
      6000
    );
    if (text.startsWith('[')) {
      body = text;
      break;
    }
  }
  if (!body) return [];

  const seenKeys = new Set(existingUrls.map(canonicalStreamKey));
  const seenNames = new Set(existingNames.map((n) => n.trim().toLowerCase()));
  const palette: [number, number][] = [
    [0xff213140, 0xff456682],
    [0xff332436, 0xff6b486e],
    [0xff21362e, 0xff487362],
    [0xff382c22, 0xff735a43],
    [0xff22283d, 0xff4e5b85]
  ];
  const nowStr = formatBeijingDateTime(new Date());
  const result: RadioStation[] = [];

  try {
    const arr = JSON.parse(body);
    if (!Array.isArray(arr)) return [];
    for (let i = 0; i < arr.length; i++) {
      const obj = arr[i];
      if (obj?.lastcheckok !== 1) continue;
      const stream = String(obj?.url_resolved || obj?.url || '').trim();
      const name = String(obj?.name || '').trim();
      if (!stream || !name || !/^https?:\/\//i.test(stream)) continue;
      const key = canonicalStreamKey(stream);
      if (seenKeys.has(key) || seenNames.has(name.toLowerCase())) continue;
      seenKeys.add(key);
      seenNames.add(name.toLowerCase());

      const state = String(obj?.state || '').trim();
      const tags = String(obj?.tags || '')
        .split(',')
        .map((t: string) => t.trim())
        .filter(Boolean)
        .slice(0, 2)
        .join(' · ');
      const subtitle = [state, tags].filter(Boolean).join(' · ') || '国内实时直播电台';
      const favicon = typeof obj?.favicon === 'string' && obj.favicon.startsWith('https://') ? obj.favicon : null;
      const { formatted, tsMs } = parseChineseDateTime(String(obj?.lastcheckoktime_iso8601 || ''));
      const [cStart, cEnd] = palette[i % palette.length];

      result.push({
        id: `cn_rb_${obj?.stationuuid || i}`,
        name,
        subtitle,
        category: 'DOMESTIC_FM',
        streamUrl: stream,
        isRssPodcast: false,
        coverUrl: favicon,
        accentHexStart: cStart,
        accentHexEnd: cEnd,
        isCustom: false,
        regionLabel: state || '国内',
        subCategory: '在线扩展',
        latestEpisodeTitle: null,
        latestDateText: formatted || nowStr,
        latestTimestampMs: tsMs || Date.now()
      });
    }
  } catch {
    return [];
  }
  return result;
}

function inferPodcastCategory(name: string, genre: string): RadioCategory {
  const t = `${name} ${genre}`.toLowerCase();
  if (/科技|tech|ai|编程|开发|极客|人工智能|游戏|硅谷/.test(t)) return 'AI_TECH';
  if (/新闻|news|商业|business|财经|投资|经济|理财/.test(t)) return 'NEWS';
  if (/喜剧|comedy|相声|脱口秀|闲聊|电影|吐槽/.test(t)) return 'COMEDY';
  if (/助眠|睡眠|sleep|冥想|白噪音|晚安|情感|治愈|深夜/.test(t)) return 'SLEEP';
  if (/音乐|music/.test(t)) return 'CN_MUSIC';
  return 'CULTURE';
}

export async function searchOnlinePodcasts(query: string, limit = 25): Promise<PodcastSearchResult[]> {
  const trimmed = query.trim();
  if (!trimmed) return [];
  const encoded = encodeURIComponent(trimmed);

  async function queryCountry(country: string): Promise<PodcastSearchResult[]> {
    const body = await fetchText(
      `https://itunes.apple.com/search?media=podcast&country=${country}&limit=${limit}&term=${encoded}`,
      9000
    );
    if (!body) return [];
    const out: PodcastSearchResult[] = [];
    const seen = new Set<string>();
    try {
      const json = JSON.parse(body);
      const arr = Array.isArray(json?.results) ? json.results : [];
      for (let i = 0; i < arr.length; i++) {
        const o = arr[i];
        const feedUrl = String(o?.feedUrl || '').trim();
        const name = String(o?.collectionName || '').trim();
        if (!feedUrl || !name || !/^https?:\/\//i.test(feedUrl)) continue;
        const k = canonicalStreamKey(feedUrl);
        if (seen.has(k)) continue;
        seen.add(k);

        const artist = String(o?.artistName || '').trim();
        const genre = String(o?.primaryGenreName || '').trim();
        const rawCover = String(o?.artworkUrl600 || o?.artworkUrl100 || '');
        const coverUrl = /^https?:\/\//i.test(rawCover) ? rawCover : null;
        out.push({
          id: String(o?.collectionId ?? `pod_${i}`),
          name,
          artist,
          feedUrl,
          coverUrl,
          genre,
          episodeCount: Number(o?.trackCount || 0),
          suggestedCategory: inferPodcastCategory(name, genre)
        });
      }
    } catch {
      return [];
    }
    return out;
  }

  const cn = await queryCountry('cn');
  return cn.length > 0 ? cn : queryCountry('us');
}
