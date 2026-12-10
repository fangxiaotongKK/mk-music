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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Podcasts
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.mk.music.data.model.RadioCategory
import com.mk.music.data.model.RadioStation
import com.mk.music.data.radio.BuiltInRadios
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

    // Strictly mutually-exclusive primary category station pool (zero cross-category duplicates!)
    val primaryStations = remember(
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
                val builtInTraffic = baseStations.filter { it.category == RadioCategory.DOMESTIC_FM }
                (builtInTraffic + ui.domesticDirectoryRadios).distinctBy { it.id }
            }
            else -> {
                baseStations.filter { it.category == ui.selectedRadioCategory }
            }
        }
    }

    // Secondary sub-categories (auto-reset to "全部" whenever primary category switches)
    var selectedSub by rememberSaveable(ui.selectedRadioCategory.name) { mutableStateOf("全部") }

    val availableSubs = remember(ui.selectedRadioCategory, primaryStations) {
        val canonical = BuiltInRadios.subCategoriesFor(ui.selectedRadioCategory)
        val present = primaryStations
            .map { BuiltInRadios.resolveSubCategory(it, ui.selectedRadioCategory) }
            .toSet()
        val ordered = canonical.filter { it in present }
        if (ordered.size >= 2) listOf("全部") + ordered else emptyList()
    }

    val effectiveSub = if (selectedSub in availableSubs) selectedSub else "全部"

    val displayed = remember(primaryStations, effectiveSub, ui.selectedRadioCategory) {
        if (effectiveSub == "全部") {
            primaryStations
        } else {
            primaryStations.filter {
                BuiltInRadios.resolveSubCategory(it, ui.selectedRadioCategory) == effectiveSub
            }
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 4.dp, bottom = 128.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Tier 1: Primary Categories (`交通综合 / 收藏 / 音乐电台 / 新闻财经 / 人文故事 / 相声闲聊 / 助眠轻音 / AI科技 / 国际精选`)
        item(key = "radio_primary_categories") {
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
                            .padding(horizontal = 14.dp, vertical = 7.dp)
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
                                contentDescription = "刷新最新电台与期数",
                                tint = colors.textPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
                item(key = "search_podcasts_online") {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(colors.chipInactive)
                            .bouncyClickable(onClick = onOpenCustomRadioImport),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = "搜全网播客订阅",
                            tint = colors.textPrimary,
                            modifier = Modifier.size(16.dp)
                        )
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

        // Tier 2: Secondary Sub-Categories (lightweight, clearly subordinated to Tier 1)
        if (availableSubs.isNotEmpty()) {
            item(key = "radio_sub_categories") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(availableSubs, key = { "${ui.selectedRadioCategory.name}_$it" }) { sub ->
                        val active = sub == effectiveSub
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (active) colors.textPrimary.copy(alpha = 0.12f)
                                    else Color.Transparent
                                )
                                .bouncyClickable { selectedSub = sub }
                                .padding(horizontal = 10.dp, vertical = 4.5.dp)
                        ) {
                            Text(
                                text = sub,
                                color = if (active) colors.textPrimary else colors.textSoft,
                                fontSize = 12.sp,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal
                            )
                        }
                    }
                }
            }
        }

        // Compact section summary bar
        item(key = "radio_count_bar") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 22.dp, end = 22.dp, top = 2.dp, bottom = 2.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                val pathLabel = if (effectiveSub == "全部") {
                    "${ui.selectedRadioCategory.label} · ${displayed.size} 个频道"
                } else {
                    "${ui.selectedRadioCategory.label} / $effectiveSub · ${displayed.size} 个频道"
                }
                Text(
                    text = pathLabel,
                    color = colors.textSoft,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium
                )
                if (ui.isLoadingDomesticFm) {
                    Text(
                        text = "同步最新期数与在线台...",
                        color = colors.textSoft,
                        fontSize = 11.sp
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
                    shape = RoundedCornerShape(24.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 40.dp, horizontal = 24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "暂未收藏电台\n点击频道右侧爱心即可加入专属电台收藏",
                            color = colors.textMuted,
                            fontSize = 13.sp,
                            lineHeight = 20.sp
                        )
                    }
                }
            }
        }

        // Compact high-density frosted list rows (~7-8 stations visible per screen!)
        itemsIndexed(displayed, key = { idx, s -> "rad_${s.id}_$idx" }) { _, station ->
            RadioCompactRow(
                station = station,
                isPlayingThis = currentPlayingId == station.id,
                isFavorited = station.id in ui.favoriteRadioIds,
                onClick = { onPlayStation(station) },
                onToggleFavorite = { onToggleFavoriteRadio(station.id) },
                modifier = Modifier.padding(horizontal = 18.dp)
            )
        }
    }
}

