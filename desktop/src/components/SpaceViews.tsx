import React, { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { createPortal } from 'react-dom';
import {
  ChevronDown,
  ChevronLeft,
  ChevronRight,
  Clock,
  FolderPlus,
  Heart,
  ListMusic,
  ListPlus,
  Loader2,
  Play,
  Plus,
  Podcast,
  Radio,
  RefreshCw,
  Search,
  Trash2,
  X,
  AudioLines
} from 'lucide-react';
import {
  type InstalledPlugin,
  type OnlineChart,
  type OnlinePlaylist,
  type OnlineZoneTag,
  type RadioCategory,
  type RadioStation,
  type Track,
  type UserPlaylist
} from '../../shared/types';
import {
  LIVE_RADIO_CATEGORIES,
  PODCAST_GENRES,
  resolvePodcastGenre,
  resolveSubCategory,
  subCategoriesFor
} from '../../shared/builtInRadios';
import { formatTime } from '../utils/audioEngine';
import { CoverArt } from './IconsAndArt';
import chartHotImg from '../assets/charts/chart_hot.jpg';
import chartSoarImg from '../assets/charts/chart_soar.jpg';
import chartNewImg from '../assets/charts/chart_new.jpg';
import chartWesternImg from '../assets/charts/chart_western.jpg';
import chartTrendImg from '../assets/charts/chart_trend.jpg';

const CHART_ART_POOL = [
  { img: chartHotImg, tag: 'HOT HITS' },
  { img: chartSoarImg, tag: 'RISING' },
  { img: chartNewImg, tag: 'NEW RELEASES' },
  { img: chartWesternImg, tag: 'GLOBAL POP' },
  { img: chartTrendImg, tag: 'TRENDING' }
];

function resolveChartEditorial(title: string, idx: number): { img: string; tag: string } {
  if (title.includes('热歌')) return CHART_ART_POOL[0];
  if (title.includes('飙升')) return CHART_ART_POOL[1];
  if (title.includes('新歌')) return CHART_ART_POOL[2];
  if (title.includes('欧美')) return CHART_ART_POOL[3];
  if (title.includes('流行') || title.includes('趋势')) return CHART_ART_POOL[4];
  return CHART_ART_POOL[idx % CHART_ART_POOL.length];
}

/**
 * Dual-Column Widescreen Editorial Hero Carousel (NetEase-inspired wide banners!):
 * - Real GPU horizontal sliding track (`translate3d` over 580ms cubic-bezier) with seamless infinite loop
 * - Clean minimalist `<` / `>` arrows positioned OUTSIDE the left & right edges of the banners
 * - Auto-rotates every 5.2s (pauses cleanly on hover) + bottom pill indicator dots
 */
function ChartHeroCarousel({
  charts,
  onOpenChart,
  onReplaceQueue
}: {
  charts: OnlineChart[];
  onOpenChart: (chart: OnlineChart) => void;
  onReplaceQueue: (tracks: Track[]) => void;
}) {
  const count = charts.length;
  const [virtualIdx, setVirtualIdx] = useState(() => (count > 2 ? count : 0));
  const [animating, setAnimating] = useState(true);
  const [hovered, setHovered] = useState(false);

  // Reset ring index cleanly if chart count changes
  useEffect(() => {
    setAnimating(false);
    setVirtualIdx(count > 2 ? count : 0);
  }, [count]);

  // Auto-slide smoothly left every 5.2s when not hovered
  useEffect(() => {
    if (count <= 2 || hovered) return;
    const timer = setInterval(() => {
      setAnimating(true);
      setVirtualIdx((prev) => prev + 1);
    }, 5200);
    return () => clearInterval(timer);
  }, [count, hovered]);

  if (count === 0) return null;

  const activeDot = ((virtualIdx % count) + count) % count;
  const slides = count > 2 ? [...charts, ...charts, ...charts] : charts;

  const step = (dir: -1 | 1) => {
    if (count <= 2) return;
    setAnimating(true);
    setVirtualIdx((prev) => prev + dir);
  };

  const handleTransitionEnd = () => {
    if (count <= 2) return;
    if (virtualIdx >= count * 2 || virtualIdx < count) {
      setAnimating(false);
      setVirtualIdx(count + (((virtualIdx % count) + count) % count));
    }
  };

  return (
    <section
      onMouseEnter={() => setHovered(true)}
      onMouseLeave={() => setHovered(false)}
      style={{ position: 'relative' }}
    >
      <div style={{ position: 'relative' }}>
        {/* Clean Outside Left / Right Minimalist Arrows (sits cleanly inside the generous 50px gutter!) */}
        {count > 2 && (
          <>
            <button
              type="button"
              className="icon-btn"
              title="上一张榜单"
              onClick={() => step(-1)}
              style={{
                position: 'absolute',
                left: -38,
                top: '50%',
                transform: 'translateY(-50%)',
                width: 30,
                height: 64,
                borderRadius: 12,
                zIndex: 5,
                color: hovered ? 'var(--text-primary)' : 'var(--text-muted)',
                opacity: hovered ? 0.92 : 0.56,
                transition: 'opacity 200ms ease, color 200ms ease, background 200ms ease'
              }}
            >
              <ChevronLeft size={24} strokeWidth={1.6} />
            </button>
            <button
              type="button"
              className="icon-btn"
              title="下一张榜单"
              onClick={() => step(1)}
              style={{
                position: 'absolute',
                right: -38,
                top: '50%',
                transform: 'translateY(-50%)',
                width: 30,
                height: 64,
                borderRadius: 12,
                zIndex: 5,
                color: hovered ? 'var(--text-primary)' : 'var(--text-muted)',
                opacity: hovered ? 0.92 : 0.56,
                transition: 'opacity 200ms ease, color 200ms ease, background 200ms ease'
              }}
            >
              <ChevronRight size={24} strokeWidth={1.6} />
            </button>
          </>
        )}

        {/* Sliding Viewport */}
        <div style={{ overflow: 'hidden', borderRadius: 18 }}>
          <div
            onTransitionEnd={handleTransitionEnd}
            style={{
              display: 'flex',
              gap: 16,
              transform:
                count > 2 ? `translate3d(calc(-${virtualIdx} * (50% + 8px)), 0, 0)` : 'translate3d(0, 0, 0)',
              transition: animating ? 'transform 560ms cubic-bezier(0.22, 1, 0.36, 1)' : 'none',
              willChange: 'transform'
            }}
          >
            {slides.map((chart, slideIdx) => {
              const origIndex = slideIdx % count;
              const art = resolveChartEditorial(chart.title, origIndex);
              return (
                <div
                  key={`${chart.id}_${slideIdx}`}
                  onClick={() => onOpenChart(chart)}
                  className="hero-banner-card"
                  style={{
                    position: 'relative',
                    flex: count === 1 ? '0 0 100%' : '0 0 calc((100% - 16px) / 2)',
                    height: 182,
                    borderRadius: 18,
                    overflow: 'hidden',
                    cursor: 'pointer',
                    boxShadow: '0 8px 24px rgba(10, 14, 24, 0.12)'
                  }}
                >
                  {/* Full-bleed editorial photography / art */}
                  <img
                    src={art.img}
                    alt={chart.title}
                    className="hero-banner-img"
                    style={{
                      position: 'absolute',
                      inset: 0,
                      width: '100%',
                      height: '100%',
                      objectFit: 'cover',
                      objectPosition: 'center'
                    }}
                  />
                  {/* Cinematic left vignette scrim */}
                  <div
                    style={{
                      position: 'absolute',
                      inset: 0,
                      background:
                        'linear-gradient(96deg, rgba(10, 12, 18, 0.84) 0%, rgba(10, 12, 18, 0.56) 48%, rgba(10, 12, 18, 0.10) 100%)'
                    }}
                  />

                  {/* Foreground Editorial Content */}
                  <div
                    style={{
                      position: 'relative',
                      zIndex: 2,
                      height: '100%',
                      padding: '18px 22px',
                      display: 'flex',
                      flexDirection: 'column',
                      justifyContent: 'space-between',
                      color: '#FFFFFF'
                    }}
                  >
                    <div>
                      <div
                        style={{
                          fontSize: 10.5,
                          fontWeight: 600,
                          letterSpacing: '0.16em',
                          color: 'rgba(255, 255, 255, 0.62)',
                          marginBottom: 4
                        }}
                      >
                        {art.tag}
                      </div>
                      <div
                        style={{
                          fontSize: 21,
                          fontWeight: 600,
                          letterSpacing: '0.02em',
                          textShadow: '0 2px 10px rgba(0,0,0,0.28)'
                        }}
                      >
                        {chart.title}
                      </div>
                    </div>

                    <div style={{ display: 'flex', alignItems: 'flex-end', justifyContent: 'space-between', gap: 12 }}>
                      <div style={{ display: 'flex', flexDirection: 'column', gap: 3, minWidth: 0, flex: 1, maxWidth: '72%' }}>
                        {chart.previewTracks.slice(0, 3).map((t, i) => (
                          <div
                            key={t.id}
                            className="line-clamp-1"
                            style={{
                              fontSize: 12.5,
                              fontWeight: 400,
                              color: 'rgba(255, 255, 255, 0.88)',
                              lineHeight: 1.55,
                              textShadow: '0 1px 4px rgba(0,0,0,0.35)'
                            }}
                          >
                            <span style={{ opacity: 0.56, marginRight: 6, fontVariantNumeric: 'tabular-nums' }}>
                              0{i + 1}
                            </span>
                            {t.title} · {t.artist}
                          </div>
                        ))}
                      </div>

                      <button
                        className="icon-btn"
                        title={`播放 ${chart.title}`}
                        onClick={(e) => {
                          e.stopPropagation();
                          onReplaceQueue(chart.previewTracks);
                        }}
                        style={{
                          width: 38,
                          height: 38,
                          flexShrink: 0,
                          background: 'rgba(255, 255, 255, 0.22)',
                          backdropFilter: 'blur(12px)',
                          WebkitBackdropFilter: 'blur(12px)',
                          color: '#FFFFFF',
                          boxShadow: '0 4px 16px rgba(0,0,0,0.22)'
                        }}
                      >
                        <Play size={16} fill="currentColor" style={{ marginLeft: 2 }} />
                      </button>
                    </div>
                  </div>
                </div>
              );
            })}
          </div>
        </div>
      </div>

      {/* Minimalist Centered Carousel Indicator Dots */}
      {count > 2 && (
        <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'center', gap: 6, marginTop: 11 }}>
          {charts.map((c, idx) => {
            const active = idx === activeDot;
            return (
              <button
                key={c.id}
                type="button"
                aria-label={c.title}
                onClick={() => {
                  setAnimating(true);
                  setVirtualIdx(count + idx);
                }}
                style={{
                  border: 'none',
                  padding: 0,
                  cursor: 'pointer',
                  height: 5,
                  width: active ? 18 : 5,
                  borderRadius: 999,
                  background: active ? 'var(--text-primary)' : 'var(--text-soft)',
                  opacity: active ? 0.82 : 0.42,
                  transition: 'width 280ms cubic-bezier(0.22, 1, 0.36, 1), opacity 200ms ease, background 200ms ease'
                }}
              />
            );
          })}
        </div>
      )}
    </section>
  );
}

