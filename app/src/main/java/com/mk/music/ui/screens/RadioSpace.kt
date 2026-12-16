package com.mk.music.ui.screens

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Close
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
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.mk.music.data.model.RadioCategory
import com.mk.music.data.model.RadioStation
import com.mk.music.data.radio.BuiltInRadios
import com.mk.music.ui.MkUiState
import com.mk.music.ui.components.ArtworkImage
import com.mk.music.ui.components.BorderlessFrostedBox
import com.mk.music.ui.components.RadioCardArtBackdrop
import com.mk.music.ui.components.bouncyClickable
import com.mk.music.ui.theme.LocalMkColors
import kotlin.math.roundToInt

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

    // Dual-channel internal switch inside 电台: 0 = 直播电台 (Live FM), 1 = 精品播客 (Chinese Podcasts)
    var channelTab by rememberSaveable { mutableIntStateOf(0) }
    var selectedPodcastGenre by rememberSaveable { mutableStateOf("全部") }
    var podcastQuery by rememberSaveable { mutableStateOf("") }

    // Effective live FM category (if legacy AI_TECH was selected, fall back cleanly to DOMESTIC_FM)
    val effectiveLiveCat = if (ui.selectedRadioCategory in BuiltInRadios.liveCategories) {
        ui.selectedRadioCategory
    } else {
        RadioCategory.DOMESTIC_FM
    }

    // ---- Channel 0: Live FM Stations (strictly !isRssPodcast) ----
    val livePrimaryStations = remember(
        effectiveLiveCat,
        ui.customRadios,
        ui.builtInRadios,
        ui.domesticDirectoryRadios,
        ui.favoriteRadioIds
    ) {
        val baseLive = (ui.customRadios + ui.builtInRadios).filter { !it.isRssPodcast }
        when (effectiveLiveCat) {
            RadioCategory.FAVORITES -> {
                (baseLive + ui.domesticDirectoryRadios.filter { !it.isRssPodcast })
                    .distinctBy { it.id }
                    .filter { it.id in ui.favoriteRadioIds }
            }
            RadioCategory.DOMESTIC_FM -> {
                val builtInTraffic = baseLive.filter { it.category == RadioCategory.DOMESTIC_FM }
                (builtInTraffic + ui.domesticDirectoryRadios.filter { !it.isRssPodcast }).distinctBy { it.id }
            }
            else -> {
                baseLive.filter { it.category == effectiveLiveCat }
            }
        }
    }

    var selectedSub by rememberSaveable(effectiveLiveCat.name) { mutableStateOf("全部") }

    val availableSubs = remember(effectiveLiveCat, livePrimaryStations) {
        val canonical = BuiltInRadios.subCategoriesFor(effectiveLiveCat)
        val present = livePrimaryStations
            .map { BuiltInRadios.resolveSubCategory(it, effectiveLiveCat) }
            .toSet()
        val ordered = canonical.filter { it in present }
        if (ordered.size >= 2) listOf("全部") + ordered else emptyList()
    }

    val effectiveSub = if (selectedSub in availableSubs) selectedSub else "全部"

    val displayedLive = remember(livePrimaryStations, effectiveSub, effectiveLiveCat) {
        if (effectiveSub == "全部") {
            livePrimaryStations
        } else {
            livePrimaryStations.filter {
                BuiltInRadios.resolveSubCategory(it, effectiveLiveCat) == effectiveSub
            }
        }
    }

    // ---- Channel 1: Chinese Podcasts (strictly Chinese RSS podcasts + custom RSS podcasts) ----
    val allChinesePodcasts = remember(ui.customRadios, ui.builtInRadios) {
        (ui.customRadios + ui.builtInRadios)
            .filter { it.isRssPodcast && (it.isCustom || it.regionLabel != "国际") }
            .distinctBy { it.id }
    }

    val displayedPodcasts = remember(allChinesePodcasts, selectedPodcastGenre, podcastQuery, ui.favoriteRadioIds) {
        val byGenre = when (selectedPodcastGenre) {
            "全部" -> allChinesePodcasts
            "收藏" -> allChinesePodcasts.filter { it.id in ui.favoriteRadioIds }
            else -> allChinesePodcasts.filter { BuiltInRadios.resolvePodcastGenre(it) == selectedPodcastGenre }
        }
        val q = podcastQuery.trim().lowercase()
        if (q.isEmpty()) byGenre
        else byGenre.filter {
            it.name.lowercase().contains(q) ||
                it.subtitle.lowercase().contains(q) ||
                BuiltInRadios.resolvePodcastGenre(it).lowercase().contains(q)
        }
    }

    val displayed = if (channelTab == 0) displayedLive else displayedPodcasts

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(top = 4.dp, bottom = 128.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Top Segmented Switch (`直播电台` | `精品播客`) + Refresh & Add Buttons
        item(key = "radio_channel_switch") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioChannelSegmentedPill(
                    selectedIndex = channelTab,
                    podcastCount = allChinesePodcasts.size,
                    onSelect = { channelTab = it },
                    modifier = Modifier.weight(1f)
                )

                Spacer(modifier = Modifier.width(10.dp))

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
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
                    Box(
                        modifier = Modifier
                            .size(36.dp)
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

        if (channelTab == 0) {
            // Live Radio Primary Categories
            item(key = "radio_primary_categories") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(BuiltInRadios.liveCategories) { cat ->
                        val active = cat == effectiveLiveCat
                        val label = if (cat == RadioCategory.COMEDY) "相声广播" else cat.label
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (active) colors.chipActiveBg else colors.chipInactive)
                                .bouncyClickable { onSelectCategory(cat) }
                                .padding(horizontal = 14.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = label,
                                color = if (active) colors.chipActiveFg else colors.textMuted,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            // Live Radio Secondary Sub-Categories
            if (availableSubs.isNotEmpty()) {
                item(key = "radio_sub_categories") {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 20.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        items(availableSubs, key = { "${effectiveLiveCat.name}_$it" }) { sub ->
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
        } else {
            // Chinese Podcast Genre Chips
            item(key = "podcast_genre_categories") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    items(BuiltInRadios.podcastGenres, key = { "pod_genre_$it" }) { genre ->
                        val active = genre == selectedPodcastGenre
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(if (active) colors.chipActiveBg else colors.chipInactive)
                                .bouncyClickable { selectedPodcastGenre = genre }
                                .padding(horizontal = 14.dp, vertical = 7.dp)
                        ) {
                            Text(
                                text = genre,
                                color = if (active) colors.chipActiveFg else colors.textMuted,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Medium
                            )
                        }
                    }
                }
            }

            // Compact inline instant search bar for 230+ Chinese podcasts
            item(key = "podcast_inline_search") {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .height(38.dp)
                        .clip(CircleShape)
                        .background(colors.glassSurface)
                        .padding(horizontal = 13.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            tint = colors.textSoft,
                            modifier = Modifier.size(16.dp)
                        )
                        Box(modifier = Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                            if (podcastQuery.isEmpty()) {
                                Text(
                                    text = "筛选 ${allChinesePodcasts.size} 档中文播客节目...",
                                    color = colors.textSoft,
                                    fontSize = 12.5.sp,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = podcastQuery,
                                onValueChange = { podcastQuery = it },
                                singleLine = true,
                                textStyle = TextStyle(color = colors.textPrimary, fontSize = 13.sp),
                                cursorBrush = SolidColor(colors.textPrimary),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (podcastQuery.isNotEmpty()) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "清除筛选",
                                tint = colors.textMuted,
                                modifier = Modifier
                                    .size(16.dp)
                                    .bouncyClickable(pressedScale = 0.8f) { podcastQuery = "" }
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
                val pathLabel = if (channelTab == 0) {
                    val catLabel = if (effectiveLiveCat == RadioCategory.COMEDY) "相声广播" else effectiveLiveCat.label
                    if (effectiveSub == "全部") {
                        "$catLabel · ${displayed.size} 个直播频道"
                    } else {
                        "$catLabel / $effectiveSub · ${displayed.size} 个直播频道"
                    }
                } else {
                    if (selectedPodcastGenre == "全部") {
                        "中文精品播客 · ${displayed.size} 档节目"
                    } else {
                        "精品播客 / $selectedPodcastGenre · ${displayed.size} 档节目"
                    }
                }
                Text(
                    text = pathLabel,
                    color = colors.textSoft,
                    fontSize = 11.5.sp,
                    fontWeight = FontWeight.Medium
                )
                if (ui.isLoadingDomesticFm && channelTab == 0) {
                    Text(
                        text = "同步在线电台...",
                        color = colors.textSoft,
                        fontSize = 11.sp
                    )
                }
            }
        }

        if (displayed.isEmpty()) {
            item(key = "radio_empty_state") {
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
                        val emptyMsg = when {
                            channelTab == 1 && selectedPodcastGenre == "收藏" ->
                                "暂未收藏播客\n点击节目右侧爱心即可加入播客收藏"
                            channelTab == 1 && podcastQuery.isNotBlank() ->
                                "未找到匹配「$podcastQuery」的播客节目"
                            else ->
                                "暂未收藏直播电台\n点击频道右侧爱心即可加入专属收藏"
                        }
                        Text(
                            text = emptyMsg,
                            color = colors.textMuted,
                            fontSize = 13.sp,
                            lineHeight = 20.sp
                        )
                    }
                }
            }
        }

        // Compact high-density frosted list rows
        itemsIndexed(displayed, key = { idx, s -> "rad_${channelTab}_${s.id}_$idx" }) { _, station ->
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

/**
 * Q-bounce spring-sliding 2-channel switcher pill (`直播电台` | `精品播客`).
 */
@Composable
private fun RadioChannelSegmentedPill(
    selectedIndex: Int,
    podcastCount: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalMkColors.current
    val slideFraction by animateFloatAsState(
        targetValue = selectedIndex.toFloat(),
        animationSpec = spring(
            dampingRatio = 0.68f,
            stiffness = Spring.StiffnessMedium
        ),
        label = "radio_channel_slide"
    )

    BoxWithConstraints(
        modifier = modifier
            .height(38.dp)
            .clip(CircleShape)
            .background(colors.chipInactive)
            .padding(3.dp)
    ) {
        val halfWidthPx = constraints.maxWidth / 2f
        val halfWidthDp = maxWidth / 2

        // Sliding active pill with smooth Q-bounce physics
        Box(
            modifier = Modifier
                .offset { IntOffset((slideFraction * halfWidthPx).roundToInt(), 0) }
                .width(halfWidthDp)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(colors.chipActiveBg)
        )

        Row(modifier = Modifier.fillMaxSize()) {
            // Segment 0: 直播电台
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .bouncyClickable(pressedScale = 0.96f) { onSelect(0) },
                horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Radio,
                    contentDescription = null,
                    tint = if (selectedIndex == 0) colors.chipActiveFg else colors.textMuted,
                    modifier = Modifier.size(14.5.dp)
                )
                Text(
                    text = "直播电台",
                    color = if (selectedIndex == 0) colors.chipActiveFg else colors.textMuted,
                    fontSize = 13.sp,
                    fontWeight = if (selectedIndex == 0) FontWeight.SemiBold else FontWeight.Medium
                )
            }

            // Segment 1: 精品播客
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clip(CircleShape)
                    .bouncyClickable(pressedScale = 0.96f) { onSelect(1) },
                horizontalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterHorizontally),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Rounded.Podcasts,
                    contentDescription = null,
                    tint = if (selectedIndex == 1) colors.chipActiveFg else colors.textMuted,
                    modifier = Modifier.size(14.5.dp)
                )
                Text(
                    text = "精品播客",
                    color = if (selectedIndex == 1) colors.chipActiveFg else colors.textMuted,
                    fontSize = 13.sp,
                    fontWeight = if (selectedIndex == 1) FontWeight.SemiBold else FontWeight.Medium
                )
                if (podcastCount > 0) {
                    Text(
                        text = "$podcastCount",
                        color = (if (selectedIndex == 1) colors.chipActiveFg else colors.textSoft).copy(alpha = 0.72f),
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
            }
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
    val tagText = remember(station.isRssPodcast, station.regionLabel, station.subCategory, station.category) {
        when {
            station.isRssPodcast -> BuiltInRadios.resolvePodcastGenre(station)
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
            // Left: Compact 50dp cover (podcast real cover / curated art, or live FM acoustic backdrop)
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .clip(RoundedCornerShape(14.dp)),
                contentAlignment = Alignment.Center
            ) {
                if (station.isRssPodcast) {
                    ArtworkImage(
                        artworkUri = station.coverUrl,
                        fallbackSeed = station.id + station.name,
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    RadioCardArtBackdrop(
                        seed = station.id + station.name,
                        modifier = Modifier.fillMaxSize()
                    )
                    Icon(
                        imageVector = Icons.Rounded.Radio,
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

            // Middle: Full readable station name + subtle region/genre chip + crisp single-line subtitle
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
