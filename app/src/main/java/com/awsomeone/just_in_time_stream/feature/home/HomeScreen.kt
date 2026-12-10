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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.awsomeone.just_in_time_stream.core.network.api.HomeCatalogBundle
import com.awsomeone.just_in_time_stream.core.network.api.OttPlatformItem
import com.awsomeone.just_in_time_stream.core.network.api.StardustyCuratedCatalog
import com.awsomeone.just_in_time_stream.core.network.api.StudioItem
import com.awsomeone.just_in_time_stream.feature.detail.DownloadOptionsModal
import com.awsomeone.just_in_time_stream.model.DownloadStatus
import com.awsomeone.just_in_time_stream.model.MediaItem
import com.awsomeone.just_in_time_stream.model.MediaType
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

private sealed class HomeRowModel(val id: String, val title: String) {
    class MediaShelf(
        id: String,
        title: String,
        val items: List<MediaItem>,
        val isTopTen: Boolean = false,
        val isContinueWatching: Boolean = false
    ) : HomeRowModel(id, title)

    class ServiceShelf(
        id: String = "browse_service",
        title: String = "Browse by Service",
        val services: List<OttPlatformItem> = StardustyCuratedCatalog.ottPlatforms
    ) : HomeRowModel(id, title)

    class StudioShelf(
        id: String = "browse_studio",
        title: String = "Browse by Studio",
        val studios: List<StudioItem> = StardustyCuratedCatalog.studios
    ) : HomeRowModel(id, title)
}

