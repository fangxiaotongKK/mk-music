import React, { useEffect, useMemo, useRef, useState } from 'react';
import { Disc3, Podcast, Radio } from 'lucide-react';
import mkLogoPng from '../assets/mk-logo.png';

/**
 * Unified MK音乐 Circular Sonic Vinyl Emblem (matching Android & Windows icons).
 */
export function MkLogoMark({ size = 34 }: { size?: number }) {
  return (
    <img
      src={mkLogoPng}
      alt="MK音乐"
      draggable={false}
      style={{
        width: size,
        height: size,
        borderRadius: '50%',
        display: 'block',
        objectFit: 'cover',
        flexShrink: 0,
        boxShadow: '0 3px 10px rgba(6, 12, 18, 0.22)'
      }}
    />
  );
}

/**
 * Top-left Brand Lockup: Circular Sonic Vinyl Emblem + Larger, Delicate Refined `MK音乐` Wordmark
 * (airy light-regular stroke weight — zero heavy bold blockiness!)
 */
export function MkBrandLockup() {
  return (
    <div style={{ display: 'inline-flex', alignItems: 'center', gap: 11 }}>
      <MkLogoMark size={34} />
      <span
        style={{
          fontFamily: '"Segoe UI Variable Display", "Segoe UI", "PingFang SC", "Microsoft YaHei", sans-serif',
          fontSize: 19.5,
          fontWeight: 350,
          letterSpacing: '0.07em',
          color: 'var(--text-primary)',
          lineHeight: 1,
          display: 'inline-flex',
          alignItems: 'baseline',
          WebkitFontSmoothing: 'antialiased'
        }}
      >
        <span style={{ fontWeight: 400, letterSpacing: '0.05em', marginRight: 3 }}>MK</span>
        <span style={{ fontWeight: 300 }}>音乐</span>
      </span>
    </div>
  );
}

/**
 * Stylized `词` badge icon matching the custom Android lyrics button aesthetic.
 */
export function LyricBadgeIcon({ active = false, size = 22 }: { active?: boolean; size?: number }) {
  return (
    <svg width={size} height={size} viewBox="0 0 24 24" fill="none">
      <rect
        x="1.5"
        y="2"
        width="21"
        height="20"
        rx="5.5"
        fill={active ? 'currentColor' : 'none'}
        stroke="currentColor"
        strokeWidth="1.65"
      />
      <text
        x="12"
        y="16.2"
        textAnchor="middle"
        fontSize="12.5"
        fontWeight="600"
        fill={active ? 'var(--play-fg)' : 'currentColor'}
        fontFamily="PingFang SC, Microsoft YaHei, sans-serif"
      >
        词
      </text>
    </svg>
  );
}

const MORANDI_THEMES: [string, string, string][] = [
  ['#242E3D', '#4A6280', '#8FB2D9'],
  ['#332533', '#684A69', '#BA8EBD'],
  ['#21332E', '#466E63', '#88C4B3'],
  ['#382B22', '#735845', '#C4A087'],
  ['#25293E', '#4F5985', '#95A2D9'],
  ['#362428', '#734B54', '#C48E9B']
];

import defaultCover01 from '../assets/default-covers/default_cover_01.jpg';
import defaultCover02 from '../assets/default-covers/default_cover_02.jpg';
import defaultCover03 from '../assets/default-covers/default_cover_03.jpg';
import defaultCover04 from '../assets/default-covers/default_cover_04.jpg';
import defaultCover05 from '../assets/default-covers/default_cover_05.jpg';
import defaultCover06 from '../assets/default-covers/default_cover_06.jpg';
import defaultCover07 from '../assets/default-covers/default_cover_07.jpg';
import defaultCover08 from '../assets/default-covers/default_cover_08.jpg';
import defaultCover09 from '../assets/default-covers/default_cover_09.jpg';
import defaultCover10 from '../assets/default-covers/default_cover_10.jpg';
import defaultCover11 from '../assets/default-covers/default_cover_11.jpg';
import defaultCover12 from '../assets/default-covers/default_cover_12.jpg';

