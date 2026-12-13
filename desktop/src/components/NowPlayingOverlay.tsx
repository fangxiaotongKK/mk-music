import React, { useEffect, useRef, useState } from 'react';
import {
  ChevronDown,
  Heart,
  ListMusic,
  ListPlus,
  Loader2,
  Minimize2,
  Minus,
  Pause,
  Pin,
  Play,
  Repeat,
  Repeat1,
  Shuffle,
  SkipBack,
  SkipForward,
  Square,
  Volume1,
  Volume2,
  VolumeX,
  X
} from 'lucide-react';
import type { LyricLine, PlayMode, Track } from '../../shared/types';
import { formatTime } from '../utils/audioEngine';
import { CoverArt, getDefaultCoverArt, LuminousProgressBar, LyricBadgeIcon } from './IconsAndArt';

export function NowPlayingOverlay({
  open,
  isDark,
  track,
  isPlaying,
  isBuffering,
  positionMs,
  durationMs,
  playMode,
  volume,
  lyrics,
  activeLyricIndex,
  isFavorite,
  accentColors,
  desktopLyricsEnabled,
  isMaximized,
  isAlwaysOnTop,
  closeToTray,
  onClose,
  onToggleAlwaysOnTop,
  onMinimize,
  onToggleMaximize,
  onCloseWindow,
  onTogglePlay,
  onPrev,
  onNext,
  onSeekTo,
  onCyclePlayMode,
  onSetVolume,
  onToggleMute,
  onToggleFavorite,
  onOpenAddToPlaylist,
  onToggleDesktopLyrics,
  onOpenQueue
}: {
  open: boolean;
  isDark: boolean;
  track: Track | null;
  isPlaying: boolean;
  isBuffering: boolean;
  positionMs: number;
  durationMs: number;
  playMode: PlayMode;
  volume: number;
  lyrics: LyricLine[];
  activeLyricIndex: number;
  isFavorite: boolean;
  accentColors: [string, string];
  desktopLyricsEnabled: boolean;
  isMaximized: boolean;
  isAlwaysOnTop: boolean;
  closeToTray: boolean;
  onClose: () => void;
  onToggleAlwaysOnTop: () => void;
  onMinimize: () => void;
  onToggleMaximize: () => void;
  onCloseWindow: () => void;
  onTogglePlay: () => void;
  onPrev: () => void;
  onNext: () => void;
  onSeekTo: (ms: number) => void;
  onCyclePlayMode: () => void;
  onSetVolume: (v: number) => void;
  onToggleMute: () => void;
  onToggleFavorite: () => void;
  onOpenAddToPlaylist: () => void;
  onToggleDesktopLyrics: () => void;
  onOpenQueue: () => void;
}) {
  const lyricListRef = useRef<HTMLDivElement>(null);
  const volRailRef = useRef<HTMLDivElement>(null);
  const [mounted, setMounted] = useState(open && Boolean(track));
  const [visible, setVisible] = useState(false);
  const [cachedTrack, setCachedTrack] = useState<Track | null>(track);
  const [volHover, setVolHover] = useState(false);
  const [volDragging, setVolDragging] = useState(false);

  useEffect(() => {
    if (track) setCachedTrack(track);
  }, [track]);

  // Interruptible silky enter + exit lifecycle (never snaps or blocks re-opening mid-exit!)
  useEffect(() => {
    if (open && track) {
      setMounted(true);
      let raf2 = 0;
      const raf1 = requestAnimationFrame(() => {
        raf2 = requestAnimationFrame(() => setVisible(true));
      });
      return () => {
        cancelAnimationFrame(raf1);
        cancelAnimationFrame(raf2);
      };
    } else {
      setVisible(false);
      const timer = setTimeout(() => setMounted(false), 430);
      return () => clearTimeout(timer);
    }
  }, [open, Boolean(track)]);

  useEffect(() => {
    if (!visible || activeLyricIndex < 0 || !lyricListRef.current) return;
    const container = lyricListRef.current;
    const el = container.querySelector(`[data-lyric-idx="${activeLyricIndex}"]`) as HTMLElement | null;
    if (el) {
      // Scroll ONLY the lyrics container (never `scrollIntoView`, which scrolls fixed parent overlays!)
      const containerRect = container.getBoundingClientRect();
      const elRect = el.getBoundingClientRect();
      const targetTop =
        container.scrollTop + (elRect.top - containerRect.top) - container.clientHeight / 2 + el.clientHeight / 2;
      container.scrollTo({ top: Math.max(0, targetTop), behavior: 'smooth' });
    }
  }, [activeLyricIndex, visible]);

  const activeTrack = track ?? cachedTrack;
  if (!mounted || !activeTrack) return null;

  const progress = durationMs > 0 ? Math.min(1, positionMs / durationMs) : 0;
  const [primaryAura, secondaryAura] = accentColors;

  const fgPrimary = isDark ? '#F6F8FC' : '#12151C';
  const fgMuted = isDark ? 'rgba(244,246,250,0.68)' : 'rgba(18,22,30,0.62)';
  const fgSoft = isDark ? 'rgba(244,246,250,0.50)' : 'rgba(18,22,30,0.46)';
  // Clearly legible upcoming (un-sung) lyrics vs gently receded past lyrics!
  const fgLyricUpcoming = isDark ? 'rgba(244,246,250,0.68)' : 'rgba(18,22,30,0.64)';
  const fgLyricPast = isDark ? 'rgba(244,246,250,0.44)' : 'rgba(18,22,30,0.42)';
  const fgLyricTrans = isDark ? 'rgba(244,246,250,0.74)' : 'rgba(18,22,30,0.66)';
  const pillBg = isDark ? 'rgba(255,255,255,0.11)' : 'rgba(20,22,26,0.08)';
  const playCircleBg = isDark ? '#FFFFFF' : '#14161A';
  const playCircleFg = isDark ? '#0D1016' : '#F8F9FB';

  return (
    <div
      className={`nowplaying-overlay ${visible ? 'open' : ''}`}
      style={{
        position: 'fixed',
        inset: 0,
        zIndex: 60,
        display: 'flex',
        flexDirection: 'column',
        background: isDark ? '#0D1016' : '#E9ECF1',
        color: fgPrimary,
        overflow: 'hidden',
        pointerEvents: visible ? 'auto' : 'none'
      }}
    >
      {/* Full-bleed deeply immersive blurred cover + cover-extracted ambient aura backdrop */}
      <img
        src={activeTrack.artworkUri || getDefaultCoverArt(activeTrack.id + activeTrack.title).src}
        alt=""
        style={{
          position: 'absolute',
          inset: -60,
          width: 'calc(100% + 120px)',
          height: 'calc(100% + 120px)',
          objectFit: 'cover',
          filter: isDark
            ? 'blur(72px) saturate(170%) brightness(0.54)'
            : 'blur(76px) saturate(165%) brightness(1.08)',
          opacity: isDark ? 0.88 : 0.48,
          transform: 'scale(1.16)',
          pointerEvents: 'none'
        }}
      />
      <div
        style={{
          position: 'absolute',
          inset: 0,
          background: isDark
            ? `radial-gradient(circle at 26% 36%, ${primaryAura}55 0%, transparent 56%), radial-gradient(circle at 78% 72%, ${secondaryAura}48 0%, rgba(10,12,18,0.52) 72%)`
            : `radial-gradient(circle at 26% 36%, ${primaryAura}38 0%, transparent 58%), radial-gradient(circle at 78% 74%, ${secondaryAura}2E 0%, rgba(242,245,250,0.54) 74%)`,
          pointerEvents: 'none'
        }}
      />

      {/* Minimalist Floating Top Bar: Left collapse chevron + Right window controls (removed `在线 · KW` label!) */}
      <div
        className="drag-region"
        style={{
          position: 'absolute',
          top: 14,
          left: 24,
          right: 18,
          zIndex: 4,
          height: 38,
          display: 'flex',
          alignItems: 'center',
          justifyContent: 'space-between'
        }}
      >
        <button
          className="icon-btn btn-collapse no-drag"
          title="收起播放页 (Esc)"
          onClick={onClose}
          style={{
            width: 36,
            height: 36,
            color: fgPrimary,
            background: pillBg
          }}
        >
          <ChevronDown size={20} />
        </button>

        {/* Top-Right Window Controls: Always-on-Top Pin / Minimize / Maximize / Close */}
        <div className="no-drag" style={{ display: 'flex', alignItems: 'center', gap: 4 }}>
          <button
            className="icon-btn btn-pin"
            title={isAlwaysOnTop ? '取消窗口置顶' : '窗口置顶'}
            onClick={onToggleAlwaysOnTop}
            style={{
              width: 32,
              height: 32,
              color: isAlwaysOnTop ? fgPrimary : fgMuted
            }}
          >
            <Pin
              size={15.5}
              fill={isAlwaysOnTop ? 'currentColor' : 'none'}
              style={{
                transform: isAlwaysOnTop ? 'rotate(0deg) scale(1.06)' : 'rotate(36deg) scale(1)',
                transition: 'transform 280ms cubic-bezier(0.34, 1.48, 0.64, 1), fill 180ms ease'
              }}
            />
          </button>
          <button
            className="icon-btn"
            title="最小化"
            onClick={onMinimize}
            style={{ width: 32, height: 32, color: fgMuted }}
          >
            <Minus size={15} />
          </button>
          <button
            className="icon-btn"
            title={isMaximized ? '还原' : '最大化'}
            onClick={onToggleMaximize}
            style={{ width: 32, height: 32, color: fgMuted }}
          >
            {isMaximized ? <Minimize2 size={13} /> : <Square size={12.5} />}
          </button>
          <button
            className="icon-btn"
            title={closeToTray ? '最小化到系统托盘' : '退出'}
            onClick={onCloseWindow}
            style={{ width: 32, height: 32, color: fgMuted }}
          >
            <X size={16} />
          </button>
        </div>
      </div>

      {/* Widescreen Split Studio Layout — Golden Balanced Vertical Margins */}
      <div
        className="nowplaying-inner"
        style={{
          position: 'relative',
          zIndex: 2,
          flex: 1,
          display: 'grid',
          gridTemplateColumns: 'minmax(336px, 418px) 1fr',
          gap: 52,
          alignItems: 'center',
          padding: '58px 60px 38px 60px',
          maxWidth: 1280,
          width: '100%',
          margin: '0 auto',
          minHeight: 0,
          overflow: 'hidden'
        }}
      >
        {/* Left Column: Generously Scaled Haloed Artwork + Info + Luminous Seek Bar + Controls */}
        <div style={{ display: 'flex', flexDirection: 'column', gap: 17, marginTop: 2 }}>
          <div
            style={{
              position: 'relative',
              width: 'min(416px, 53vh, 100%)',
              aspectRatio: '1 / 1',
              margin: '0 auto'
            }}
          >
            {/* Soft cover-tinted ambient bloom dissolving the artwork edges into the backdrop */}
            <div
              style={{
                position: 'absolute',
                inset: -18,
                borderRadius: 36,
                background: `radial-gradient(circle, ${primaryAura}${isDark ? '52' : '44'} 0%, transparent 72%)`,
                filter: 'blur(26px)',
                pointerEvents: 'none'
              }}
            />
            <div
              style={{
                position: 'relative',
                width: '100%',
                height: '100%',
                borderRadius: 22,
                overflow: 'hidden',
                boxShadow: isDark
                  ? `0 26px 68px rgba(0,0,0,0.48), 0 0 42px ${primaryAura}30`
                  : `0 22px 56px ${primaryAura}38, 0 8px 24px rgba(18,24,36,0.12)`
              }}
            >
              <CoverArt
                src={activeTrack.artworkUri}
                seed={activeTrack.id + activeTrack.title}
                size="100%"
                radius={22}
                kind={
                  activeTrack.sourceType === 'RADIO_LIVE'
                    ? 'radio'
                    : activeTrack.sourceType === 'PODCAST_RSS'
                      ? 'podcast'
                      : 'music'
                }
              />
            </div>
          </div>

          {/* Title + Artist + Favorite/Playlist Icons */}
          <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 12 }}>
            <div style={{ minWidth: 0, flex: 1 }}>
              <div
                className="line-clamp-1"
                style={{ fontSize: 21, fontWeight: 600, color: fgPrimary, lineHeight: 1.35 }}
              >
                {activeTrack.title}
              </div>
              <div
                className="line-clamp-1"
                style={{ fontSize: 14, fontWeight: 400, color: fgMuted, marginTop: 3 }}
              >
                {activeTrack.artist}
                {activeTrack.album ? ` · ${activeTrack.album}` : ''}
              </div>
            </div>
            <div style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
              {activeTrack.sourceType !== 'RADIO_LIVE' && (
                <button
                  className="icon-btn btn-lift"
                  title="添加到歌单"
                  onClick={onOpenAddToPlaylist}
                  style={{ width: 36, height: 36, color: fgMuted }}
                >
                  <ListPlus size={19} />
                </button>
              )}
              <button
                className={`icon-btn btn-heart ${isFavorite ? 'is-fav' : ''}`}
                title={isFavorite ? '取消收藏' : '红心收藏'}
                onClick={onToggleFavorite}
                style={{ width: 36, height: 36, color: isFavorite ? '#EB576C' : fgMuted }}
              >
                <Heart size={19} fill={isFavorite ? '#EB576C' : 'none'} />
              </button>
            </div>
          </div>

          {/* Living Canvas Luminous Gradient Seek Bar (sleek 6.5px height — 1/4 slimmer!) */}
          <div>
            <LuminousProgressBar
              progress={progress}
              accentHex={primaryAura}
              height={6.5}
              isDark={isDark}
              isLive={activeTrack.isLiveStream}
              isPlaying={isPlaying}
              onSeekRatio={(r) => {
                if (durationMs > 0) onSeekTo(r * durationMs);
              }}
            />
            <div
              style={{
                display: 'flex',
                justifyContent: 'space-between',
                fontSize: 12,
                fontVariantNumeric: 'tabular-nums',
                color: fgSoft,
                marginTop: 2
              }}
            >
              <span>{activeTrack.isLiveStream ? 'LIVE' : formatTime(positionMs)}</span>
              <span>{activeTrack.isLiveStream ? '直播中' : formatTime(durationMs)}</span>
            </div>
          </div>

          {/* Symmetrical 2 · 3 · 2 Transport Row: [Volume, Mode] · [Prev, Play/Pause, Next] · [Lyrics, Queue] */}
          <div style={{ display: 'grid', gridTemplateColumns: '1fr auto 1fr', alignItems: 'center' }}>
            <div style={{ display: 'flex', alignItems: 'center', gap: 6, justifySelf: 'start' }}>
              {/* Minimalist Volume Icon + Floating Vertical Frosted Volume Capsule */}
              <div
                style={{ position: 'relative', display: 'inline-flex', alignItems: 'center' }}
                onMouseEnter={() => setVolHover(true)}
                onMouseLeave={() => {
                  if (!volDragging) setVolHover(false);
                }}
                onWheel={(e) => {
                  e.preventDefault();
                  const step = e.deltaY < 0 ? 0.05 : -0.05;
                  onSetVolume(Math.max(0, Math.min(1, Math.round((volume + step) * 100) / 100)));
                }}
              >
                {/* Hover popover with invisible 10px bottom bridge so cursor glides seamlessly up into the slider */}
                <div
                  style={{
                    position: 'absolute',
                    left: '50%',
                    bottom: '100%',
                    paddingBottom: 10,
                    transform:
                      volHover || volDragging
                        ? 'translate3d(-50%, 0, 0) scale(1)'
                        : 'translate3d(-50%, 10px, 0) scale(0.9)',
                    opacity: volHover || volDragging ? 1 : 0,
                    pointerEvents: volHover || volDragging ? 'auto' : 'none',
                    transformOrigin: 'bottom center',
                    transition:
                      'transform 260ms cubic-bezier(0.34, 1.4, 0.64, 1), opacity 160ms ease',
                    zIndex: 20
                  }}
                >
                  <div
                    className="frosted-sheet"
                    style={{
                      width: 38,
                      borderRadius: 999,
                      padding: '10px 0 12px',
                      display: 'flex',
                      flexDirection: 'column',
                      alignItems: 'center',
                      gap: 8,
                      border: '1px solid var(--popover-border)'
                    }}
                  >
                    <span
                      style={{
                        fontSize: 10.5,
                        fontVariantNumeric: 'tabular-nums',
                        color: fgMuted,
                        lineHeight: 1
                      }}
                    >
                      {Math.round(volume * 100)}
                    </span>
                    <div
                      ref={volRailRef}
                      onPointerDown={(e) => {
                        (e.currentTarget as HTMLElement).setPointerCapture(e.pointerId);
                        setVolDragging(true);
                        const rect = e.currentTarget.getBoundingClientRect();
                        const ratio = Math.max(0, Math.min(1, (rect.bottom - e.clientY) / rect.height));
                        onSetVolume(Math.round(ratio * 100) / 100);
                      }}
                      onPointerMove={(e) => {
                        if (!volDragging || !volRailRef.current) return;
                        const rect = volRailRef.current.getBoundingClientRect();
                        const ratio = Math.max(0, Math.min(1, (rect.bottom - e.clientY) / rect.height));
                        onSetVolume(Math.round(ratio * 100) / 100);
                      }}
                      onPointerUp={(e) => {
                        if (!volDragging) return;
                        setVolDragging(false);
                        const rect = e.currentTarget.getBoundingClientRect();
                        const ratio = Math.max(0, Math.min(1, (rect.bottom - e.clientY) / rect.height));
                        onSetVolume(Math.round(ratio * 100) / 100);
                      }}
                      style={{
                        position: 'relative',
                        width: 24,
                        height: 88,
                        display: 'flex',
                        justifyContent: 'center',
                        cursor: 'pointer'
                      }}
                    >
                      <div
                        style={{
                          position: 'relative',
                          width: volDragging ? 6.5 : 4.5,
                          height: '100%',
                          borderRadius: 999,
                          background: 'var(--accent-track)',
                          overflow: 'hidden',
                          transition: 'width 180ms cubic-bezier(0.34, 1.4, 0.64, 1)'
                        }}
                      >
                        <div
                          style={{
                            position: 'absolute',
                            left: 0,
                            right: 0,
                            bottom: 0,
                            height: `${Math.round(volume * 100)}%`,
                            borderRadius: 999,
                            background: `linear-gradient(to top, ${primaryAura}AA 0%, ${primaryAura} 100%)`
                          }}
                        />
                      </div>
                      <div
                        style={{
                          position: 'absolute',
                          bottom: `calc(${Math.round(volume * 100)}% - ${volDragging ? 6 : 5}px)`,
                          width: volDragging ? 12 : 10,
                          height: volDragging ? 12 : 10,
                          borderRadius: '50%',
                          background: volDragging ? '#FFFFFF' : fgPrimary,
                          boxShadow: volDragging
                            ? `0 0 0 3px ${primaryAura}55, 0 2px 6px rgba(0,0,0,0.28)`
                            : '0 1px 4px rgba(0,0,0,0.24)',
                          pointerEvents: 'none',
                          transition: 'width 160ms ease, height 160ms ease, box-shadow 160ms ease'
                        }}
                      />
                    </div>
                  </div>
                </div>

                <button
                  className="icon-btn btn-vol"
                  title={volume === 0 ? '取消静音（滚轮调音量）' : `音量 ${Math.round(volume * 100)}%（点击静音 / 滚轮微调）`}
                  onClick={onToggleMute}
                  style={{ width: 38, height: 38, color: fgMuted }}
                >
                  <span
                    key={volume === 0 ? 'mute' : volume < 0.5 ? 'low' : 'high'}
                    className="icon-pop"
                    style={{ display: 'inline-flex' }}
                  >
                    {volume === 0 ? (
                      <VolumeX size={18.5} />
                    ) : volume < 0.5 ? (
                      <Volume1 size={18.5} />
                    ) : (
                      <Volume2 size={18.5} />
                    )}
                  </span>
                </button>
              </div>

              <button
                className="icon-btn btn-mode"
                title={
                  playMode === 'LOOP_ALL' ? '列表循环' : playMode === 'LOOP_ONE' ? '单曲循环' : '随机播放'
                }
                onClick={onCyclePlayMode}
                style={{ width: 38, height: 38, color: fgMuted }}
              >
                <span key={playMode} className="icon-pop" style={{ display: 'inline-flex' }}>
                  {playMode === 'LOOP_ONE' ? (
                    <Repeat1 size={18} />
                  ) : playMode === 'SHUFFLE' ? (
                    <Shuffle size={18} />
                  ) : (
                    <Repeat size={18} />
                  )}
                </span>
              </button>
            </div>

            <div style={{ display: 'flex', alignItems: 'center', gap: 18, justifySelf: 'center' }}>
              <button
                className="icon-btn btn-prev"
                title="上一首"
                onClick={onPrev}
                style={{ width: 42, height: 42, color: fgPrimary }}
              >
                <SkipBack size={22} fill="currentColor" />
              </button>
              <button
                className="icon-btn btn-play-main"
                title={isPlaying ? '暂停' : '播放'}
                onClick={onTogglePlay}
                style={{
                  width: 56,
                  height: 56,
                  background: playCircleBg,
                  color: playCircleFg,
                  boxShadow: isDark ? '0 8px 26px rgba(255,255,255,0.16)' : '0 10px 24px rgba(20,22,26,0.18)'
                }}
              >
                {isBuffering ? (
                  <Loader2 size={24} className="spin" />
                ) : isPlaying ? (
                  <span key="pause" className="icon-pop" style={{ display: 'inline-flex' }}>
                    <Pause size={24} fill="currentColor" />
                  </span>
                ) : (
                  <span key="play" className="icon-pop" style={{ display: 'inline-flex' }}>
                    <Play size={24} fill="currentColor" style={{ marginLeft: 2 }} />
                  </span>
                )}
              </button>
              <button
                className="icon-btn btn-next"
                title="下一首"
                onClick={onNext}
                style={{ width: 42, height: 42, color: fgPrimary }}
              >
                <SkipForward size={22} fill="currentColor" />
              </button>
            </div>

            <div style={{ display: 'flex', alignItems: 'center', gap: 6, justifySelf: 'end' }}>
              <button
                className="icon-btn btn-lyrics"
                title={desktopLyricsEnabled ? '关闭桌面悬浮歌词' : '开启桌面悬浮歌词'}
                onClick={onToggleDesktopLyrics}
                style={{
                  width: 38,
                  height: 38,
                  color: desktopLyricsEnabled ? fgPrimary : fgMuted
                }}
              >
                <span key={String(desktopLyricsEnabled)} className="icon-pop" style={{ display: 'inline-flex' }}>
                  <LyricBadgeIcon active={desktopLyricsEnabled} size={22} />
                </span>
              </button>
              <button
                className="icon-btn btn-lift"
                title="播放队列"
                onClick={onOpenQueue}
                style={{ width: 38, height: 38, color: fgMuted }}
              >
                <ListMusic size={19} />
              </button>
            </div>
          </div>
        </div>

        {/* Right Column: Large Silky Synced Lyrics with Crisp Upcoming Contrast */}
        <div
          ref={lyricListRef}
          className="hide-scrollbar"
          style={{
            height: '100%',
            overflowY: 'auto',
            padding: '130px 8px',
            display: 'flex',
            flexDirection: 'column',
            gap: 20,
            maskImage: 'linear-gradient(to bottom, transparent 0%, black 8%, black 92%, transparent 100%)',
            WebkitMaskImage: 'linear-gradient(to bottom, transparent 0%, black 8%, black 92%, transparent 100%)'
          }}
        >
          {lyrics.length === 0 ? (
            <div
              style={{
                margin: 'auto',
                width: '100%',
                textAlign: 'center',
                fontSize: 17,
                color: fgMuted,
                fontWeight: 400
              }}
            >
              {activeTrack.isLiveStream
                ? '正在收听实时广播直播'
                : activeTrack.sourceType === 'PODCAST_RSS'
                  ? '播客单集 · 沉浸聆听'
                  : '暂无同步歌词，静享纯音'}
            </div>
          ) : (
            lyrics.map((line, idx) => {
              const active = idx === activeLyricIndex;
              const isPast = activeLyricIndex >= 0 && idx < activeLyricIndex;
              const lineColor = active ? fgPrimary : isPast ? fgLyricPast : fgLyricUpcoming;
              return (
                <div
                  key={`${line.timeMs}_${idx}`}
                  data-lyric-idx={idx}
                  onClick={() => onSeekTo(line.timeMs)}
                  style={{
                    cursor: 'pointer',
                    fontSize: active ? 25 : 18,
                    fontWeight: active ? 600 : 400,
                    lineHeight: 1.5,
                    color: lineColor,
                    transform: active ? 'scale(1.015)' : 'scale(1)',
                    transformOrigin: 'left center',
                    transition:
                      'color 280ms cubic-bezier(0.22, 1, 0.36, 1), font-size 280ms cubic-bezier(0.22, 1, 0.36, 1), transform 280ms cubic-bezier(0.22, 1, 0.36, 1)'
                  }}
                >
                  <div>{line.text}</div>
                  {line.translation && (
                    <div
                      style={{
                        fontSize: active ? 15 : 13,
                        fontWeight: 400,
                        marginTop: 4,
                        color: active ? fgLyricTrans : lineColor
                      }}
                    >
                      {line.translation}
                    </div>
                  )}
                </div>
              );
            })
          )}
        </div>
      </div>
    </div>
  );
}
