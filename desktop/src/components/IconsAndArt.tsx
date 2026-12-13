import React, { useEffect, useMemo, useRef, useState } from 'react';
import { Podcast, Radio, Disc3 } from 'lucide-react';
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

function hashStr(s: string): number {
  let h = 0;
  for (let i = 0; i < s.length; i++) h = (h * 31 + s.charCodeAt(i)) | 0;
  return Math.abs(h);
}

/**
 * Harmonious Morandi acoustic artwork placeholder (for tracks, playlists, and radio stations without cover art).
 */
export function CoverArt({
  src,
  seed,
  size = 48,
  radius = 13,
  kind = 'music',
  className = ''
}: {
  src?: string | null;
  seed: string;
  size?: number | string;
  radius?: number;
  kind?: 'music' | 'radio' | 'podcast';
  className?: string;
}) {
  const [failed, setFailed] = useState(false);
  useEffect(() => {
    setFailed(false);
  }, [src]);
  const idx = useMemo(() => hashStr(seed) % MORANDI_THEMES.length, [seed]);
  const [base, mid, glow] = MORANDI_THEMES[idx];
  const showImg = Boolean(src && !failed);
  const iconPx = typeof size === 'number' ? Math.round(size * 0.4) : 28;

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
      {/* Subtle acoustic concentric rings */}
      <svg
        width="100%"
        height="100%"
        viewBox="0 0 80 80"
        style={{ position: 'absolute', inset: 0, opacity: 0.42 }}
      >
        <circle cx="66" cy="18" r="34" fill={glow} fillOpacity="0.28" />
        <circle cx="62" cy="56" r="24" stroke="#fff" strokeOpacity="0.22" strokeWidth="1.4" fill="none" />
        <circle cx="62" cy="56" r="38" stroke="#fff" strokeOpacity="0.14" strokeWidth="1.2" fill="none" />
      </svg>

      {kind === 'radio' ? (
        <Radio size={iconPx} color="rgba(255,255,255,0.85)" strokeWidth={1.8} />
      ) : kind === 'podcast' ? (
        <Podcast size={iconPx} color="rgba(255,255,255,0.85)" strokeWidth={1.8} />
      ) : (
        <Disc3 size={iconPx} color="rgba(255,255,255,0.82)" strokeWidth={1.6} />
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
  onSeekRatio
}: {
  progress: number;
  accentHex: string;
  height?: number;
  interactive?: boolean;
  isLive?: boolean;
  isPlaying?: boolean;
  onSeekRatio?: (ratio: number) => void;
}) {
  const trackRef = useRef<HTMLDivElement>(null);
  const canvasRef = useRef<HTMLCanvasElement>(null);
  const [dragging, setDragging] = useState(false);
  const [hovered, setHovered] = useState(false);
  const [dragRatio, setDragRatio] = useState(progress);

  const clamped = Math.max(0, Math.min(1, isLive ? 1 : dragging ? dragRatio : progress));
  const visualHeight = dragging ? height + 3 : hovered && interactive && !isLive ? height + 1.5 : height;

  // Keep live animation parameters in refs so the 60fps rAF clock NEVER resets on audio progress ticks!
  const startMsRef = useRef(performance.now());
  const targetRatioRef = useRef(clamped);
  const smoothRatioRef = useRef(clamped);
  const accentRef = useRef(accentHex);
  const playingRef = useRef(isPlaying);
  const draggingRef = useRef(dragging);
  const heightRef = useRef(visualHeight);
  const repaintOnceRef = useRef<(() => void) | null>(null);

  targetRatioRef.current = clamped;
  accentRef.current = accentHex;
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
      const rect = canvas.getBoundingClientRect();
      const w = rect.width;
      const h = rect.height;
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
          if (fillW > 0.8) {
            const baseRgb = parseHexRgb(accentRef.current);
            const whiteRgb: [number, number, number] = [255, 255, 255];
            const tailRgb = mixRgb(baseRgb, whiteRgb, 0.10);
            const midRgb = mixRgb(baseRgb, whiteRgb, 0.28);
            const tipRgb = mixRgb(baseRgb, whiteRgb, 0.64);
            const elapsedSec = (nowMs - startMsRef.current) / 1000;
            const phase = playingRef.current ? (elapsedSec / 4.2) % 1 : 0.35;
            const pulse = playingRef.current ? 0.5 + 0.5 * Math.sin(elapsedSec * 2.6) : 0.4;

            // 1. 7-stop ultra-smooth cover-tinted horizontal gradient (crisp straight vertical leading edge!)
            const grad = ctx.createLinearGradient(0, 0, fillW, 0);
            grad.addColorStop(0.0, rgbaStr(tailRgb, 0.52));
            grad.addColorStop(0.28, rgbaStr(mixRgb(tailRgb, midRgb, 0.35), 0.72));
            grad.addColorStop(0.56, rgbaStr(midRgb, 0.86));
            grad.addColorStop(0.78, rgbaStr(mixRgb(midRgb, tipRgb, 0.45), 0.94));
            grad.addColorStop(0.92, rgbaStr(mixRgb(tipRgb, whiteRgb, 0.42), 0.98));
            grad.addColorStop(1.0, 'rgba(255,255,255,0.98)');
            ctx.fillStyle = grad;
            ctx.fillRect(0, 0, fillW, h);

            // 2. Subtle flowing energy shimmer wave gliding smoothly toward the frontier while playing
            if (playingRef.current && fillW > 36) {
              const waveCenter = (((elapsedSec * 0.42) % 1.35) - 0.15) * fillW;
              const waveSpan = Math.max(48, Math.min(140, fillW * 0.38));
              const waveGrad = ctx.createLinearGradient(waveCenter - waveSpan, 0, waveCenter + waveSpan, 0);
              waveGrad.addColorStop(0, 'rgba(255,255,255,0)');
              waveGrad.addColorStop(0.5, 'rgba(255,255,255,0.28)');
              waveGrad.addColorStop(1, 'rgba(255,255,255,0)');
              ctx.fillStyle = waveGrad;
              ctx.fillRect(0, 0, fillW, h);
            }

            // 3. Concentrated volumetric radial bloom gathering behind the straight leading edge
            const bloomSpan = Math.min(fillW, Math.max(26, h * 4.4));
            if (bloomSpan > 3) {
              const rad = ctx.createRadialGradient(fillW, h * 0.5, 0, fillW, h * 0.5, bloomSpan);
              rad.addColorStop(0.0, `rgba(255,255,255,${(0.52 + pulse * 0.22).toFixed(3)})`);
              rad.addColorStop(0.38, rgbaStr(tipRgb, 0.28 + pulse * 0.12));
              rad.addColorStop(1.0, rgbaStr(midRgb, 0));
              ctx.fillStyle = rad;
              ctx.fillRect(fillW - bloomSpan, 0, bloomSpan, h);
            }

            // 4. Soft exponential forward luminous spill illuminating the unplayed track ahead
            const spillW = Math.min(w - fillW, Math.max(14, h * 2.2));
            if (spillW > 1) {
              const spill = ctx.createLinearGradient(fillW, 0, fillW + spillW, 0);
              spill.addColorStop(0.0, rgbaStr(tipRgb, 0.42 + pulse * 0.14));
              spill.addColorStop(0.35, rgbaStr(midRgb, 0.16));
              spill.addColorStop(1.0, rgbaStr(midRgb, 0));
              ctx.fillStyle = spill;
              ctx.fillRect(fillW, 0, spillW, h);
            }

            // 5. Crisp straight vertical luminous leading beam
            ctx.fillStyle = `rgba(255,255,255,${(0.84 + pulse * 0.16).toFixed(3)})`;
            ctx.fillRect(Math.max(0, fillW - 2), 0, 2, h);

            // 6. Living starlight motes drifting & converging smoothly into the luminous edge!
            const gatherZone = Math.min(fillW, Math.max(46, h * 7.5));
            if (gatherZone > 12) {
              const scaleR = h >= 8 ? 1.0 : 0.72;
              for (const m of LUMINOUS_MOTES) {
                const t = (phase * m.speed + m.phaseOffset) % 1;
                const eased = t * t * (3 - 2 * t);
                const x = fillW - (1 - eased) * gatherZone * m.reach;
                if (x <= 2 || x >= fillW - 1) continue;

                const converge = 1 - eased * 0.30;
                const yNorm =
                  0.5 + (m.yCenter - 0.5) * converge + Math.sin(t * Math.PI * 2 + m.phaseOffset * 6) * m.yAmp;
                const y = Math.max(h * 0.14, Math.min(h * 0.86, yNorm * h));

                const fadeIn = Math.min(1, t / 0.22);
                const fadeOut = Math.min(1, (1 - t) / 0.12);
                const alpha = Math.min(0.95, m.maxA * fadeIn * fadeOut * (0.55 + 0.45 * eased));
                if (alpha <= 0.04) continue;

                const r = m.r * scaleR * (0.76 + 0.32 * eased);
                if (r >= 1.15) {
                  const halo = ctx.createRadialGradient(x, y, 0, x, y, r * 2.8);
                  halo.addColorStop(0, rgbaStr(tipRgb, alpha * 0.55));
                  halo.addColorStop(1, rgbaStr(tipRgb, 0));
                  ctx.fillStyle = halo;
                  ctx.beginPath();
                  ctx.arc(x, y, r * 2.8, 0, Math.PI * 2);
                  ctx.fill();
                }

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
  }, [clamped, accentHex, visualHeight, isPlaying, dragging]);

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
        height: Math.max(height + 12, 16),
        display: 'flex',
        alignItems: 'center',
        cursor: interactive && !isLive ? 'pointer' : 'default'
      }}
    >
      {/* Background recessed rail with elastic hover/drag swell */}
      <div
        style={{
          position: 'relative',
          width: '100%',
          height: visualHeight,
          borderRadius: 999,
          background: 'var(--accent-track)',
          overflow: 'hidden',
          transition: 'height 220ms cubic-bezier(0.22, 1, 0.36, 1)'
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
