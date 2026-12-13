import React, { useEffect, useMemo, useRef, useState } from 'react';
import { Podcast, Radio, Disc3 } from 'lucide-react';
import mkLogoPng from '../assets/mk-logo.png';

/**
 * Upgraded Flagship MK音乐 Emblem (Nano Banana refined vinyl sound-ring + musical note squircle).
 */
export function MkLogoMark({ size = 28 }: { size?: number }) {
  return (
    <img
      src={mkLogoPng}
      alt="MK音乐"
      draggable={false}
      style={{
        width: size,
        height: size,
        display: 'block',
        objectFit: 'contain',
        flexShrink: 0,
        filter: 'drop-shadow(0 2px 6px rgba(226, 30, 68, 0.22))'
      }}
    />
  );
}

/**
 * Top-left Brand Lockup: Flagship Emblem + Cohesive Unified `MK音乐` Wordmark
 * (harmonized stroke weight & baseline between `MK` and `音乐`, zero split feel!)
 */
export function MkBrandLockup() {
  return (
    <div style={{ display: 'inline-flex', alignItems: 'center', gap: 9 }}>
      <MkLogoMark size={28} />
      <span
        style={{
          fontSize: 16.5,
          fontWeight: 600,
          letterSpacing: '0.05em',
          color: 'var(--text-primary)',
          lineHeight: 1,
          display: 'inline-flex',
          alignItems: 'center'
        }}
      >
        <span style={{ letterSpacing: '0.02em', marginRight: 2 }}>MK</span>
        <span>音乐</span>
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

/**
 * Ensures the luminous glow around the progress bar head is ALWAYS bright and airy,
 * never casting a dark/black smudge on light frosted surfaces!
 */
function toLuminousGlowHex(hex: string): string {
  const clean = hex.replace('#', '');
  if (clean.length !== 6) return '#9CB4D4';
  const r = parseInt(clean.slice(0, 2), 16);
  const g = parseInt(clean.slice(2, 4), 16);
  const b = parseInt(clean.slice(4, 6), 16);
  if (Number.isNaN(r) || Number.isNaN(g) || Number.isNaN(b)) return '#9CB4D4';
  // Lift 48% toward pure white so even dark/neutral covers produce a crisp bright highlight
  const lr = Math.round(r + (255 - r) * 0.48);
  const lg = Math.round(g + (255 - g) * 0.48);
  const lb = Math.round(b + (255 - b) * 0.48);
  return `#${lr.toString(16).padStart(2, '0')}${lg.toString(16).padStart(2, '0')}${lb.toString(16).padStart(2, '0')}`;
}

/**
 * Signature MK音乐 Cover-Adaptive Luminous Gradient Progress Bar:
 * - Smooth cover-tinted luminous horizontal gradient
 * - Crisp straight vertical leading edge (zero rounded bulb!)
 * - Soft luminous highlight bloom + subtle gathering starlight motes (never dark/muddy!)
 */
export function LuminousProgressBar({
  progress,
  accentHex,
  height = 5,
  interactive = true,
  isLive = false,
  onSeekRatio
}: {
  progress: number;
  accentHex: string;
  height?: number;
  interactive?: boolean;
  isLive?: boolean;
  onSeekRatio?: (ratio: number) => void;
}) {
  const trackRef = useRef<HTMLDivElement>(null);
  const [dragging, setDragging] = useState(false);
  const [dragRatio, setDragRatio] = useState(progress);

  const clamped = Math.max(0, Math.min(1, isLive ? 1 : dragging ? dragRatio : progress));
  const pct = `${(clamped * 100).toFixed(3)}%`;
  const glowHex = toLuminousGlowHex(accentHex);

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
        height: Math.max(height + 10, 14),
        display: 'flex',
        alignItems: 'center',
        cursor: interactive && !isLive ? 'pointer' : 'default'
      }}
    >
      {/* Background recessed rail */}
      <div
        style={{
          position: 'relative',
          width: '100%',
          height: dragging ? height + 2 : height,
          borderRadius: 999,
          background: 'var(--accent-track)',
          overflow: 'hidden',
          transition: 'height 180ms cubic-bezier(0.22, 1, 0.36, 1)'
        }}
      >
        {/* Cover-adaptive luminous fill with crisp straight right edge (0px right radius!) */}
        <div
          style={{
            position: 'absolute',
            left: 0,
            top: 0,
            bottom: 0,
            width: pct,
            background: `linear-gradient(90deg, ${accentHex}66 0%, ${accentHex}BB 44%, ${glowHex}F5 84%, #FFFFFF 100%)`,
            borderRadius: '999px 0 0 999px',
            boxShadow: `0 0 12px ${glowHex}CC`,
            transition: dragging ? 'none' : 'width 240ms linear'
          }}
        >
          {/* Subtle gathering starlight motes near the bright leading edge */}
          {clamped > 0.04 && (
            <>
              <span
                style={{
                  position: 'absolute',
                  right: 14,
                  top: '22%',
                  width: 2.5,
                  height: 2.5,
                  borderRadius: '50%',
                  background: 'rgba(255,255,255,0.88)'
                }}
              />
              <span
                style={{
                  position: 'absolute',
                  right: 26,
                  bottom: '22%',
                  width: 2,
                  height: 2,
                  borderRadius: '50%',
                  background: 'rgba(255,255,255,0.60)'
                }}
              />
              <span
                style={{
                  position: 'absolute',
                  right: 4,
                  top: '50%',
                  transform: 'translateY(-50%)',
                  width: 3,
                  height: '100%',
                  background: 'linear-gradient(90deg, transparent, rgba(255,255,255,0.96))'
                }}
              />
            </>
          )}
        </div>
      </div>

      {/* Crisp bright luminous gleam right at the leading edge (zero dark smudge!) */}
      {clamped > 0.01 && clamped < 0.995 && (
        <div
          style={{
            position: 'absolute',
            left: pct,
            top: '50%',
            transform: 'translate(-45%, -50%)',
            width: 18,
            height: height + 8,
            pointerEvents: 'none',
            background: `radial-gradient(circle, rgba(255,255,255,0.92) 0%, ${glowHex}66 42%, transparent 72%)`,
            filter: 'blur(2.5px)'
          }}
        />
      )}
    </div>
  );
}
