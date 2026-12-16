import Hls from 'hls.js';
import type { LyricLine } from '../../shared/types';

export function formatTime(ms: number): string {
  if (!Number.isFinite(ms) || ms <= 0) return '00:00';
  const totalSec = Math.floor(ms / 1000);
  const m = Math.floor(totalSec / 60);
  const s = totalSec % 60;
  return `${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`;
}

export function parseLrcText(raw: string): LyricLine[] {
  if (!raw) return [];
  const out: LyricLine[] = [];
  const re = /\[(\d{1,2}):(\d{2})(?:\.(\d{1,3}))?\]/g;
  for (const line of raw.split(/\r?\n/)) {
    const matches = [...line.matchAll(re)];
    if (!matches.length) continue;
    const text = line.replace(re, '').trim();
    if (!text) continue;
    for (const m of matches) {
      const min = Number(m[1]);
      const sec = Number(m[2]);
      const frac = m[3] ? Number(m[3].padEnd(3, '0').slice(0, 3)) : 0;
      out.push({ timeMs: min * 60000 + sec * 1000 + frac, text });
    }
  }
  out.sort((a, b) => a.timeMs - b.timeMs);
  return out;
}

export function findActiveLyricIndex(lyrics: LyricLine[], positionMs: number): number {
  if (!lyrics.length) return -1;
  let lo = 0;
  let hi = lyrics.length - 1;
  let ans = -1;
  while (lo <= hi) {
    const mid = (lo + hi) >> 1;
    if (lyrics[mid].timeMs <= positionMs + 180) {
      ans = mid;
      lo = mid + 1;
    } else {
      hi = mid - 1;
    }
  }
  return ans;
}

function rgbToHsl(r: number, g: number, b: number): [number, number, number] {
  const rn = r / 255;
  const gn = g / 255;
  const bn = b / 255;
  const max = Math.max(rn, gn, bn);
  const min = Math.min(rn, gn, bn);
  const l = (max + min) / 2;
  if (max === min) return [0, 0, l];
  const d = max - min;
  const s = l > 0.5 ? d / (2 - max - min) : d / (max + min);
  let h = 0;
  if (max === rn) h = (gn - bn) / d + (gn < bn ? 6 : 0);
  else if (max === gn) h = (bn - rn) / d + 2;
  else h = (rn - gn) / d + 4;
  return [h * 60, s, l];
}

function hslToHex(h: number, s: number, l: number): string {
  const hue = ((h % 360) + 360) % 360;
  const sat = Math.max(0, Math.min(1, s));
  const lig = Math.max(0, Math.min(1, l));
  const c = (1 - Math.abs(2 * lig - 1)) * sat;
  const x = c * (1 - Math.abs(((hue / 60) % 2) - 1));
  const m = lig - c / 2;
  let r = 0, g = 0, b = 0;
  if (hue < 60) [r, g, b] = [c, x, 0];
  else if (hue < 120) [r, g, b] = [x, c, 0];
  else if (hue < 180) [r, g, b] = [0, c, x];
  else if (hue < 240) [r, g, b] = [0, x, c];
  else if (hue < 300) [r, g, b] = [x, 0, c];
  else [r, g, b] = [c, 0, x];
  return (
    '#' +
    [r + m, g + m, b + m]
      .map((v) => Math.max(0, Math.min(255, Math.round(v * 255))).toString(16).padStart(2, '0'))
      .join('')
  );
}

/**
 * Extracts a vivid, cover-harmonized pair of luminous colors from any album cover via hue-clustered Canvas sampling.
 */