/**
 * Desktop-friendly Horizontal Pill Strip:
 * - Translates vertical mouse-wheel scrolling into smooth horizontal scrolling
 * - Supports click-and-drag horizontal swiping
 * - Automatically reveals sleek frosted `<` / `>` arrow buttons whenever pills overflow on narrower windows
 */
function HorizontalPillStrip({
  children,
  gap = 8
}: {
  children: React.ReactNode;
  gap?: number;
}) {
  const scrollRef = useRef<HTMLDivElement>(null);
  const [canLeft, setCanLeft] = useState(false);
  const [canRight, setCanRight] = useState(false);
  const dragState = useRef<{ active: boolean; startX: number; startLeft: number; moved: boolean }>({
    active: false,
    startX: 0,
    startLeft: 0,
    moved: false
  });

  const updateScrollEdges = useCallback(() => {
    const el = scrollRef.current;
    if (!el) return;
    setCanLeft(el.scrollLeft > 4);
    setCanRight(el.scrollLeft + el.clientWidth < el.scrollWidth - 4);
  }, []);

  useEffect(() => {
    const el = scrollRef.current;
    if (!el) return;
    updateScrollEdges();
    const ro = new ResizeObserver(updateScrollEdges);
    ro.observe(el);
    // Also re-check shortly after children mount/update
    const t = setTimeout(updateScrollEdges, 80);
    return () => {
      ro.disconnect();
      clearTimeout(t);
    };
  }, [updateScrollEdges, children]);

  // Attach native non-passive wheel listener so vertical mouse-wheel smoothly scrolls horizontally
  useEffect(() => {
    const el = scrollRef.current;
    if (!el) return;
    const onWheel = (e: WheelEvent) => {
      if (el.scrollWidth <= el.clientWidth + 2) return;
      const delta = Math.abs(e.deltaX) > Math.abs(e.deltaY) ? e.deltaX : e.deltaY;
      if (delta !== 0) {
        e.preventDefault();
        el.scrollLeft += delta * 1.15;
        updateScrollEdges();
      }
    };
    el.addEventListener('wheel', onWheel, { passive: false });
    return () => el.removeEventListener('wheel', onWheel);
  }, [updateScrollEdges]);

  const scrollByStep = (dir: -1 | 1) => {
    const el = scrollRef.current;
    if (!el) return;
    el.scrollBy({ left: dir * Math.max(220, el.clientWidth * 0.55), behavior: 'smooth' });
  };

  return (
    <div style={{ position: 'relative', flex: 1, minWidth: 0, display: 'flex', alignItems: 'center' }}>
      <div
        ref={scrollRef}
        className="hide-scrollbar"
        onScroll={updateScrollEdges}
        onMouseDown={(e) => {
          const el = scrollRef.current;
          if (!el || el.scrollWidth <= el.clientWidth + 2) return;
          dragState.current = { active: true, startX: e.clientX, startLeft: el.scrollLeft, moved: false };
        }}
        onMouseMove={(e) => {
          const d = dragState.current;
          const el = scrollRef.current;
          if (!d.active || !el) return;
          const dx = e.clientX - d.startX;
          if (Math.abs(dx) > 5) d.moved = true;
          if (d.moved) {
            el.scrollLeft = d.startLeft - dx;
            updateScrollEdges();
          }
        }}
        onMouseUp={() => {
          dragState.current.active = false;
        }}
        onMouseLeave={() => {
          dragState.current.active = false;
        }}
        onClickCapture={(e) => {
          if (dragState.current.moved) {
            e.preventDefault();
            e.stopPropagation();
            dragState.current.moved = false;
          }
        }}
        style={{
          display: 'flex',
          gap,
          overflowX: 'auto',
          flex: 1,
          minWidth: 0,
          scrollBehavior: 'auto',
          paddingLeft: canLeft ? 28 : 0,
          paddingRight: canRight ? 28 : 0,
          transition: 'padding 220ms cubic-bezier(0.22, 1, 0.36, 1)'
        }}
      >
        {children}
      </div>

      {/* Left overflow arrow */}
      <button
        type="button"
        className="icon-btn frosted"
        title="向左滚动分区"
        onClick={() => scrollByStep(-1)}
        style={{
          position: 'absolute',
          left: 0,
          width: 26,
          height: 26,
          zIndex: 3,
          background: 'var(--seg-active)',
          boxShadow: '0 2px 10px rgba(12, 16, 26, 0.14)',
          opacity: canLeft ? 1 : 0,
          transform: canLeft ? 'scale(1)' : 'scale(0.82)',
          pointerEvents: canLeft ? 'auto' : 'none',
          transition: 'opacity 200ms ease, transform 220ms cubic-bezier(0.22, 1, 0.36, 1)'
        }}
      >
        <ChevronLeft size={15} />
      </button>

      {/* Right overflow arrow */}
      <button
        type="button"
        className="icon-btn frosted"
        title="向右滚动更多分区"
        onClick={() => scrollByStep(1)}
        style={{
          position: 'absolute',
          right: 0,
          width: 26,
          height: 26,
          zIndex: 3,
          background: 'var(--seg-active)',
          boxShadow: '0 2px 10px rgba(12, 16, 26, 0.14)',
          opacity: canRight ? 1 : 0,
          transform: canRight ? 'scale(1)' : 'scale(0.82)',
          pointerEvents: canRight ? 'auto' : 'none',
          transition: 'opacity 200ms ease, transform 220ms cubic-bezier(0.22, 1, 0.36, 1)'
        }}
      >
        <ChevronRight size={15} />
      </button>
    </div>
  );
}