const DEFAULT_COVER_PRESETS: Array<{ src: string; primary: string; secondary: string }> = [
  { src: defaultCover01, primary: '#E0966C', secondary: '#5C6994' },
  { src: defaultCover02, primary: '#3E7C85', secondary: '#8CAEB5' },
  { src: defaultCover03, primary: '#B85A9E', secondary: '#3B7A9E' },
  { src: defaultCover04, primary: '#D49EA8', secondary: '#9C92B2' },
  { src: defaultCover05, primary: '#C69754', secondary: '#7F8654' },
  { src: defaultCover06, primary: '#C89452', secondary: '#3D5B5C' },
  { src: defaultCover07, primary: '#C76B38', secondary: '#7A4C2E' },
  { src: defaultCover08, primary: '#6B78B4', secondary: '#3B4268' },
  { src: defaultCover09, primary: '#A88B68', secondary: '#7E8F78' },
  { src: defaultCover10, primary: '#5EA8D0', secondary: '#E2A8BC' },
  { src: defaultCover11, primary: '#4AB890', secondary: '#315266' },
  { src: defaultCover12, primary: '#4E9EA8', secondary: '#C89B66' }
];

function hashStr(s: string): number {
  let h = 0;
  for (let i = 0; i < s.length; i++) h = (h * 31 + s.charCodeAt(i)) | 0;
  return Math.abs(h);
}

export function getDefaultCoverArt(seed: string): { src: string; primary: string; secondary: string } {
  return DEFAULT_COVER_PRESETS[hashStr(seed) % DEFAULT_COVER_PRESETS.length];
}

/**
 * Curated high-aesthetic artwork component backed by 12 diverse default cover artworks
 * (anime, landscapes, portraits, neon night, pastel ocean, cozy lo-fi, aurora, vintage vinyl).
 */
export function CoverArt({
  src,
  seed,
  size = 48,
  radius = 13,
  kind = 'music',
  minimal = false,
  className = ''
}: {
  src?: string | null;
  seed: string;
  size?: number | string;
  radius?: number;
  kind?: 'music' | 'radio' | 'podcast';
  minimal?: boolean;
  className?: string;
}) {
  const [failed, setFailed] = useState(false);
  useEffect(() => {
    setFailed(false);
  }, [src]);
  const themeIdx = useMemo(() => (minimal ? 0 : hashStr(seed) % MORANDI_THEMES.length), [seed, minimal]);
  const [base, mid, glow] = MORANDI_THEMES[themeIdx];
  const showImg = Boolean(src && !failed);
  const defaultSrc = useMemo(() => getDefaultCoverArt(seed).src, [seed]);
  const iconPx = typeof size === 'number' ? Math.round(size * 0.42) : 26;

  return (
    <div
      className={className}
      style={{
        width: size,
        height: size,
        borderRadius: radius,
        position: 'relative',
        overflow: 'hidden',
        flexShrink: 0,
        background: `linear-gradient(135deg, ${base}, ${mid})`,
        display: 'flex',
        alignItems: 'center',
        justifyContent: 'center'
      }}
    >
      {minimal ? (
        <>
          <svg
            width="100%"
            height="100%"
            viewBox="0 0 80 80"
            style={{ position: 'absolute', inset: 0, opacity: 0.42 }}
          >
            <circle cx="40" cy="40" r="34" fill={glow} fillOpacity="0.22" />
            <circle cx="40" cy="40" r="24" stroke="#fff" strokeOpacity="0.22" strokeWidth="1.4" fill="none" />
            <circle cx="40" cy="40" r="34" stroke="#fff" strokeOpacity="0.14" strokeWidth="1.2" fill="none" />
          </svg>
          <Disc3 size={iconPx} color="rgba(255,255,255,0.82)" strokeWidth={1.6} />
        </>
      ) : (
        <img
          src={defaultSrc}
          alt=""
          loading="lazy"
          style={{
            position: 'absolute',
            inset: 0,
            width: '100%',
            height: '100%',
            objectFit: 'cover'
          }}
        />
      )}

      {showImg && (
        <img
          src={src!}
          alt=""
          loading="lazy"
          onError={() => setFailed(true)}
          style={{
            position: 'absolute',
            inset: 0,
            width: '100%',
            height: '100%',
            objectFit: 'cover'
          }}
        />
      )}

      {!showImg && (kind === 'radio' || kind === 'podcast') && (
        <div
          style={{
            position: 'absolute',
            right: 5,
            bottom: 5,
            width: 20,
            height: 20,
            borderRadius: 999,
            background: 'rgba(15, 18, 24, 0.56)',
            backdropFilter: 'blur(6px)',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'center'
          }}
        >
          {kind === 'radio' ? (
            <Radio size={11} color="#fff" strokeWidth={2} />
          ) : (
            <Podcast size={11} color="#fff" strokeWidth={2} />
          )}
        </div>
      )}
    </div>
  );
}

