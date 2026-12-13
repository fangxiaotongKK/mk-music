import Hls from 'hls.js';
import type { LyricLine } from '../../shared/types';

export function formatTime(ms: number): string {
  if (!Number.isFinite(ms) || ms <= 0) return '00:00';
  const totalSec = Math.floor(ms / 1000);
  const m = Math.floor(totalSec / 60);
  const s = totalSec % 60;
  return `${String(m).padStart(2, '0')}:${String(s).padStart(2, '0')}`;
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

/**
 * Extracts a harmonious pair of Morandi ambient colors from any album cover image via offscreen Canvas.
 */
export function extractCoverColors(imageUrl: string | null): Promise<[string, string]> {
  const fallback: [string, string] = ['#6E85A3', '#495870'];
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

        let r1 = 0, g1 = 0, b1 = 0, n1 = 0;
        let r2 = 0, g2 = 0, b2 = 0, n2 = 0;
        for (let i = 0; i < data.length; i += 4) {
          const r = data[i], g = data[i + 1], b = data[i + 2];
          const max = Math.max(r, g, b);
          const min = Math.min(r, g, b);
          const sat = max === 0 ? 0 : (max - min) / max;
          const lum = (r * 0.299 + g * 0.587 + b * 0.114) / 255;
          if (lum > 0.14 && lum < 0.88 && sat > 0.18) {
            r1 += r; g1 += g; b1 += b; n1++;
          } else {
            r2 += r; g2 += g; b2 += b; n2++;
          }
        }
        // Lift overly dark or muddy charcoal covers into luminous refined Morandi tones
        const toLuminousHex = (r: number, g: number, b: number, minLum: number) => {
          let rr = Math.max(0, Math.min(255, r));
          let gg = Math.max(0, Math.min(255, g));
          let bb = Math.max(0, Math.min(255, b));
          const max = Math.max(rr, gg, bb);
          const min = Math.min(rr, gg, bb);
          const sat = max === 0 ? 0 : (max - min) / max;
          const lum = (rr * 0.299 + gg * 0.587 + bb * 0.114) / 255;
          // If nearly neutral dark gray/black, blend gently toward refined cool slate-blue
          if (sat < 0.14 && lum < 0.45) {
            rr = rr * 0.4 + 114 * 0.6;
            gg = gg * 0.4 + 136 * 0.6;
            bb = bb * 0.4 + 168 * 0.6;
          }
          const curLum = (rr * 0.299 + gg * 0.587 + bb * 0.114) / 255;
          if (curLum < minLum) {
            const lift = (minLum - curLum) / Math.max(0.15, 1 - curLum);
            rr = rr + (232 - rr) * lift;
            gg = gg + (236 - gg) * lift;
            bb = bb + (244 - bb) * lift;
          }
          return (
            '#' +
            [rr, gg, bb]
              .map((v) => Math.max(60, Math.min(230, Math.round(v))).toString(16).padStart(2, '0'))
              .join('')
          );
        };

        const p =
          n1 > 4
            ? toLuminousHex(r1 / n1, g1 / n1, b1 / n1, 0.46)
            : n2 > 0
              ? toLuminousHex(r2 / n2, g2 / n2, b2 / n2, 0.52)
              : fallback[0];
        const s =
          n2 > 4
            ? toLuminousHex((r2 / n2) * 0.78, (g2 / n2) * 0.78, (b2 / n2) * 0.84, 0.36)
            : n1 > 0
              ? toLuminousHex((r1 / n1) * 0.72, (g1 / n1) * 0.72, (b1 / n1) * 0.80, 0.36)
              : fallback[1];
        resolve([p, s]);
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