/* ============================================================================
 * 1. MUSIC SPACE (音乐)
 * ============================================================================ */
export function MusicSpace({
  activePlugin,
  enabledPlugins,
  zones,
  activeZoneIndex,
  charts,
  playlists,
  isLoading,
  onSelectPlugin,
  onSelectZone,
  onOpenChart,
  onOpenPlaylist,
  onReplaceQueue,
  onOpenPluginManager
}: {
  activePlugin: InstalledPlugin | null;
  enabledPlugins: InstalledPlugin[];
  zones: OnlineZoneTag[];
  activeZoneIndex: number;
  charts: OnlineChart[];
  playlists: OnlinePlaylist[];
  isLoading: boolean;
  onSelectPlugin: (pluginId: string) => void;
  onSelectZone: (idx: number) => void;
  onOpenChart: (chart: OnlineChart) => void;
  onOpenPlaylist: (pl: OnlinePlaylist) => void;
  onReplaceQueue: (tracks: Track[]) => void;
  onOpenPluginManager: () => void;
}) {
  const [sourceMenuOpen, setSourceMenuOpen] = useState(false);
  const [moreZonesOpen, setMoreZonesOpen] = useState(false);
  const [sourceAnchor, setSourceAnchor] = useState<{ left: number; top: number }>({ left: 50, top: 112 });
  const [moreAnchor, setMoreAnchor] = useState<{ right: number; top: number }>({ right: 50, top: 112 });
  const sourceBtnRef = useRef<HTMLButtonElement>(null);
  const moreBtnRef = useRef<HTMLButtonElement>(null);

  // Close popovers on Esc or window resize
  useEffect(() => {
    if (!sourceMenuOpen && !moreZonesOpen) return;
    const onKey = (e: KeyboardEvent) => {
      if (e.key === 'Escape') {
        setSourceMenuOpen(false);
        setMoreZonesOpen(false);
      }
    };
    const onResize = () => {
      setSourceMenuOpen(false);
      setMoreZonesOpen(false);
    };
    window.addEventListener('keydown', onKey);
    window.addEventListener('resize', onResize);
    return () => {
      window.removeEventListener('keydown', onKey);
      window.removeEventListener('resize', onResize);
    };
  }, [sourceMenuOpen, moreZonesOpen]);

  const toggleSourceMenu = () => {
    if (enabledPlugins.length === 0) {
      onOpenPluginManager();
      return;
    }
    if (!sourceMenuOpen && sourceBtnRef.current) {
      const rect = sourceBtnRef.current.getBoundingClientRect();
      setSourceAnchor({ left: Math.round(rect.left), top: Math.round(rect.bottom + 8) });
    }
    setMoreZonesOpen(false);
    setSourceMenuOpen((v) => !v);
  };

  const toggleMoreZones = () => {
    if (!moreZonesOpen && moreBtnRef.current) {
      const rect = moreBtnRef.current.getBoundingClientRect();
      setMoreAnchor({
        right: Math.max(16, Math.round(window.innerWidth - rect.right)),
        top: Math.round(rect.bottom + 8)
      });
    }
    setSourceMenuOpen(false);
    setMoreZonesOpen((v) => !v);
  };

  // Show top 8 zones inline + fold the rest into a clean `更多 v` popover (matching NetEase Fig 1!)
  const INLINE_ZONE_LIMIT = 8;
  const visibleZones = zones.slice(0, INLINE_ZONE_LIMIT);
  const overflowZones = zones.slice(INLINE_ZONE_LIMIT);
  const isOverflowActive = activeZoneIndex >= INLINE_ZONE_LIMIT;
  const activeOverflowName = isOverflowActive ? zones[activeZoneIndex]?.name : null;

  // Max 4 characters for source selector pill (matches user's exact mobile rule!)
  const shortSourceName = activePlugin
    ? activePlugin.name.slice(0, 4)
    : enabledPlugins.length > 0
      ? enabledPlugins[0].name.slice(0, 4)
      : '导入音源';

  return (
    <div className="tab-pane-enter" style={{ flex: 1, minHeight: 0, display: 'flex', flexDirection: 'column' }}>
      {/* Portal Click-Catcher & Floating Popovers above header (`zIndex: 54/55`) so clicking ANYWHERE (including top title bar!) closes immediately */}
      {createPortal(
        <>
          {(sourceMenuOpen || moreZonesOpen) && (
            <div
              className="no-drag"
              onMouseDown={() => {
                setSourceMenuOpen(false);
                setMoreZonesOpen(false);
              }}
              style={{ position: 'fixed', inset: 0, zIndex: 54, background: 'transparent' }}
            />
          )}

          {/* Source Picker Popover: Outer rounded shell (`overflow: hidden`) + Inner scroll area (scrollbar NEVER pokes outside corner!) */}
          {enabledPlugins.length > 0 && (
            <div
              className={`no-drag frosted-sheet popover-menu ${sourceMenuOpen ? 'open' : ''}`}
              onMouseDown={(e) => e.stopPropagation()}
              style={{
                position: 'fixed',
                top: sourceAnchor.top,
                left: sourceAnchor.left,
                zIndex: 55,
                width: 214,
                borderRadius: 18,
                overflow: 'hidden',
                padding: '6px 0',
                border: '1px solid var(--popover-border)'
              }}
            >
              <div
                className="popover-scroll"
                style={{
                  maxHeight: 272,
                  overflowY: 'auto',
                  padding: '0 6px',
                  display: 'flex',
                  flexDirection: 'column',
                  gap: 2
                }}
              >
                {enabledPlugins.map((p) => {
                  const active = p.id === activePlugin?.id;
                  return (
                    <button
                      key={p.id}
                      className={`menu-item ${active ? 'active' : ''}`}
                      onClick={() => {
                        onSelectPlugin(p.id);
                        setSourceMenuOpen(false);
                      }}
                      style={{
                        fontSize: 13,
                        fontWeight: active ? 500 : 400
                      }}
                    >
                      {p.name}
                    </button>
                  );
                })}
                <div style={{ height: 1, background: 'var(--hairline)', margin: '4px 6px', flexShrink: 0 }} />
                <button
                  className="menu-item"
                  onClick={() => {
                    setSourceMenuOpen(false);
                    onOpenPluginManager();
                  }}
                  style={{
                    fontSize: 12,
                    color: 'var(--text-muted)'
                  }}
                >
                  管理与导入音源...
                </button>
              </div>
            </div>
          )}

          {/* `更多` Zones Grid Popover */}
          {overflowZones.length > 0 && (
            <div
              className={`no-drag frosted-sheet popover-menu ${moreZonesOpen ? 'open' : ''}`}
              onMouseDown={(e) => e.stopPropagation()}
              style={{
                position: 'fixed',
                top: moreAnchor.top,
                right: moreAnchor.right,
                zIndex: 55,
                width: 286,
                borderRadius: 18,
                overflow: 'hidden',
                padding: 12,
                border: '1px solid var(--popover-border)',
                display: 'grid',
                gridTemplateColumns: 'repeat(3, minmax(0, 1fr))',
                gap: 8
              }}
            >
              {overflowZones.map((z, offset) => {
                const realIdx = INLINE_ZONE_LIMIT + offset;
                const active = realIdx === activeZoneIndex;
                return (
                  <button
                    key={z.id}
                    className={`chip ${active ? 'active' : ''}`}
                    onClick={() => {
                      onSelectZone(realIdx);
                      setMoreZonesOpen(false);
                    }}
                    style={{ justifyContent: 'center', padding: '6px 8px' }}
                  >
                    {z.name}
                  </button>
                );
              })}
            </div>
          )}
        </>,
        document.body
      )}

      {/* Pinned Top Filter Row: Source Picker + Core Zone Pills + `更多 v` Trigger (50px generous side margins!) */}
      <div style={{ flexShrink: 0, padding: '8px 50px 12px 50px', position: 'relative', zIndex: 20 }}>
        <div
          style={{
            maxWidth: 1320,
            margin: '0 auto',
            display: 'flex',
            alignItems: 'center',
            gap: 8,
            position: 'relative'
          }}
        >
          <div style={{ position: 'relative', flexShrink: 0 }}>
            <button
              ref={sourceBtnRef}
              className="chip"
              onClick={toggleSourceMenu}
              style={{ color: 'var(--text-primary)', fontWeight: 400 }}
            >
              <span>{shortSourceName}</span>
              <ChevronDown
                size={13}
                style={{
                  transform: sourceMenuOpen ? 'rotate(180deg)' : 'rotate(0deg)',
                  transition: 'transform 220ms cubic-bezier(0.22, 1, 0.36, 1)'
                }}
              />
            </button>
          </div>

          <div style={{ display: 'flex', alignItems: 'center', gap: 8, flexWrap: 'nowrap', flex: 1, minWidth: 0 }}>
            {visibleZones.map((z, idx) => (
              <button
                key={z.id}
                className={`chip ${idx === activeZoneIndex ? 'active' : ''}`}
                onClick={() => {
                  if (sourceMenuOpen) setSourceMenuOpen(false);
                  if (moreZonesOpen) setMoreZonesOpen(false);
                  onSelectZone(idx);
                }}
              >
                {z.name}
              </button>
            ))}

            {overflowZones.length > 0 && (
              <div style={{ position: 'relative', flexShrink: 0 }}>
                <button
                  ref={moreBtnRef}
                  className={`chip ${isOverflowActive ? 'active' : ''}`}
                  onClick={toggleMoreZones}
                >
                  <span>{activeOverflowName ?? '更多'}</span>
                  <ChevronDown
                    size={13}
                    style={{
                      transform: moreZonesOpen ? 'rotate(180deg)' : 'rotate(0deg)',
                      transition: 'transform 220ms cubic-bezier(0.22, 1, 0.36, 1)'
                    }}
                  />
                </button>
              </div>
            )}
          </div>
        </div>
      </div>

      {/* Independent Scrollable Content Body below the Pinned Zone Bar (generous 50px gutters!) */}
      <div
        onClick={() => {
          if (sourceMenuOpen) setSourceMenuOpen(false);
          if (moreZonesOpen) setMoreZonesOpen(false);
        }}
        style={{
          flex: 1,
          minHeight: 0,
          overflowY: 'auto',
          padding: '4px 44px 32px 50px'
        }}
      >
        <div style={{ maxWidth: 1320, margin: '0 auto', display: 'flex', flexDirection: 'column', gap: 24, paddingBottom: 20 }}>

      {!activePlugin && enabledPlugins.length === 0 && (
        <div
          className="frosted"
          style={{
            borderRadius: 24,
            padding: '22px 24px',
            display: 'flex',
            alignItems: 'center',
            justifyContent: 'space-between',
            gap: 16
          }}
        >
          <div>
            <div style={{ fontSize: 15, fontWeight: 600 }}>尚未导入音乐音源</div>
            <div style={{ fontSize: 12.5, color: 'var(--text-muted)', marginTop: 4 }}>
              支持一键导入手机端备份 JSON，或直接粘贴洛雪 / MusicFree 音源网址
            </div>
          </div>
          <button
            className="chip active"
            onClick={onOpenPluginManager}
            style={{ padding: '9px 18px', fontSize: 13 }}
          >
            导入音源 / 备份
          </button>
        </div>
      )}

      {isLoading && charts.length === 0 && playlists.length === 0 ? (
        <div style={{ padding: '64px 0', display: 'flex', justifyContent: 'center' }}>
          <Loader2 size={24} className="spin" color="var(--text-muted)" />
        </div>
      ) : (
        <>
          {/* Dual-Column Widescreen Editorial Auto-Carousel Hero Banners */}
          {charts.length > 0 && (
            <ChartHeroCarousel
              charts={charts}
              onOpenChart={onOpenChart}
              onReplaceQueue={onReplaceQueue}
            />
          )}

          {/* Curated Playlist Gallery — Crisp 5-Column NetEase-Ratio Borderless Cover Tiles */}
          {playlists.length > 0 && (
            <section>
              <div style={{ fontSize: 17, fontWeight: 600, color: 'var(--text-primary)', marginBottom: 12, letterSpacing: '0.01em' }}>
                精选歌单
              </div>
              <div
                style={{
                  display: 'grid',
                  gridTemplateColumns: 'repeat(auto-fill, minmax(156px, 1fr))',
                  gap: '20px 16px'
                }}
              >
                {playlists.map((pl) => (
                  <div
                    key={`${pl.sourceKey}_${pl.id}`}
                    onClick={() => onOpenPlaylist(pl)}
                    className="playlist-tile"
                    style={{
                      display: 'flex',
                      flexDirection: 'column',
                      gap: 8
                    }}
                  >
                    <div
                      className="playlist-cover-wrap"
                      style={{
                        position: 'relative',
                        width: '100%',
                        aspectRatio: '1 / 1',
                        borderRadius: 14,
                        overflow: 'hidden'
                      }}
                    >
                      <CoverArt src={pl.coverUrl} seed={pl.id + pl.title} size="100%" radius={14} />
                      <div
                        className="playlist-hover-play"
                        style={{
                          position: 'absolute',
                          right: 10,
                          bottom: 10,
                          width: 34,
                          height: 34,
                          borderRadius: 999,
                          background: 'rgba(20, 22, 26, 0.72)',
                          backdropFilter: 'blur(10px)',
                          color: '#FFFFFF',
                          display: 'flex',
                          alignItems: 'center',
                          justifyContent: 'center'
                        }}
                      >
                        <Play size={15} fill="currentColor" style={{ marginLeft: 1 }} />
                      </div>
                    </div>
                    <div style={{ padding: '0 2px' }}>
                      <div className="line-clamp-1" style={{ fontSize: 13.5, fontWeight: 400, lineHeight: 1.48 }}>
                        {pl.title}
                      </div>
                      <div
                        className="line-clamp-1"
                        style={{ fontSize: 12, fontWeight: 400, color: 'var(--text-muted)', marginTop: 3, lineHeight: 1.4 }}
                      >
                        {pl.subtitle}
                      </div>
                    </div>
                  </div>
                ))}
              </div>
            </section>
          )}
        </>
      )}
        </div>
      </div>
    </div>
  );
}