function parseHexRgb(hex: string): [number, number, number] {
  const clean = hex.replace('#', '');
  if (clean.length !== 6) return [124, 152, 188];
  const r = parseInt(clean.slice(0, 2), 16);
  const g = parseInt(clean.slice(2, 4), 16);
  const b = parseInt(clean.slice(4, 6), 16);
  if (Number.isNaN(r) || Number.isNaN(g) || Number.isNaN(b)) return [124, 152, 188];
  return [r, g, b];
}

function mixRgb(a: [number, number, number], b: [number, number, number], t: number): [number, number, number] {
  return [
    Math.round(a[0] + (b[0] - a[0]) * t),
    Math.round(a[1] + (b[1] - a[1]) * t),
    Math.round(a[2] + (b[2] - a[2]) * t)
  ];
}

function rgbaStr(rgb: [number, number, number], alpha: number): string {
  return `rgba(${rgb[0]},${rgb[1]},${rgb[2]},${alpha.toFixed(3)})`;
}

function hslToRgbTuple(h: number, s: number, l: number): [number, number, number] {
  const hue = ((h % 360) + 360) % 360;
  const sat = Math.max(0, Math.min(1, s));
  const lig = Math.max(0, Math.min(1, l));
  const c = (1 - Math.abs(2 * lig - 1)) * sat;
  const x = c * (1 - Math.abs(((hue / 60) % 2) - 1));
  const m = lig - c / 2;
  let rr = 0, gg = 0, bb = 0;
  if (hue < 60) [rr, gg, bb] = [c, x, 0];
  else if (hue < 120) [rr, gg, bb] = [x, c, 0];
  else if (hue < 180) [rr, gg, bb] = [0, c, x];
  else if (hue < 240) [rr, gg, bb] = [0, x, c];
  else if (hue < 300) [rr, gg, bb] = [x, 0, c];
  else [rr, gg, bb] = [c, 0, x];
  return [
    Math.round((rr + m) * 255),
    Math.round((gg + m) * 255),
    Math.round((bb + m) * 255)
  ];
}

/**
 * Derives a gentle, eye-comfortable body tone AND a high-saturation vibrant front-tip accent
 * from the album cover's exact hue: calm across the played span, rich luminous glow at the leading edge!
 */
function deriveCoverProgressColors(
  hex: string,
  isDark: boolean
): { softBody: [number, number, number]; vividFront: [number, number, number] } {
  const [r, g, b] = parseHexRgb(hex);
  const rn = r / 255, gn = g / 255, bn = b / 255;
  const max = Math.max(rn, gn, bn), min = Math.min(rn, gn, bn);
  const l = (max + min) / 2;
  let h = 212;
  let s = 0;
  if (max !== min) {
    const d = max - min;
    s = l > 0.5 ? d / (2 - max - min) : d / (max + min);
    if (max === rn) h = ((gn - bn) / d + (gn < bn ? 6 : 0)) * 60;
    else if (max === gn) h = ((bn - rn) / d + 2) * 60;
    else h = ((rn - gn) / d + 4) * 60;
  }

  if (s < 0.10) {
    // Monochrome cover -> calm silver-blue body with vivid azure front glow
    return {
      softBody: hslToRgbTuple(212, isDark ? 0.22 : 0.30, isDark ? 0.72 : 0.50),
      vividFront: hslToRgbTuple(212, isDark ? 0.78 : 0.84, isDark ? 0.66 : 0.50)
    };
  }

  const bodyS = isDark
    ? Math.max(0.28, Math.min(0.46, s * 0.80))
    : Math.max(0.32, Math.min(0.50, s * 0.84));
  const bodyL = isDark
    ? Math.max(0.64, Math.min(0.74, l + 0.12))
    : Math.max(0.48, Math.min(0.58, l));

  // Leading front tip: high-saturation vivid cover hue for a crisp, lively glowing edge!
  const frontS = isDark
    ? Math.max(0.80, Math.min(0.95, s * 1.48))
    : Math.max(0.82, Math.min(0.96, s * 1.52));
  const frontL = isDark
    ? Math.max(0.62, Math.min(0.72, l + 0.10))
    : Math.max(0.48, Math.min(0.56, l));

  return {
    softBody: hslToRgbTuple(h, bodyS, bodyL),
    vividFront: hslToRgbTuple(h, frontS, frontL)
  };
}

