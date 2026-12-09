package com.mk.music.data.local

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.DocumentsContract
import com.mk.music.data.model.LyricLine
import com.mk.music.data.model.Track
import com.mk.music.data.model.TrackSourceType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URLDecoder

object LocalMusicScanner {

    private val audioExtensions = setOf(
        "mp3", "flac", "wav", "m4a", "aac", "ogg", "opus", "ape", "alac", "wma"
    )

    /**
     * Converts a SAF tree URI (e.g. content://.../tree/primary%3AMusic%2FHiRes) into a readable label.
     */
    fun folderDisplayName(treeUriString: String): String {
        return runCatching {
            val uri = Uri.parse(treeUriString)
            val docId = DocumentsContract.getTreeDocumentId(uri)
            val decoded = URLDecoder.decode(docId, "UTF-8")
            val clean = decoded.substringAfter(':', decoded).trim('/')
            if (clean.isBlank()) "根目录" else clean.substringAfterLast('/')
        }.getOrElse {
            treeUriString.substringAfterLast('/').ifBlank { "已选文件夹" }
        }
    }

    /**
     * Scans ONLY the user-selected SAF folder trees (never scans the whole phone!).
     * Works across Android 8–15+ with zero broad storage permissions required, and matches
     * sidecar `.lrc` files inside the same folder.
     */
    suspend fun scanSelectedFolders(
        context: Context,
        folderTreeUris: List<String>,
        useMediaStore: Boolean = false
    ): List<Track> = withContext(Dispatchers.IO) {
        if (folderTreeUris.isEmpty()) return@withContext emptyList()
        val tracks = mutableListOf<Track>()
        val seenIds = mutableSetOf<String>()

        for (treeUriStr in folderTreeUris) {
            val treeUri = runCatching { Uri.parse(treeUriStr) }.getOrNull() ?: continue
            val rootDocId = runCatching { DocumentsContract.getTreeDocumentId(treeUri) }.getOrNull() ?: continue
            val folderLabel = folderDisplayName(treeUriStr)
            walkFolderTree(
                context = context,
                treeUri = treeUri,
                parentDocId = rootDocId,
                folderLabel = folderLabel,
                depth = 0,
                out = tracks,
                seenIds = seenIds
            )
        }
        tracks.sortedBy { it.title.lowercase() }
    }

