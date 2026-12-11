package com.awsomeone.just_in_time_stream.feature.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import com.awsomeone.just_in_time_stream.ui.components.LocalIsListScrolling
import com.awsomeone.just_in_time_stream.ui.components.dpadThrottle
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.awsomeone.just_in_time_stream.core.model.DeviceTier
import com.awsomeone.just_in_time_stream.core.network.api.HomeShelfRow
import com.awsomeone.just_in_time_stream.core.network.api.MarketRegion
import com.awsomeone.just_in_time_stream.core.network.api.OttPlatformItem
import com.awsomeone.just_in_time_stream.core.network.api.StardustyCuratedCatalog
import com.awsomeone.just_in_time_stream.core.network.api.StudioItem
import com.awsomeone.just_in_time_stream.feature.detail.DownloadOptionsModal
import com.awsomeone.just_in_time_stream.model.MediaItem
import com.awsomeone.just_in_time_stream.repository.StardustyRepository
import com.awsomeone.just_in_time_stream.ui.components.LandscapeMediaCard
import com.awsomeone.just_in_time_stream.ui.components.MicroBadge
import com.awsomeone.just_in_time_stream.ui.components.QuickContextMenuDialog
import com.awsomeone.just_in_time_stream.ui.components.StardustyPillButton
import com.awsomeone.just_in_time_stream.ui.components.TopTenPosterCard
import com.awsomeone.just_in_time_stream.ui.theme.LocalDeviceTier
import com.awsomeone.just_in_time_stream.ui.theme.StardustyColors
import com.awsomeone.just_in_time_stream.ui.theme.StardustyDimens
import com.awsomeone.just_in_time_stream.ui.theme.StardustyType
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun HomeScreen(
    onOpenDetail: (Long) -> Unit,
    onPlayMedia: (Long) -> Unit,
    onOpenDiscover: () -> Unit
) {
    val heroItems by StardustyRepository.homeHeroItems.collectAsState()
    val shelves by StardustyRepository.homeShelves.collectAsState()
    val isLoading by StardustyRepository.isHomeLoading.collectAsState()
    val myListIds by StardustyRepository.myListIds.collectAsState()
    val selectedMarket by StardustyRepository.selectedMarket.collectAsState()
    val deviceTier = LocalDeviceTier.current
    val scope = rememberCoroutineScope()

    var heroCarouselIndex by remember { mutableIntStateOf(0) }
    var focusedPreviewCandidate by remember { mutableStateOf<MediaItem?>(null) }
    var focusedPreviewHero by remember { mutableStateOf<MediaItem?>(null) }
    var activeHeroLogo by remember { mutableStateOf<String?>(null) }

    var contextTarget by remember { mutableStateOf<MediaItem?>(null) }
    var downloadModalTarget by remember { mutableStateOf<MediaItem?>(null) }
    var drilldownTitle by remember { mutableStateOf<String?>(null) }
    var drilldownItems by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var showMarketPicker by remember { mutableStateOf(false) }
    var showAllServicesModal by remember { mutableStateOf(false) }

    val columnState = rememberLazyListState()
    val isListScrollingState = remember { derivedStateOf { columnState.isScrollInProgress } }

    val modalOpen = contextTarget != null ||
        downloadModalTarget != null ||
        drilldownTitle != null ||
        showMarketPicker ||
        showAllServicesModal

    // Auto-rotate 5-item Hollywood Hero Carousel every 7,500 ms unless paused by focus or modal
    LaunchedEffect(heroItems.size, focusedPreviewHero?.id, modalOpen) {
        if (heroItems.size > 1 && focusedPreviewHero == null && !modalOpen) {
            while (true) {
                delay(7_500L)
                heroCarouselIndex = (heroCarouselIndex + 1) % heroItems.size
            }
        }
    }

    // 600ms debounce before prewarming / switching hero preview on shelf focus
    LaunchedEffect(focusedPreviewCandidate, isListScrollingState.value) {
        val candidate = focusedPreviewCandidate ?: return@LaunchedEffect
        // If the user is actively holding down the D-Pad to scroll, wait.
        if (isListScrollingState.value) {
            return@LaunchedEffect
        }
        delay(600L)
        focusedPreviewHero = candidate
        StardustyRepository.prewarmFocusedItem(candidate)
    }

    val activeHero = focusedPreviewHero
        ?: heroItems.getOrNull(heroCarouselIndex.coerceIn(0, (heroItems.size - 1).coerceAtLeast(0)))

    // Load /api/title-logo and prewarm 300ms after hero displays
    LaunchedEffect(activeHero?.id) {
        activeHeroLogo = activeHero?.logoUrl?.takeIf { it.isNotBlank() }
        val target = activeHero ?: return@LaunchedEffect
        if (activeHeroLogo == null && target.isRealTmdb) {
            activeHeroLogo = StardustyRepository.loadTitleLogo(target)
        }
        delay(300L)
        StardustyRepository.prewarmFocusedItem(target)
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(StardustyColors.BgCanvas)
    ) {
        HeroBackdropLayer(
            hero = activeHero,
            deviceTier = deviceTier,
            onImageError = {
                activeHero?.let { broken ->
                    scope.launch { StardustyRepository.healBrokenImage(broken) }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .height(320.dp)
                .align(Alignment.TopCenter)
        )
        
        CompositionLocalProvider(LocalIsListScrolling provides isListScrollingState) {
            LazyColumn(
                state = columnState,
                modifier = Modifier
                    .fillMaxSize()
                    .dpadThrottle(150L),
                contentPadding = PaddingValues(bottom = StardustyDimens.OverscanVertical + 32.dp)
            ) {
            item(key = "hero_header") {
                HeroContentHeader(
                    hero = activeHero,
                    logoUrl = activeHeroLogo,
                    carouselCount = if (focusedPreviewHero == null) heroItems.size else 0,
                    carouselIndex = heroCarouselIndex,
                    selectedMarket = selectedMarket,
                    isLoading = isLoading,
                    onPlay = { activeHero?.let { onPlayMedia(it.id) } },
                    onDownload = { activeHero?.let { downloadModalTarget = it } },
                    onDetails = { activeHero?.let { onOpenDetail(it.id) } },
                    onOpenRegionPicker = { showMarketPicker = true },
                    onRefresh = {
                        focusedPreviewCandidate = null
                        focusedPreviewHero = null
                        heroCarouselIndex = 0
                        StardustyRepository.refreshHomeCatalogs(forceClearCache = true)
                    },
                    onHeroFocused = {
                        focusedPreviewCandidate = null
                        focusedPreviewHero = null
                    }
                )
            }

            itemsIndexed(
                items = shelves,
                key = { _, row -> row.id }
            ) { _, row ->
                when (row) {
                    is HomeShelfRow.MediaRow -> {
                        ShelfSection(
                            shelf = row,
                            onCardClick = { item ->
                                if (row.isContinueWatching) onPlayMedia(item.id) else onOpenDetail(item.id)
                            },
                            onCardLongPress = { item -> contextTarget = item },
                            onCardFocused = { item -> focusedPreviewCandidate = item }
                        )
                        if (row.showMarketSelectorAfter) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(
                                        start = StardustyDimens.OverscanHorizontal,
                                        end = StardustyDimens.OverscanHorizontal,
                                        top = 6.dp,
                                        bottom = 6.dp
                                    ),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "Recommendations for",
                                    style = StardustyType.Caption.copy(color = StardustyColors.TextSecondary)
                                )
                                StardustyPillButton(
                                    text = selectedMarket.displayLabel,
                                    icon = Icons.Rounded.Public,
                                    horizontalPadding = 14.dp,
                                    verticalPadding = 7.dp,
                                    onClick = { showMarketPicker = true }
                                )
                            }
                        }
                    }

                    is HomeShelfRow.ServiceRow -> ServiceShelfRow(
                        title = row.title,
                        services = row.services,
                        onClick = { srv ->
                            drilldownTitle = "${srv.name} — ${srv.tagline}"
                            drilldownItems = StardustyRepository.filterByService(srv)
                        },
                        onViewAll = { showAllServicesModal = true }
                    )

                    is HomeShelfRow.StudioRow -> StudioShelfRow(
                        title = row.title,
                        studios = row.studios,
                        thumbnails = row.thumbnails,
                        onClick = { studio ->
                            drilldownTitle = "${studio.name} Showcase"
                            drilldownItems = StardustyRepository.filterByStudio(studio)
                        }
                    )
                }
            }

            if (shelves.isNotEmpty()) {
                item(key = "discover_cta") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = StardustyDimens.OverscanHorizontal,
                                end = StardustyDimens.OverscanHorizontal,
                                top = 20.dp
                            ),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        StardustyPillButton(
                            text = "Discover Full Catalog",
                            icon = Icons.Rounded.Explore,
                            isPrimary = true,
                            onClick = onOpenDiscover
                        )
                        Text(
                            text = "Browse movies, series, regional hits & genre filters",
                            style = StardustyType.Caption.copy(color = StardustyColors.TextMuted)
                        )
                    }
                }
            }
        }
    }

    contextTarget?.let { target ->
        QuickContextMenuDialog(
            item = target,
            isInMyList = target.id in myListIds,
            onDismiss = { contextTarget = null },
            onPlayNow = { onPlayMedia(target.id) },
            onDownloadOptions = { downloadModalTarget = target },
            onOpenDetails = { onOpenDetail(target.id) },
            onToggleMyList = { StardustyRepository.toggleMyList(target.id) }
        )
    }

    downloadModalTarget?.let { target ->
        DownloadOptionsModal(
            item = target,
            episodesToDownload = target.episodes.takeIf { it.isNotEmpty() },
            onDismiss = { downloadModalTarget = null }
        )
    }

    if (showMarketPicker) {
        MarketPickerDialog(
            markets = StardustyCuratedCatalog.markets,
            selectedMarket = selectedMarket,
            onSelect = { market ->
                showMarketPicker = false
                StardustyRepository.selectMarketRegion(market.code)
            },
            onDismiss = { showMarketPicker = false }
        )
    }

    if (showAllServicesModal) {
        AllOttServicesDialog(
            services = StardustyCuratedCatalog.ottPlatforms,
            onSelect = { srv ->
                showAllServicesModal = false
                drilldownTitle = "${srv.name} — ${srv.tagline}"
                drilldownItems = StardustyRepository.filterByService(srv)
            },
            onDismiss = { showAllServicesModal = false }
        )
    }

    if (drilldownTitle != null) {
        CollectionDrilldownDialog(
            title = drilldownTitle!!,
            items = drilldownItems,
            onDismiss = { drilldownTitle = null },
            onOpenDetail = { id -> drilldownTitle = null; onOpenDetail(id) },
            onLongPress = { item -> contextTarget = item }
        )
    }
}
}

