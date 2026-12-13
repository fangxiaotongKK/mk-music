import React, { useEffect, useState } from 'react';
import { Lock, Minus, Pause, Play, Plus, SkipBack, SkipForward, X } from 'lucide-react';
import type { LyricsSyncPayload } from '../../shared/types';

export function DesktopLyricsView() {
  const [state, setState] = useState<LyricsSyncPayload>({
    trackTitle: 'MK音乐',
    trackArtist: '',
    currentLine: '聆听此刻',
    nextLine: '',
    isPlaying: false,
    accentColor: '#90B4E0',
    locked: false,
    fontSize: 28
  });
  const [hovered, setHovered] = useState(false);

  useEffect(() => {
    document.body.classList.add('lyrics-window-body');
    window.mkApi.getLyricsState().then((s: LyricsSyncPayload) => {
      if (s) setState(s);
    });
    const unsub = window.mkApi.onLyricsUpdate((p) => setState(p));
    return () => {
      unsub();
      document.body.classList.remove('lyrics-window-body');
    };
  }, []);

  const showControls = hovered && !state.locked;

  return (
    <div
      onMouseEnter={() => setHovered(true)}
      onMouseLeave={() => setHovered(false)}
      className={state.locked ? '' : 'drag-region'}
      style={{
        width: '100vw',
        height: '100vh',
        display: 'flex',
        flexDirection: 'column',
        alignItems: 'center',
        justifyContent: 'center',
        padding: '6px 20px',
        borderRadius: 18,
        background: showControls ? 'rgba(14, 17, 24, 0.62)' : 'transparent',
        transition: 'background 180ms ease'
      }}
    >
      {/* Floating Hover Icon Bar (pure icon-only!) */}
      <div
        className="no-drag"
        style={{
          height: 28,
          display: 'flex',
          alignItems: 'center',
          gap: 6,
          opacity: showControls ? 1 : 0,
          pointerEvents: showControls ? 'auto' : 'none',
          transition: 'opacity 160ms ease',
          marginBottom: 4
        }}
      >
        <button
          className="icon-btn"
          title="上一首"
          onClick={() => window.mkApi.sendLyricsCommand('prev')}
          style={{ width: 26, height: 26, color: '#F2F4F8' }}
        >
          <SkipBack size={14} />
        </button>
        <button
          className="icon-btn"
          title={state.isPlaying ? '暂停' : '播放'}
          onClick={() => window.mkApi.sendLyricsCommand('toggle-play')}
          style={{ width: 26, height: 26, color: '#F2F4F8' }}
        >
          {state.isPlaying ? <Pause size={14} /> : <Play size={14} />}
        </button>
        <button
          className="icon-btn"
          title="下一首"
          onClick={() => window.mkApi.sendLyricsCommand('next')}
          style={{ width: 26, height: 26, color: '#F2F4F8' }}
        >
          <SkipForward size={14} />
        </button>
        <span style={{ width: 1, height: 12, background: 'rgba(255,255,255,0.22)', margin: '0 2px' }} />
        <button
          className="icon-btn"
          title="缩小字号"
          onClick={() => window.mkApi.setDesktopLyricsFontSize(state.fontSize - 2)}
          style={{ width: 26, height: 26, color: '#F2F4F8' }}
        >
          <Minus size={14} />
        </button>
        <button
          className="icon-btn"
          title="放大字号"
          onClick={() => window.mkApi.setDesktopLyricsFontSize(state.fontSize + 2)}
          style={{ width: 26, height: 26, color: '#F2F4F8' }}
        >
          <Plus size={14} />
        </button>
        <button
          className="icon-btn"
          title="锁定桌面歌词（鼠标穿透，托盘可解锁）"
          onClick={() => window.mkApi.sendLyricsCommand('lock')}
          style={{ width: 26, height: 26, color: '#F2F4F8' }}
        >
          <Lock size={13} />
        </button>
        <button
          className="icon-btn"
          title="关闭桌面歌词"
          onClick={() => window.mkApi.sendLyricsCommand('close')}
          style={{ width: 26, height: 26, color: '#F2F4F8' }}
        >
          <X size={14} />
        </button>
      </div>

      {/* Primary Active Lyric Line — crisp outline + tight shadow with safe padding (zero rectangular shadow clipping!) */}
      <div
        style={{
          fontSize: state.fontSize,
          fontWeight: 600,
          letterSpacing: '0.025em',
          textAlign: 'center',
          lineHeight: 1.35,
          maxWidth: '100%',
          padding: '4px 16px',
          overflow: 'hidden',
          textOverflow: 'ellipsis',
          whiteSpace: 'nowrap',
          color: '#FFFFFF',
          WebkitTextStroke: '0.35px rgba(10, 12, 18, 0.48)',
          textShadow: '0 1px 2px rgba(0, 0, 0, 0.90), 0 2px 5px rgba(0, 0, 0, 0.45)'
        }}
      >
        {state.currentLine || state.trackTitle || 'MK音乐'}
      </div>

      {/* Subtle Next Line Preview */}
      {state.nextLine && (
        <div
          style={{
            marginTop: 2,
            padding: '2px 14px',
            fontSize: Math.max(13, Math.round(state.fontSize * 0.50)),
            fontWeight: 400,
            color: 'rgba(244, 246, 250, 0.90)',
            textAlign: 'center',
            maxWidth: '94%',
            overflow: 'hidden',
            textOverflow: 'ellipsis',
            whiteSpace: 'nowrap',
            textShadow: '0 1px 2px rgba(0, 0, 0, 0.92), 0 1px 4px rgba(0, 0, 0, 0.50)'
          }}
        >
          {state.nextLine}
        </div>
      )}
    </div>
  );
}