// Deterministic optical starlight mote seeds (ported directly from Android's living LiquidProgressBar!)
const LUMINOUS_MOTES = [
  { phaseOffset: 0.02, speed: 1.00, yCenter: 0.28, yAmp: 0.14, reach: 1.00, r: 1.7, maxA: 0.88 },
  { phaseOffset: 0.15, speed: 1.18, yCenter: 0.70, yAmp: 0.15, reach: 0.88, r: 1.3, maxA: 0.72 },
  { phaseOffset: 0.27, speed: 0.88, yCenter: 0.46, yAmp: 0.12, reach: 0.96, r: 2.1, maxA: 0.94 },
  { phaseOffset: 0.39, speed: 1.26, yCenter: 0.22, yAmp: 0.10, reach: 0.76, r: 1.1, maxA: 0.65 },
  { phaseOffset: 0.51, speed: 0.95, yCenter: 0.78, yAmp: 0.12, reach: 0.92, r: 1.6, maxA: 0.82 },
  { phaseOffset: 0.63, speed: 1.10, yCenter: 0.54, yAmp: 0.16, reach: 0.84, r: 1.9, maxA: 0.90 },
  { phaseOffset: 0.74, speed: 0.92, yCenter: 0.36, yAmp: 0.11, reach: 0.70, r: 1.2, maxA: 0.70 },
  { phaseOffset: 0.85, speed: 1.22, yCenter: 0.62, yAmp: 0.13, reach: 0.95, r: 1.5, maxA: 0.84 },
  { phaseOffset: 0.93, speed: 1.05, yCenter: 0.48, yAmp: 0.15, reach: 0.62, r: 2.0, maxA: 0.92 },
  { phaseOffset: 0.09, speed: 1.32, yCenter: 0.30, yAmp: 0.09, reach: 0.54, r: 1.0, maxA: 0.76 },
  { phaseOffset: 0.44, speed: 0.82, yCenter: 0.66, yAmp: 0.10, reach: 1.06, r: 1.4, maxA: 0.74 },
  { phaseOffset: 0.68, speed: 1.15, yCenter: 0.40, yAmp: 0.14, reach: 0.78, r: 1.8, maxA: 0.86 }
];

/**
 * Living 60fps Canvas Luminous Progress Bar (1:1 port of Android MK音乐's LiquidProgressBar!):
 * - 7-stop silky cover-adaptive gradient with crisp straight vertical leading edge
 * - Volumetric radial bloom + flowing shimmer pulse while playing
 * - Exponential forward light spill into the unplayed track
 * - Living starlight motes drifting & converging smoothly into the luminous edge (zero idle CPU when paused!)
 */