/* ============================================================================
 * 2. RADIO SPACE (电台 · 零重复一二级分类 + 桌面双/三列紧凑磨砂卡片)
 * ============================================================================ */
export function RadioSpace({
  selectedCategory,
  builtInRadios,
  customRadios,
  directoryRadios,
  favoriteRadioIds,
  currentPlayingId,
  isLoading,
  onSelectCategory,
  onRefresh,
  onPlayStation,
  onToggleFavorite,
  onOpenAddCustom
}: {
  selectedCategory: RadioCategory;
  builtInRadios: RadioStation[];
  customRadios: RadioStation[];
  directoryRadios: RadioStation[];
  favoriteRadioIds: Set<string>;
  currentPlayingId: string | null;
  isLoading: boolean;
  onSelectCategory: (cat: RadioCategory) => void;
  onRefresh: () => void;
  onPlayStation: (st: RadioStation) => void;
  onToggleFavorite: (id: string) => void;
  onOpenAddCustom: () => void;
}) {
  const [channelTab, setChannelTab] = useState<'live' | 'podcast'>('live');
  const [selectedSub, setSelectedSub] = useState('全部');
  const [selectedPodcastGenre, setSelectedPodcastGenre] = useState<string>('全部');
  const [podcastQuery, setPodcastQuery] = useState('');

  const effectiveLiveCat: RadioCategory = useMemo(() => {
    return LIVE_RADIO_CATEGORIES.some((c) => c.key === selectedCategory) ? selectedCategory : 'DOMESTIC_FM';
  }, [selectedCategory]);

  // ---- Channel 1: Live FM Streams (strictly !isRssPodcast) ----
  const livePrimaryStations = useMemo(() => {
    const baseLive = [...customRadios, ...builtInRadios].filter((s) => !s.isRssPodcast);
    if (effectiveLiveCat === 'FAVORITES') {
      const seen = new Set<string>();
      return [...baseLive, ...directoryRadios.filter((s) => !s.isRssPodcast)].filter((s) => {
        if (seen.has(s.id) || !favoriteRadioIds.has(s.id)) return false;
        seen.add(s.id);
        return true;
      });
    }
    if (effectiveLiveCat === 'DOMESTIC_FM') {
      const seen = new Set<string>();
      return [...baseLive.filter((s) => s.category === 'DOMESTIC_FM'), ...directoryRadios.filter((s) => !s.isRssPodcast)].filter((s) => {
        if (seen.has(s.id)) return false;
        seen.add(s.id);
        return true;
      });
    }
    return baseLive.filter((s) => s.category === effectiveLiveCat);
  }, [effectiveLiveCat, customRadios, builtInRadios, directoryRadios, favoriteRadioIds]);

  const availableSubs = useMemo(() => {
    const present = new Set(livePrimaryStations.map((s) => resolveSubCategory(s, effectiveLiveCat)));
    const ordered = subCategoriesFor(effectiveLiveCat).filter((sub) => present.has(sub));
    return ordered.length >= 2 ? ['全部', ...ordered] : [];
  }, [livePrimaryStations, effectiveLiveCat]);

  const effectiveSub = availableSubs.includes(selectedSub) ? selectedSub : '全部';

  const displayedLive = useMemo(() => {
    if (effectiveSub === '全部') return livePrimaryStations;
    return livePrimaryStations.filter((s) => resolveSubCategory(s, effectiveLiveCat) === effectiveSub);
  }, [livePrimaryStations, effectiveSub, effectiveLiveCat]);

  // ---- Channel 2: Chinese Podcasts (strictly Chinese RSS podcasts + user custom RSS) ----
  const allChinesePodcasts = useMemo(() => {
    const seen = new Set<string>();
    return [...customRadios, ...builtInRadios].filter((s) => {
      if (!s.isRssPodcast) return false;
      if (!s.isCustom && s.regionLabel === '国际') return false;
      if (seen.has(s.id)) return false;
      seen.add(s.id);
      return true;
    });
  }, [customRadios, builtInRadios]);

  const displayedPodcasts = useMemo(() => {
    const byGenre =
      selectedPodcastGenre === '全部'
        ? allChinesePodcasts
        : selectedPodcastGenre === '收藏'
          ? allChinesePodcasts.filter((s) => favoriteRadioIds.has(s.id))
          : allChinesePodcasts.filter((s) => resolvePodcastGenre(s) === selectedPodcastGenre);
    const q = podcastQuery.trim().toLowerCase();
    if (!q) return byGenre;
    return byGenre.filter(
      (s) =>
        s.name.toLowerCase().includes(q) ||
        s.subtitle.toLowerCase().includes(q) ||
        resolvePodcastGenre(s).toLowerCase().includes(q)
    );
  }, [allChinesePodcasts, selectedPodcastGenre, podcastQuery, favoriteRadioIds]);

  const displayed = channelTab === 'live' ? displayedLive : displayedPodcasts;

  return (
    <div className="tab-pane-enter" style={{ flex: 1, minHeight: 0, display: 'flex', flexDirection: 'column' }}>
      {/* Pinned Dual-Channel Header (`直播电台` | `精品播客`) + Category Bars */}
      <div style={{ flexShrink: 0, padding: '8px 50px 10px 50px', position: 'relative', zIndex: 20 }}>
        <div style={{ maxWidth: 1320, margin: '0 auto', display: 'flex', flexDirection: 'column', gap: 11 }}>
          {/* Row 1: Q-Bounce Segmented Channel Toggle + Inline Podcast Filter (when in podcast mode) + Refresh/Add */}
          <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 12 }}>
            <div style={{ display: 'flex', alignItems: 'center', gap: 12, flex: 1, minWidth: 0 }}>
              {/* Smooth Q-Bounce 2-Channel Switcher (`直播电台` | `精品播客`) */}
              <div
                style={{
                  position: 'relative',
                  display: 'inline-grid',
                  gridTemplateColumns: '1fr 1fr',
                  width: 248,
                  height: 36,
                  padding: 3,
                  borderRadius: 999,
                  background: 'var(--seg-track)',
                  flexShrink: 0
                }}
              >
                <div
                  style={{
                    position: 'absolute',
                    top: 3,
                    left: 3,
                    width: 'calc(50% - 3px)',
                    height: 'calc(100% - 6px)',
                    borderRadius: 999,
                    background: 'var(--chip-active-bg)',
                    transform: channelTab === 'live' ? 'translateX(0%)' : 'translateX(100%)',
                    transition: 'transform 0.36s cubic-bezier(0.34, 1.48, 0.64, 1)',
                    boxShadow: '0 2px 8px rgba(0, 0, 0, 0.14)',
                    pointerEvents: 'none'
                  }}
                />
                <button
                  onClick={() => setChannelTab('live')}
                  style={{
                    position: 'relative',
                    zIndex: 1,
                    border: 'none',
                    background: 'transparent',
                    cursor: 'pointer',
                    display: 'flex',
                    alignItems: 'center',
                    justifyContent: 'center',
                    gap: 5,
                    fontSize: 13,
                    fontWeight: channelTab === 'live' ? 600 : 500,
                    color: channelTab === 'live' ? 'var(--chip-active-fg)' : 'var(--text-muted)',
                    transition: 'color 0.22s ease'
                  }}
                >
                  <Radio size={14} />
                  直播电台
                </button>
                <button
                  onClick={() => setChannelTab('podcast')}
                  style={{
                    position: 'relative',
                    zIndex: 1,
                    border: 'none',
                    background: 'transparent',
                    cursor: 'pointer',
                    display: 'flex',
                    alignItems: 'center',
                    justifyContent: 'center',
                    gap: 5,
                    fontSize: 13,
                    fontWeight: channelTab === 'podcast' ? 600 : 500,
                    color: channelTab === 'podcast' ? 'var(--chip-active-fg)' : 'var(--text-muted)',
                    transition: 'color 0.22s ease'
                  }}
                >
                  <Podcast size={14} />
                  精品播客
                  <span style={{ fontSize: 10.5, opacity: 0.72 }}>{allChinesePodcasts.length}</span>
                </button>
              </div>

              {channelTab === 'podcast' && (
                <div
                  className="frosted"
                  style={{
                    display: 'flex',
                    alignItems: 'center',
                    gap: 7,
                    height: 36,
                    padding: '0 12px',
                    borderRadius: 999,
                    width: 240,
                    maxWidth: '45%'
                  }}
                >
                  <Search size={14} color="var(--text-soft)" style={{ flexShrink: 0 }} />
                  <input
                    value={podcastQuery}
                    onChange={(e) => setPodcastQuery(e.target.value)}
                    placeholder={`筛选 ${allChinesePodcasts.length} 档中文播客...`}
                    style={{
                      flex: 1,
                      minWidth: 0,
                      border: 'none',
                      outline: 'none',
                      background: 'transparent',
                      color: 'var(--text-primary)',
                      fontSize: 12.5
                    }}
                  />
                  {podcastQuery && (
                    <button
                      onClick={() => setPodcastQuery('')}
                      style={{
                        border: 'none',
                        background: 'transparent',
                        color: 'var(--text-muted)',
                        cursor: 'pointer',
                        display: 'flex',
                        padding: 0
                      }}
                    >
                      <X size={13} />
                    </button>
                  )}
                </div>
              )}
            </div>

            <div style={{ display: 'flex', alignItems: 'center', gap: 6, flexShrink: 0 }}>
              <button
                className="icon-btn"
                title="刷新最新期数与在线电台"
                onClick={onRefresh}
                style={{ width: 32, height: 32, background: 'var(--chip-inactive)' }}
              >
                <RefreshCw size={15} className={isLoading ? 'spin' : ''} />
              </button>
              <button
                className="icon-btn"
                title="添加自定义电台或 RSS"
                onClick={onOpenAddCustom}
                style={{ width: 32, height: 32, background: 'var(--chip-inactive)' }}
              >
                <Plus size={17} />
              </button>
            </div>
          </div>

          {/* Row 2: Channel-specific Primary Categories + Count */}
          <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 12 }}>
            {channelTab === 'live' ? (
              <HorizontalPillStrip gap={8}>
                {LIVE_RADIO_CATEGORIES.map((c) => (
                  <button
                    key={c.key}
                    className={`chip ${c.key === effectiveLiveCat ? 'active' : ''}`}
                    onClick={() => {
                      onSelectCategory(c.key);
                      setSelectedSub('全部');
                    }}
                  >
                    {c.label}
                  </button>
                ))}
              </HorizontalPillStrip>
            ) : (
              <HorizontalPillStrip gap={8}>
                {PODCAST_GENRES.map((g) => (
                  <button
                    key={g}
                    className={`chip ${g === selectedPodcastGenre ? 'active' : ''}`}
                    onClick={() => setSelectedPodcastGenre(g)}
                  >
                    {g}
                  </button>
                ))}
              </HorizontalPillStrip>
            )}
            <div style={{ fontSize: 12, color: 'var(--text-soft)', whiteSpace: 'nowrap' }}>
              {channelTab === 'live' ? `${displayed.length} 个直播频道` : `${displayed.length} 档中文播客`}
            </div>
          </div>

          {/* Row 3: Live Radio Secondary Sub-Categories (only shown in live mode when available) */}
          {channelTab === 'live' && availableSubs.length > 0 && (
            <HorizontalPillStrip gap={6}>
              {availableSubs.map((sub) => (
                <button
                  key={sub}
                  className={`sub-chip ${sub === effectiveSub ? 'active' : ''}`}
                  onClick={() => setSelectedSub(sub)}
                >
                  {sub}
                </button>
              ))}
            </HorizontalPillStrip>
          )}
        </div>
      </div>

      {/* Independent Scrollable Stations Grid */}
      <div style={{ flex: 1, minHeight: 0, overflowY: 'auto', padding: '4px 44px 32px 50px' }}>
        <div style={{ maxWidth: 1320, margin: '0 auto', paddingBottom: 24 }}>

      {/* Empty State Notice */}
      {displayed.length === 0 ? (
        <div
          className="frosted"
          style={{
            borderRadius: 22,
            padding: '44px 20px',
            textAlign: 'center',
            color: 'var(--text-muted)',
            fontSize: 13
          }}
        >
          {channelTab === 'podcast' && selectedPodcastGenre === '收藏'
            ? '暂未收藏播客，点击节目右侧爱心即可加入播客收藏'
            : channelTab === 'podcast' && podcastQuery.trim()
              ? `未找到匹配「${podcastQuery.trim()}」的中文播客`
              : '暂未收藏直播电台，点击频道右侧爱心即可加入专属收藏'}
        </div>
      ) : (
        /* Widescreen 2–3 Column Compact Frosted Radio / Podcast Cards */
        <div
          style={{
            display: 'grid',
            gridTemplateColumns: 'repeat(auto-fill, minmax(305px, 1fr))',
            gap: 10
          }}
        >
          {displayed.map((st) => {
            const playing = currentPlayingId === st.id;
            const fav = favoriteRadioIds.has(st.id);
            const tag = st.isRssPodcast
              ? resolvePodcastGenre(st)
              : st.regionLabel && st.regionLabel !== '国内'
                ? st.regionLabel
                : '直播';
            const sub = st.latestEpisodeTitle ? `最新：${st.latestEpisodeTitle}` : st.subtitle;

            return (
              <div
                key={st.id}
                onClick={() => onPlayStation(st)}
                className="frosted card-interactive"
                style={{
                  borderRadius: 18,
                  padding: '10px 12px',
                  display: 'flex',
                  alignItems: 'center',
                  gap: 11,
                  background: playing ? 'var(--glass-elevated)' : undefined
                }}
              >
                <div style={{ position: 'relative', flexShrink: 0 }}>
                  <CoverArt
                    src={st.coverUrl}
                    seed={st.id + st.name}
                    size={48}
                    radius={13}
                    kind={st.isRssPodcast ? 'podcast' : 'radio'}
                  />
                  {!st.isRssPodcast && (
                    <span
                      style={{
                        position: 'absolute',
                        right: 3,
                        bottom: 3,
                        padding: 2.5,
                        borderRadius: 999,
                        background: 'rgba(0,0,0,0.48)',
                        display: 'flex'
                      }}
                    >
                      <span className={`live-dot ${playing ? 'pulsing' : ''}`} />
                    </span>
                  )}
                </div>

                <div style={{ flex: 1, minWidth: 0 }}>
                  <div style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
                    <span className="line-clamp-1" style={{ fontSize: 13.5, fontWeight: 600 }}>
                      {st.name}
                    </span>
                    <span
                      style={{
                        fontSize: 10,
                        padding: '1.5px 6px',
                        borderRadius: 6,
                        background: 'var(--seg-track)',
                        color: 'var(--text-soft)',
                        flexShrink: 0
                      }}
                    >
                      {tag}
                    </span>
                  </div>
                  <div
                    className="line-clamp-1"
                    style={{
                      fontSize: 11.5,
                      color: playing ? 'var(--live)' : 'var(--text-muted)',
                      marginTop: 3
                    }}
                  >
                    {playing ? `正在收听 · ${sub}` : sub}
                  </div>
                </div>

                <div style={{ display: 'flex', alignItems: 'center', gap: 2, flexShrink: 0 }}>
                  <button
                    className="icon-btn"
                    title={fav ? '取消收藏' : '收藏电台'}
                    onClick={(e) => {
                      e.stopPropagation();
                      onToggleFavorite(st.id);
                    }}
                    style={{ width: 32, height: 32, color: fav ? 'var(--heart)' : 'var(--text-soft)' }}
                  >
                    <Heart size={16} fill={fav ? 'var(--heart)' : 'none'} />
                  </button>
                  <div
                    style={{
                      width: 30,
                      height: 30,
                      borderRadius: 999,
                      background: playing ? 'var(--play-bg)' : 'var(--chip-inactive)',
                      color: playing ? 'var(--play-fg)' : 'var(--text-primary)',
                      display: 'flex',
                      alignItems: 'center',
                      justifyContent: 'center'
                    }}
                  >
                    {playing ? (
                      <AudioLines size={15} />
                    ) : st.isRssPodcast ? (
                      <ChevronRight size={16} />
                    ) : (
                      <Play size={14} fill="currentColor" style={{ marginLeft: 1 }} />
                    )}
                  </div>
                </div>
              </div>
            );
          })}
        </div>
      )}
        </div>
      </div>
    </div>
  );
}

