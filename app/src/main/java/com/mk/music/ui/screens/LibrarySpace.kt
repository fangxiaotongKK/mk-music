package com.mk.music.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.mk.music.data.local.LocalMusicScanner
import com.mk.music.data.model.Track
import com.mk.music.ui.MkUiState
import com.mk.music.ui.components.ArtworkImage
import com.mk.music.ui.components.BorderlessFrostedBox
import com.mk.music.ui.components.FrostedCircleIconButton
import com.mk.music.ui.components.bouncyClickable
import com.mk.music.ui.components.formatDuration
import com.mk.music.ui.theme.LocalMkColors

@Composable
fun LibrarySpace(
    ui: MkUiState,
    currentPlayingId: String?,
    onOpenFavorites: () -> Unit,
    onOpenHistory: () -> Unit,
    onOpenPlaylists: () -> Unit,
    onPickLocalFolder: () -> Unit,
    onRemoveLocalFolder: (String) -> Unit,
    onScanLocal: () -> Unit,
    onReplaceLocalQueue: (List<Track>) -> Unit,
    onAddToQueueAndPlay: (Track) -> Unit,
    onEnqueueWithoutPlaying: (Track) -> Unit,
    onAddToUserPlaylist: (Track) -> Unit
) {
    val colors = LocalMkColors.current
    val selectedFolders = ui.settings.localFolderUris

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 20.dp, end = 20.dp, top = 6.dp, bottom = 128.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Atmospheric Visual Dual Cards: Favorites & Playlists
        item(key = "library_visual_cards") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Red Heart Favorites Visual Card
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(156.dp)
                        .shadow(16.dp, RoundedCornerShape(30.dp), ambientColor = Color.Black.copy(alpha = 0.24f))
                        .clip(RoundedCornerShape(30.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(Color(0xFF3E2833), Color(0xFF7A4159), Color(0xFF1F1824))
                            )
                        )
                        .bouncyClickable(onClick = onOpenFavorites)
                        .padding(18.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Favorite,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                        Column {
                            Text("红心收藏", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                            Text("${ui.favoriteIds.size} 首", color = Color.White.copy(alpha = 0.68f), fontSize = 12.sp)
                        }
                    }
                }

                // Curated Playlists Visual Card
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(156.dp)
                        .shadow(16.dp, RoundedCornerShape(30.dp), ambientColor = Color.Black.copy(alpha = 0.24f))
                        .clip(RoundedCornerShape(30.dp))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(Color(0xFF1E303C), Color(0xFF3B647A), Color(0xFF131D24))
                            )
                        )
                        .bouncyClickable(onClick = onOpenPlaylists)
                        .padding(18.dp)
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(Color.White.copy(alpha = 0.16f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column {
                            Text("我的歌单", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
                            Text("${ui.playlists.size} 个歌单", color = Color.White.copy(alpha = 0.68f), fontSize = 12.sp)
                        }
                    }
                }
            }
        }

        // 1.5 Cloud-Synced Play History Banner Card
        item(key = "library_play_history_card") {
            BorderlessFrostedBox(
                modifier = Modifier
                    .fillMaxWidth()
                    .bouncyClickable(onClick = onOpenHistory),
                shape = RoundedCornerShape(24.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color(0xFF5D76E8).copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = Color(0xFF5D76E8),
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "播放历史",
                            color = colors.textPrimary,
                            fontSize = 15.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "${ui.historyIds.size} 首最近播放 · 随账号自动同步",
                            color = colors.textMuted,
                            fontSize = 12.sp
                        )
                    }
                    Icon(
                        imageVector = Icons.Rounded.ChevronRight,
                        contentDescription = null,
                        tint = colors.textSoft,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // 2. Local Music Header + Folder Picker + Optional Play-All & Refresh
        item(key = "local_header") {
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "本地音乐",
                        color = colors.textPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "${ui.localTracks.size}",
                        color = colors.textMuted,
                        fontSize = 13.sp
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (ui.localTracks.isNotEmpty()) {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colors.playButtonBg)
                                .bouncyClickable { onReplaceLocalQueue(ui.localTracks) }
                                .padding(horizontal = 11.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.PlaylistPlay,
                                contentDescription = "一键替换播放",
                                tint = colors.playButtonFg,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "播放全部",
                                color = colors.playButtonFg,
                                fontSize = 11.5.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(colors.chipInactive)
                            .bouncyClickable(onClick = onPickLocalFolder)
                            .padding(horizontal = 11.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CreateNewFolder,
                            contentDescription = "选择文件夹",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = "选择文件夹",
                            color = colors.textPrimary,
                            fontSize = 11.5.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }

                    if (selectedFolders.isNotEmpty()) {
                        FrostedCircleIconButton(
                            onClick = onScanLocal,
                            size = 32.dp
                        ) {
                            if (ui.isScanningLocal) {
                                CircularProgressIndicator(
                                    color = colors.textPrimary,
                                    strokeWidth = 2.dp,
                                    modifier = Modifier.size(14.dp)
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Rounded.Refresh,
                                    contentDescription = "刷新已选文件夹",
                                    tint = colors.textPrimary,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 3. Chosen Folder Chips (removable individually)
        if (selectedFolders.isNotEmpty()) {
            item(key = "selected_folders_row") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(selectedFolders, key = { it }) { folderUri ->
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colors.glassSurface)
                                .padding(start = 12.dp, end = 8.dp, top = 6.dp, bottom = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FolderOpen,
                                contentDescription = null,
                                tint = colors.textMuted,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = LocalMusicScanner.folderDisplayName(folderUri),
                                color = colors.textPrimary,
                                fontSize = 12.sp,
                                fontWeight = FontWeight.Medium,
                                maxLines = 1
                            )
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "移除文件夹",
                                tint = colors.textMuted,
                                modifier = Modifier
                                    .size(15.dp)
                                    .bouncyClickable(pressedScale = 0.8f) { onRemoveLocalFolder(folderUri) }
                            )
                        }
                    }
                }
            }
        }

        // 4. Folder Picker Onboarding OR Local Track List (ONLY from user-chosen folders!)
        if (selectedFolders.isEmpty()) {
            item(key = "local_choose_folder_card") {
                BorderlessFrostedBox(
                    modifier = Modifier
                        .fillMaxWidth()
                        .bouncyClickable(onClick = onPickLocalFolder),
                    shape = RoundedCornerShape(30.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(46.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(colors.playButtonBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.FolderOpen,
                                contentDescription = null,
                                tint = colors.playButtonFg,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "手动选择本地音乐文件夹",
                                color = colors.textPrimary,
                                fontSize = 15.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "只读取你指定的文件夹（支持 FLAC / WAV / MP3 / M4A），绝不自动扫描手机其他音频",
                                color = colors.textMuted,
                                fontSize = 12.sp,
                                lineHeight = 17.sp
                            )
                        }
                    }
                }
            }
        } else if (ui.localTracks.isEmpty() && !ui.isScanningLocal) {
            item(key = "local_empty") {
                BorderlessFrostedBox(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(30.dp)) {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 34.dp, horizontal = 20.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "已选文件夹中暂未发现音频文件，可点击上方「选择文件夹」添加其他目录",
                            color = colors.textMuted,
                            fontSize = 13.sp,
                            lineHeight = 19.sp
                        )
                    }
                }
            }
        } else {
            item(key = "local_track_list") {
                BorderlessFrostedBox(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(30.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ui.localTracks.forEach { track ->
                            val isCurrent = track.id == currentPlayingId
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(20.dp))
                                    .background(if (isCurrent) colors.glassElevated else Color.Transparent)
                                    .bouncyClickable(pressedScale = 0.98f) {
                                        onAddToQueueAndPlay(track)
                                    }
                                    .padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                ArtworkImage(
                                    artworkUri = track.artworkUri,
                                    fallbackSeed = track.title,
                                    modifier = Modifier
                                        .size(46.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = track.title,
                                        color = colors.textPrimary,
                                        fontSize = 14.5.sp,
                                        fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = track.artist,
                                        color = colors.textMuted,
                                        fontSize = 12.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Text(
                                    text = formatDuration(track.durationMs),
                                    color = colors.textSoft,
                                    fontSize = 11.5.sp
                                )
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .bouncyClickable(pressedScale = 0.84f) {
                                            onAddToUserPlaylist(track)
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                                        contentDescription = "收藏到歌单",
                                        tint = colors.textMuted,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .background(colors.chipInactive)
                                        .bouncyClickable(pressedScale = 0.84f) {
                                            onEnqueueWithoutPlaying(track)
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "加入播放列表",
                                        tint = colors.textPrimary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