export function LuminousProgressBar({
  progress,
  accentHex,
  height = 5,
  interactive = true,
  isLive = false,
  isPlaying = true,
  isDark,
  dockFlush = false,
  onSeekRatio
}: {
  progress: number;
  accentHex: string;
  height?: number;
  interactive?: boolean;
  isLive?: boolean;
  isPlaying?: boolean;
  isDark?: boolean;
  dockFlush?: boolean;
  onSeekRatio?: (ratio: number) => void;
}) {
  const trackRef = useRef<HTMLDivElement>(null);
  const canvasRef = useRef<HTMLCanvasElement>(null);
  const [dragging, setDragging] = useState(false);
  const [hovered, setHovered] = useState(false);
  const [dragRatio, setDragRatio] = useState(progress);

  const resolvedDark =
    typeof isDark === 'boolean' ? isDark : document.documentElement.getAttribute('data-theme') === 'dark';

  const clamped = Math.max(0, Math.min(1, isLive ? 1 : dragging ? dragRatio : progress));
  const maxVisualHeight = height + 3.5;
  const visualHeight = dragging ? maxVisualHeight : hovered && interactive && !isLive ? height + 1.8 : height;
  const scaleY = visualHeight / maxVisualHeight;

  // Keep live animation parameters in refs so the 60fps rAF clock NEVER resets on audio progress ticks!
  const startMsRef = useRef(performance.now());
  const targetRatioRef = useRef(clamped);
  const smoothRatioRef = useRef(clamped);
  const accentRef = useRef(accentHex);
  const darkRef = useRef(resolvedDark);
  const dockFlushRef = useRef(dockFlush);
  const playingRef = useRef(isPlaying);
  const draggingRef = useRef(dragging);
  const heightRef = useRef(visualHeight);
  const repaintOnceRef = useRef<(() => void) | null>(null);

  targetRatioRef.current = clamped;
  accentRef.current = accentHex;
  darkRef.current = resolvedDark;
  dockFlushRef.current = dockFlush;
  playingRef.current = isPlaying;
  draggingRef.current = dragging;
  heightRef.current = visualHeight;

  useEffect(() => {
    const canvas = canvasRef.current;
    if (!canvas) return;
    let rafId = 0;
    let running = true;

    const drawFrame = (nowMs: number) => {
      if (!running) return;
      // Use untransformed offsetWidth/offsetHeight so GPU `scaleY` swell NEVER reallocates canvas backing buffer!
      const w = canvas.offsetWidth;
      const h = canvas.offsetHeight;
      if (w > 1 && h > 1) {
        const dpr = Math.min(window.devicePixelRatio || 1, 2);
        const pw = Math.round(w * dpr);
        const ph = Math.round(h * dpr);
        if (canvas.width !== pw || canvas.height !== ph) {
          canvas.width = pw;
          canvas.height = ph;
        }
        const ctx = canvas.getContext('2d');
        if (ctx) {
          ctx.setTransform(dpr, 0, 0, dpr, 0, 0);
          ctx.clearRect(0, 0, w, h);

          // Smoothly interpolate progress bar width at 60fps (instant when dragging or jumping tracks)
          if (draggingRef.current || Math.abs(targetRatioRef.current - smoothRatioRef.current) > 0.08) {
            smoothRatioRef.current = targetRatioRef.current;
          } else {
            smoothRatioRef.current += (targetRatioRef.current - smoothRatioRef.current) * 0.14;
          }

          const fillW = Math.max(0, Math.min(w, w * smoothRatioRef.current));
          const darkMode = darkRef.current;
          const isDock = dockFlushRef.current;

          // For the NowPlaying player page (`!isDock`), draw an ultra-delicate unplayed rail inside the canvas
          // whose left end dissolves cleanly behind the comet tail (no heavy opaque gray pill blocking the fade-out!)
          if (!isDock) {
            const railRgb: [number, number, number] = darkMode ? [255, 255, 255] : [20, 22, 26];
            const railAlpha = darkMode ? 0.085 : 0.095;
            if (fillW > 24) {
              const railFadeEnd = Math.min(fillW * 0.72, w * 0.45);
              const railGrad = ctx.createLinearGradient(0, 0, Math.max(1, railFadeEnd), 0);
              railGrad.addColorStop(0.0, rgbaStr(railRgb, 0.0));
              railGrad.addColorStop(0.35, rgbaStr(railRgb, railAlpha * 0.35));
              railGrad.addColorStop(1.0, rgbaStr(railRgb, railAlpha));
              ctx.fillStyle = railGrad;
              ctx.fillRect(0, 0, railFadeEnd, h);
              ctx.fillStyle = rgbaStr(railRgb, railAlpha);
              ctx.fillRect(railFadeEnd, 0, w - railFadeEnd, h);
            } else {
              ctx.fillStyle = rgbaStr(railRgb, railAlpha);
              ctx.fillRect(0, 0, w, h);
            }
          }

          if (fillW > 0.8) {
            const { softBody, vividFront } = deriveCoverProgressColors(accentRef.current, darkMode);
            const whiteRgb: [number, number, number] = [255, 255, 255];
            const midRgb = mixRgb(softBody, vividFront, 0.50);
            const tipRgb = vividFront;
            const elapsedSec = (nowMs - startMsRef.current) / 1000;
            const phase = playingRef.current ? (elapsedSec / 4.2) % 1 : 0.35;
            const pulse = playingRef.current ? 0.5 + 0.5 * Math.sin(elapsedSec * 2.6) : 0.4;

            // 1. Comet-tail optical fade-out gradient anchored to `fillW` (exact v1.0.30 tuning):
            const minGradSpan = Math.min(w, isDock ? 210 : 140);
            const gradSpan = Math.max(fillW, minGradSpan);
            const gradStartX = fillW - gradSpan;
            const grad = ctx.createLinearGradient(gradStartX, 0, fillW, 0);
            const whiteZoneFrac = Math.min(0.18, Math.max(14, h * 2.1) / Math.max(gradSpan, 1));
            const deepTailRgb: [number, number, number] = darkMode
              ? [Math.round(softBody[0] * 0.72), Math.round(softBody[1] * 0.72), Math.round(softBody[2] * 0.74)]
              : [Math.round(softBody[0] * 0.88), Math.round(softBody[1] * 0.88), Math.round(softBody[2] * 0.90)];
            const minTailAlpha = isDock ? (darkMode ? 0.08 : 0.14) : 0.0;
            const alphaPower = isDock ? 1.38 : 1.95;
            const stops = [0.0, 0.12, 0.25, 0.38, 0.52, 0.65, 0.76, 0.85, 0.92, 0.965, 1.0];
            for (const sPos of stops) {
              // Smooth color ramp: deep calm tail -> soft body -> high-saturation vivid cover front
              let rgb: [number, number, number];
              if (sPos < 0.45) {
                rgb = mixRgb(deepTailRgb, softBody, sPos / 0.45);
              } else {
                const vividT = Math.pow((sPos - 0.45) / 0.55, 1.35);
                rgb = mixRgb(softBody, vividFront, vividT);
              }
              // Smooth white-hot core ramp concentrated at the leading front
              const whiteStart = 1 - whiteZoneFrac * 1.65;
              if (sPos > whiteStart) {
                const wt = Math.max(0, Math.min(1, (sPos - whiteStart) / Math.max(0.01, 1 - whiteStart)));
                const easedW = Math.pow(wt * wt * (3 - 2 * wt), 1.35);
                rgb = mixRgb(rgb, whiteRgb, easedW * (darkMode ? 0.96 : 0.90));
              }
              // Comet-tail alpha fade-out toward the back end
              const alpha = minTailAlpha + (1 - minTailAlpha) * Math.pow(sPos, alphaPower);
              grad.addColorStop(sPos, rgbaStr(rgb, alpha));
            }
            ctx.fillStyle = grad;
            ctx.fillRect(0, 0, fillW, h);

            // 2. Thick volumetric white-to-vivid radial bloom (fixed natural radius, cleanly clipped to [0, fillW])
            const bloomRadius = Math.max(32, h * 5.2);
            const bloomLeft = Math.max(0, fillW - bloomRadius);
            if (fillW - bloomLeft > 1) {
              const rad = ctx.createRadialGradient(fillW, h * 0.5, 0, fillW, h * 0.5, bloomRadius);
              rad.addColorStop(0.0, `rgba(255,255,255,${(0.76 + pulse * 0.20).toFixed(3)})`);
              rad.addColorStop(0.24, `rgba(255,255,255,${(0.36 + pulse * 0.14).toFixed(3)})`);
              rad.addColorStop(0.52, rgbaStr(tipRgb, 0.34 + pulse * 0.12));
              rad.addColorStop(1.0, rgbaStr(midRgb, 0));
              ctx.fillStyle = rad;
              ctx.fillRect(bloomLeft, 0, fillW - bloomLeft, h);
            }

            // 3. Soft exponential forward luminous spill (dark mode only; light mode stays razor-clean at the edge!)
            if (darkMode) {
              const spillW = Math.min(w - fillW, Math.max(18, h * 2.8));
              if (spillW > 1) {
                const spill = ctx.createLinearGradient(fillW, 0, fillW + spillW, 0);
                spill.addColorStop(0.0, rgbaStr(mixRgb(tipRgb, whiteRgb, 0.35), 0.56 + pulse * 0.14));
                spill.addColorStop(0.32, rgbaStr(tipRgb, 0.24));
                spill.addColorStop(1.0, rgbaStr(midRgb, 0));
                ctx.fillStyle = spill;
                ctx.fillRect(fillW, 0, spillW, h);
              }
            }

            // 4. Thicker, brightest feathered pure-white luminous leading front cap (never squashed!)
            const whiteCapSpan = Math.max(5.0, h * 0.68);
            const capLeft = Math.max(0, fillW - whiteCapSpan);
            const capGrad = ctx.createLinearGradient(fillW - whiteCapSpan, 0, fillW, 0);
            capGrad.addColorStop(0.0, 'rgba(255,255,255,0)');
            capGrad.addColorStop(0.42, `rgba(255,255,255,${(0.72 + pulse * 0.18).toFixed(3)})`);
            capGrad.addColorStop(1.0, `rgba(255,255,255,${(0.96 + pulse * 0.04).toFixed(3)})`);
            ctx.fillStyle = capGrad;
            ctx.fillRect(capLeft, 0, fillW - capLeft, h);

            // 6. Delicate pure-white starlight motes drifting & converging cleanly (no colored outline/halo!)
            const gatherZone = Math.min(fillW, Math.max(46, h * 7.5));
            if (gatherZone > 12) {
              const scaleR = h >= 8 ? 0.58 : 0.44;
              for (const m of LUMINOUS_MOTES) {
                const t = (phase * m.speed + m.phaseOffset) % 1;
                const eased = t * t * (3 - 2 * t);
                const x = fillW - (1 - eased) * gatherZone * m.reach;
                if (x <= 2 || x >= fillW - 1) continue;

                const converge = 1 - eased * 0.30;
                const yNorm =
                  0.5 + (m.yCenter - 0.5) * converge + Math.sin(t * Math.PI * 2 + m.phaseOffset * 6) * m.yAmp;
                const y = Math.max(h * 0.16, Math.min(h * 0.84, yNorm * h));

                const fadeIn = Math.min(1, t / 0.22);
                const fadeOut = Math.min(1, (1 - t) / 0.12);
                const alpha = Math.min(0.92, m.maxA * fadeIn * fadeOut * (0.55 + 0.45 * eased));
                if (alpha <= 0.04) continue;

                const r = m.r * scaleR * (0.76 + 0.28 * eased);
                ctx.fillStyle = `rgba(255,255,255,${alpha.toFixed(3)})`;
                ctx.beginPath();
                ctx.arc(x, y, r, 0, Math.PI * 2);
                ctx.fill();
              }
            }
          }
        }
      }

      if (playingRef.current || draggingRef.current) {
        rafId = requestAnimationFrame(drawFrame);
      }
    };

    repaintOnceRef.current = () => {
      cancelAnimationFrame(rafId);
      rafId = requestAnimationFrame(drawFrame);
    };

    rafId = requestAnimationFrame(drawFrame);
    return () => {
      running = false;
      repaintOnceRef.current = null;
      cancelAnimationFrame(rafId);
    };
  }, [isPlaying, dragging]);

  // Repaint immediately when paused and user seeks or theme/cover changes
  useEffect(() => {
    if (!isPlaying && !dragging) {
      repaintOnceRef.current?.();
    }
  }, [clamped, accentHex, resolvedDark, visualHeight, isPlaying, dragging]);

  const updateFromClientX = (clientX: number, commit: boolean) => {
    if (!trackRef.current || isLive || !interactive) return;
    const rect = trackRef.current.getBoundingClientRect();
    if (rect.width <= 0) return;
    const r = Math.max(0, Math.min(1, (clientX - rect.left) / rect.width));
    setDragRatio(r);
    if (commit) onSeekRatio?.(r);
  };

  return (
    <div
      ref={trackRef}
      onMouseEnter={() => setHovered(true)}
      onMouseLeave={() => setHovered(false)}
      onPointerDown={(e) => {
        if (!interactive || isLive) return;
        (e.currentTarget as HTMLElement).setPointerCapture(e.pointerId);
        setDragging(true);
        updateFromClientX(e.clientX, false);
      }}
      onPointerMove={(e) => {
        if (!dragging) return;
        updateFromClientX(e.clientX, false);
      }}
      onPointerUp={(e) => {
        if (!dragging) return;
        setDragging(false);
        updateFromClientX(e.clientX, true);
      }}
      style={{
        position: 'relative',
        width: '100%',
        height: Math.max(maxVisualHeight + 10, 18),
        display: 'flex',
        alignItems: 'center',
        cursor: interactive && !isLive ? 'pointer' : 'default'
      }}
    >
      {/* Background rail: pure GPU `scaleY` symmetrical up+down swell (120fps zero canvas reallocation!) */}
      {/* In dockFlush mode, an opaque dock-matched rail backing prevents scrolling artwork above from bleeding through */}
      <div
        style={{
          position: 'relative',
          width: '100%',
          height: maxVisualHeight,
          borderRadius: dockFlush ? 0 : 999,
          background: dockFlush ? 'var(--dock-rail-solid)' : 'transparent',
          overflow: 'hidden',
          transform: `scaleY(${scaleY.toFixed(4)})`,
          transformOrigin: 'center center',
          willChange: 'transform',
          transition: 'transform 220ms cubic-bezier(0.34, 1.36, 0.64, 1)'
        }}
      >
        <canvas
          ref={canvasRef}
          style={{
            width: '100%',
            height: '100%',
            display: 'block'
          }}
        />
      </div>
    </div>
  );
}