export function extractCoverColors(imageUrl: string | null): Promise<[string, string]> {
  const fallback: [string, string] = ['#76A6E8', '#5270A2'];
  if (!imageUrl) return Promise.resolve(fallback);

  return new Promise((resolve) => {
    const img = new Image();
    img.crossOrigin = 'anonymous';
    const timer = setTimeout(() => resolve(fallback), 3500);

    img.onload = () => {
      clearTimeout(timer);
      try {
        const c = document.createElement('canvas');
        c.width = 24;
        c.height = 24;
        const ctx = c.getContext('2d');
        if (!ctx) return resolve(fallback);
        ctx.drawImage(img, 0, 0, 24, 24);
        const data = ctx.getImageData(0, 0, 24, 24).data;

        // 12 hue buckets (30° each) so vibrant dominant colors win instead of averaging into muddy gray!
        const buckets = Array.from({ length: 12 }, () => ({
          sinSum: 0,
          cosSum: 0,
          sSum: 0,
          lSum: 0,
          weightSum: 0,
          count: 0
        }));

        for (let i = 0; i < data.length; i += 4) {
          const r = data[i], g = data[i + 1], b = data[i + 2];
          const [h, s, l] = rgbToHsl(r, g, b);
          if (s >= 0.14 && l >= 0.06 && l <= 0.94) {
            const idx = Math.floor(((h % 360) + 360) % 360 / 30) % 12;
            const lumWeight = 0.55 + (1 - Math.abs(l - 0.52));
            const satWeight = 0.35 + s * 1.45;
            const w = lumWeight * satWeight;
            const rad = (h * Math.PI) / 180;
            const bk = buckets[idx];
            bk.sinSum += Math.sin(rad) * w;
            bk.cosSum += Math.cos(rad) * w;
            bk.sSum += s * w;
            bk.lSum += l * w;
            bk.weightSum += w;
            bk.count++;
          }
        }

        const ranked = buckets
          .map((bk, idx) => ({
            idx,
            bk,
            score: bk.count > 0 ? bk.weightSum * Math.pow(bk.count, 0.35) : 0
          }))
          .filter((x) => x.bk.count >= 3)
          .sort((a, b) => b.score - a.score);

        if (ranked.length === 0) {
          resolve(fallback);
          return;
        }

        const top = ranked[0].bk;
        const h1 = ((Math.atan2(top.sinSum, top.cosSum) * 180) / Math.PI + 360) % 360;
        const s1 = Math.max(0.28, Math.min(0.62, (top.sSum / top.weightSum) * 0.95));
        const l1 = Math.max(0.54, Math.min(0.68, top.lSum / top.weightSum + 0.10));
        const p = hslToHex(h1, s1, l1);

        const secondEntry = ranked.find((x) => {
          const diff = Math.abs(x.idx - ranked[0].idx);
          return Math.min(diff, 12 - diff) >= 2;
        });
        let sColor: string;
        if (secondEntry) {
          const sb = secondEntry.bk;
          const h2 = ((Math.atan2(sb.sinSum, sb.cosSum) * 180) / Math.PI + 360) % 360;
          const s2 = Math.max(0.24, Math.min(0.54, (sb.sSum / sb.weightSum) * 0.88));
          const l2 = Math.max(0.42, Math.min(0.56, sb.lSum / sb.weightSum + 0.04));
          sColor = hslToHex(h2, s2, l2);
        } else {
          sColor = hslToHex(h1 + 20, Math.max(0.24, s1 * 0.78), Math.max(0.38, l1 - 0.14));
        }

        resolve([p, sColor]);
      } catch {
        resolve(fallback);
      }
    };
    img.onerror = () => {
      clearTimeout(timer);
      resolve(fallback);
    };
    img.src = imageUrl;
  });
}

/**
 * Unified HTML5 `<audio>` + `hls.js` desktop audio driver supporting MP3/FLAC/M4A/WAV/OGG/AAC
 * as well as live `.m3u8` HLS domestic Chinese radio streams!
 */
export class DesktopAudioDriver {
  readonly audio: HTMLAudioElement;
  private hls: Hls | null = null;

  constructor() {
    this.audio = new Audio();
    this.audio.preload = 'auto';
  }

  loadAndPlay(url: string, startPositionMs = 0, autoPlay = true): void {
    this.destroyHls();
    const isHls = /\.m3u8(\?|$)/i.test(url) || /chunklist/i.test(url) || /playlist\.m3u8/i.test(url);

    if (isHls && Hls.isSupported()) {
      const hls = new Hls({
        enableWorker: true,
        lowLatencyMode: false,
        backBufferLength: 30,
        maxBufferLength: 60
      });
      this.hls = hls;
      hls.loadSource(url);
      hls.attachMedia(this.audio);
      hls.on(Hls.Events.MANIFEST_PARSED, () => {
        if (startPositionMs > 0 && Number.isFinite(this.audio.duration)) {
          this.audio.currentTime = startPositionMs / 1000;
        }
        if (autoPlay) {
          this.audio.play().catch(() => {});
        }
      });
      hls.on(Hls.Events.ERROR, (_e, data) => {
        if (data.fatal) {
          if (data.type === Hls.ErrorTypes.NETWORK_ERROR) {
            hls.startLoad();
          } else if (data.type === Hls.ErrorTypes.MEDIA_ERROR) {
            hls.recoverMediaError();
          } else {
            this.audio.dispatchEvent(new Event('error'));
          }
        }
      });
    } else {
      this.audio.src = url;
      this.audio.load();
      if (startPositionMs > 0) {
        const applySeek = () => {
          if (Number.isFinite(this.audio.duration) && startPositionMs / 1000 < this.audio.duration) {
            this.audio.currentTime = startPositionMs / 1000;
          }
          this.audio.removeEventListener('loadedmetadata', applySeek);
        };
        this.audio.addEventListener('loadedmetadata', applySeek);
      }
      if (autoPlay) {
        this.audio.play().catch(() => {});
      }
    }
  }

  pause(): void {
    this.audio.pause();
  }

  play(): Promise<void> {
    return this.audio.play();
  }

  seekTo(ms: number): void {
    if (!Number.isFinite(this.audio.duration)) return;
    this.audio.currentTime = Math.max(0, Math.min(ms / 1000, this.audio.duration));
  }

  setVolume(vol: number): void {
    this.audio.volume = Math.max(0, Math.min(1, vol));
  }

  stop(): void {
    this.destroyHls();
    this.audio.pause();
    this.audio.removeAttribute('src');
    this.audio.load();
  }

  private destroyHls(): void {
    if (this.hls) {
      this.hls.destroy();
      this.hls = null;
    }
  }
}