/* ============================================================================
 * 3. LIBRARY SPACE (曲库)
 * ============================================================================ */
export function LibrarySpace({
  favoriteCount,
  historyCount,
  playlists,
  localFolders,
  localTracks,
  isScanning,
  currentPlayingId,
  favoriteIds,
  onOpenFavorites,
  onOpenHistory,
  onOpenUserPlaylist,
  onCreatePlaylist,
  onDeletePlaylist,
  onPickLocalFolder,
  onRemoveLocalFolder,
  onRescanLocal,
  onReplaceLocalQueue,
  onPlayTrack,
  onToggleFavorite,
  onEnqueueTrack,
  onAddTrackToPlaylist
}: {
  favoriteCount: number;
  historyCount: number;
  playlists: UserPlaylist[];
  localFolders: string[];
  localTracks: Track[];
  isScanning: boolean;
  currentPlayingId: string | null;
  favoriteIds: Set<string>;
  onOpenFavorites: () => void;
  onOpenHistory: () => void;
  onOpenUserPlaylist: (pl: UserPlaylist) => void;
  onCreatePlaylist: (name: string) => void;
  onDeletePlaylist: (id: string) => void;
  onPickLocalFolder: () => void;
  onRemoveLocalFolder: (folder: string) => void;
  onRescanLocal: () => void;
  onReplaceLocalQueue: (tracks: Track[]) => void;
  onPlayTrack: (t: Track) => void;
  onToggleFavorite: (t: Track) => void;
  onEnqueueTrack: (t: Track) => void;
  onAddTrackToPlaylist: (t: Track) => void;
}) {
  const [creating, setCreating] = useState(false);
  const [newName, setNewName] = useState('');

  return (
    <div className="tab-pane-enter" style={{ flex: 1, minHeight: 0, overflowY: 'auto', padding: '10px 44px 32px 50px' }}>
      <div style={{ maxWidth: 1320, margin: '0 auto', display: 'flex', flexDirection: 'column', gap: 24, paddingBottom: 24 }}>
      {/* Top Collections Grid: Favorites + User Playlists */}
      <div
        style={{
          display: 'grid',
          gridTemplateColumns: 'repeat(auto-fill, minmax(220px, 1fr))',
          gap: 12
        }}
      >
        <div
          onClick={onOpenFavorites}
          className="frosted card-interactive"
          style={{
            borderRadius: 20,
            padding: '16px 18px',
            display: 'flex',
            alignItems: 'center',
            gap: 14
          }}
        >
          <div
            style={{
              width: 46,
              height: 46,
              borderRadius: 14,
              background: 'rgba(235, 87, 108, 0.16)',
              color: 'var(--heart)',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center'
            }}
          >
            <Heart size={21} fill="var(--heart)" />
          </div>
          <div>
            <div style={{ fontSize: 15, fontWeight: 600 }}>红心收藏</div>
            <div style={{ fontSize: 12, color: 'var(--text-muted)', marginTop: 2 }}>{favoriteCount} 首歌曲</div>
          </div>
        </div>

        <div
          onClick={onOpenHistory}
          className="frosted card-interactive"
          style={{
            borderRadius: 20,
            padding: '16px 18px',
            display: 'flex',
            alignItems: 'center',
            gap: 14
          }}
        >
          <div
            style={{
              width: 46,
              height: 46,
              borderRadius: 14,
              background: 'rgba(104, 134, 178, 0.16)',
              color: '#5F7EA8',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'center'
            }}
          >
            <Clock size={21} />
          </div>
          <div>
            <div style={{ fontSize: 15, fontWeight: 600 }}>播放历史</div>
            <div style={{ fontSize: 12, color: 'var(--text-muted)', marginTop: 2 }}>{historyCount} 首最近播放</div>
          </div>
        </div>

        {playlists.map((pl) => (
          <div
            key={pl.id}
            onClick={() => onOpenUserPlaylist(pl)}
            className="frosted card-interactive"
            style={{
              borderRadius: 20,
              padding: '16px 18px',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'space-between',
              gap: 10
            }}
          >
            <div style={{ display: 'flex', alignItems: 'center', gap: 12, minWidth: 0 }}>
              <CoverArt seed={pl.id + pl.name} size={46} radius={14} />
              <div style={{ minWidth: 0 }}>
                <div className="line-clamp-1" style={{ fontSize: 14.5, fontWeight: 600 }}>
                  {pl.name}
                </div>
                <div style={{ fontSize: 12, color: 'var(--text-muted)', marginTop: 2 }}>
                  {pl.trackIds.length} 首
                </div>
              </div>
            </div>
            <button
              className="icon-btn"
              title="删除歌单"
              onClick={(e) => {
                e.stopPropagation();
                onDeletePlaylist(pl.id);
              }}
              style={{ width: 30, height: 30, color: 'var(--text-soft)' }}
            >
              <Trash2 size={14} />
            </button>
          </div>
        ))}

        {/* Compact Create Playlist Tile */}
        <div
          className="frosted"
          style={{
            borderRadius: 20,
            padding: '14px 16px',
            display: 'flex',
            alignItems: 'center',
            gap: 10
          }}
        >
          {creating ? (
            <form
              onSubmit={(e) => {
                e.preventDefault();
                if (newName.trim()) {
                  onCreatePlaylist(newName.trim());
                  setNewName('');
                  setCreating(false);
                }
              }}
              style={{ display: 'flex', alignItems: 'center', gap: 8, width: '100%' }}
            >
              <input
                autoFocus
                value={newName}
                onChange={(e) => setNewName(e.target.value)}
                onBlur={() => {
                  if (!newName.trim()) setCreating(false);
                }}
                placeholder="输入歌单名回车"
                style={{
                  flex: 1,
                  minWidth: 0,
                  border: 'none',
                  outline: 'none',
                  background: 'transparent',
                  color: 'var(--text-primary)',
                  fontSize: 13.5
                }}
              />
              <button className="chip active" type="submit" style={{ padding: '5px 12px', fontSize: 12 }}>
                创建
              </button>
            </form>
          ) : (
            <button
              onClick={() => setCreating(true)}
              style={{
                border: 'none',
                background: 'transparent',
                color: 'var(--text-muted)',
                display: 'flex',
                alignItems: 'center',
                gap: 10,
                cursor: 'pointer',
                width: '100%',
                fontSize: 13.5,
                fontWeight: 500
              }}
            >
              <div
                style={{
                  width: 40,
                  height: 40,
                  borderRadius: 12,
                  background: 'var(--seg-track)',
                  display: 'flex',
                  alignItems: 'center',
                  justifyContent: 'center'
                }}
              >
                <Plus size={18} />
              </div>
              新建歌单
            </button>
          )}
        </div>
      </div>

      {/* Local Music Section */}
      <section style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
        <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between' }}>
          <div style={{ display: 'flex', alignItems: 'center', gap: 10 }}>
            <span style={{ fontSize: 14, fontWeight: 600, color: 'var(--text-muted)' }}>
              本地音乐 · {localTracks.length} 首
            </span>
          </div>
          <div style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
            {localTracks.length > 0 && (
              <button
                className="chip active"
                title="一键替换播放全部本地歌曲"
                onClick={() => onReplaceLocalQueue(localTracks)}
                style={{ padding: '6px 13px', fontSize: 12 }}
              >
                <Play size={13} fill="currentColor" />
                播放全部
              </button>
            )}
            <button
              className="icon-btn"
              title="添加本地音乐文件夹"
              onClick={onPickLocalFolder}
              style={{ width: 32, height: 32, background: 'var(--chip-inactive)' }}
            >
              <FolderPlus size={16} />
            </button>
            {localFolders.length > 0 && (
              <button
                className="icon-btn"
                title="重新扫描"
                onClick={onRescanLocal}
                style={{ width: 32, height: 32, background: 'var(--chip-inactive)' }}
              >
                <RefreshCw size={15} className={isScanning ? 'spin' : ''} />
              </button>
            )}
          </div>
        </div>

        {/* Selected local folder chips */}
        {localFolders.length > 0 && (
          <div style={{ display: 'flex', flexWrap: 'wrap', gap: 6 }}>
            {localFolders.map((f) => (
              <span
                key={f}
                className="frosted"
                style={{
                  display: 'inline-flex',
                  alignItems: 'center',
                  gap: 6,
                  padding: '4px 10px',
                  borderRadius: 999,
                  fontSize: 11.5,
                  color: 'var(--text-muted)'
                }}
              >
                {f}
                <button
                  className="icon-btn"
                  title="移除目录"
                  onClick={() => onRemoveLocalFolder(f)}
                  style={{ width: 18, height: 18, color: 'var(--text-soft)' }}
                >
                  ×
                </button>
              </span>
            ))}
          </div>
        )}

        {localTracks.length === 0 ? (
          <div
            className="frosted"
            style={{
              borderRadius: 20,
              padding: '36px 20px',
              textAlign: 'center',
              color: 'var(--text-muted)',
              fontSize: 13
            }}
          >
            点击右上角文件夹图标添加电脑音乐目录（支持 FLAC / MP3 / M4A / WAV / 同名 .lrc 歌词）
          </div>
        ) : (
          <div style={{ display: 'flex', flexDirection: 'column', gap: 2 }}>
            {localTracks.map((t) => {
              const playing = currentPlayingId === t.id;
              const isFav = favoriteIds.has(t.id);
              return (
                <div
                  key={t.id}
                  onClick={() => onPlayTrack(t)}
                  className={`list-row ${playing ? 'is-active' : ''}`}
                  style={{
                    borderRadius: 14,
                    padding: '9px 12px',
                    display: 'flex',
                    alignItems: 'center',
                    gap: 10
                  }}
                >
                  <CoverArt src={t.artworkUri} seed={t.id + t.title} size={42} radius={11} />
                  <div style={{ flex: 1, minWidth: 0 }}>
                    <div className="line-clamp-1" style={{ fontSize: 13.5, fontWeight: 600 }}>
                      {t.title}
                    </div>
                    <div className="line-clamp-1" style={{ fontSize: 11.5, color: 'var(--text-muted)', marginTop: 2 }}>
                      {t.artist} {t.album ? `· ${t.album}` : ''}
                    </div>
                  </div>
                  <span style={{ fontSize: 11.5, color: 'var(--text-soft)', flexShrink: 0 }}>
                    {formatTime(t.durationMs)}
                  </span>
                  <button
                    className={`icon-btn btn-heart ${isFav ? 'is-fav' : ''}`}
                    title={isFav ? '取消红心收藏' : '红心收藏'}
                    onClick={(e) => {
                      e.stopPropagation();
                      onToggleFavorite(t);
                    }}
                    style={{ width: 30, height: 30, color: isFav ? 'var(--heart)' : 'var(--text-muted)', flexShrink: 0 }}
                  >
                    <Heart size={15} fill={isFav ? 'var(--heart)' : 'none'} />
                  </button>
                  <button
                    className="icon-btn btn-lift"
                    title="加入当前播放列表（不立即播放）"
                    onClick={(e) => {
                      e.stopPropagation();
                      onEnqueueTrack(t);
                    }}
                    style={{ width: 30, height: 30, color: 'var(--text-muted)', flexShrink: 0 }}
                  >
                    <Plus size={16} />
                  </button>
                  <button
                    className="icon-btn btn-lift"
                    title="添加到我的歌单"
                    onClick={(e) => {
                      e.stopPropagation();
                      onAddTrackToPlaylist(t);
                    }}
                    style={{ width: 30, height: 30, color: 'var(--text-muted)', flexShrink: 0 }}
                  >
                    <ListPlus size={15} />
                  </button>
                </div>
              );
            })}
          </div>
        )}
      </section>
      </div>
    </div>
  );
}