/**
 * Tactile Cover-Adaptive Desktop Volume Slider:
 * - Dynamic active fill that smoothly shifts color intensity & brightness as volume moves from 0% -> 100%
 * - Elastic track thickness swell on hover (6px) & drag (7.5px)
 * - Smooth glowing knob feedback + mouse-wheel fine adjustment
 */
export function VolumeSlider({
  value,
  accentHex,
  isDark,
  width = 86,
  onChange
}: {
  value: number;
  accentHex: string;
  isDark: boolean;
  width?: number;
  onChange: (next: number) => void;
}) {
  const railRef = useRef<HTMLDivElement>(null);
  const [hovered, setHovered] = useState(false);
  const [dragging, setDragging] = useState(false);

  const clamped = Math.max(0, Math.min(1, value));
  const pct = clamped * 100;
  const trackH = dragging ? 7.5 : hovered ? 6 : 4;
  const knobSize = dragging ? 13 : hovered ? 11.5 : 9.5;

  const { softBody, vividFront } = useMemo(
    () => deriveCoverProgressColors(accentHex, isDark),
    [accentHex, isDark]
  );
  // Dynamically intensify fill tint as volume rises (calm soft at low vol -> rich luminous at high vol)
  const tipRgb = mixRgb(softBody, vividFront, 0.25 + clamped * 0.75);
  const fillBg =
    clamped <= 0.001
      ? 'transparent'
      : `linear-gradient(90deg, ${rgbaStr(softBody, 0.72 + clamped * 0.20)} 0%, ${rgbaStr(tipRgb, 0.96)} 100%)`;

  const applyClientX = (clientX: number) => {
    const el = railRef.current;
    if (!el) return;
    const rect = el.getBoundingClientRect();
    if (rect.width <= 0) return;
    const next = Math.max(0, Math.min(1, (clientX - rect.left) / rect.width));
    onChange(Math.round(next * 100) / 100);
  };

  return (
    <div
      ref={railRef}
      role="slider"
      aria-label="音量"
      aria-valuemin={0}
      aria-valuemax={100}
      aria-valuenow={Math.round(pct)}
      title={`音量 ${Math.round(pct)}%（滚轮可微调）`}
      onMouseEnter={() => setHovered(true)}
      onMouseLeave={() => setHovered(false)}
      onWheel={(e) => {
        e.preventDefault();
        const step = e.deltaY < 0 ? 0.05 : -0.05;
        onChange(Math.max(0, Math.min(1, Math.round((clamped + step) * 100) / 100)));
      }}
      onPointerDown={(e) => {
        (e.currentTarget as HTMLElement).setPointerCapture(e.pointerId);
        setDragging(true);
        applyClientX(e.clientX);
      }}
      onPointerMove={(e) => {
        if (!dragging) return;
        applyClientX(e.clientX);
      }}
      onPointerUp={(e) => {
        if (!dragging) return;
        setDragging(false);
        applyClientX(e.clientX);
      }}
      style={{
        position: 'relative',
        width,
        height: 24,
        display: 'flex',
        alignItems: 'center',
        cursor: 'pointer'
      }}
    >
      {/* Recessed track + dynamic cover-tinted active fill */}
      <div
        style={{
          position: 'relative',
          width: '100%',
          height: trackH,
          borderRadius: 999,
          background: 'var(--accent-track)',
          overflow: 'hidden',
          transition: 'height 220ms cubic-bezier(0.34, 1.4, 0.64, 1)'
        }}
      >
        <div
          style={{
            position: 'absolute',
            left: 0,
            top: 0,
            bottom: 0,
            width: `${pct}%`,
            borderRadius: 999,
            background: fillBg,
            transition: dragging ? 'none' : 'width 120ms ease, background 220ms ease'
          }}
        />
      </div>

      {/* Tactile swelling thumb with subtle cover-tinted glow on drag */}
      <div
        style={{
          position: 'absolute',
          left: `calc(${pct}% - ${knobSize / 2}px)`,
          width: knobSize,
          height: knobSize,
          borderRadius: '50%',
          background: dragging ? '#FFFFFF' : 'var(--text-primary)',
          boxShadow: dragging
            ? `0 0 0 3px ${rgbaStr(tipRgb, 0.34)}, 0 2px 8px rgba(0,0,0,0.28)`
            : '0 1px 4px rgba(0,0,0,0.24)',
          pointerEvents: 'none',
          transition: dragging
            ? 'width 160ms ease, height 160ms ease, box-shadow 160ms ease, background 160ms ease'
            : 'left 120ms ease, width 200ms cubic-bezier(0.34, 1.45, 0.64, 1), height 200ms cubic-bezier(0.34, 1.45, 0.64, 1), box-shadow 180ms ease'
        }}
      />
    </div>
  );
}
