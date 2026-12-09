package com.mk.music.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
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
import com.mk.music.data.model.RadioCategory
import com.mk.music.data.model.RadioStation
import com.mk.music.ui.MkUiState
import com.mk.music.ui.components.BorderlessFrostedBox
import com.mk.music.ui.components.RadioCardArtBackdrop
import com.mk.music.ui.components.bouncyClickable
import com.mk.music.ui.theme.LocalMkColors

@Composable
fun RadioSpace(
    ui: MkUiState,
    currentPlayingId: String?,
    onSelectCategory: (RadioCategory) -> Unit,
    onRefreshRadios: () -> Unit,
    onPlayStation: (RadioStation) -> Unit,
    onToggleFavoriteRadio: (String) -> Unit,
    onOpenCustomRadioImport: () -> Unit
) {
    val colors = LocalMkColors.current
    val displayed = androidx.compose.runtime.remember(
        ui.selectedRadioCategory,
        ui.customRadios,
        ui.builtInRadios,
        ui.domesticDirectoryRadios,
        ui.favoriteRadioIds
    ) {
        val baseStations = ui.customRadios + ui.builtInRadios
        when (ui.selectedRadioCategory) {
            RadioCategory.FAVORITES -> {
                (baseStations + ui.domesticDirectoryRadios)
                    .distinctBy { it.id }
                    .filter { it.id in ui.favoriteRadioIds }
            }
            RadioCategory.DOMESTIC_FM -> {
                val domesticLive = baseStations.filter { !it.isRssPodcast && it.regionLabel != "国际" }
                (domesticLive + ui.domesticDirectoryRadios).distinctBy { it.streamUrl }
            }
            else -> {
                baseStations
                    .filter { it.category == ui.selectedRadioCategory }
                    .sortedByDescending { it.latestTimestampMs }
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 4.dp, bottom = 128.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Rich categories (`国内FM / 收藏 / 新闻资讯 / AI科技 / 华语音乐 / 人文故事 / 相声闲聊 / 助眠解压 / 国际精选`)
        item(key = "radio_categories") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                items(RadioCategory.entries) { cat ->
                    val active = cat == ui.selectedRadioCategory
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (active) colors.chipActiveBg else colors.chipInactive)
                            .bouncyClickable { onSelectCategory(cat) }
                            .padding(horizontal = 15.dp, vertical = 7.dp)
                    ) {
                        Text(
                            text = cat.label,
                            color = if (active) colors.chipActiveFg else colors.textMuted,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.Medium
                        )
                    }
                }
                item(key = "refresh_radios") {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(colors.chipInactive)
                            .bouncyClickable(onClick = onRefreshRadios),
                        contentAlignment = Alignment.Center
                    ) {
                        if (ui.isLoadingDomesticFm) {
                            CircularProgressIndicator(
                                color = colors.textPrimary,
                                strokeWidth = 1.8.dp,
                                modifier = Modifier.size(14.dp)
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "刷新最新电台与时间",
                                tint = colors.textPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
                item(key = "add_custom_radio") {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(colors.chipInactive)
                            .bouncyClickable(onClick = onOpenCustomRadioImport),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "添加电台或RSS",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }

        item(key = "radio_count_bar") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${ui.selectedRadioCategory.label} · ${displayed.size} 个频道",
                    color = colors.textMuted,
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Medium
                )
                if (ui.isLoadingDomesticFm) {
                    Text(
                        text = "同步最新期数与国内台...",
                        color = colors.textSoft,
                        fontSize = 11.5.sp
                    )
                }
            }
        }

        if (ui.selectedRadioCategory == RadioCategory.FAVORITES && displayed.isEmpty()) {
            item(key = "radio_fav_empty") {
                BorderlessFrostedBox(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    shape = RoundedCornerShape(30.dp)
                ) {
                    Box(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 44.dp, horizontal = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "暂未收藏电台\n点击电台卡片上的爱心即可加入电台专属收藏",
                            color = colors.textMuted,
                            fontSize = 13.sp,
                            lineHeight = 20.sp
                        )
                    }
                }
            }
        }

        itemsIndexed(displayed, key = { idx, s -> "rad_${s.id}_$idx" }) { _, station ->
            RadioPosterCard(
                station = station,
                isPlayingThis = currentPlayingId == station.id,
                isFavorited = station.id in ui.favoriteRadioIds,
                onClick = { onPlayStation(station) },
                onToggleFavorite = { onToggleFavoriteRadio(station.id) },
                modifier = Modifier.padding(horizontal = 20.dp)
            )
        }
    }
}

@Composable
private fun LiveStatusDot(isPlayingThis: Boolean, accentColor: Color) {
    val alpha = if (isPlayingThis) {
        val pulseTransition = rememberInfiniteTransition(label = "live_pulse")
        val a by pulseTransition.animateFloat(
            initialValue = 0.42f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(1100),
                repeatMode = RepeatMode.Reverse
            ),
            label = "live_alpha"
        )
        a
    } else {
        0.88f
    }
    Box(
        modifier = Modifier
            .size(6.dp)
            .clip(CircleShape)
            .background(accentColor.copy(alpha = alpha))
    )
}

@Composable
private fun RadioPosterCard(
    station: RadioStation,
    isPlayingThis: Boolean,
    isFavorited: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalMkColors.current

    Box(
        modifier = modifier
            .fillMaxWidth()
            .height(156.dp)
            .shadow(
                elevation = 16.dp,
                shape = RoundedCornerShape(30.dp),
                ambientColor = Color.Black.copy(alpha = 0.22f),
                spotColor = Color.Black.copy(alpha = 0.22f)
            )
            .clip(RoundedCornerShape(30.dp))
            .bouncyClickable(pressedScale = 0.965f, onClick = onClick)
    ) {
        // Cohesive Morandi acoustic patterned backdrop (replaces garish flat gradient blocks!)
        RadioCardArtBackdrop(
            seed = station.id + station.name,
            modifier = Modifier.fillMaxSize()
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 18.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.16f))
                        .padding(horizontal = 10.dp, vertical = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (!station.isRssPodcast) {
                        LiveStatusDot(isPlayingThis = isPlayingThis, accentColor = colors.liveAccent)
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Podcasts,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                    Text(
                        text = if (station.isRssPodcast) {
                            "${station.category.label} · 最新一期"
                        } else if (station.regionLabel.isNotBlank() && station.regionLabel != "国内") {
                            "${station.regionLabel} · 直播中"
                        } else {
                            "${station.category.label} · 直播中"
                        },
                        color = Color.White.copy(alpha = 0.94f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium
                    )
                }

                if (!station.latestDateText.isNullOrBlank()) {
                    Text(
                        text = station.latestDateText,
                        color = Color.White.copy(alpha = 0.84f),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        maxLines = 1
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Bottom
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                    Text(
                        text = station.name,
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = station.latestEpisodeTitle?.let { "最新：$it" } ?: station.subtitle,
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 12.5.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 17.sp
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Dedicated Radio Favorite Heart (separate from Music Library Favorites!)
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.16f))
                            .bouncyClickable(pressedScale = 0.84f, onClick = onToggleFavorite),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (isFavorited) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "收藏电台",
                            tint = if (isFavorited) colors.heartAccent else Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(CircleShape)
                            .background(if (isPlayingThis) Color.White else Color.White.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (station.isRssPodcast) Icons.Rounded.Radio else Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = if (isPlayingThis) Color(0xFF14161A) else Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }
    }
}