@Composable
fun HomeScreen(
    category: String,
    onOpenDetail: (Long) -> Unit,
    onPlayMedia: (Long) -> Unit
) {
    val catalogBundle by StardustyRepository.homeCatalog.collectAsState()
    val isLoading by StardustyRepository.isHomeLoading.collectAsState()
    val continueWatching by StardustyRepository.continueWatching.collectAsState()
    val downloads by StardustyRepository.downloadQueue.collectAsState()
    val myListIds by StardustyRepository.myListIds.collectAsState()
    val selectedRegion by StardustyRepository.selectedRegion.collectAsState()
    val deviceTier = LocalDeviceTier.current

    var activeGenreFilter by remember(category) { mutableStateOf("All") }

    val downloadedMedia = remember(downloads, catalogBundle) {
        val readyIds = downloads.filter { it.status == DownloadStatus.READY }.map { it.mediaId }.toSet()
        if (readyIds.isEmpty()) emptyList()
        else readyIds.map { StardustyRepository.findMediaById(it).copy(isDownloaded = true) }
    }

    val rows = remember(category, catalogBundle, continueWatching, downloadedMedia, selectedRegion, activeGenreFilter) {
        buildRowsForCategory(category, catalogBundle, continueWatching, downloadedMedia, selectedRegion, activeGenreFilter)
    }

    val initialHero = remember(category, catalogBundle) {
        when (category.uppercase()) {
            "MOVIES" -> catalogBundle.popularMovies.firstOrNull()
            "SERIES" -> catalogBundle.topRatedSeries.firstOrNull()
            "ANIME" -> catalogBundle.anime.firstOrNull() ?: catalogBundle.bollywood.firstOrNull()
            else -> catalogBundle.heroItems.firstOrNull()
        } ?: StardustyRepository.dune
    }
    var pendingHero by remember(category) { mutableStateOf(initialHero) }
    var activeHero by remember(category) { mutableStateOf(initialHero) }

    LaunchedEffect(initialHero.id) {
        if (activeHero.id == StardustyRepository.dune.id && initialHero.id != StardustyRepository.dune.id) {
            activeHero = initialHero
            pendingHero = initialHero
        }
    }

    LaunchedEffect(pendingHero.id) {
        delay(300)
        activeHero = pendingHero
        StardustyRepository.prewarmFocusedItem(pendingHero)
    }

    var contextTarget by remember { mutableStateOf<MediaItem?>(null) }
    var downloadModalTarget by remember { mutableStateOf<MediaItem?>(null) }
    var drilldownTitle by remember { mutableStateOf<String?>(null) }
    var drilldownItems by remember { mutableStateOf<List<MediaItem>>(emptyList()) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(StardustyColors.BgCanvas)
    ) {
        HeroBackdropLayer(
            hero = activeHero,
            deviceTier = deviceTier,
            modifier = Modifier
                .fillMaxWidth()
                .height(310.dp)
                .align(Alignment.TopCenter)
        )

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(bottom = StardustyDimens.OverscanVertical + 28.dp)
        ) {
            item(key = "hero_header") {
                HeroContentHeader(
                    hero = activeHero,
                    category = category,
                    selectedRegion = selectedRegion,
                    isLoading = isLoading,
                    onPlay = { onPlayMedia(activeHero.id) },
                    onDownload = { downloadModalTarget = activeHero },
                    onDetails = { onOpenDetail(activeHero.id) },
                    onCycleRegion = { StardustyRepository.cycleRegion() },
                    onRefresh = { StardustyRepository.refreshHomeCatalogs() }
                )
            }

            if (category.uppercase() != "ALL") {
                item(key = "category_filters") {
                    CategoryFilterBar(
                        category = category,
                        selectedFilter = activeGenreFilter,
                        onSelect = { activeGenreFilter = it }
                    )
                }
            }

            itemsIndexed(
                items = rows,
                key = { _, row -> row.id }
            ) { _, row ->
                when (row) {
                    is HomeRowModel.MediaShelf -> ShelfSection(
                        shelf = row,
                        onCardClick = { item ->
                            if (row.isContinueWatching) onPlayMedia(item.id) else onOpenDetail(item.id)
                        },
                        onCardLongPress = { item -> contextTarget = item },
                        onCardFocused = { item -> pendingHero = item }
                    )
                    is HomeRowModel.ServiceShelf -> ServiceShelfRow(
                        title = row.title,
                        services = row.services,
                        onClick = { srv ->
                            drilldownTitle = "${srv.name} — ${srv.tagline}"
                            drilldownItems = StardustyRepository.filterByService(srv)
                        }
                    )
                    is HomeRowModel.StudioShelf -> StudioShelfRow(
                        title = row.title,
                        studios = row.studios,
                        onClick = { studio ->
                            drilldownTitle = "${studio.name} Showcase"
                            drilldownItems = StardustyRepository.filterByStudio(studio)
                        }
                    )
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

@Composable
private fun HeroBackdropLayer(
    hero: MediaItem,
    deviceTier: DeviceTier,
    modifier: Modifier = Modifier
) {
    val backdropUrl = if (deviceTier == DeviceTier.LOW_RAM) {
        hero.cardImageUrl.ifBlank { hero.backgroundImageUrl }
    } else {
        hero.backgroundImageUrl.ifBlank { hero.cardImageUrl }
    }

    Box(modifier = modifier) {
        AsyncImage(
            model = backdropUrl,
            contentDescription = hero.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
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
    hero: MediaItem,
    category: String,
    selectedRegion: String,
    isLoading: Boolean,
    onPlay: () -> Unit,
    onDownload: () -> Unit,
    onDetails: () -> Unit,
    onCycleRegion: () -> Unit,
    onRefresh: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = StardustyDimens.OverscanHorizontal,
                end = StardustyDimens.OverscanHorizontal,
                top = StardustyDimens.OverscanVertical,
                bottom = 16.dp
            )
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Star,
                contentDescription = null,
                tint = StardustyColors.BadgeGold,
                modifier = Modifier.size(16.dp)
            )
            Text(
                text = "${hero.rating}  ·  ${hero.year}  ·  ${hero.duration}  ·  ${hero.ageRating}",
                style = StardustyType.Caption.copy(color = StardustyColors.TextSecondary)
            )
            if (hero.has4K) MicroBadge("4K HDR", StardustyColors.BadgeGold, StardustyColors.BgCanvas)
            if (hero.hasHindiDub) MicroBadge("MULTI-DUB", StardustyColors.AccentRuby, StardustyColors.TextPrimary)
            if (hero.isDownloaded) MicroBadge("OFFLINE READY", StardustyColors.StatusLive, StardustyColors.BgCanvas)
            if (isLoading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                    color = StardustyColors.AccentRose
                )
            }
        }

        Spacer(Modifier.height(10.dp))

        Text(
            text = hero.title,
            style = StardustyType.HeroDisplay,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(0.65f)
        )

        Spacer(Modifier.height(8.dp))

        Text(
            text = hero.synopsis,
            style = StardustyType.Body,
            maxLines = 3,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(0.56f)
        )

        Spacer(Modifier.height(16.dp))

        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            StardustyPillButton(
                text = if (hero.watchProgressPercent > 0) "Resume" else "Play",
                icon = Icons.Rounded.PlayArrow,
                isPrimary = true,
                onClick = onPlay
            )
            StardustyPillButton(
                text = "Download",
                icon = Icons.Rounded.Download,
                isSelected = true,
                onClick = onDownload
            )
            StardustyPillButton(
                text = "Details",
                icon = Icons.Rounded.Info,
                onClick = onDetails
            )
            if (category.uppercase() == "ALL") {
                StardustyPillButton(
                    text = "Region: $selectedRegion",
                    icon = Icons.Rounded.Public,
                    onClick = onCycleRegion
                )
            }
            StardustyPillButton(
                text = "Sync",
                icon = Icons.Rounded.Refresh,
                onClick = onRefresh
            )
        }
    }
}