@Composable
private fun HeroBackdropLayer(
    hero: MediaItem?,
    deviceTier: DeviceTier,
    onImageError: () -> Unit,
    modifier: Modifier = Modifier
) {
    val backdropUrl = if (hero == null) {
        ""
    } else if (deviceTier == DeviceTier.LOW_RAM) {
        hero.cardImageUrl.ifBlank { hero.backgroundImageUrl }
    } else {
        hero.backgroundImageUrl.ifBlank { hero.cardImageUrl }
    }

    Box(modifier = modifier) {
        if (backdropUrl.isNotBlank()) {
            AsyncImage(
                model = backdropUrl,
                contentDescription = hero?.title,
                contentScale = ContentScale.Crop,
                onError = { onImageError() },
                modifier = Modifier.fillMaxSize()
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            StardustyColors.BgCanvas,
                            StardustyColors.BgCanvas.copy(alpha = 0.78f),
                            Color.Transparent
                        )
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            StardustyColors.BgCanvas.copy(alpha = 0.55f),
                            StardustyColors.BgCanvas
                        )
                    )
                )
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun HeroContentHeader(
    hero: MediaItem?,
    logoUrl: String?,
    carouselCount: Int,
    carouselIndex: Int,
    selectedMarket: MarketRegion,
    isLoading: Boolean,
    onPlay: () -> Unit,
    onDownload: () -> Unit,
    onDetails: () -> Unit,
    onOpenRegionPicker: () -> Unit,
    onRefresh: () -> Unit,
    onHeroFocused: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = StardustyDimens.OverscanHorizontal,
                end = StardustyDimens.OverscanHorizontal,
                top = StardustyDimens.OverscanVertical,
                bottom = 14.dp
            )
    ) {
        if (hero == null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(16.dp),
                    strokeWidth = 2.dp,
                    color = StardustyColors.AccentRose
                )
                Text(
                    text = "Fetching live catalog from Stardusty, TMDB, Cinemeta & Kitsu...",
                    style = StardustyType.Body.copy(color = StardustyColors.TextSecondary)
                )
            }
            Spacer(Modifier.height(16.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StardustyPillButton(
                    text = "Region: ${selectedMarket.displayLabel}",
                    icon = Icons.Rounded.Public,
                    onClick = onOpenRegionPicker
                )
                StardustyPillButton(
                    text = "Sync",
                    icon = Icons.Rounded.Refresh,
                    onClick = onRefresh
                )
            }
            return
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (hero.rating.isNotBlank()) {
                Icon(
                    imageVector = Icons.Rounded.Star,
                    contentDescription = null,
                    tint = StardustyColors.BadgeGold,
                    modifier = Modifier.size(16.dp)
                )
            }
            Text(
                text = listOf(hero.displayMetadata, hero.genres.take(3).joinToString(" · "))
                    .filter { it.isNotBlank() }
                    .joinToString(" · "),
                style = StardustyType.Caption.copy(color = StardustyColors.TextSecondary)
            )
            MicroBadge("${hero.matchScore}% MATCH", StardustyColors.StatusLive, StardustyColors.BgCanvas)
            if (hero.badge != null) {
                MicroBadge(hero.badge.uppercase(), StardustyColors.AccentRuby, StardustyColors.TextPrimary)
            }
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                    color = StardustyColors.AccentRose
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        if (!logoUrl.isNullOrBlank()) {
            AsyncImage(
                model = logoUrl,
                contentDescription = hero.title,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .height(64.dp)
                    .fillMaxWidth(0.45f)
            )
        } else {
            Text(
                text = hero.title,
                style = StardustyType.HeroDisplay,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.fillMaxWidth(0.65f)
            )
        }

        Spacer(Modifier.height(8.dp))

        Text(
            text = hero.synopsis,
            style = StardustyType.Body,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(0.56f)
        )

        Spacer(Modifier.height(14.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            StardustyPillButton(
                text = if (hero.watchProgressPercent > 0) "Resume" else "Play",
                icon = Icons.Rounded.PlayArrow,
                isPrimary = true,
                onClick = { onHeroFocused(); onPlay() }
            )
            StardustyPillButton(
                text = "Download",
                icon = Icons.Rounded.Download,
                isSelected = true,
                onClick = { onHeroFocused(); onDownload() }
            )
            StardustyPillButton(
                text = "Details",
                icon = Icons.Rounded.Info,
                onClick = { onHeroFocused(); onDetails() }
            )
            StardustyPillButton(
                text = "Sync",
                icon = Icons.Rounded.Refresh,
                onClick = onRefresh
            )

            if (carouselCount > 1) {
                Spacer(Modifier.width(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    repeat(carouselCount) { idx ->
                        Box(
                            modifier = Modifier
                                .size(if (idx == carouselIndex) 10.dp else 7.dp)
                                .clip(CircleShape)
                                .background(
                                    if (idx == carouselIndex) StardustyColors.AccentRose
                                    else StardustyColors.TextMuted.copy(alpha = 0.4f)
                                )
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun ShelfSection(
    shelf: HomeShelfRow.MediaRow,
    onCardClick: (MediaItem) -> Unit,
    onCardLongPress: (MediaItem) -> Unit,
    onCardFocused: (MediaItem) -> Unit
) {
    val rowState = rememberLazyListState()
    val parentIsScrollingState = LocalIsListScrolling.current
    val isScrollingState = remember { derivedStateOf { parentIsScrollingState.value || rowState.isScrollInProgress } }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 6.dp)
    ) {
        Text(
            text = shelf.title,
            style = StardustyType.ShelfHeader,
            modifier = Modifier.padding(start = StardustyDimens.OverscanHorizontal, bottom = 10.dp)
        )

        CompositionLocalProvider(LocalIsListScrolling provides isScrollingState) {
            LazyRow(
                state = rowState,
                modifier = Modifier.dpadThrottle(150L),
                contentPadding = PaddingValues(horizontal = StardustyDimens.OverscanHorizontal),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                itemsIndexed(
                    items = shelf.items,
                    key = { idx, item -> "${shelf.id}_${item.id}_$idx" },
                    contentType = { _, _ -> if (shelf.isTopTen) "top10_card" else "media_card" }
                ) { idx, item ->
                    if (shelf.isTopTen) {
                        TopTenPosterCard(
                            rank = idx + 1,
                            item = item,
                            onClick = { onCardClick(item) },
                            onLongPress = { onCardLongPress(item) },
                            onFocused = { onCardFocused(item) }
                        )
                    } else {
                        LandscapeMediaCard(
                            item = item,
                            show4KBadge = shelf.show4KBadges,
                            onClick = { onCardClick(item) },
                            onLongPress = { onCardLongPress(item) },
                            onFocused = { onCardFocused(item) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun ServiceShelfRow(
    title: String,
    services: List<OttPlatformItem>,
    onClick: (OttPlatformItem) -> Unit,
    onViewAll: () -> Unit
) {
    val rowState = rememberLazyListState()
    val parentIsScrollingState = LocalIsListScrolling.current
    val isScrollingState = remember { derivedStateOf { parentIsScrollingState.value || rowState.isScrollInProgress } }

    Column(modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 6.dp)) {
        Text(
            text = title,
            style = StardustyType.ShelfHeader,
            modifier = Modifier.padding(start = StardustyDimens.OverscanHorizontal, bottom = 10.dp)
        )
        CompositionLocalProvider(LocalIsListScrolling provides isScrollingState) {
            LazyRow(
                state = rowState,
                modifier = Modifier.dpadThrottle(150L),
                contentPadding = PaddingValues(horizontal = StardustyDimens.OverscanHorizontal),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(services, key = { it.id }) { srv ->
                    OttServiceTile(srv = srv, onClick = { onClick(srv) })
                }
                item(key = "view_all_services") {
                    val shape = RoundedCornerShape(12.dp)
                    Surface(
                        onClick = onViewAll,
                        modifier = Modifier.width(190.dp).height(88.dp),
                        shape = ClickableSurfaceDefaults.shape(shape),
                        colors = ClickableSurfaceDefaults.colors(
                            containerColor = StardustyColors.BgElevated,
                            focusedContainerColor = StardustyColors.AccentRuby.copy(alpha = 0.5f)
                        ),
                        border = ClickableSurfaceDefaults.border(
                            border = Border(BorderStroke(1.dp, StardustyColors.AccentRose.copy(alpha = 0.35f)), shape = shape),
                            focusedBorder = Border(BorderStroke(2.5.dp, StardustyColors.AccentRose), shape = shape)
                        ),
                        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.06f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxSize().padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Apps,
                                contentDescription = null,
                                tint = StardustyColors.AccentRose,
                                modifier = Modifier.size(24.dp)
                            )
                            Column {
                                Text("All ${StardustyCuratedCatalog.ottPlatforms.size} Services", style = StardustyType.CardTitle)
                                Text("Browse full OTT directory", style = StardustyType.Caption)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun OttServiceTile(
    srv: OttPlatformItem,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(12.dp)
    Surface(
        onClick = onClick,
        modifier = modifier.width(210.dp).height(88.dp),
        shape = ClickableSurfaceDefaults.shape(shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = StardustyColors.BgCard,
            focusedContainerColor = StardustyColors.BgCardHover
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(1.dp, StardustyColors.AccentRose.copy(alpha = 0.2f)), shape = shape),
            focusedBorder = Border(BorderStroke(2.5.dp, StardustyColors.AccentRose), shape = shape)
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.06f)
    ) {
        Row(
            modifier = Modifier.fillMaxSize().padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color(srv.accentHex)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = srv.badge,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Black,
                    color = Color.White,
                    maxLines = 1
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(srv.name, style = StardustyType.CardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(srv.tagline, style = StardustyType.Caption, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun StudioShelfRow(
    title: String,
    studios: List<StudioItem>,
    thumbnails: Map<String, String>,
    onClick: (StudioItem) -> Unit
) {
    val rowState = rememberLazyListState()
    val parentIsScrollingState = LocalIsListScrolling.current
    val isScrollingState = remember { derivedStateOf { parentIsScrollingState.value || rowState.isScrollInProgress } }

    Column(modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 6.dp)) {
        Text(
            text = title,
            style = StardustyType.ShelfHeader,
            modifier = Modifier.padding(start = StardustyDimens.OverscanHorizontal, bottom = 10.dp)
        )
        CompositionLocalProvider(LocalIsListScrolling provides isScrollingState) {
            LazyRow(
                state = rowState,
                modifier = Modifier.dpadThrottle(150L),
                contentPadding = PaddingValues(horizontal = StardustyDimens.OverscanHorizontal),
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                items(studios, key = { it.id }) { studio ->
                    val shape = RoundedCornerShape(12.dp)
                    val thumbUrl = thumbnails[studio.id].orEmpty()
                    var isImageLoaded by remember(thumbUrl) { mutableStateOf(false) }
                    val imageModel = if (isImageLoaded || !isScrollingState.value) thumbUrl else null

                    Surface(
                        onClick = { onClick(studio) },
                        modifier = Modifier.width(205.dp).height(94.dp),
                        shape = ClickableSurfaceDefaults.shape(shape),
                        colors = ClickableSurfaceDefaults.colors(
                            containerColor = StardustyColors.BgCard,
                            focusedContainerColor = StardustyColors.BgCardHover
                        ),
                        border = ClickableSurfaceDefaults.border(
                            border = Border(BorderStroke(1.dp, StardustyColors.AccentRose.copy(alpha = 0.2f)), shape = shape),
                            focusedBorder = Border(BorderStroke(2.5.dp, StardustyColors.AccentRose), shape = shape)
                        ),
                        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.06f)
                    ) {
                        Box(modifier = Modifier.fillMaxSize()) {
                            if (thumbUrl.isNotBlank()) {
                                AsyncImage(
                                    model = imageModel,
                                    contentDescription = studio.name,
                                    contentScale = ContentScale.Crop,
                                    onSuccess = { isImageLoaded = true },
                                    modifier = Modifier.fillMaxSize()
                                )
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(
                                        Brush.horizontalGradient(
                                            listOf(
                                                StardustyColors.BgCanvas.copy(alpha = 0.92f),
                                                StardustyColors.BgCanvas.copy(alpha = 0.55f)
                                            )
                                        )
                                    )
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxSize().padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(Color(studio.accentHex))
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = studio.badge,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color.White,
                                    maxLines = 1
                                )
                            }
                            Text(
                                text = studio.name,
                                style = StardustyType.CardTitle,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }
        }
    }
}
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun MarketPickerDialog(
    markets: List<MarketRegion>,
    selectedMarket: MarketRegion,
    onSelect: (MarketRegion) -> Unit,
    onDismiss: () -> Unit
) {
    val closeFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { closeFocus.requestFocus() } }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .width(780.dp)
                .height(480.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(StardustyColors.BgSurface)
                .border(1.5.dp, StardustyColors.AccentRose.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                .padding(24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Recommendations for Region (${markets.size - 1} Markets)",
                    style = StardustyType.ShelfHeader
                )
                StardustyPillButton(
                    text = "Close",
                    icon = Icons.Rounded.Close,
                    horizontalPadding = 12.dp,
                    verticalPadding = 6.dp,
                    onClick = onDismiss,
                    modifier = Modifier.focusRequester(closeFocus)
                )
            }
            Spacer(Modifier.height(14.dp))
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(markets, key = { it.code }) { market ->
                    StardustyPillButton(
                        text = market.displayLabel,
                        isSelected = market.code == selectedMarket.code,
                        horizontalPadding = 12.dp,
                        verticalPadding = 9.dp,
                        onClick = { onSelect(market) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun AllOttServicesDialog(
    services: List<OttPlatformItem>,
    onSelect: (OttPlatformItem) -> Unit,
    onDismiss: () -> Unit
) {
    val closeFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { closeFocus.requestFocus() } }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .width(860.dp)
                .height(500.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(StardustyColors.BgSurface)
                .border(1.5.dp, StardustyColors.AccentRose.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                .padding(24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(text = "Browse by Service (${services.size} Platforms)", style = StardustyType.ShelfHeader)
                StardustyPillButton(
                    text = "Close",
                    icon = Icons.Rounded.Close,
                    horizontalPadding = 12.dp,
                    verticalPadding = 6.dp,
                    onClick = onDismiss,
                    modifier = Modifier.focusRequester(closeFocus)
                )
            }
            Spacer(Modifier.height(14.dp))
            LazyVerticalGrid(
                columns = GridCells.Fixed(3),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(services, key = { it.id }) { srv ->
                    OttServiceTile(
                        srv = srv,
                        onClick = { onSelect(srv) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun CollectionDrilldownDialog(
    title: String,
    items: List<MediaItem>,
    onDismiss: () -> Unit,
    onOpenDetail: (Long) -> Unit,
    onLongPress: (MediaItem) -> Unit
) {
    val closeFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { closeFocus.requestFocus() } }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .width(860.dp)
                .height(500.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(StardustyColors.BgSurface)
                .border(1.5.dp, StardustyColors.AccentRose.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                .padding(24.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(text = title, style = StardustyType.ShelfHeader, maxLines = 1, overflow = TextOverflow.Ellipsis)
                StardustyPillButton(
                    text = "Close",
                    icon = Icons.Rounded.Close,
                    horizontalPadding = 12.dp,
                    verticalPadding = 6.dp,
                    onClick = onDismiss,
                    modifier = Modifier.focusRequester(closeFocus)
                )
            }
            Spacer(Modifier.height(14.dp))
            if (items.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text("Loading live catalog items for this collection...", style = StardustyType.Body)
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = StardustyDimens.CardLandscapeWidth),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(items, key = { idx, item -> "drill_${item.id}_$idx" }) { _, item ->
                        LandscapeMediaCard(
                            item = item,
                            onClick = { onOpenDetail(item.id) },
                            onLongPress = { onLongPress(item) },
                            onFocused = {}
                        )
                    }
                }
            }
        }
    }
}
