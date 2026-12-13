package com.mk.music.ui.screens

import androidx.compose.foundation.Image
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
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.PlayArrow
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.util.lerp
import com.mk.music.R
import com.mk.music.data.model.OnlineChart
import com.mk.music.data.model.OnlinePlaylist
import com.mk.music.ui.MkUiState
import com.mk.music.ui.components.ArtworkImage
import com.mk.music.ui.components.BorderlessFrostedBox
import com.mk.music.ui.components.ElasticWormPagerIndicator
import com.mk.music.ui.components.bouncyClickable
import com.mk.music.ui.theme.LocalMkColors
import kotlin.math.absoluteValue

/**
 * Pure Online Music Space — ZERO Radio stations mixed in!
 * Tapping the active source pill opens the Source Picker popup sheet.
 */
@Composable
fun OnlineSpace(
    ui: MkUiState,
    onOpenSourcePicker: () -> Unit,
    onSelectZone: (Int) -> Unit,
    onOpenOnlinePlaylist: (OnlinePlaylist) -> Unit,
    onOpenPluginManager: () -> Unit,
    onOpenChart: (OnlineChart) -> Unit
) {
    val colors = LocalMkColors.current
    val enabledPlugins = androidx.compose.runtime.remember(ui.plugins) { ui.plugins.filter { it.enabled } }
    val activePlugin = androidx.compose.runtime.remember(enabledPlugins, ui.activeOnlinePluginId) {
        enabledPlugins.firstOrNull { it.id == ui.activeOnlinePluginId } ?: enabledPlugins.firstOrNull()
    }

    val heroPlaylists = androidx.compose.runtime.remember(ui.onlinePlaylists) { ui.onlinePlaylists.take(5) }
    val secondaryPlaylists = androidx.compose.runtime.remember(ui.onlinePlaylists) {
        if (ui.onlinePlaylists.size > 5) ui.onlinePlaylists.drop(5) else ui.onlinePlaylists
    }
    val pagerState = rememberPagerState(pageCount = { heroPlaylists.size.coerceAtLeast(1) })

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 4.dp, bottom = 128.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        // 1. Source Selector Pill + Dynamic Online Music Category Tags (ONLY shown when a source is mounted — ZERO duplicate import button!)
        if (activePlugin != null) {
            item(key = "dynamic_zones") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    item(key = "active_source_chip") {
                        Row(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(colors.glassElevated)
                                .bouncyClickable(onClick = onOpenSourcePicker)
                                .padding(start = 13.dp, end = 9.dp, top = 7.dp, bottom = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            val shortSourceName = activePlugin.name.trim().take(4)
                            Text(
                                text = shortSourceName,
                                color = colors.textPrimary,
                                fontSize = 12.5.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1
                            )
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "选择音源",
                                tint = colors.textMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }

                    itemsIndexed(ui.onlineZones, key = { idx, tag -> "${tag.pluginId}_${tag.id}_$idx" }) { idx, zone ->
                        val active = idx == ui.activeZoneIndex
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (active) colors.chipActiveBg else colors.chipInactive)
                                .bouncyClickable { onSelectZone(idx) }
                                .padding(horizontal = 15.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = zone.name,
                                color = if (active) colors.chipActiveFg else colors.textMuted,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }
        }

        // 2. Massive Editorial Hero Music Gallery (PURE Online Music Playlists — NEVER Radio!)
        if (heroPlaylists.isNotEmpty()) {
            item(key = "hero_gallery") {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    HorizontalPager(
                        state = pagerState,
                        contentPadding = PaddingValues(horizontal = 24.dp),
                        pageSpacing = 14.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) { page ->
                        val pl = heroPlaylists[page]
                        val pageOffset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction).absoluteValue
                        val cardScale = lerp(0.92f, 1f, 1f - pageOffset.coerceIn(0f, 1f))
                        val cardAlpha = lerp(0.72f, 1f, 1f - pageOffset.coerceIn(0f, 1f))

                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(332.dp)
                                .graphicsLayer {
                                    scaleX = cardScale
                                    scaleY = cardScale
                                    alpha = cardAlpha
                                }
                                .shadow(
                                    elevation = 24.dp,
                                    shape = RoundedCornerShape(34.dp),
                                    ambientColor = Color.Black.copy(alpha = 0.32f),
                                    spotColor = Color.Black.copy(alpha = 0.32f)
                                )
                                .clip(RoundedCornerShape(34.dp))
                                .bouncyClickable(pressedScale = 0.965f) { onOpenOnlinePlaylist(pl) }
                        ) {
                            ArtworkImage(
                                artworkUri = pl.coverUrl,
                                fallbackSeed = pl.title,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .align(Alignment.BottomStart)
                                    .background(
                                        Brush.verticalGradient(
                                            colors = listOf(
                                                Color.Transparent,
                                                Color(0x45080A0E),
                                                Color(0xCC080A0E)
                                            )
                                        )
                                    )
                                    .padding(horizontal = 22.dp, vertical = 22.dp)
                            ) {
                                Column {
                                    Text(
                                        text = pl.title,
                                        color = Color.White,
                                        fontSize = 21.sp,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                        lineHeight = 27.sp
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = pl.subtitle,
                                        color = Color.White.copy(alpha = 0.76f),
                                        fontSize = 12.5.sp,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                        }
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    ElasticWormPagerIndicator(
                        pagerState = pagerState,
                        pageCount = heroPlaylists.size
                    )
                }
            }
        } else if (ui.isLoadingOnline) {
            // Clean frosted loading card (never mixes Radio into Online!)
            item(key = "hero_loading_skeleton") {
                BorderlessFrostedBox(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp)
                        .height(320.dp),
                    shape = RoundedCornerShape(34.dp)
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(
                            color = colors.textPrimary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }
            }
        }

        // 3. Live Poster-Style Hot Charts Carousel
        if (ui.onlineCharts.isNotEmpty()) {
            item(key = "charts_section") {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "热门榜单",
                        color = colors.textPrimary,
                        fontSize = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 24.dp)
                    )
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        itemsIndexed(ui.onlineCharts, key = { _, c -> c.id }) { idx, chart ->
                            PosterChartCard(chart = chart, index = idx, onClick = { onOpenChart(chart) })
                        }
                    }
                }
            }
        }

        // 4. Curated Zone Playlists Visual Cards Grid
        if (secondaryPlaylists.isNotEmpty()) {
            item(key = "zone_playlists_header") {
                val activeZoneName = ui.onlineZones.getOrNull(ui.activeZoneIndex)?.name ?: "精选"
                Text(
                    text = "$activeZoneName · 歌单画廊",
                    color = colors.textPrimary,
                    fontSize = 17.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(horizontal = 24.dp)
                )
            }
            val chunked = secondaryPlaylists.take(6).chunked(2)
            items(chunked.size, key = { "pl_row_$it" }) { rowIdx ->
                val pair = chunked[rowIdx]
                Row(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    pair.forEach { pl ->
                        ZonePlaylistVisualCard(
                            playlist = pl,
                            onClick = { onOpenOnlinePlaylist(pl) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (pair.size == 1) Spacer(modifier = Modifier.weight(1f))
                }
            }
        }

        // 5. Onboarding card ONLY when zero plugins installed
        if (enabledPlugins.isEmpty()) {
            item(key = "plugin_onboarding_card") {
                BorderlessFrostedBox(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .bouncyClickable(onClick = onOpenPluginManager),
                    shape = RoundedCornerShape(30.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(18.dp))
                                .background(colors.playButtonBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Extension,
                                contentDescription = null,
                                tint = colors.playButtonFg,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "挂载你的在线音源",
                                color = colors.textPrimary,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                            Spacer(modifier = Modifier.height(3.dp))
                            Text(
                                text = "导入洛雪（LX）自定义源或 MusicFree .js 后，即刻解锁全网搜索、动态分区与热门榜单",
                                color = colors.textMuted,
                                fontSize = 12.5.sp,
                                lineHeight = 18.sp
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ZonePlaylistVisualCard(
    playlist: OnlinePlaylist,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .height(172.dp)
            .shadow(14.dp, RoundedCornerShape(28.dp), ambientColor = Color.Black.copy(alpha = 0.22f))
            .clip(RoundedCornerShape(28.dp))
            .bouncyClickable(pressedScale = 0.96f, onClick = onClick)
    ) {
        ArtworkImage(
            artworkUri = playlist.coverUrl,
            fallbackSeed = playlist.title,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.BottomStart)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color(0xC9080A0E))
                    )
                )
                .padding(14.dp)
        ) {
            Text(
                text = playlist.title,
                color = Color.White,
                fontSize = 13.5.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                lineHeight = 18.sp
            )
        }
    }
}

private fun resolveChartArtworkRes(title: String, index: Int): Int {
    return when {
        title.contains("热歌") -> R.drawable.chart_hot
        title.contains("飙升") -> R.drawable.chart_soar
        title.contains("新歌") -> R.drawable.chart_new
        title.contains("欧美") -> R.drawable.chart_western
        title.contains("流行") || title.contains("趋势") || title.contains("热搜") -> R.drawable.chart_trend
        else -> when (index % 5) {
            0 -> R.drawable.chart_hot
            1 -> R.drawable.chart_soar
            2 -> R.drawable.chart_new
            3 -> R.drawable.chart_western
            else -> R.drawable.chart_trend
        }
    }
}

@Composable
private fun PosterChartCard(
    chart: OnlineChart,
    index: Int,
    onClick: () -> Unit
) {
    val coverRes = androidx.compose.runtime.remember(chart.title, index) {
        resolveChartArtworkRes(chart.title, index)
    }
    Box(
        modifier = Modifier
            .width(244.dp)
            .height(152.dp)
            .shadow(
                elevation = 16.dp,
                shape = RoundedCornerShape(26.dp),
                ambientColor = Color.Black.copy(alpha = 0.28f),
                spotColor = Color.Black.copy(alpha = 0.28f)
            )
            .clip(RoundedCornerShape(26.dp))
            .background(
                Brush.linearGradient(
                    colors = listOf(Color(chart.gradientStart), Color(chart.gradientEnd))
                )
            )
            .bouncyClickable(onClick = onClick)
    ) {
        Image(
            painter = painterResource(id = coverRes),
            contentDescription = chart.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        // Atmospheric gradient scrim so title & top-3 preview tracks stay effortlessly legible over cover art
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color(0x40080A10),
                            Color(0x78080A10),
                            Color(0xD2080A10)
                        )
                    )
                )
                .padding(horizontal = 18.dp, vertical = 16.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = chart.title,
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.22f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }

                if (chart.previewTracks.isNotEmpty()) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        chart.previewTracks.take(3).forEachIndexed { i, t ->
                            Text(
                                text = "0${i + 1}  ${t.title} · ${t.artist}",
                                color = Color.White.copy(alpha = if (i == 0) 0.96f else 0.78f),
                                fontSize = 12.5.sp,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                } else {
                    Text(
                        text = chart.subtitle.ifBlank { "点击收听精选榜单" },
                        color = Color.White.copy(alpha = 0.78f),
                        fontSize = 12.5.sp,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
        }
    }
}
