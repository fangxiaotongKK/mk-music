import fs from 'fs';
import path from 'path';
import crypto from 'crypto';
import type { LyricLine, Track } from '../../shared/types';
import { parseLrc } from './catalogClient';

const AUDIO_EXTS = new Set(['.mp3', '.flac', '.m4a', '.wav', '.ogg', '.aac', '.opus', '.wma']);

function walkAudioFiles(dir: string, acc: string[], depth = 0): void {
  if (depth > 6 || !fs.existsSync(dir)) return;
  let entries: fs.Dirent[];
  try {
    entries = fs.readdirSync(dir, { withFileTypes: true });
  } catch {
    return;
  }
  for (const e of entries) {
    const full = path.join(dir, e.name);
    if (e.isDirectory()) {
      walkAudioFiles(full, acc, depth + 1);
    } else if (e.isFile()) {
      const ext = path.extname(e.name).toLowerCase();
      if (AUDIO_EXTS.has(ext)) acc.push(full);
    }
  }
}

export async function scanLocalFolders(folders: string[]): Promise<Track[]> {
  const files: string[] = [];
  for (const f of folders) {
    if (f && !f.startsWith('content://')) {
      walkAudioFiles(f, files);
    }
  }

  let parseFileFn: ((p: string) => Promise<any>) | null = null;
  try {
    const mm: any = await import('music-metadata');
    if (typeof mm.parseFile === 'function') {
      parseFileFn = mm.parseFile;
    } else if (typeof mm.parseBuffer === 'function') {
      parseFileFn = async (p: string) => mm.parseBuffer(fs.readFileSync(p));
    }
  } catch {
    parseFileFn = null;
  }

  const tracks: Track[] = [];
  for (const filePath of files) {
    const base = path.basename(filePath, path.extname(filePath));
    const id = `local_${crypto.createHash('md5').update(filePath).digest('hex').slice(0, 12)}`;
    let title = base;
    let artist = '本地歌手';
    let album = path.basename(path.dirname(filePath));
    let durationMs = 0;
    let artworkUri: string | null = null;

    if (base.includes(' - ')) {
      const [a, t] = base.split(' - ', 2);
      if (a.trim() && t.trim()) {
        artist = a.trim();
        title = t.trim();
      }
    }

    if (parseFileFn) {
      try {
        const meta = await parseFileFn(filePath);
        if (meta?.common?.title) title = String(meta.common.title).trim();
        if (meta?.common?.artist) artist = String(meta.common.artist).trim();
        if (meta?.common?.album) album = String(meta.common.album).trim();
        if (meta?.format?.duration) durationMs = Math.round(meta.format.duration * 1000);
        const pic = meta?.common?.picture?.[0];
        if (pic?.data && pic.data.length < 2 * 1024 * 1024) {
          const b64 = Buffer.from(pic.data).toString('base64');
          artworkUri = `data:${pic.format || 'image/jpeg'};base64,${b64}`;
        }
      } catch {
        // Fallback to filename metadata
      }
    }

    tracks.push({
      id,
      title,
      artist,
      album,
      durationMs,
      artworkUri,
      streamUri: null,
      localPath: filePath,
      sourceType: 'LOCAL',
      pluginId: null,
      pluginSourceKey: null,
      rawExtraJson: null,
      mimeType: null,
      qualityLabel: path.extname(filePath).slice(1).toUpperCase(),
      isLiveStream: false
    });
  }
  return tracks;
}

export function loadLocalSidecarLyrics(localPath: string | null): LyricLine[] {
  if (!localPath) return [];
  const lrcPath = localPath.replace(/\.[^.]+$/, '.lrc');
  if (!fs.existsSync(lrcPath)) return [];
  try {
    const raw = fs.readFileSync(lrcPath, 'utf8');
    return parseLrc(raw);
  } catch {
    return [];
  }
}