@Composable
private fun LiveStatusDot(isPlayingThis: Boolean, accentColor: Color) {
    val alpha = if (isPlayingThis) {
        val pulseTransition = rememberInfiniteTransition(label = "live_pulse")
        val a by pulseTransition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1f,
            animationSpec = infiniteRepeatable(
                animation = tween(950),
                repeatMode = RepeatMode.Reverse
            ),
            label = "live_alpha"
        )
        a
    } else {
        0.92f
    }
    Box(
        modifier = Modifier
            .size(6.5.dp)
            .clip(CircleShape)
            .background(accentColor.copy(alpha = alpha))
    )
}

@Composable
private fun RadioCompactRow(
    station: RadioStation,
    isPlayingThis: Boolean,
    isFavorited: Boolean,
    onClick: () -> Unit,
    onToggleFavorite: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalMkColors.current
    val tagText = remember(station.isRssPodcast, station.regionLabel) {
        when {
            station.isRssPodcast -> "播客"
            station.regionLabel.isNotBlank() && station.regionLabel != "国内" -> station.regionLabel
            else -> "直播"
        }
    }
    val subLine = remember(station.latestEpisodeTitle, station.subtitle, isPlayingThis) {
        val base = station.latestEpisodeTitle?.let { "最新：$it" } ?: station.subtitle
        if (isPlayingThis) "正在收听 · $base" else base
    }

    BorderlessFrostedBox(
        modifier = modifier
            .fillMaxWidth()
            .bouncyClickable(pressedScale = 0.975f, onClick = onClick),
        shape = RoundedCornerShape(20.dp),
        containerColor = if (isPlayingThis) {
            colors.glassElevated
        } else {
            colors.glassSurface
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left: Compact 50dp square Morandi acoustic cover (or official podcast art)
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                RadioCardArtBackdrop(
                    seed = station.id + station.name,
                    modifier = Modifier.fillMaxSize()
                )
                Icon(
                    imageVector = if (station.isRssPodcast) Icons.Rounded.Podcasts else Icons.Rounded.Radio,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.84f),
                    modifier = Modifier.size(21.dp)
                )
                if (!station.coverUrl.isNullOrBlank()) {
                    AsyncImage(
                        model = station.coverUrl,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }
                // Subtle corner live dot for real-time radio streams
                if (!station.isRssPodcast) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(4.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.48f))
                            .padding(2.5.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        LiveStatusDot(isPlayingThis = isPlayingThis, accentColor = colors.liveAccent)
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            // Middle: Full readable station name + subtle region/type chip + crisp single-line subtitle
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.Center
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = station.name,
                        color = colors.textPrimary,
                        fontSize = 14.5.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(6.dp))
                            .background(colors.chipInactive)
                            .padding(horizontal = 5.5.dp, vertical = 1.5.dp)
                    ) {
                        Text(
                            text = tagText,
                            color = colors.textSoft,
                            fontSize = 9.5.sp,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1
                        )
                    }
                }
                Spacer(modifier = Modifier.height(3.dp))
                Text(
                    text = subLine,
                    color = if (isPlayingThis) colors.liveAccent else colors.textMuted,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(modifier = Modifier.width(6.dp))

            // Right: Compact favorite heart + play/episodes action button
            Row(
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .bouncyClickable(pressedScale = 0.84f, onClick = onToggleFavorite),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isFavorited) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        contentDescription = "收藏电台",
                        tint = if (isFavorited) colors.heartAccent else colors.textSoft,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(if (isPlayingThis) colors.playButtonBg else colors.chipInactive),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = when {
                            isPlayingThis -> Icons.Rounded.GraphicEq
                            station.isRssPodcast -> Icons.Rounded.ChevronRight
                            else -> Icons.Rounded.PlayArrow
                        },
                        contentDescription = null,
                        tint = if (isPlayingThis) colors.playButtonFg else colors.textPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}