    private fun walkFolderTree(
        context: Context,
        treeUri: Uri,
        parentDocId: String,
        folderLabel: String,
        depth: Int,
        out: MutableList<Track>,
        seenIds: MutableSet<String>
    ) {
        if (depth > 6) return
        val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, parentDocId)
        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_SIZE
        )

        val audioDocs = mutableListOf<Triple<String, String, String>>() // docId, displayName, mime
        val lrcMap = mutableMapOf<String, String>() // lowercase stem -> lrc doc URI
        val subFolders = mutableListOf<String>()

        runCatching {
            context.contentResolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                val idCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                val nameCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                val mimeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                while (cursor.moveToNext()) {
                    val docId = if (idCol >= 0) cursor.getString(idCol).orEmpty() else continue
                    val name = if (nameCol >= 0) cursor.getString(nameCol).orEmpty() else ""
                    val mime = if (mimeCol >= 0) cursor.getString(mimeCol).orEmpty() else ""
                    if (docId.isBlank() || name.isBlank() || name.startsWith(".")) continue

                    when {
                        mime == DocumentsContract.Document.MIME_TYPE_DIR -> subFolders.add(docId)
                        name.endsWith(".lrc", ignoreCase = true) -> {
                            val stem = name.substringBeforeLast('.').lowercase()
                            val lrcUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId).toString()
                            lrcMap[stem] = lrcUri
                        }
                        isAudioFile(name, mime) -> audioDocs.add(Triple(docId, name, mime))
                    }
                }
            }
        }

        val retriever = MediaMetadataRetriever()
        try {
            for ((docId, displayName, mime) in audioDocs) {
                val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                val id = "saf_${docUri.toString().hashCode().toUInt()}"
                if (!seenIds.add(id)) continue

                val stem = displayName.substringBeforeLast('.')
                val ext = displayName.substringAfterLast('.', "").uppercase()
                var title = stem
                var artist = folderLabel
                var album = ""
                var durationMs = 0L

                runCatching {
                    retriever.setDataSource(context, docUri)
                    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                        ?.trim()?.takeIf { it.isNotBlank() }?.let { title = it }
                    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                        ?.trim()?.takeIf { it.isNotBlank() && it != "<unknown>" }?.let { artist = it }
                    retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                        ?.trim()?.takeIf { it.isNotBlank() && it != "<unknown>" }?.let { album = it }
                    durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                        ?.toLongOrNull() ?: 0L
                }

                // Fallback parse "Artist - Title" from filename when ID3 tags are empty
                if (title == stem && stem.contains(" - ")) {
                    val parts = stem.split(" - ", limit = 2)
                    if (parts.size == 2 && parts[0].isNotBlank() && parts[1].isNotBlank()) {
                        if (artist == folderLabel) artist = parts[0].trim()
                        title = parts[1].trim()
                    }
                }

                // Skip tiny notification clips (< 10s) unless duration couldn't be read
                if (durationMs in 1L..9_999L) continue

                val quality = when (ext) {
                    "FLAC", "WAV", "ALAC", "APE" -> "本地无损 · $ext"
                    "MP3", "M4A", "AAC", "OGG", "OPUS" -> "本地音频 · $ext"
                    else -> "本地音频"
                }

                out.add(
                    Track(
                        id = id,
                        title = title,
                        artist = artist,
                        album = album,
                        durationMs = durationMs,
                        artworkUri = null,
                        streamUri = docUri.toString(),
                        localPath = lrcMap[stem.lowercase()], // direct SAF URI to sidecar .lrc if present
                        sourceType = TrackSourceType.LOCAL,
                        mimeType = mime.ifBlank { null },
                        qualityLabel = quality
                    )
                )
            }
        } finally {
            runCatching { retriever.release() }
        }

        for (subId in subFolders) {
            walkFolderTree(context, treeUri, subId, folderLabel, depth + 1, out, seenIds)
        }
    }

    private fun isAudioFile(name: String, mime: String): Boolean {
        val ext = name.substringAfterLast('.', "").lowercase()
        if (ext in audioExtensions) return true
        return mime.startsWith("audio/", ignoreCase = true)
    }

    /**
     * Loads a sidecar `.lrc` from either a SAF `content://` URI or a direct filesystem path.
     */
    suspend fun loadLocalLrc(context: Context, localLrcRef: String?): List<LyricLine> = withContext(Dispatchers.IO) {
        if (localLrcRef.isNullOrBlank()) return@withContext emptyList()
        val raw = if (localLrcRef.startsWith("content://")) {
            runCatching {
                context.contentResolver.openInputStream(Uri.parse(localLrcRef))
                    ?.bufferedReader(Charsets.UTF_8)
                    ?.use { it.readText() }
            }.getOrNull()
        } else {
            val file = File(localLrcRef)
            val lrcFile = if (file.extension.equals("lrc", ignoreCase = true)) {
                file
            } else {
                File(file.parentFile, "${file.nameWithoutExtension}.lrc")
            }
            if (lrcFile.exists() && lrcFile.canRead()) {
                runCatching { lrcFile.readText(Charsets.UTF_8) }.getOrNull()
            } else null
        } ?: return@withContext emptyList()
        parseLrc(raw)
    }

    fun parseLrc(rawLrc: String): List<LyricLine> {
        val regex = Regex("""\[(\d{1,2}):(\d{2})(?:[.:](\d{1,3}))?](.*)""")
        val lines = mutableListOf<LyricLine>()
        rawLrc.lineSequence().forEach { line ->
            val matches = regex.findAll(line).toList()
            if (matches.isEmpty()) return@forEach
            val text = line.replace(Regex("""\[\d{1,2}:\d{2}(?:[.:]\d{1,3})?]"""), "").trim()
            if (text.isEmpty()) return@forEach
            matches.forEach { m ->
                val min = m.groupValues[1].toLongOrNull() ?: 0L
                val sec = m.groupValues[2].toLongOrNull() ?: 0L
                val fracStr = m.groupValues[3]
                val ms = when (fracStr.length) {
                    1 -> (fracStr.toLongOrNull() ?: 0L) * 100
                    2 -> (fracStr.toLongOrNull() ?: 0L) * 10
                    3 -> fracStr.toLongOrNull() ?: 0L
                    else -> 0L
                }
                val totalMs = min * 60_000L + sec * 1000L + ms
                lines.add(LyricLine(timeMs = totalMs, text = text))
            }
        }
        return lines.sortedBy { it.timeMs }
    }
}
