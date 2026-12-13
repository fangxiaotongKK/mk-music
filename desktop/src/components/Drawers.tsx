import React, { createContext, useContext, useEffect, useMemo, useState } from 'react';
import {
  CheckCircle2,
  Cloud,
  Download,
  Eye,
  EyeOff,
  FileCode2,
  ListPlus,
  Loader2,
  LogOut,
  Play,
  Plus,
  RefreshCw,
  Search,
  Trash2,
  Upload,
  User,
  X,
  Zap
} from 'lucide-react';
import {
  RADIO_CATEGORIES,
  radioCategoryLabel,
  type CloudAccountInfo,
  type InstalledPlugin,
  type OnlineAlbum,
  type OnlinePlaylist,
  type PodcastSearchResult,
  type RadioCategory,
  type RadioEpisode,
  type RadioStation,
  type ThemeMode,
  type Track,
  type UserPlaylist
} from '../../shared/types';
import { formatTime } from '../utils/audioEngine';
import { CoverArt } from './IconsAndArt';

export type ActiveDrawer =
  | null
  | { type: 'music-search' }
  | { type: 'radio-search'; initialTab?: 'search' | 'manual' }
  | { type: 'track-list'; title: string; subtitle?: string; tracks: Track[]; loading?: boolean; isHistory?: boolean }
  | { type: 'podcast-episodes'; station: RadioStation; episodes: RadioEpisode[]; loading: boolean }
  | { type: 'queue' }
  | { type: 'add-to-playlist'; track: Track }
  | { type: 'settings'; initialSection?: 'general' | 'plugins' };

export const DrawerMotionContext = createContext<boolean>(true);

export function DrawerShell({
  title,
  headerRight,
  onClose,
  width = 460,
  children
}: {
  title: string;
  headerRight?: React.ReactNode;
  onClose: () => void;
  width?: number;
  children: React.ReactNode;
}) {
  const isOpen = useContext(DrawerMotionContext);
  return (
    <div
      onMouseDown={onClose}
      className={`no-drag drawer-backdrop ${isOpen ? 'open' : ''}`}
      style={{
        position: 'fixed',
        inset: 0,
        zIndex: 72,
        display: 'flex',
        justifyContent: 'flex-end',
        padding: '80px 24px 90px 24px',
        pointerEvents: isOpen ? 'auto' : 'none'
      }}
    >
      <div
        onMouseDown={(e) => e.stopPropagation()}
        onClick={(e) => e.stopPropagation()}
        className={`frosted-sheet drawer-panel ${isOpen ? 'open' : ''}`}
        style={{
          width: Math.min(width, window.innerWidth - 32),
          height: '100%',
          borderRadius: 26,
          padding: '18px 20px',
          display: 'flex',
          flexDirection: 'column',
          gap: 14,
          overflow: 'hidden'
        }}
      >
        <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 10 }}>
          <div className="line-clamp-1" style={{ fontSize: 16, fontWeight: 600 }}>
            {title}
          </div>
          <div style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
            {headerRight}
            <button className="icon-btn" title="关闭 (Esc)" onClick={onClose} style={{ width: 32, height: 32 }}>
              <X size={17} />
            </button>
          </div>
        </div>
        <div style={{ flex: 1, minHeight: 0, display: 'flex', flexDirection: 'column', gap: 12, overflow: 'hidden' }}>
          {children}
        </div>
      </div>
    </div>
  );
}

/* ============================================================================
 * 1. MUSIC SEARCH DRAWER (歌曲 / 专辑 / 歌单)
 * ============================================================================ */
export function MusicSearchDrawer({
  query,
  tracks,
  albums,
  playlists,
  loading,
  onSearch,
  onPlayTrack,
  onEnqueueTrack,
  onAddToPlaylist,
  onOpenAlbum,
  onOpenPlaylist,
  onClose
}: {
  query: string;
  tracks: Track[];
  albums: OnlineAlbum[];
  playlists: OnlinePlaylist[];
  loading: boolean;
  onSearch: (q: string) => void;
  onPlayTrack: (t: Track) => void;
  onEnqueueTrack: (t: Track) => void;
  onAddToPlaylist: (t: Track) => void;
  onOpenAlbum: (a: OnlineAlbum) => void;
  onOpenPlaylist: (p: OnlinePlaylist) => void;
  onClose: () => void;
}) {
  const [input, setInput] = useState(query);
  const [scope, setScope] = useState<'单曲' | '专辑' | '歌单'>('单曲');

  return (
    <DrawerShell title="搜索音乐" onClose={onClose} width={500}>
      <form
        onSubmit={(e) => {
          e.preventDefault();
          onSearch(input);
        }}
        style={{ display: 'flex', gap: 8 }}
      >
        <input
          autoFocus
          value={input}
          onChange={(e) => setInput(e.target.value)}
          placeholder="搜索歌名、歌手、专辑或歌单..."
          className="frosted"
          style={{
            flex: 1,
            height: 40,
            borderRadius: 999,
            border: 'none',
            outline: 'none',
            padding: '0 16px',
            color: 'var(--text-primary)',
            fontSize: 13.5
          }}
        />
        <button
          type="submit"
          className="icon-btn"
          title="搜索"
          style={{ width: 40, height: 40, background: 'var(--play-bg)', color: 'var(--play-fg)' }}
        >
          <Search size={17} />
        </button>
      </form>

      <div style={{ display: 'flex', gap: 6 }}>
        {(['单曲', '专辑', '歌单'] as const).map((s) => (
          <button key={s} className={`chip ${scope === s ? 'active' : ''}`} onClick={() => setScope(s)}>
            {s}
          </button>
        ))}
      </div>

      <div style={{ flex: 1, overflowY: 'auto', display: 'flex', flexDirection: 'column', gap: 6 }}>
        {loading ? (
          <div style={{ margin: 'auto', padding: 32 }}>
            <Loader2 size={22} className="spin" color="var(--text-muted)" />
          </div>
        ) : scope === '单曲' ? (
          tracks.length === 0 ? (
            <div style={{ margin: 'auto', color: 'var(--text-soft)', fontSize: 13 }}>输入关键词回车即可搜索全网歌曲</div>
          ) : (
            tracks.map((t) => (
              <div
                key={t.id}
                onClick={() => onPlayTrack(t)}
                className="frosted card-interactive"
                style={{ borderRadius: 16, padding: '8px 10px', display: 'flex', alignItems: 'center', gap: 10 }}
              >
                <CoverArt src={t.artworkUri} seed={t.id + t.title} size={42} radius={10} />
                <div style={{ flex: 1, minWidth: 0 }}>
                  <div className="line-clamp-1" style={{ fontSize: 13.5, fontWeight: 600 }}>
                    {t.title}
                  </div>
                  <div className="line-clamp-1" style={{ fontSize: 11.5, color: 'var(--text-muted)', marginTop: 2 }}>
                    {t.artist} {t.album ? `· ${t.album}` : ''}
                  </div>
                </div>
                <button
                  className="icon-btn"
                  title="添加到当前播放列表（不播放）"
                  onClick={(e) => {
                    e.stopPropagation();
                    onEnqueueTrack(t);
                  }}
                  style={{ width: 30, height: 30, color: 'var(--text-muted)' }}
                >
                  <Plus size={16} />
                </button>
                <button
                  className="icon-btn"
                  title="收藏到我的歌单"
                  onClick={(e) => {
                    e.stopPropagation();
                    onAddToPlaylist(t);
                  }}
                  style={{ width: 30, height: 30, color: 'var(--text-muted)' }}
                >
                  <ListPlus size={15} />
                </button>
              </div>
            ))
          )
        ) : scope === '专辑' ? (
          albums.map((a) => (
            <div
              key={`${a.sourceKey}_${a.id}`}
              onClick={() => onOpenAlbum(a)}
              className="frosted card-interactive"
              style={{ borderRadius: 16, padding: '8px 10px', display: 'flex', alignItems: 'center', gap: 10 }}
            >
              <CoverArt src={a.coverUrl} seed={a.id + a.title} size={46} radius={11} />
              <div style={{ flex: 1, minWidth: 0 }}>
                <div className="line-clamp-1" style={{ fontSize: 13.5, fontWeight: 600 }}>
                  {a.title}
                </div>
                <div className="line-clamp-1" style={{ fontSize: 11.5, color: 'var(--text-muted)', marginTop: 2 }}>
                  {a.artist} {a.trackCount ? `· ${a.trackCount}首` : ''} {a.publishDate ? `· ${a.publishDate}` : ''}
                </div>
              </div>
            </div>
          ))
        ) : (
          playlists.map((p) => (
            <div
              key={`${p.sourceKey}_${p.id}`}
              onClick={() => onOpenPlaylist(p)}
              className="frosted card-interactive"
              style={{ borderRadius: 16, padding: '8px 10px', display: 'flex', alignItems: 'center', gap: 10 }}
            >
              <CoverArt src={p.coverUrl} seed={p.id + p.title} size={46} radius={11} />
              <div style={{ flex: 1, minWidth: 0 }}>
                <div className="line-clamp-1" style={{ fontSize: 13.5, fontWeight: 600 }}>
                  {p.title}
                </div>
                <div className="line-clamp-1" style={{ fontSize: 11.5, color: 'var(--text-muted)', marginTop: 2 }}>
                  {p.subtitle}
                </div>
              </div>
            </div>
          ))
        )}
      </div>
    </DrawerShell>
  );
}

