import vm from 'vm';
import crypto from 'crypto';
import zlib from 'zlib';
import type { InstalledPlugin, PluginType, Track, UrlResolveResult } from '../../shared/types';

const UA =
  'Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36';

const PROXY_PREFIXES = [
  'https://gh-proxy.org/',
  'https://ghproxy.net/',
  'https://mirror.ghproxy.com/',
  'https://ghfast.top/',
  'https://gh.llkk.cc/',
  'https://ghp.ci/',
  'https://gh-proxy.com/',
  'https://cors.isteed.cc/',
  'https://proxy.v2gh.com/',
  'https://hub.gitmirror.com/',
  'https://github.moeyy.xyz/',
  'https://ghproxy.cc/',
  'https://gh.ddlc.top/',
  'https://gh.api.99988866.xyz/',
  'https://slink.ltd/',
  'https://cf.ghproxy.cc/'
];

export function canonicalScriptUrl(url: string): string {
  let u = url.trim().replace(/^http:\/\//i, 'https://');
  // Strip any known mirror/proxy prefix (supports nested proxies too!)
  let changed = true;
  while (changed) {
    changed = false;
    for (const prefix of PROXY_PREFIXES) {
      if (u.toLowerCase().startsWith(prefix)) {
        u = u.slice(prefix.length).replace(/^http:\/\//i, 'https://');
        changed = true;
        break;
      }
    }
    const genericProxy = /^https:\/\/[^/]+\/(https?:\/\/.+)$/i.exec(u);
    if (genericProxy) {
      u = genericProxy[1].replace(/^http:\/\//i, 'https://');
      changed = true;
    }
  }
  // Normalize jsDelivr -> raw.githubusercontent.com
  const jsdelivr = /^https:\/\/(?:fastly\.|gcore\.|testingcf\.)?cdn\.jsdelivr\.net\/gh\/([^/]+)\/([^/@]+)@([^/]+)\/(.+)$/i.exec(u);
  if (jsdelivr) {
    return `https://raw.githubusercontent.com/${jsdelivr[1]}/${jsdelivr[2]}/${jsdelivr[3]}/${jsdelivr[4]}`.toLowerCase();
  }
  // Normalize github.com/.../raw/... or /blob/... -> raw.githubusercontent.com
  const ghRaw = /^https:\/\/github\.com\/([^/]+)\/([^/]+)\/(?:raw|blob)\/(?:refs\/heads\/)?(.+)$/i.exec(u);
  if (ghRaw) {
    return `https://raw.githubusercontent.com/${ghRaw[1]}/${ghRaw[2]}/${ghRaw[3]}`.toLowerCase();
  }
  // Strip /refs/heads/ in raw.githubusercontent.com
  u = u.replace(/raw\.githubusercontent\.com\/([^/]+)\/([^/]+)\/refs\/heads\//i, 'raw.githubusercontent.com/$1/$2/');
  return u.split('?')[0].toLowerCase();
}

export function deduplicatePlugins(list: InstalledPlugin[]): InstalledPlugin[] {
  const seenUrl = new Set<string>();
  const seenHash = new Set<string>();
  const seenNameVer = new Set<string>();
  const out: InstalledPlugin[] = [];

  for (const p of list) {
    const urlKey = p.sourceUrl ? canonicalScriptUrl(p.sourceUrl) : '';
    const hashKey = crypto.createHash('md5').update(p.scriptContent.trim()).digest('hex');
    const nameVerKey = `${p.name.trim().toLowerCase()}@${p.version.trim().toLowerCase()}`;

    if ((urlKey && seenUrl.has(urlKey)) || seenHash.has(hashKey) || seenNameVer.has(nameVerKey)) {
      continue;
    }
    if (urlKey) seenUrl.add(urlKey);
    seenHash.add(hashKey);
    seenNameVer.add(nameVerKey);
    out.push(p);
  }
  return out;
}

function parseHeaderComments(script: string): Record<string, string> {
  const out: Record<string, string> = {};
  const head = script.slice(0, 2000);
  const rx = /^\s*\*\s*@(\w+)\s+(.+)$/gm;
  let m: RegExpExecArray | null;
  while ((m = rx.exec(head)) !== null) {
    out[m[1].toLowerCase()] = m[2].trim();
  }
  return out;
}

export function isLikelyLxScript(script: string): boolean {
  const meta = parseHeaderComments(script);
  const hasMf =
    script.includes('module.exports') &&
    (script.includes('getMediaSource') ||
      script.includes('getTopLists') ||
      script.includes('getRecommendSheetTags'));
  if (hasMf) return false;
  return (
    script.includes('globalThis.lx') ||
    script.includes('lx.EVENT_NAMES') ||
    script.includes('lx.send(') ||
    script.includes('lx.on(') ||
    'name' in meta ||
    !script.includes('module.exports')
  );
}

export function inspectAndBuildPlugin(
  scriptContent: string,
  fallbackName: string,
  sourceUrl: string | null = null
): InstalledPlugin {
  const meta = parseHeaderComments(scriptContent);
  const isLx = isLikelyLxScript(scriptContent);
  const type: PluginType = isLx ? 'LX_SOURCE' : 'MUSICFREE';
  const name = meta.name || fallbackName.replace(/\.js$/i, '').trim() || '自定义音源';
  const version = meta.version || '1.0.0';
  const author = meta.author || '';
  const description = meta.description || (isLx ? '洛雪自定义音源脚本' : 'MusicFree 扩展插件');

  const detectedSources: string[] = [];
  for (const key of ['kw', 'wy', 'kg', 'tx', 'mg']) {
    if (
      new RegExp(`['"]${key}['"]\\s*:`).test(scriptContent) ||
      scriptContent.includes(`source === '${key}'`) ||
      scriptContent.includes(`source == '${key}'`)
    ) {
      detectedSources.push(key);
    }
  }

  return {
    id: `plg_${crypto.randomBytes(5).toString('hex')}`,
    name,
    version,
    author,
    description,
    type,
    scriptContent,
    sourceUrl,
    enabled: true,
    supportedSources: detectedSources.length > 0 ? detectedSources : ['kw', 'wy', 'kg', 'tx', 'mg'],
    addedAtMs: Date.now()
  };
}

/**
 * Resolves a playable audio URL via LX Music (`globalThis.lx`) or MusicFree (`module.exports.getMediaSource`)
 * inside an isolated Node `vm` context with full LX crypto/zlib/buffer/request APIs!
 */
export async function resolvePlayableUrl(
  plugin: InstalledPlugin,
  track: Track,
  verifyPlayable = false
): Promise<UrlResolveResult> {
  if (plugin.type === 'MUSICFREE') {
    return resolveViaMusicFree(plugin, track, verifyPlayable);
  }
  return resolveViaLx(plugin, track, verifyPlayable);
}

async function lxHttpRequest(
  url: string,
  options: any = {},
  controllers: Set<AbortController>
): Promise<{ statusCode: number; headers: Record<string, string>; body: any }> {
  const ctrl = new AbortController();
  controllers.add(ctrl);
  const timeout = Math.min(Number(options?.timeout || 10000), 12000);
  const timer = setTimeout(() => ctrl.abort(), timeout);
  try {
    const method = String(options?.method || 'GET').toUpperCase();
    const headers: Record<string, string> = {
      'User-Agent': UA,
      ...(options?.headers || {})
    };
    let body: any = undefined;
    if (method !== 'GET' && method !== 'HEAD') {
      if (options?.form) {
        body = new URLSearchParams(options.form).toString();
        if (!headers['Content-Type'] && !headers['content-type']) {
          headers['Content-Type'] = 'application/x-www-form-urlencoded';
        }
      } else if (options?.body !== undefined) {
        body = typeof options.body === 'string' ? options.body : JSON.stringify(options.body);
        if (typeof options.body !== 'string' && !headers['Content-Type'] && !headers['content-type']) {
          headers['Content-Type'] = 'application/json';
        }
      }
    }
    const resp = await fetch(url, {
      method,
      headers,
      body,
      redirect: options?.follow_max === 0 ? 'manual' : 'follow',
      signal: ctrl.signal
    });
    const text = await resp.text();
    let parsed: any = text;
    try {
      if (text.trim().startsWith('{') || text.trim().startsWith('[')) parsed = JSON.parse(text);
    } catch {
      parsed = text;
    }
    const respHeaders: Record<string, string> = {};
    resp.headers.forEach((v, k) => {
      respHeaders[k.toLowerCase()] = v;
    });
    return { statusCode: resp.status, headers: respHeaders, body: parsed };
  } finally {
    clearTimeout(timer);
    controllers.delete(ctrl);
  }
}

async function probeAudioUrl(url: string): Promise<{ ok: boolean; err: string | null }> {
  const ctrl = new AbortController();
  const timer = setTimeout(() => ctrl.abort(), 5000);
  try {
    const resp = await fetch(url, {
      headers: { 'User-Agent': UA, Range: 'bytes=0-127' },
      redirect: 'follow',
      signal: ctrl.signal
    });
    const ct = (resp.headers.get('content-type') || '').toLowerCase();
    if ((resp.status < 200 || resp.status >= 300) && resp.status !== 416) {
      return { ok: false, err: `音频地址失效 (HTTP ${resp.status})` };
    }
    if (ct.includes('text/html') || ct.includes('application/json')) {
      return { ok: false, err: '返回的不是有效音频流' };
    }
    return { ok: true, err: null };
  } catch (e: any) {
    return { ok: false, err: `音频服务器超时或不可达 (${e?.name || 'Error'})` };
  } finally {
    clearTimeout(timer);
  }
}

// Warm VM handler cache: compiles each LX Music plugin ONCE so track switches take 0ms VM overhead!
const lxHandlerCache = new Map<
  string,
  { scriptHash: string; handler: (payload: any) => Promise<any> }
>();

async function getOrInitLxHandler(
  plugin: InstalledPlugin
): Promise<{ handler: ((payload: any) => Promise<any>) | null; error: string | null }> {
  const scriptHash = crypto.createHash('md5').update(plugin.scriptContent).digest('hex');
  const cached = lxHandlerCache.get(plugin.id);
  if (cached && cached.scriptHash === scriptHash) {
    return { handler: cached.handler, error: null };
  }

  try {
    let requestHandler: ((payload: any) => Promise<any>) | null = null;
    let initResolve!: () => void;
    const initDone = new Promise<void>((r) => {
      initResolve = r;
    });

    const lxApi = {
      EVENT_NAMES: {
        request: 'request',
        inited: 'inited',
        updateAlert: 'updateAlert'
      },
      version: '2.0.0',
      env: 'desktop',
      currentScriptInfo: {
        name: plugin.name,
        description: plugin.description,
        version: plugin.version,
        author: plugin.author,
        homepage: '',
        rawScript: plugin.scriptContent
      },
      on(eventName: string, handler: (payload: any) => Promise<any>) {
        if (eventName === 'request') requestHandler = handler;
      },
      send(eventName: string) {
        if (eventName === 'inited') initResolve();
        return Promise.resolve();
      },
      request(url: string, options: any, cb: (err: any, resp: any, body: any) => void) {
        const localCtrls = new Set<AbortController>();
        const ctrl = new AbortController();
        localCtrls.add(ctrl);
        lxHttpRequest(url, options, localCtrls)
          .then((res) => {
            cb(null, { statusCode: res.statusCode, headers: res.headers, body: res.body }, res.body);
          })
          .catch((err) => {
            cb(err, null, null);
          });
        return () => ctrl.abort();
      },
      utils: {
        crypto: {
          aesEncrypt(buffer: any, mode: string, key: any, iv: any) {
            const cipher = crypto.createCipheriv(mode, Buffer.from(key), Buffer.from(iv || ''));
            return Buffer.concat([cipher.update(Buffer.from(buffer)), cipher.final()]);
          },
          md5(str: string) {
            return crypto.createHash('md5').update(String(str)).digest('hex');
          },
          randomBytes(size: number) {
            return crypto.randomBytes(size);
          },
          rsaEncrypt(buffer: any, key: string) {
            return crypto.publicEncrypt(
              { key, padding: crypto.constants.RSA_NO_PADDING },
              Buffer.from(buffer)
            );
          }
        },
        buffer: {
          from: (...args: any[]) => (Buffer.from as any)(...args),
          bufToString: (buf: Buffer, format: BufferEncoding) => Buffer.from(buf).toString(format)
        },
        zlib: {
          inflate: (buf: Buffer) =>
            new Promise((resolve, reject) =>
              zlib.inflate(Buffer.from(buf), (err, res) => (err ? reject(err) : resolve(res)))
            ),
          deflate: (buf: Buffer) =>
            new Promise((resolve, reject) =>
              zlib.deflate(Buffer.from(buf), (err, res) => (err ? reject(err) : resolve(res)))
            )
        }
      }
    };

    const sandbox: any = {
      lx: lxApi,
      Buffer,
      URL,
      URLSearchParams,
      TextEncoder,
      TextDecoder,
      atob,
      btoa,
      console: { log: () => {}, warn: () => {}, error: () => {} },
      setTimeout: (fn: (...a: any[]) => void, ms?: number, ...args: any[]) =>
        setTimeout(fn, Math.min(ms ?? 0, 6000), ...args),
      clearTimeout
    };
    sandbox.globalThis = sandbox;
    sandbox.window = sandbox;
    sandbox.self = sandbox;

    const ctx = vm.createContext(sandbox);
    vm.runInContext(plugin.scriptContent, ctx, { timeout: 3500 });

    // Wait briefly for `lx.send('inited')` (only once per plugin!)
    await Promise.race([initDone, new Promise((r) => setTimeout(r, 350))]);
    if (!requestHandler) {
      return { handler: null, error: `${plugin.name}：未注册 request 处理器` };
    }
    lxHandlerCache.set(plugin.id, { scriptHash, handler: requestHandler });
    return { handler: requestHandler, error: null };
  } catch (e: any) {
    return { handler: null, error: `${plugin.name}：脚本异常 (${e?.message || 'error'})` };
  }
}

async function resolveViaLx(
  plugin: InstalledPlugin,
  track: Track,
  verifyPlayable: boolean
): Promise<UrlResolveResult> {
  try {
    const { handler: activeHandler, error } = await getOrInitLxHandler(plugin);
    if (!activeHandler) {
      return { url: null, errorDetail: error || `${plugin.name}：未注册 request 处理器` };
    }

    const source = (track.pluginSourceKey || 'kw').toLowerCase();
    const musicInfo = track.rawExtraJson
      ? JSON.parse(track.rawExtraJson)
      : {
          songmid: track.id.replace(/^(kw|wy|kg|tx|mg)_/, ''),
          id: track.id,
          name: track.title,
          singer: track.artist,
          source
        };

    const qualities = ['320k', '128k'];
    const timeoutMs = verifyPlayable ? 6500 : 4500;
    let lastErr: string | null = null;
    for (const quality of qualities) {
      try {
        const res = await Promise.race([
          activeHandler({ source, action: 'musicUrl', info: { type: quality, musicInfo } }),
          new Promise((_, rej) => setTimeout(() => rej(new Error('解析超时')), timeoutMs))
        ]);
        const url = typeof res === 'string' ? res.trim() : String(res?.url || '').trim();
        if (url && /^https?:\/\//i.test(url)) {
          if (verifyPlayable) {
            const p = await probeAudioUrl(url);
            if (!p.ok) {
              lastErr = p.err;
              continue;
            }
          }
          return { url, errorDetail: null };
        }
      } catch (e: any) {
        lastErr = e?.message || '解析失败';
      }
    }
    return { url: null, errorDetail: `${plugin.name}：${lastErr || '未返回有效音频地址'}` };
  } catch (e: any) {
    return { url: null, errorDetail: `${plugin.name}：脚本异常 (${e?.message || 'error'})` };
  }
}

async function resolveViaMusicFree(
  plugin: InstalledPlugin,
  track: Track,
  verifyPlayable: boolean
): Promise<UrlResolveResult> {
  try {
    const mod: { exports: any } = { exports: {} };
    const axiosShim = {
      get: async (url: string, cfg?: any) => {
        const r = await lxHttpRequest(url, { method: 'GET', headers: cfg?.headers }, new Set());
        return { data: r.body, status: r.statusCode, headers: r.headers };
      },
      post: async (url: string, data?: any, cfg?: any) => {
        const r = await lxHttpRequest(url, { method: 'POST', body: data, headers: cfg?.headers }, new Set());
        return { data: r.body, status: r.statusCode, headers: r.headers };
      }
    };
    const sandbox: any = {
      module: mod,
      exports: mod.exports,
      require: (name: string) => {
        if (name === 'axios') return axiosShim;
        return {};
      },
      Buffer,
      URL,
      URLSearchParams,
      console: { log: () => {}, warn: () => {}, error: () => {} }
    };
    sandbox.globalThis = sandbox;
    const ctx = vm.createContext(sandbox);
    vm.runInContext(plugin.scriptContent, ctx, { timeout: 4000 });

    const fn = mod.exports?.getMediaSource;
    if (typeof fn !== 'function') {
      return { url: null, errorDetail: `${plugin.name}：不支持 getMediaSource` };
    }
    const item = track.rawExtraJson ? JSON.parse(track.rawExtraJson) : { id: track.id, title: track.title, artist: track.artist };
    const res = await Promise.race([
      fn(item, 'high'),
      new Promise((_, rej) => setTimeout(() => rej(new Error('解析超时')), 9000))
    ]);
    const url = String((res as any)?.url || '').trim();
    if (!url || !/^https?:\/\//i.test(url)) {
      return { url: null, errorDetail: `${plugin.name}：未返回有效音频地址` };
    }
    if (verifyPlayable) {
      const p = await probeAudioUrl(url);
      if (!p.ok) return { url: null, errorDetail: `${plugin.name}：${p.err}` };
    }
    return { url, errorDetail: null };
  } catch (e: any) {
    return { url: null, errorDetail: `${plugin.name}：${e?.message || '解析异常'}` };
  }
}

export async function testPluginAlive(plugin: InstalledPlugin): Promise<{ alive: boolean; detail: string }> {
  const probeTracks: Track[] = [
    {
      id: 'kw_228908',
      title: '晴天',
      artist: '周杰伦',
      album: '叶惠美',
      durationMs: 269000,
      artworkUri: null,
      streamUri: null,
      localPath: null,
      sourceType: 'PLUGIN_LX',
      pluginId: plugin.id,
      pluginSourceKey: 'kw',
      rawExtraJson: JSON.stringify({
        songmid: '228908',
        id: 'kw_228908',
        musicrid: 'MUSIC_228908',
        hash: '228908',
        name: '晴天',
        singer: '周杰伦',
        source: 'kw'
      }),
      mimeType: null,
      qualityLabel: '',
      isLiveStream: false
    },
    {
      id: 'wy_186016',
      title: '晴天',
      artist: '周杰伦',
      album: '叶惠美',
      durationMs: 269000,
      artworkUri: null,
      streamUri: null,
      localPath: null,
      sourceType: 'PLUGIN_LX',
      pluginId: plugin.id,
      pluginSourceKey: 'wy',
      rawExtraJson: JSON.stringify({
        songmid: '186016',
        id: 'wy_186016',
        name: '晴天',
        singer: '周杰伦',
        source: 'wy'
      }),
      mimeType: null,
      qualityLabel: '',
      isLiveStream: false
    }
  ];

  let lastErr = '测活失败';
  for (const t of probeTracks) {
    const res = await resolvePlayableUrl(plugin, t, true);
    if (res.url) return { alive: true, detail: '测活通过' };
    if (res.errorDetail) lastErr = res.errorDetail;
  }
  return { alive: false, detail: lastErr };
}

/**
 * Fetches a single `.js` plugin URL OR extracts & batch-imports all `.js` plugin links
 * from an aggregator web page / GitHub repo (e.g. `https://github.com/pdone/lx-music-source`),
 * deduplicating proxy/raw duplicates automatically!
 */
export async function importPluginsFromUrl(
  rawUrl: string,
  onProgress?: (status: string) => void
): Promise<InstalledPlugin[]> {
  let url = rawUrl.trim();
  if (!/^https?:\/\//i.test(url)) return [];

  // Convert github blob URL to raw URL
  const ghBlob = /^https?:\/\/github\.com\/([^/]+)\/([^/]+)\/blob\/(.+)$/i.exec(url);
  if (ghBlob) {
    url = `https://raw.githubusercontent.com/${ghBlob[1]}/${ghBlob[2]}/${ghBlob[3]}`;
  }

  // Direct .js file
  if (/\.js(\?.*)?$/i.test(url)) {
    onProgress?.('正在下载音源脚本...');
    const text = await fetchWithProxyFallback(url);
    if (!text) return [];
    const fname = url.split('/').pop()?.split('?')[0] || 'plugin.js';
    return [inspectAndBuildPlugin(text, fname, url)];
  }

  // GitHub repo page -> try README raw first, then HTML
  onProgress?.('正在解析音源目录页面...');
  const ghRepo = /^https?:\/\/github\.com\/([^/]+)\/([^/?#]+)\/?$/i.exec(url);
  let pageText = '';
  if (ghRepo) {
    for (const branch of ['main', 'master']) {
      pageText = await fetchWithProxyFallback(
        `https://raw.githubusercontent.com/${ghRepo[1]}/${ghRepo[2]}/${branch}/README.md`
      );
      if (pageText) break;
    }
  }
  if (!pageText) {
    pageText = await fetchWithProxyFallback(url);
  }
  if (!pageText) return [];

  // Extract all .js links & deduplicate by canonical script URL (preferring domestic mirror!)
  const found = pageText.match(/https?:\/\/[^\s"'<>()`]+\.js(?:\?[^\s"'<>()`]*)?/gi) || [];
  const byCanon = new Map<string, string>();
  for (const link of found) {
    const clean = link.replace(/[),.;]+$/, '');
    const canon = canonicalScriptUrl(clean);
    const existing = byCanon.get(canon);
    const isProxied = PROXY_PREFIXES.some((p) => clean.toLowerCase().startsWith(p)) || clean.includes('jsdelivr');
    if (!existing || isProxied) {
      byCanon.set(canon, clean);
    }
  }

  const uniqueLinks = Array.from(byCanon.values());
  if (uniqueLinks.length === 0) return [];

  const results: InstalledPlugin[] = [];
  let done = 0;
  let cursor = 0;
  const total = uniqueLinks.length;
  onProgress?.(`正在批量导入 (0/${total})...`);

  const workers = Array.from({ length: Math.min(6, total) }, async () => {
    while (cursor < total) {
      const link = uniqueLinks[cursor++];
      const text = await fetchWithProxyFallback(link);
      done++;
      onProgress?.(`正在批量导入 (${done}/${total})...`);
      if (text && text.length > 80 && !text.trim().startsWith('<!doctype') && !text.trim().startsWith('<html')) {
        const fname = link.split('/').pop()?.split('?')[0] || 'plugin.js';
        results.push(inspectAndBuildPlugin(text, fname, link));
      }
    }
  });
  await Promise.all(workers);
  return deduplicatePlugins(results);
}

async function fetchWithProxyFallback(url: string): Promise<string> {
  const candidates = [url];
  if (url.includes('raw.githubusercontent.com') && !url.startsWith('https://gh-proxy.org/')) {
    candidates.unshift(`https://gh-proxy.org/${url}`);
  } else if (url.startsWith('https://gh-proxy.org/')) {
    candidates.push(url.replace('https://gh-proxy.org/', ''));
  }

  for (const u of candidates) {
    const ctrl = new AbortController();
    const timer = setTimeout(() => ctrl.abort(), 8000);
    try {
      const resp = await fetch(u, { signal: ctrl.signal, redirect: 'follow', headers: { 'User-Agent': UA } });
      if (resp.ok) {
        const txt = await resp.text();
        if (txt && txt.length > 40) return txt;
      }
    } catch {
      // try next candidate
    } finally {
      clearTimeout(timer);
    }
  }
  return '';
}