@Composable
private fun CategoryFilterBar(
    category: String,
    selectedFilter: String,
    onSelect: (String) -> Unit
) {
    val filters = remember(category) {
        when (category.uppercase()) {
            "MOVIES" -> listOf("All", "Action", "Sci-Fi", "Drama", "Comedy", "Thriller", "Bollywood")
            "SERIES" -> listOf("All", "Drama", "Crime", "Sci-Fi", "Comedy", "Thriller", "K-Drama", "Pakistani")
            "ANIME" -> listOf("All", "Anime", "Bollywood", "South Indian", "Punjabi", "Pakistani", "K-Drama")
            else -> listOf("All")
        }
    }

    LazyRow(
        contentPadding = PaddingValues(horizontal = StardustyDimens.OverscanHorizontal, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(filters) { filter ->
            StardustyPillButton(
                text = filter,
                isSelected = selectedFilter == filter,
                horizontalPadding = 14.dp,
                verticalPadding = 7.dp,
                onClick = { onSelect(filter) }
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun ShelfSection(
    shelf: HomeRowModel.MediaShelf,
    onCardClick: (MediaItem) -> Unit,
    onCardLongPress: (MediaItem) -> Unit,
    onCardFocused: (MediaItem) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp, bottom = 8.dp)
    ) {
        Text(
            text = shelf.title,
            style = StardustyType.ShelfHeader,
            modifier = Modifier.padding(start = StardustyDimens.OverscanHorizontal, bottom = 10.dp)
        )

        LazyRow(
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
                        onClick = { onCardClick(item) },
                        onLongPress = { onCardLongPress(item) },
                        onFocused = { onCardFocused(item) }
                    )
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
    onClick: (OttPlatformItem) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 8.dp)) {
        Text(
            text = title,
            style = StardustyType.ShelfHeader,
            modifier = Modifier.padding(start = StardustyDimens.OverscanHorizontal, bottom = 10.dp)
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = StardustyDimens.OverscanHorizontal),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            items(services, key = { it.id }) { srv ->
                val shape = RoundedCornerShape(12.dp)
                Surface(
                    onClick = { onClick(srv) },
                    modifier = Modifier.width(210.dp).height(88.dp),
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
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun StudioShelfRow(
    title: String,
    studios: List<StudioItem>,
    onClick: (StudioItem) -> Unit
) {
    Column(modifier = Modifier.fillMaxWidth().padding(top = 12.dp, bottom = 8.dp)) {
        Text(
            text = title,
            style = StardustyType.ShelfHeader,
            modifier = Modifier.padding(start = StardustyDimens.OverscanHorizontal, bottom = 10.dp)
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = StardustyDimens.OverscanHorizontal),
            horizontalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            items(studios, key = { it.id }) { studio ->
                val shape = RoundedCornerShape(12.dp)
                Surface(
                    onClick = { onClick(studio) },
                    modifier = Modifier.width(180.dp).height(76.dp),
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
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = StardustyDimens.CardLandscapeWidth),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                items(items, key = { it.id }) { item ->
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

private fun buildRowsForCategory(
    category: String,
    bundle: HomeCatalogBundle,
    continueWatching: List<MediaItem>,
    downloadedMedia: List<MediaItem>,
    selectedRegion: String,
    genreFilter: String
): List<HomeRowModel> {
    fun filterGenre(list: List<MediaItem>): List<MediaItem> {
        if (genreFilter == "All") return list
        return list.filter { item ->
            item.genres.any { it.contains(genreFilter, ignoreCase = true) }
        }
    }

    return when (category.uppercase()) {
        "MOVIES" -> buildList {
            val pool = filterGenre(bundle.popularMovies)
            if (pool.isNotEmpty()) {
                add(HomeRowModel.MediaShelf("movies_pop", "Popular Movies", pool))
                add(HomeRowModel.MediaShelf("movies_top10", "Top 10 Movies", pool.take(10), isTopTen = true))
            }
            val in4k = filterGenre(bundle.newIn4K.filter { it.type == MediaType.MOVIE })
            if (in4k.isNotEmpty()) add(HomeRowModel.MediaShelf("movies_4k", "New in 4K", in4k))
            val action = filterGenre(bundle.actionSciFi.filter { it.type == MediaType.MOVIE })
            if (action.isNotEmpty()) add(HomeRowModel.MediaShelf("movies_action", "Action & Sci-Fi", action))
            val bolly = filterGenre(bundle.bollywood.filter { it.type == MediaType.MOVIE })
            if (bolly.isNotEmpty()) add(HomeRowModel.MediaShelf("movies_bolly", "Bollywood & Hindi Movies", bolly))
        }

        "SERIES" -> buildList {
            val pool = filterGenre(bundle.topRatedSeries)
            if (pool.isNotEmpty()) {
                add(HomeRowModel.MediaShelf("series_top", "Top Rated Series", pool))
                add(HomeRowModel.MediaShelf("series_top10", "Top 10 Series", pool.take(10), isTopTen = true))
            }
            val newEps = filterGenre(bundle.newReleases.filter { it.type == MediaType.SERIES })
            if (newEps.isNotEmpty()) add(HomeRowModel.MediaShelf("series_new", "New Episodes", newEps))
            val pak = filterGenre(bundle.pakistani)
            if (pak.isNotEmpty()) add(HomeRowModel.MediaShelf("series_pak", "Pakistani Dramas", pak))
            val kd = filterGenre(bundle.kdrama)
            if (kd.isNotEmpty()) add(HomeRowModel.MediaShelf("series_kd", "K-Drama", kd))
            val bolly = filterGenre(bundle.bollywood.filter { it.type == MediaType.SERIES })
            if (bolly.isNotEmpty()) add(HomeRowModel.MediaShelf("series_bolly", "Indian Web Series", bolly))
        }

        "ANIME" -> buildList {
            val animePool = filterGenre(bundle.anime)
            if (animePool.isNotEmpty()) {
                add(HomeRowModel.MediaShelf("anime_hits", "Anime Catalog", animePool))
                add(HomeRowModel.MediaShelf("anime_top10", "Top 10 Anime", animePool.take(10), isTopTen = true))
            }
            val bolly = filterGenre(bundle.bollywood)
            if (bolly.isNotEmpty()) add(HomeRowModel.MediaShelf("regional_bolly", "Bollywood & Hindi Cinema", bolly))
            val pak = filterGenre(bundle.pakistani)
            if (pak.isNotEmpty()) add(HomeRowModel.MediaShelf("regional_pak", "Pakistani Drama Serials", pak))
            val kd = filterGenre(bundle.kdrama)
            if (kd.isNotEmpty()) add(HomeRowModel.MediaShelf("regional_kd", "Asian & K-Drama", kd))
        }

        else -> buildList {
            if (continueWatching.isNotEmpty()) {
                add(HomeRowModel.MediaShelf("continue", "Continue Watching", continueWatching, isContinueWatching = true))
            }
            if (downloadedMedia.isNotEmpty()) {
                add(HomeRowModel.MediaShelf("downloaded", "Downloaded & Ready Offline", downloadedMedia))
            }
            if (bundle.top10Today.isNotEmpty()) {
                val topTitle = if (selectedRegion == "Global") "Top 10 Today" else "Top 10 in $selectedRegion Today"
                add(HomeRowModel.MediaShelf("top10", topTitle, bundle.top10Today, isTopTen = true))
            }
            if (bundle.popularMovies.isNotEmpty()) {
                add(HomeRowModel.MediaShelf("pop_movies", "Popular Movies", bundle.popularMovies))
            }
            add(HomeRowModel.ServiceShelf())
            if (bundle.topRatedSeries.isNotEmpty()) {
                add(HomeRowModel.MediaShelf("top_series", "Top Rated Series", bundle.topRatedSeries))
            }
            if (bundle.newIn4K.isNotEmpty()) {
                add(HomeRowModel.MediaShelf("new_4k", "New in 4K", bundle.newIn4K))
            }
            add(HomeRowModel.StudioShelf())
            if (bundle.newReleases.isNotEmpty()) {
                add(HomeRowModel.MediaShelf("new_releases", "New Releases & Episodes", bundle.newReleases))
            }
            if (bundle.bollywood.isNotEmpty()) {
                add(HomeRowModel.MediaShelf("bollywood", "Bollywood & Hindi Cinema", bundle.bollywood))
            }
            if (bundle.pakistani.isNotEmpty()) {
                add(HomeRowModel.MediaShelf("pakistani", "Pakistani Dramas & Cinema", bundle.pakistani))
            }
            if (bundle.kdrama.isNotEmpty()) {
                add(HomeRowModel.MediaShelf("kdrama", "Asian & K-Drama", bundle.kdrama))
            }
            if (bundle.anime.isNotEmpty()) {
                add(HomeRowModel.MediaShelf("anime", "Anime Catalog", bundle.anime))
            }
            if (bundle.actionSciFi.isNotEmpty()) {
                add(HomeRowModel.MediaShelf("action_scifi", "Action & Sci-Fi Thrillers", bundle.actionSciFi))
            }
            if (bundle.sportsDocs.isNotEmpty()) {
                add(HomeRowModel.MediaShelf("sports_docs", "Sports & Documentaries", bundle.sportsDocs))
            }
            if (bundle.comingSoon.isNotEmpty()) {
                add(HomeRowModel.MediaShelf("coming_soon", "Coming Soon", bundle.comingSoon))
            }
        }
    }
}