/* ============================================================================
 * 2. RADIO & PODCAST SEARCH + MANUAL IMPORT DRAWER
 * ============================================================================ */
export function RadioSearchDrawer({
  initialTab = 'search',
  allStations,
  builtInRadios,
  customRadios,
  podcastResults,
  isSearchingPodcasts,
  onSearchPodcasts,
  onPlayStation,
  onPreviewPodcast,
  onToggleSubscribePodcast,
  onAddCustomRadio,
  onClose
}: {
  initialTab?: 'search' | 'manual';
  allStations: RadioStation[];
  builtInRadios: RadioStation[];
  customRadios: RadioStation[];
  podcastResults: PodcastSearchResult[];
  isSearchingPodcasts: boolean;
  onSearchPodcasts: (q: string) => void;
  onPlayStation: (s: RadioStation) => void;
  onPreviewPodcast: (p: PodcastSearchResult) => void;
  onToggleSubscribePodcast: (p: PodcastSearchResult, cat: RadioCategory | null) => void;
  onAddCustomRadio: (name: string, url: string, cat: RadioCategory, isRss: boolean) => void;
  onClose: () => void;
}) {
  const [tab, setTab] = useState<'search' | 'manual'>(initialTab);
  const [query, setQuery] = useState('');
  const [targetCat, setTargetCat] = useState<RadioCategory | null>(null);

  // Manual form
  const [mName, setMName] = useState('');
  const [mUrl, setMUrl] = useState('');
  const [mRss, setMRss] = useState(false);
  const [mCat, setMCat] = useState<RadioCategory>('AI_TECH');

  const normKey = (u: string) => u.trim().toLowerCase().replace(/^https?:\/\//, '').split('?')[0];
  const subKeys = useMemo(() => new Set(customRadios.map((r) => normKey(r.streamUrl))), [customRadios]);
  const builtKeys = useMemo(() => new Set(builtInRadios.map((r) => normKey(r.streamUrl))), [builtInRadios]);

  const localMatches = useMemo(() => {
    const q = query.trim().toLowerCase();
    if (!q) return [];
    return allStations
      .filter(
        (s) =>
          s.name.toLowerCase().includes(q) ||
          s.subtitle.toLowerCase().includes(q) ||
          s.regionLabel.toLowerCase().includes(q)
      )
      .slice(0, 14);
  }, [query, allStations]);

  const hotWords = ['交通', '音乐', 'AI大模型', '商业财经', '故事', '脱口秀', '历史人文', '助眠'];

  return (
    <DrawerShell
      title={tab === 'search' ? '搜电台与播客' : '手动添加电台'}
      headerRight={
        <div
          style={{
            display: 'flex',
            background: 'var(--seg-track)',
            borderRadius: 999,
            padding: 3,
            gap: 2
          }}
        >
          <button
            className={`chip ${tab === 'search' ? 'active' : ''}`}
            onClick={() => setTab('search')}
            style={{ padding: '4px 10px', fontSize: 11.5 }}
          >
            搜索
          </button>
          <button
            className={`chip ${tab === 'manual' ? 'active' : ''}`}
            onClick={() => setTab('manual')}
            style={{ padding: '4px 10px', fontSize: 11.5 }}
          >
            填链接
          </button>
        </div>
      }
      onClose={onClose}
      width={500}
    >
      {tab === 'search' ? (
        <>
          <form
            onSubmit={(e) => {
              e.preventDefault();
              onSearchPodcasts(query);
            }}
            style={{ display: 'flex', gap: 8 }}
          >
            <input
              autoFocus
              value={query}
              onChange={(e) => setQuery(e.target.value)}
              placeholder="搜省市 FM 直播台或全网公开播客..."
              className="frosted"
              style={{
                flex: 1,
                height: 40,
                borderRadius: 999,
                border: 'none',
                outline: 'none',
                padding: '0 16px',
                color: 'var(--text-primary)',
                fontSize: 13.5
              }}
            />
            <button
              type="submit"
              className="icon-btn"
              title="搜索全网播客"
              style={{ width: 40, height: 40, background: 'var(--play-bg)', color: 'var(--play-fg)' }}
            >
              <Search size={17} />
            </button>
          </form>

          <div className="hide-scrollbar" style={{ display: 'flex', gap: 6, overflowX: 'auto' }}>
            <button
              className={`chip ${targetCat === null ? 'active' : ''}`}
              onClick={() => setTargetCat(null)}
              style={{ padding: '4px 10px', fontSize: 11.5 }}
            >
              自动归类
            </button>
            {RADIO_CATEGORIES.filter((c) => c.key !== 'FAVORITES').map((c) => (
              <button
                key={c.key}
                className={`chip ${targetCat === c.key ? 'active' : ''}`}
                onClick={() => setTargetCat(c.key)}
                style={{ padding: '4px 10px', fontSize: 11.5 }}
              >
                {c.label}
              </button>
            ))}
          </div>

          <div style={{ flex: 1, overflowY: 'auto', display: 'flex', flexDirection: 'column', gap: 8 }}>
            {localMatches.length === 0 && podcastResults.length === 0 && !isSearchingPodcasts && (
              <div style={{ display: 'flex', flexDirection: 'column', gap: 10, paddingTop: 6 }}>
                <div style={{ fontSize: 12, color: 'var(--text-muted)' }}>热门发现 · 点击直搜</div>
                <div style={{ display: 'flex', flexWrap: 'wrap', gap: 8 }}>
                  {hotWords.map((w) => (
                    <button
                      key={w}
                      className="chip"
                      onClick={() => {
                        setQuery(w);
                        onSearchPodcasts(w);
                      }}
                    >
                      {w}
                    </button>
                  ))}
                </div>
              </div>
            )}

            {localMatches.length > 0 && (
              <>
                <div style={{ fontSize: 11.5, color: 'var(--text-soft)' }}>站内电台与播客 · {localMatches.length}</div>
                {localMatches.map((st) => (
                  <div
                    key={st.id}
                    onClick={() => onPlayStation(st)}
                    className="frosted card-interactive"
                    style={{ borderRadius: 16, padding: '8px 10px', display: 'flex', alignItems: 'center', gap: 10 }}
                  >
                    <CoverArt
                      src={st.coverUrl}
                      seed={st.id + st.name}
                      size={42}
                      radius={11}
                      kind={st.isRssPodcast ? 'podcast' : 'radio'}
                    />
                    <div style={{ flex: 1, minWidth: 0 }}>
                      <div className="line-clamp-1" style={{ fontSize: 13.5, fontWeight: 600 }}>
                        {st.name}
                      </div>
                      <div className="line-clamp-1" style={{ fontSize: 11.5, color: 'var(--text-muted)' }}>
                        {radioCategoryLabel(st.category)} · {st.subtitle}
                      </div>
                    </div>
                    <Play size={15} />
                  </div>
                ))}
              </>
            )}

            {isSearchingPodcasts && (
              <div style={{ display: 'flex', justifyContent: 'center', padding: 18 }}>
                <Loader2 size={20} className="spin" color="var(--text-muted)" />
              </div>
            )}

            {podcastResults.length > 0 && (
              <>
                <div style={{ fontSize: 11.5, color: 'var(--text-soft)', marginTop: 4 }}>
                  全网公开播客 · {podcastResults.length}
                </div>
                {podcastResults.map((item) => {
                  const k = normKey(item.feedUrl);
                  const isSub = subKeys.has(k);
                  const isBuilt = builtKeys.has(k);
                  const isXyz = item.feedUrl.toLowerCase().includes('xyzfm.space');
                  return (
                    <div
                      key={`${item.id}_${item.feedUrl}`}
                      onClick={() => onPreviewPodcast(item)}
                      className="frosted card-interactive"
                      style={{ borderRadius: 16, padding: '8px 10px', display: 'flex', alignItems: 'center', gap: 10 }}
                    >
                      <CoverArt src={item.coverUrl} seed={item.id + item.name} size={44} radius={11} kind="podcast" />
                      <div style={{ flex: 1, minWidth: 0 }}>
                        <div style={{ display: 'flex', alignItems: 'center', gap: 5 }}>
                          <span className="line-clamp-1" style={{ fontSize: 13.5, fontWeight: 600 }}>
                            {item.name}
                          </span>
                          {isXyz && (
                            <span
                              style={{
                                fontSize: 9.5,
                                padding: '1px 5px',
                                borderRadius: 5,
                                background: 'var(--seg-track)',
                                color: 'var(--text-soft)',
                                flexShrink: 0
                              }}
                            >
                              平台受限
                            </span>
                          )}
                        </div>
                        <div className="line-clamp-1" style={{ fontSize: 11.5, color: 'var(--text-muted)' }}>
                          {[item.artist, item.genre, item.episodeCount ? `${item.episodeCount}期` : '']
                            .filter(Boolean)
                            .join(' · ')}
                        </div>
                      </div>
                      <button
                        className={`chip ${!isBuilt && !isSub ? 'active' : ''}`}
                        onClick={(e) => {
                          e.stopPropagation();
                          onToggleSubscribePodcast(item, targetCat);
                        }}
                        style={{ padding: '5px 11px', fontSize: 11.5 }}
                      >
                        {isBuilt ? '已内置' : isSub ? '已订阅' : '+ 订阅'}
                      </button>
                    </div>
                  );
                })}
              </>
            )}
          </div>
        </>
      ) : (
        <div style={{ display: 'flex', flexDirection: 'column', gap: 12 }}>
          <input
            value={mName}
            onChange={(e) => setMName(e.target.value)}
            placeholder="名称（例如：深夜电台 / 科技播客）"
            className="frosted"
            style={{
              height: 42,
              borderRadius: 14,
              border: 'none',
              outline: 'none',
              padding: '0 14px',
              color: 'var(--text-primary)',
              fontSize: 13.5
            }}
          />
          <input
            value={mUrl}
            onChange={(e) => setMUrl(e.target.value)}
            placeholder="直播流 (.m3u8/.mp3) / 播客 RSS / 喜马拉雅专辑链接"
            className="frosted"
            style={{
              height: 42,
              borderRadius: 14,
              border: 'none',
              outline: 'none',
              padding: '0 14px',
              color: 'var(--text-primary)',
              fontSize: 13.5
            }}
          />
          <div style={{ display: 'flex', gap: 8 }}>
            <button
              className={`chip ${!mRss ? 'active' : ''}`}
              onClick={() => setMRss(false)}
              style={{ flex: 1, justifyContent: 'center' }}
            >
              直播流
            </button>
            <button
              className={`chip ${mRss ? 'active' : ''}`}
              onClick={() => setMRss(true)}
              style={{ flex: 1, justifyContent: 'center' }}
            >
              RSS 播客
            </button>
          </div>
          <div style={{ display: 'flex', flexWrap: 'wrap', gap: 6 }}>
            {RADIO_CATEGORIES.filter((c) => c.key !== 'FAVORITES').map((c) => (
              <button
                key={c.key}
                className={`chip ${mCat === c.key ? 'active' : ''}`}
                onClick={() => setMCat(c.key)}
                style={{ padding: '5px 11px', fontSize: 12 }}
              >
                {c.label}
              </button>
            ))}
          </div>
          <button
            className="chip active"
            onClick={() => {
              if (mName.trim() && mUrl.trim()) {
                onAddCustomRadio(mName.trim(), mUrl.trim(), mCat, mRss);
                onClose();
              }
            }}
            style={{ justifyContent: 'center', padding: '11px 0', fontSize: 13.5, marginTop: 4 }}
          >
            保存并加入电台列表
          </button>
        </div>
      )}
    </DrawerShell>
  );
}

/* ============================================================================
 * 3. TRACKLIST / QUEUE / PODCAST EPISODES / ADD-TO-PLAYLIST DRAWERS
 * ============================================================================ */
export function TrackListDrawer({
  title,
  tracks,
  loading,
  currentPlayingId,
  width = 390,
  onReplaceAll,
  onClearAll,
  onPlayTrack,
  onEnqueueTrack,
  onAddToPlaylist,
  onClose
}: {
  title: string;
  tracks: Track[];
  loading?: boolean;
  currentPlayingId: string | null;
  width?: number;
  onReplaceAll?: () => void;
  onClearAll?: () => void;
  onPlayTrack: (t: Track) => void;
  onEnqueueTrack?: (t: Track) => void;
  onAddToPlaylist?: (t: Track) => void;
  onClose: () => void;
}) {
  return (
    <DrawerShell
      title={title}
      headerRight={
        <>
          {onReplaceAll && tracks.length > 0 && (
            <button
              className="chip active"
              title="一键替换播放列表并播放第一首"
              onClick={onReplaceAll}
              style={{ padding: '5px 12px', fontSize: 12 }}
            >
              <Play size={12} fill="currentColor" />
              播放全部
            </button>
          )}
          {onClearAll && tracks.length > 0 && (
            <button className="icon-btn" title="清空列表" onClick={onClearAll} style={{ width: 30, height: 30 }}>
              <Trash2 size={15} />
            </button>
          )}
        </>
      }
      onClose={onClose}
      width={width}
    >
      <div style={{ flex: 1, overflowY: 'auto', display: 'flex', flexDirection: 'column', gap: 6 }}>
        {loading ? (
          <div style={{ margin: 'auto', padding: 32 }}>
            <Loader2 size={22} className="spin" color="var(--text-muted)" />
          </div>
        ) : tracks.length === 0 ? (
          <div style={{ margin: 'auto', color: 'var(--text-soft)', fontSize: 13 }}>列表为空</div>
        ) : (
          tracks.map((t, idx) => {
            const active = currentPlayingId === t.id;
            return (
              <div
                key={`${t.id}_${idx}`}
                onClick={() => onPlayTrack(t)}
                className="frosted card-interactive"
                style={{
                  borderRadius: 14,
                  padding: '8px 10px',
                  display: 'flex',
                  alignItems: 'center',
                  gap: 9,
                  background: active ? 'var(--glass-elevated)' : undefined
                }}
              >
                <span
                  style={{
                    width: 22,
                    textAlign: 'center',
                    fontSize: 12,
                    color: 'var(--text-soft)',
                    fontVariantNumeric: 'tabular-nums',
                    flexShrink: 0
                  }}
                >
                  {idx + 1}
                </span>
                <CoverArt src={t.artworkUri} seed={t.id + t.title} size={38} radius={9} />
                <div style={{ flex: 1, minWidth: 0 }}>
                  <div className="line-clamp-1" style={{ fontSize: 14, fontWeight: active ? 600 : 400, lineHeight: 1.35 }}>
                    {t.title}
                  </div>
                  <div className="line-clamp-1" style={{ fontSize: 12, fontWeight: 400, color: 'var(--text-muted)', marginTop: 1 }}>
                    {t.artist}
                  </div>
                </div>
                {t.durationMs > 0 && !t.isLiveStream && (
                  <span
                    style={{
                      fontSize: 12,
                      color: 'var(--text-soft)',
                      fontVariantNumeric: 'tabular-nums',
                      flexShrink: 0
                    }}
                  >
                    {formatTime(t.durationMs)}
                  </span>
                )}
                {onEnqueueTrack && (
                  <button
                    className="icon-btn"
                    title="加入当前播放列表（不播放）"
                    onClick={(e) => {
                      e.stopPropagation();
                      onEnqueueTrack(t);
                    }}
                    style={{ width: 28, height: 28, color: 'var(--text-muted)', flexShrink: 0 }}
                  >
                    <Plus size={15} />
                  </button>
                )}
                {onAddToPlaylist && (
                  <button
                    className="icon-btn"
                    title="添加到我的歌单"
                    onClick={(e) => {
                      e.stopPropagation();
                      onAddToPlaylist(t);
                    }}
                    style={{ width: 28, height: 28, color: 'var(--text-muted)', flexShrink: 0 }}
                  >
                    <ListPlus size={15} />
                  </button>
                )}
              </div>
            );
          })
        )}
      </div>
    </DrawerShell>
  );
}

export function PodcastEpisodesDrawer({
  station,
  episodes,
  loading,
  onPlayEpisode,
  onUnsubscribe,
  onClose
}: {
  station: RadioStation;
  episodes: RadioEpisode[];
  loading: boolean;
  onPlayEpisode: (ep: RadioEpisode) => void;
  onUnsubscribe?: () => void;
  onClose: () => void;
}) {
  const isXyz = station.streamUrl.toLowerCase().includes('xyzfm.space');
  return (
    <DrawerShell
      title={station.name}
      headerRight={
        onUnsubscribe ? (
          <button className="chip" onClick={onUnsubscribe} style={{ padding: '4px 11px', fontSize: 11.5 }}>
            取消订阅
          </button>
        ) : undefined
      }
      onClose={onClose}
      width={420}
    >
      <div style={{ fontSize: 12.5, color: 'var(--text-muted)', lineHeight: 1.5, flexShrink: 0 }}>{station.subtitle}</div>
      <div style={{ flex: 1, overflowY: 'auto', display: 'flex', flexDirection: 'column', gap: 8 }}>
        {loading ? (
          <div style={{ margin: 'auto', padding: 32 }}>
            <Loader2 size={22} className="spin" color="var(--text-muted)" />
          </div>
        ) : episodes.length === 0 ? (
          <div style={{ margin: 'auto', textAlign: 'center', padding: 20, color: 'var(--text-muted)', fontSize: 13 }}>
            {isXyz
              ? '该播客托管于小宇宙（xyzfm.space），平台开启了 IP 访问限制，无法直接拉取单集列表'
              : '暂未拉取到最新节目，请检查网络连接'}
          </div>
        ) : (
          episodes.map((ep) => (
            <div
              key={ep.id}
              onClick={() => onPlayEpisode(ep)}
              className="frosted card-interactive"
              style={{
                borderRadius: 16,
                padding: '11px 14px',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'space-between',
                gap: 12
              }}
            >
              <div style={{ flex: 1, minWidth: 0 }}>
                <div style={{ fontSize: 13.5, fontWeight: 500, lineHeight: 1.4 }}>{ep.title}</div>
                <div style={{ fontSize: 11.5, color: 'var(--text-muted)', marginTop: 4 }}>
                  {[ep.pubDate, ep.durationMs > 0 ? formatTime(ep.durationMs) : ''].filter(Boolean).join(' · ')}
                </div>
              </div>
              <Play size={16} />
            </div>
          ))
        )}
      </div>
    </DrawerShell>
  );
}

export function AddToPlaylistDrawer({
  track,
  playlists,
  onToggleInPlaylist,
  onCreateAndAdd,
  onClose
}: {
  track: Track;
  playlists: UserPlaylist[];
  onToggleInPlaylist: (playlistId: string, track: Track) => void;
  onCreateAndAdd: (name: string, track: Track) => void;
  onClose: () => void;
}) {
  const [name, setName] = useState('');
  return (
    <DrawerShell title={`收藏「${track.title}」到歌单`} onClose={onClose} width={420}>
      <form
        onSubmit={(e) => {
          e.preventDefault();
          if (name.trim()) {
            onCreateAndAdd(name.trim(), track);
            setName('');
          }
        }}
        style={{ display: 'flex', gap: 8 }}
      >
        <input
          value={name}
          onChange={(e) => setName(e.target.value)}
          placeholder="新建歌单并加入..."
          className="frosted"
          style={{
            flex: 1,
            height: 38,
            borderRadius: 999,
            border: 'none',
            outline: 'none',
            padding: '0 14px',
            color: 'var(--text-primary)',
            fontSize: 13
          }}
        />
        <button type="submit" className="chip active">
          新建
        </button>
      </form>
      <div style={{ flex: 1, overflowY: 'auto', display: 'flex', flexDirection: 'column', gap: 6 }}>
        {playlists.map((pl) => {
          const has = pl.trackIds.includes(track.id);
          return (
            <div
              key={pl.id}
              onClick={() => onToggleInPlaylist(pl.id, track)}
              className="frosted card-interactive"
              style={{
                borderRadius: 15,
                padding: '10px 14px',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'space-between'
              }}
            >
              <div>
                <div style={{ fontSize: 13.5, fontWeight: 600 }}>{pl.name}</div>
                <div style={{ fontSize: 11.5, color: 'var(--text-muted)' }}>{pl.trackIds.length} 首</div>
              </div>
              {has && <CheckCircle2 size={18} color="var(--live)" />}
            </div>
          );
        })}
      </div>
    </DrawerShell>
  );
}

/* ============================================================================
 * 4. SETTINGS + PLUGIN MANAGER + ANDROID BACKUP SYNC DRAWER
 * ============================================================================ */
export function SettingsDrawer({
  initialSection = 'general',
  themeMode,
  closeToTray,
  autoBackupPath,
  cloudAccount,
  cloudSyncing,
  plugins,
  activePluginId,
  pluginImportStatus,
  onSetTheme,
  onSetCloseToTray,
  onCloudSignIn,
  onCloudSignUp,
  onCloudSignOut,
  onCloudSyncNow,
  onExportBackup,
  onImportBackup,
  onPickPluginFile,
  onImportPluginUrl,
  onSelectPlugin,
  onTogglePlugin,
  onDeletePlugin,
  onTestPlugin,
  onBatchTestPlugins,
  onClose
}: {
  initialSection?: 'general' | 'plugins';
  themeMode: ThemeMode;
  closeToTray: boolean;
  autoBackupPath: string | null;
  cloudAccount: CloudAccountInfo | null;
  cloudSyncing: boolean;
  plugins: InstalledPlugin[];
  activePluginId: string | null;
  pluginImportStatus: string | null;
  onSetTheme: (m: ThemeMode) => void;
  onSetCloseToTray: (v: boolean) => void;
  onCloudSignIn: (account: string, password: string) => Promise<string | null>;
  onCloudSignUp: (account: string, password: string) => Promise<string | null>;
  onCloudSignOut: () => void;
  onCloudSyncNow: () => void;
  onExportBackup: () => void;
  onImportBackup: () => void;
  onPickPluginFile: () => void;
  onImportPluginUrl: (url: string) => void;
  onSelectPlugin: (id: string) => void;
  onTogglePlugin: (id: string) => void;
  onDeletePlugin: (id: string) => void;
  onTestPlugin: (p: InstalledPlugin) => void;
  onBatchTestPlugins: () => void;
  onClose: () => void;
}) {
  const [sec, setSec] = useState<'general' | 'plugins'>(initialSection);
  const [pluginUrl, setPluginUrl] = useState('');
  const [authExpanded, setAuthExpanded] = useState(false);
  const [authMode, setAuthMode] = useState<'login' | 'register'>('login');
  const [authAccount, setAuthAccount] = useState('');
  const [authPassword, setAuthPassword] = useState('');
  const [authPasswordConfirm, setAuthPasswordConfirm] = useState('');
  const [showPwd, setShowPwd] = useState(false);
  const [showPwdConfirm, setShowPwdConfirm] = useState(false);
  const [authBusy, setAuthBusy] = useState(false);
  const [authErr, setAuthErr] = useState<string | null>(null);

  const submitCloudAuth = async (e: React.FormEvent) => {
    e.preventDefault();
    if (authBusy) return;
    setAuthErr(null);
    if (authMode === 'register') {
      if (authPassword.length < 6) {
        setAuthErr('密码至少需要 6 位');
        return;
      }
      if (authPassword !== authPasswordConfirm) {
        setAuthErr('两次输入的密码不一致');
        return;
      }
    }
    setAuthBusy(true);
    const err =
      authMode === 'login'
        ? await onCloudSignIn(authAccount, authPassword)
        : await onCloudSignUp(authAccount, authPassword);
    setAuthBusy(false);
    if (err) {
      setAuthErr(err);
    } else {
      setAuthPassword('');
      setAuthPasswordConfirm('');
      setShowPwd(false);
      setShowPwdConfirm(false);
      setAuthExpanded(false);
    }
  };
  const [updateState, setUpdateState] = useState<
    | { phase: 'idle' }
    | { phase: 'checking' }
    | { phase: 'up-to-date' }
    | { phase: 'available'; latestVersion: string; downloadUrl: string; assetName: string }
    | { phase: 'downloading'; latestVersion: string; percent: number; detail: string }
    | { phase: 'error'; message: string }
  >({ phase: 'idle' });

  const renderToggleSwitch = (checked: boolean, onToggle: (e: React.MouseEvent) => void, ariaLabel: string) => (
    <button
      type="button"
      role="switch"
      aria-checked={checked}
      aria-label={ariaLabel}
      onClick={onToggle}
      style={{
        position: 'relative',
        width: 42,
        height: 24,
        borderRadius: 999,
        border: 'none',
        padding: 0,
        cursor: 'pointer',
        background: checked ? 'var(--chip-active-bg)' : 'var(--seg-track)',
        transition: 'background 260ms ease',
        flexShrink: 0
      }}
    >
      <span
        style={{
          position: 'absolute',
          top: 3,
          left: 3,
          width: 18,
          height: 18,
          borderRadius: 999,
          background: checked ? 'var(--chip-active-fg)' : '#FFFFFF',
          boxShadow: '0 2px 6px rgba(10, 14, 22, 0.22)',
          transform: `translate3d(${checked ? 18 : 0}px, 0, 0)`,
          transition: 'transform 380ms cubic-bezier(0.34, 1.48, 0.64, 1)'
        }}
      />
    </button>
  );

  const themeIdx = themeMode === 'SYSTEM' ? 0 : themeMode === 'LIGHT' ? 1 : 2;

  useEffect(() => {
    return window.mkApi.onUpdateProgress((p) => {
      setUpdateState((prev) =>
        prev.phase === 'downloading'
          ? {
              ...prev,
              percent: p.percent,
              detail: p.totalMB ? `${p.receivedMB}/${p.totalMB} MB` : `${p.receivedMB} MB`
            }
          : prev
      );
    });
  }, []);

  const handleCheckUpdate = async () => {
    if (updateState.phase === 'checking' || updateState.phase === 'downloading') return;
    setUpdateState({ phase: 'checking' });
    const res = await window.mkApi.checkUpdate();
    if (res.status === 'available' && res.downloadUrl && res.latestVersion) {
      setUpdateState({
        phase: 'available',
        latestVersion: res.latestVersion,
        downloadUrl: res.downloadUrl,
        assetName: res.assetName || `MKMusic-Desktop-v${res.latestVersion}-Setup.exe`
      });
    } else if (res.status === 'up-to-date') {
      setUpdateState({ phase: 'up-to-date' });
    } else {
      setUpdateState({ phase: 'error', message: res.error || '检查失败' });
    }
  };

  const handleDownloadUpdate = async () => {
    if (updateState.phase !== 'available') return;
    const { latestVersion, downloadUrl, assetName } = updateState;
    setUpdateState({ phase: 'downloading', latestVersion, percent: 0, detail: '连接中...' });
    const res = await window.mkApi.downloadAndInstallUpdate(downloadUrl, assetName);
    if (!res.ok) {
      setUpdateState({ phase: 'error', message: res.error || '下载失败' });
    } else {
      setUpdateState({ phase: 'idle' });
    }
  };

  return (
    <DrawerShell
      title="设置"
      headerRight={
        <div
          style={{
            position: 'relative',
            display: 'inline-flex',
            background: 'var(--seg-track)',
            borderRadius: 999,
            padding: 3
          }}
        >
          {/* Q-bounce sliding dark capsule indicator */}
          <div
            style={{
              position: 'absolute',
              top: 3,
              left: 3,
              width: sec === 'general' ? 56 : 86,
              height: 'calc(100% - 6px)',
              borderRadius: 999,
              background: 'var(--chip-active-bg)',
              boxShadow: '0 2px 8px rgba(14, 18, 28, 0.14)',
              transform: `translate3d(${sec === 'general' ? 0 : 56}px, 0, 0)`,
              transition:
                'transform 400ms cubic-bezier(0.34, 1.42, 0.64, 1), width 360ms cubic-bezier(0.34, 1.32, 0.64, 1)',
              pointerEvents: 'none'
            }}
          />
          <button
            type="button"
            onClick={() => setSec('general')}
            style={{
              position: 'relative',
              zIndex: 1,
              border: 'none',
              background: 'transparent',
              width: 56,
              padding: '4.5px 0',
              fontSize: 12,
              fontWeight: sec === 'general' ? 500 : 400,
              cursor: 'pointer',
              color: sec === 'general' ? 'var(--chip-active-fg)' : 'var(--text-muted)',
              transition: 'color 220ms ease'
            }}
          >
            常规
          </button>
          <button
            type="button"
            onClick={() => setSec('plugins')}
            style={{
              position: 'relative',
              zIndex: 1,
              border: 'none',
              background: 'transparent',
              width: 86,
              padding: '4.5px 0',
              fontSize: 12,
              fontWeight: sec === 'plugins' ? 500 : 400,
              cursor: 'pointer',
              color: sec === 'plugins' ? 'var(--chip-active-fg)' : 'var(--text-muted)',
              transition: 'color 220ms ease'
            }}
          >
            音源 ({plugins.length})
          </button>
        </div>
      }
      onClose={onClose}
      width={408}
    >
      {sec === 'general' ? (
        <div style={{ flex: 1, overflowY: 'auto', display: 'flex', flexDirection: 'column', gap: 12 }}>
          {/* Ultra-clean MK音乐 identity + Manual Check Update button */}
          <div style={{ padding: '2px 4px 2px', display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 10 }}>
            <div style={{ display: 'flex', alignItems: 'baseline', gap: 8 }}>
              <span style={{ fontSize: 17, fontWeight: 600 }}>MK音乐</span>
              <span style={{ fontSize: 12, color: 'var(--text-muted)' }}>v1.0.19</span>
            </div>
            <button
              className="chip"
              onClick={handleCheckUpdate}
              disabled={updateState.phase === 'checking' || updateState.phase === 'downloading'}
              style={{ padding: '4px 12px', fontSize: 12, color: 'var(--text-primary)' }}
            >
              {updateState.phase === 'checking' ? (
                <>
                  <Loader2 size={12} className="spin" />
                  检查中
                </>
              ) : updateState.phase === 'up-to-date' ? (
                '已是最新 ✓'
              ) : (
                '检查更新'
              )}
            </button>
          </div>

          {updateState.phase === 'available' && (
            <div
              className="frosted"
              style={{
                borderRadius: 16,
                padding: '10px 14px',
                display: 'flex',
                alignItems: 'center',
                justifyContent: 'space-between',
                gap: 10
              }}
            >
              <span style={{ fontSize: 13, fontWeight: 500, color: 'var(--live)' }}>
                发现新版本 v{updateState.latestVersion}
              </span>
              <button
                className="chip active"
                onClick={handleDownloadUpdate}
                style={{ padding: '4px 12px', fontSize: 12 }}
              >
                <Download size={13} />
                下载安装
              </button>
            </div>
          )}

          {updateState.phase === 'downloading' && (
            <div className="frosted" style={{ borderRadius: 16, padding: '10px 14px', display: 'flex', flexDirection: 'column', gap: 6 }}>
              <div style={{ display: 'flex', justifyContent: 'space-between', fontSize: 12 }}>
                <span style={{ fontWeight: 500 }}>下载 v{updateState.latestVersion}</span>
                <span style={{ color: 'var(--text-muted)', fontVariantNumeric: 'tabular-nums' }}>
                  {updateState.percent}% · {updateState.detail}
                </span>
              </div>
              <div style={{ height: 4, borderRadius: 999, background: 'var(--accent-track)', overflow: 'hidden' }}>
                <div
                  style={{
                    height: '100%',
                    width: `${updateState.percent}%`,
                    background: 'var(--text-primary)',
                    transition: 'width 160ms linear'
                  }}
                />
              </div>
            </div>
          )}

          {updateState.phase === 'error' && (
            <div style={{ fontSize: 12, color: 'var(--heart)', paddingLeft: 4 }}>{updateState.message}</div>
          )}

          {/* Minimalist Cloud Account & Auto-Sync Card */}
          <div className="frosted" style={{ borderRadius: 16, padding: '12px 14px', display: 'flex', flexDirection: 'column', gap: 10 }}>
            {cloudAccount ? (
              <>
                <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 8 }}>
                  <div style={{ display: 'flex', alignItems: 'center', gap: 9, minWidth: 0 }}>
                    <div
                      style={{
                        width: 30,
                        height: 30,
                        borderRadius: 999,
                        background: 'var(--play-bg)',
                        color: 'var(--play-fg)',
                        display: 'flex',
                        alignItems: 'center',
                        justifyContent: 'center',
                        flexShrink: 0
                      }}
                    >
                      <User size={15} />
                    </div>
                    <div style={{ minWidth: 0 }}>
                      <div className="line-clamp-1" style={{ fontSize: 13.5, fontWeight: 600 }}>
                        {cloudAccount.displayName}
                      </div>
                      <div style={{ fontSize: 11, color: 'var(--live)', marginTop: 1 }}>
                        {cloudSyncing
                          ? '云端同步中...'
                          : cloudAccount.lastSyncedAtMs > 0
                            ? '已云端自动同步'
                            : '已登录'}
                      </div>
                    </div>
                  </div>
                  <div style={{ display: 'flex', alignItems: 'center', gap: 4, flexShrink: 0 }}>
                    <button
                      className="icon-btn btn-spin"
                      title="立即同步"
                      disabled={cloudSyncing}
                      onClick={onCloudSyncNow}
                      style={{ width: 30, height: 30, color: 'var(--text-primary)' }}
                    >
                      <RefreshCw size={15} className={cloudSyncing ? 'spin' : ''} />
                    </button>
                    <button
                      className="icon-btn btn-next"
                      title="退出登录"
                      onClick={onCloudSignOut}
                      style={{ width: 30, height: 30, color: 'var(--text-muted)' }}
                    >
                      <LogOut size={15} />
                    </button>
                  </div>
                </div>
              </>
            ) : (
              <>
                <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 8 }}>
                  <div style={{ display: 'flex', alignItems: 'center', gap: 8 }}>
                    <Cloud size={16} color="var(--text-primary)" />
                    <span style={{ fontSize: 13.5, fontWeight: 500 }}>云账号同步</span>
                  </div>
                  <button
                    className={`chip ${authExpanded ? '' : 'active'}`}
                    onClick={() => {
                      setAuthErr(null);
                      setAuthExpanded((v) => !v);
                    }}
                    style={{ padding: '4px 12px', fontSize: 12 }}
                  >
                    {authExpanded ? '收起' : '登录 / 注册'}
                  </button>
                </div>

                {authExpanded && (
                  <form onSubmit={submitCloudAuth} style={{ display: 'flex', flexDirection: 'column', gap: 8, marginTop: 2 }}>
                    <div style={{ display: 'flex', gap: 6 }}>
                      <button
                        type="button"
                        className={`sub-chip ${authMode === 'login' ? 'active' : ''}`}
                        onClick={() => { setAuthMode('login'); setAuthErr(null); }}
                      >
                        登录
                      </button>
                      <button
                        type="button"
                        className={`sub-chip ${authMode === 'register' ? 'active' : ''}`}
                        onClick={() => { setAuthMode('register'); setAuthErr(null); }}
                      >
                        注册新账号
                      </button>
                    </div>
                    <input
                      value={authAccount}
                      onChange={(e) => setAuthAccount(e.target.value)}
                      placeholder="用户名（字母/数字）或邮箱"
                      className="frosted"
                      style={{
                        height: 36,
                        borderRadius: 12,
                        border: 'none',
                        outline: 'none',
                        padding: '0 12px',
                        color: 'var(--text-primary)',
                        fontSize: 13
                      }}
                    />
                    <div style={{ position: 'relative', display: 'flex', alignItems: 'center' }}>
                      <input
                        type={showPwd ? 'text' : 'password'}
                        value={authPassword}
                        onChange={(e) => setAuthPassword(e.target.value)}
                        placeholder="密码（至少 6 位）"
                        className="frosted"
                        style={{
                          width: '100%',
                          height: 36,
                          borderRadius: 12,
                          border: 'none',
                          outline: 'none',
                          padding: '0 38px 0 12px',
                          color: 'var(--text-primary)',
                          fontSize: 13
                        }}
                      />
                      <button
                        type="button"
                        className="icon-btn"
                        title={showPwd ? '隐藏密码' : '查看密码'}
                        onClick={() => setShowPwd((v) => !v)}
                        style={{
                          position: 'absolute',
                          right: 4,
                          width: 28,
                          height: 28,
                          color: 'var(--text-muted)'
                        }}
                      >
                        {showPwd ? <EyeOff size={15} /> : <Eye size={15} />}
                      </button>
                    </div>
                    {authMode === 'register' && (
                      <div style={{ position: 'relative', display: 'flex', alignItems: 'center' }}>
                        <input
                          type={showPwdConfirm ? 'text' : 'password'}
                          value={authPasswordConfirm}
                          onChange={(e) => setAuthPasswordConfirm(e.target.value)}
                          placeholder="再次输入密码确认"
                          className="frosted"
                          style={{
                            width: '100%',
                            height: 36,
                            borderRadius: 12,
                            border: 'none',
                            outline: 'none',
                            padding: '0 38px 0 12px',
                            color: 'var(--text-primary)',
                            fontSize: 13
                          }}
                        />
                        <button
                          type="button"
                          className="icon-btn"
                          title={showPwdConfirm ? '隐藏密码' : '查看密码'}
                          onClick={() => setShowPwdConfirm((v) => !v)}
                          style={{
                            position: 'absolute',
                            right: 4,
                            width: 28,
                            height: 28,
                            color: 'var(--text-muted)'
                          }}
                        >
                          {showPwdConfirm ? <EyeOff size={15} /> : <Eye size={15} />}
                        </button>
                      </div>
                    )}
                    {authErr && <div style={{ fontSize: 12, color: 'var(--heart)' }}>{authErr}</div>}
                    <button
                      type="submit"
                      className="chip active"
                      disabled={authBusy}
                      style={{ justifyContent: 'center', padding: '8px 0', fontSize: 13 }}
                    >
                      {authBusy ? <Loader2 size={14} className="spin" /> : authMode === 'login' ? '登录并同步' : '注册并登录'}
                    </button>
                  </form>
                )}
              </>
            )}
          </div>

          {/* 1-Row Theme Selector with Silky Q-Bounce Sliding Black Pill */}
          <div
            className="frosted"
            style={{
              borderRadius: 16,
              padding: '10px 14px',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'space-between'
            }}
          >
            <span style={{ fontSize: 13.5, fontWeight: 500 }}>主题</span>
            <div
              style={{
                position: 'relative',
                display: 'inline-flex',
                background: 'var(--seg-track)',
                borderRadius: 999,
                padding: 3
              }}
            >
              <div
                style={{
                  position: 'absolute',
                  top: 3,
                  left: 3,
                  width: 52,
                  height: 'calc(100% - 6px)',
                  borderRadius: 999,
                  background: 'var(--chip-active-bg)',
                  boxShadow: '0 2px 8px rgba(14, 18, 28, 0.14)',
                  transform: `translate3d(${themeIdx * 52}px, 0, 0)`,
                  transition: 'transform 400ms cubic-bezier(0.34, 1.44, 0.64, 1)',
                  pointerEvents: 'none'
                }}
              />
              {(
                [
                  ['SYSTEM', '系统'],
                  ['LIGHT', '浅色'],
                  ['DARK', '深色']
                ] as const
              ).map(([m, label]) => {
                const active = themeMode === m;
                return (
                  <button
                    key={m}
                    type="button"
                    onClick={() => onSetTheme(m)}
                    style={{
                      position: 'relative',
                      zIndex: 1,
                      border: 'none',
                      background: 'transparent',
                      width: 52,
                      padding: '4.5px 0',
                      fontSize: 12,
                      fontWeight: active ? 500 : 400,
                      cursor: 'pointer',
                      color: active ? 'var(--chip-active-fg)' : 'var(--text-muted)',
                      transition: 'color 220ms ease'
                    }}
                  >
                    {label}
                  </button>
                );
              })}
            </div>
          </div>

          {/* Minimalist Close-to-Tray Row with Q-Bounce Sliding Switch */}
          <div
            className="frosted"
            style={{
              borderRadius: 16,
              padding: '11px 14px',
              display: 'flex',
              alignItems: 'center',
              justifyContent: 'space-between',
              gap: 10
            }}
          >
            <span style={{ fontSize: 13.5, fontWeight: 500 }}>关闭时最小化到托盘</span>
            {renderToggleSwitch(closeToTray, () => onSetCloseToTray(!closeToTray), '关闭时最小化到托盘')}
          </div>

          {/* Minimalist Backup & Sync */}
          <div className="frosted" style={{ borderRadius: 16, padding: '12px 14px', display: 'flex', flexDirection: 'column', gap: 10 }}>
            <div style={{ display: 'flex', alignItems: 'center', justifyContent: 'space-between', gap: 8 }}>
              <span style={{ fontSize: 13.5, fontWeight: 500 }}>数据备份</span>
              <span className="line-clamp-1" style={{ fontSize: 11.5, color: autoBackupPath && !autoBackupPath.startsWith('content://') ? 'var(--live)' : 'var(--text-soft)' }}>
                {autoBackupPath && !autoBackupPath.startsWith('content://') ? '自动同步中' : '与手机端通用'}
              </span>
            </div>
            <div style={{ display: 'flex', gap: 8 }}>
              <button className="chip active" onClick={onExportBackup} style={{ flex: 1, justifyContent: 'center', padding: '8px 0', fontSize: 12.5 }}>
                <Download size={14} />
                导出备份
              </button>
              <button className="chip" onClick={onImportBackup} style={{ flex: 1, justifyContent: 'center', padding: '8px 0', fontSize: 12.5, color: 'var(--text-primary)' }}>
                <Upload size={14} />
                导入备份
              </button>
            </div>
          </div>

          {/* Crisp Shortcuts */}
          <div className="frosted" style={{ borderRadius: 16, padding: '11px 14px', display: 'flex', flexDirection: 'column', gap: 6 }}>
            <span style={{ fontSize: 13.5, fontWeight: 500 }}>快捷键</span>
            <div style={{ fontSize: 12, color: 'var(--text-muted)', display: 'flex', justifyContent: 'space-between' }}>
              <span>Space 播放</span>
              <span>Ctrl+K 搜索</span>
              <span>Esc 关闭</span>
            </div>
          </div>
        </div>
      ) : (
        <div style={{ flex: 1, display: 'flex', flexDirection: 'column', gap: 11, minHeight: 0 }}>
          {/* Mobile-Inspired Unified Smart Batch Import Pill */}
          <form
            onSubmit={(e) => {
              e.preventDefault();
              if (pluginUrl.trim()) {
                onImportPluginUrl(pluginUrl.trim());
                setPluginUrl('');
              }
            }}
            className="frosted"
            style={{
              display: 'flex',
              alignItems: 'center',
              gap: 8,
              borderRadius: 999,
              padding: '5px 5px 5px 15px'
            }}
          >
            <input
              value={pluginUrl}
              onChange={(e) => setPluginUrl(e.target.value)}
              placeholder="粘贴 GitHub 仓库 / JSON / .js 链接..."
              style={{
                flex: 1,
                height: 30,
                border: 'none',
                outline: 'none',
                background: 'transparent',
                color: 'var(--text-primary)',
                fontSize: 12.5
              }}
            />
            <button type="submit" className="chip active" style={{ padding: '6px 14px', fontSize: 12 }}>
              导入
            </button>
          </form>

          {/* Clean Action Bar matching Mobile: `导入文件` + `一键测活` */}
          <div style={{ display: 'flex', gap: 8 }}>
            <button
              className="chip active"
              onClick={onPickPluginFile}
              style={{ flex: 1, justifyContent: 'center', padding: '7.5px 0', fontSize: 12.5 }}
            >
              <Upload size={14} />
              导入文件
            </button>
            <button
              className="chip"
              onClick={onBatchTestPlugins}
              style={{ flex: 1, justifyContent: 'center', padding: '7.5px 0', color: 'var(--text-primary)', fontSize: 12.5 }}
            >
              <Zap size={14} />
              一键测活
            </button>
          </div>

          {pluginImportStatus && (
            <div
              className="frosted"
              style={{
                borderRadius: 14,
                padding: '8px 12px',
                display: 'flex',
                alignItems: 'center',
                gap: 8,
                fontSize: 12,
                color: 'var(--text-primary)'
              }}
            >
              <Loader2 size={14} className="spin" />
              <span>{pluginImportStatus}</span>
            </div>
          )}

          {/* Mobile-Inspired Clean Plugin Cards (`测试` Pill + Q-Bounce Toggle Switch + Delete) */}
          <div className="popover-scroll" style={{ flex: 1, overflowY: 'auto', display: 'flex', flexDirection: 'column', gap: 8, paddingRight: 2 }}>
            {plugins.length === 0 ? (
              <div style={{ margin: 'auto', color: 'var(--text-soft)', fontSize: 12.5, textAlign: 'center', lineHeight: 1.7 }}>
                暂未安装音源插件<br />支持粘贴链接批量导入或点击「导入文件」
              </div>
            ) : (
              plugins.map((p) => {
                const isActive = p.id === activePluginId;
                return (
                  <div
                    key={p.id}
                    onClick={() => onSelectPlugin(p.id)}
                    className="frosted card-interactive"
                    style={{
                      borderRadius: 18,
                      padding: '10px 13px',
                      display: 'flex',
                      alignItems: 'center',
                      justifyContent: 'space-between',
                      gap: 10,
                      background: isActive ? 'var(--glass-elevated)' : undefined
                    }}
                  >
                    <div style={{ display: 'flex', alignItems: 'center', gap: 10, minWidth: 0, flex: 1 }}>
                      <FileCode2 size={18} color={p.enabled ? 'var(--text-primary)' : 'var(--text-soft)'} style={{ flexShrink: 0 }} />
                      <div style={{ minWidth: 0, flex: 1 }}>
                        <div style={{ display: 'flex', alignItems: 'center', gap: 6 }}>
                          <span className="line-clamp-1" style={{ fontSize: 13.5, fontWeight: 600 }}>
                            {p.name}
                          </span>
                          {isActive && (
                            <span style={{ fontSize: 10.5, color: 'var(--live)', fontWeight: 600, flexShrink: 0 }}>使用中</span>
                          )}
                        </div>
                        <div className="line-clamp-1" style={{ fontSize: 11, color: 'var(--text-muted)', marginTop: 2 }}>
                          {p.type === 'LX_SOURCE' ? '洛雪音源' : 'MusicFree'} · v{p.version}
                        </div>
                      </div>
                    </div>

                    <div style={{ display: 'flex', alignItems: 'center', gap: 8, flexShrink: 0 }}>
                      <button
                        className="chip"
                        title="测活此音源"
                        onClick={(e) => {
                          e.stopPropagation();
                          onTestPlugin(p);
                        }}
                        style={{ padding: '4px 10px', fontSize: 11.5, color: 'var(--text-primary)' }}
                      >
                        测试
                      </button>
                      {renderToggleSwitch(
                        p.enabled,
                        (e) => {
                          e.stopPropagation();
                          onTogglePlugin(p.id);
                        },
                        `开关 ${p.name}`
                      )}
                      <button
                        className="icon-btn btn-lift"
                        title="删除音源"
                        onClick={(e) => {
                          e.stopPropagation();
                          onDeletePlugin(p.id);
                        }}
                        style={{ width: 28, height: 28, color: 'var(--text-muted)' }}
                      >
                        <Trash2 size={15} />
                      </button>
                    </div>
                  </div>
                );
              })
            )}
          </div>
        </div>
      )}
    </DrawerShell>
  );
}
