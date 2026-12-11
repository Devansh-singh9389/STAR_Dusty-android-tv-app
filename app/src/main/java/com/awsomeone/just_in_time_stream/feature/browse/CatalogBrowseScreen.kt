package com.awsomeone.just_in_time_stream.feature.browse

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import com.awsomeone.just_in_time_stream.ui.components.dpadThrottle
import androidx.compose.runtime.LaunchedEffect
import com.awsomeone.just_in_time_stream.ui.components.LocalIsListScrolling
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.awsomeone.just_in_time_stream.core.network.api.CatalogProjector
import com.awsomeone.just_in_time_stream.core.network.api.CatalogSortOption
import com.awsomeone.just_in_time_stream.core.network.api.CatalogTaxonomy
import com.awsomeone.just_in_time_stream.feature.detail.DownloadOptionsModal
import com.awsomeone.just_in_time_stream.model.MediaItem
import com.awsomeone.just_in_time_stream.model.MediaType
import com.awsomeone.just_in_time_stream.repository.StardustyRepository
import com.awsomeone.just_in_time_stream.ui.components.LandscapeMediaCard
import com.awsomeone.just_in_time_stream.ui.components.MicroBadge
import com.awsomeone.just_in_time_stream.ui.components.QuickContextMenuDialog
import com.awsomeone.just_in_time_stream.ui.components.StardustyPillButton
import com.awsomeone.just_in_time_stream.ui.theme.StardustyColors
import com.awsomeone.just_in_time_stream.ui.theme.StardustyDimens
import com.awsomeone.just_in_time_stream.ui.theme.StardustyType
import java.util.Locale

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun CatalogBrowseScreen(
    tabId: String,
    onOpenDetail: (Long) -> Unit,
    onPlayMedia: (Long) -> Unit
) {
    val allItems by StardustyRepository.catalogItems.collectAsState()
    val isHomeLoading by StardustyRepository.isHomeLoading.collectAsState()
    val isLoadingMore by StardustyRepository.isLoadingMore.collectAsState()
    val currentPage by StardustyRepository.currentPage.collectAsState()
    val myListIds by StardustyRepository.myListIds.collectAsState()

    val normalizedTab = tabId.lowercase(Locale.US)
    val subTabs = remember(normalizedTab) {
        when (normalizedTab) {
            "bollywood" -> listOf("All Indian", "Indian Dramas & Serials", "Hindi Movies", "South Indian", "Punjabi & Regional")
            "pakistani" -> listOf("All Pakistani", "Dramas & Serials", "Lollywood Movies")
            "sports" -> listOf("All Sports", "Cricket Movies & Series", "Kabaddi & Football", "Docs & Biopics")
            else -> emptyList()
        }
    }

    var selectedSubTab by remember(normalizedTab) { mutableStateOf(subTabs.firstOrNull() ?: "All") }
    var selectedSort by remember(normalizedTab) { mutableStateOf(CatalogSortOption.POPULAR) }
    var selectedType by remember(normalizedTab) { mutableStateOf("All") }
    var selectedGenre by remember(normalizedTab) { mutableStateOf("All") }
    var selectedYear by remember(normalizedTab) { mutableStateOf("All") }
    var selectedAzLetter by remember(normalizedTab) { mutableStateOf("ALL") }

    var contextTarget by remember { mutableStateOf<MediaItem?>(null) }
    var downloadTarget by remember { mutableStateOf<MediaItem?>(null) }

    val availableYears = remember(allItems, normalizedTab) {
        val years = allItems
            .asSequence()
            .filter {
                when (normalizedTab) {
                    "movies" -> it.type == MediaType.MOVIE
                    "tv" -> it.type == MediaType.SERIES
                    else -> true
                }
            }
            .mapNotNull { it.year.takeIf { y -> y.length == 4 && y.all(Char::isDigit) } }
            .distinct()
            .sortedDescending()
            .take(20)
            .toList()
        listOf("All") + years
    }

    val availableGenres = remember(allItems, normalizedTab) {
        if (normalizedTab == "movies" || normalizedTab == "tv") {
            CatalogTaxonomy.movieGenreFilterPills
        } else {
            val dynamic = allItems.flatMap { it.genres }
                .distinctBy { it.lowercase(Locale.US) }
                .sorted()
                .take(18)
            listOf("All") + dynamic
        }
    }

    val filteredItems = remember(
        allItems,
        normalizedTab,
        selectedSubTab,
        selectedSort,
        selectedType,
        selectedGenre,
        selectedYear,
        selectedAzLetter
    ) {
        CatalogProjector.projectTabItems(
            tabId = normalizedTab,
            allItems = allItems,
            watchlistIds = myListIds,
            subTab = selectedSubTab,
            sort = selectedSort,
            typeFilter = selectedType,
            genreFilter = selectedGenre,
            yearFilter = selectedYear,
            azLetter = selectedAzLetter
        )
    }

    val showPerTabHero = normalizedTab in setOf(
        "movies", "tv", "bollywood", "anime", "kdrama", "pakistani", "sports"
    )
    val tabHero = remember(normalizedTab, allItems, filteredItems) {
        if (!showPerTabHero) null
        else filteredItems.firstOrNull { !it.isLive && it.catalogStatus != "coming-soon" && it.backgroundImageUrl.isNotBlank() }
            ?: CatalogProjector.buildTabHero(normalizedTab, allItems)
    }

    val gridState = rememberLazyGridState()
    val shouldLoadMore by remember(filteredItems.size) {
        derivedStateOf {
            val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
            filteredItems.size >= 16 &&
                gridState.firstVisibleItemIndex > 0 &&
                lastVisible >= (filteredItems.size - 6)
        }
    }

    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) {
            StardustyRepository.loadMoreCatalog()
        }
    }

    val tabTitle = remember(normalizedTab) {
        when (normalizedTab) {
            "movies" -> "Movies"
            "tv" -> "Series"
            "discover" -> "Discover"
            "bollywood" -> "Bollywood & Indian Cinema"
            "anime" -> "Anime"
            "kdrama" -> "Asian Drama"
            "pakistani" -> "Pakistani"
            "sports" -> "Sports"
            "popular" -> "New & Popular"
            "atoz" -> "A–Z Catalog"
            else -> tabId.replaceFirstChar { it.uppercase() }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(StardustyColors.BgCanvas)
    ) {
        val isListScrollingState = remember { derivedStateOf { gridState.isScrollInProgress } }
        CompositionLocalProvider(LocalIsListScrolling provides isListScrollingState) {
            LazyVerticalGrid(
                state = gridState,
            columns = GridCells.Adaptive(minSize = StardustyDimens.CardLandscapeWidth),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
            contentPadding = PaddingValues(
                start = StardustyDimens.OverscanHorizontal,
                end = StardustyDimens.OverscanHorizontal,
                top = StardustyDimens.OverscanVertical,
                bottom = StardustyDimens.OverscanVertical + 32.dp
            ),
            modifier = Modifier.fillMaxSize().dpadThrottle(150L)
        ) {
            if (tabHero != null) {
                item(key = "tab_hero", span = { GridItemSpan(maxLineSpan) }) {
                    TabHeroCard(
                        tabTitle = tabTitle,
                        hero = tabHero,
                        onPlay = { onPlayMedia(tabHero.id) },
                        onDownload = { downloadTarget = tabHero },
                        onDetails = { onOpenDetail(tabHero.id) }
                    )
                }
            } else {
                item(key = "tab_header", span = { GridItemSpan(maxLineSpan) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(bottom = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(text = tabTitle, style = StardustyType.ScreenTitle)
                        Text(
                            text = "${filteredItems.size} titles · Page $currentPage",
                            style = StardustyType.Caption.copy(color = StardustyColors.AccentRose)
                        )
                    }
                }
            }

            if (subTabs.isNotEmpty()) {
                item(key = "subtabs", span = { GridItemSpan(maxLineSpan) }) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(subTabs) { st ->
                            StardustyPillButton(
                                text = st,
                                isSelected = selectedSubTab == st,
                                horizontalPadding = 14.dp,
                                verticalPadding = 7.dp,
                                onClick = { selectedSubTab = st }
                            )
                        }
                    }
                }
            }

            if (normalizedTab == "atoz") {
                item(key = "az_bar", span = { GridItemSpan(maxLineSpan) }) {
                    val letters = remember { listOf("ALL", "#") + ('A'..'Z').map { it.toString() } }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        items(letters) { letter ->
                            StardustyPillButton(
                                text = letter,
                                isSelected = selectedAzLetter == letter,
                                horizontalPadding = 12.dp,
                                verticalPadding = 6.dp,
                                onClick = { selectedAzLetter = letter }
                            )
                        }
                    }
                }
            }

            if (normalizedTab in setOf("movies", "tv", "discover")) {
                item(key = "sort_year_controls", span = { GridItemSpan(maxLineSpan) }) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        StardustyPillButton(
                            text = "Sort: ${selectedSort.label}",
                            icon = Icons.AutoMirrored.Rounded.Sort,
                            horizontalPadding = 14.dp,
                            verticalPadding = 7.dp,
                            onClick = {
                                val vals = CatalogSortOption.entries
                                selectedSort = vals[(vals.indexOf(selectedSort) + 1) % vals.size]
                            }
                        )
                        if (normalizedTab == "discover") {
                            StardustyPillButton(
                                text = "Type: $selectedType",
                                icon = Icons.Rounded.Category,
                                horizontalPadding = 14.dp,
                                verticalPadding = 7.dp,
                                onClick = {
                                    val types = listOf("All", "Movies", "Series")
                                    selectedType = types[(types.indexOf(selectedType) + 1) % types.size]
                                }
                            )
                            StardustyPillButton(
                                text = "Genre: $selectedGenre",
                                icon = Icons.Rounded.FilterList,
                                horizontalPadding = 14.dp,
                                verticalPadding = 7.dp,
                                onClick = {
                                    val idx = availableGenres.indexOf(selectedGenre)
                                    selectedGenre = availableGenres[(idx + 1) % availableGenres.size]
                                }
                            )
                        }
                        StardustyPillButton(
                            text = "Year: $selectedYear",
                            icon = Icons.Rounded.CalendarMonth,
                            horizontalPadding = 14.dp,
                            verticalPadding = 7.dp,
                            onClick = {
                                val idx = availableYears.indexOf(selectedYear)
                                selectedYear = availableYears[(idx + 1) % availableYears.size]
                            }
                        )
                        Text(
                            text = "${filteredItems.size} titles",
                            style = StardustyType.Caption.copy(color = StardustyColors.TextMuted)
                        )
                    }
                }
            }

            if (normalizedTab == "movies" || normalizedTab == "tv") {
                item(key = "genre_pills", span = { GridItemSpan(maxLineSpan) }) {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(availableGenres) { genre ->
                            StardustyPillButton(
                                text = genre,
                                isSelected = selectedGenre == genre,
                                horizontalPadding = 14.dp,
                                verticalPadding = 7.dp,
                                onClick = { selectedGenre = genre }
                            )
                        }
                    }
                }
            }

            if (filteredItems.isEmpty()) {
                item(key = "empty_state", span = { GridItemSpan(maxLineSpan) }) {
                    Box(
                        modifier = Modifier.fillMaxWidth().height(220.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        if (isHomeLoading || isLoadingMore) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = StardustyColors.AccentRose
                                )
                                Text("Loading live $tabTitle catalog...", style = StardustyType.Body)
                            }
                        } else {
                            StardustyPillButton(
                                text = "No matching items — Load More / Sync",
                                icon = Icons.Rounded.Refresh,
                                onClick = { StardustyRepository.loadMoreCatalog() }
                            )
                        }
                    }
                }
            } else {
                itemsIndexed(
                    items = filteredItems,
                    key = { idx, item -> "${normalizedTab}_${item.id}_$idx" }
                ) { _, item ->
                    LandscapeMediaCard(
                        item = item,
                        onClick = { onOpenDetail(item.id) },
                        onLongPress = { contextTarget = item },
                        onFocused = {}
                    )
                }

                item(key = "load_more_footer", span = { GridItemSpan(maxLineSpan) }) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isLoadingMore) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                strokeWidth = 2.dp,
                                color = StardustyColors.AccentRose
                            )
                            Spacer(Modifier.size(10.dp))
                            Text("Fetching page ${currentPage + 1}...", style = StardustyType.Caption)
                        } else {
                            StardustyPillButton(
                                text = "Load More (Page ${currentPage + 1})",
                                icon = Icons.Rounded.Refresh,
                                onClick = { StardustyRepository.loadMoreCatalog() }
                            )
                        }
                    }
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
            onDownloadOptions = { downloadTarget = target },
            onOpenDetails = { onOpenDetail(target.id) },
            onToggleMyList = { StardustyRepository.toggleMyList(target.id) }
        )
    }

    downloadTarget?.let { target ->
        DownloadOptionsModal(
            item = target,
            episodesToDownload = target.episodes.takeIf { it.isNotEmpty() },
            onDismiss = { downloadTarget = null }
        )
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun TabHeroCard(
    tabTitle: String,
    hero: MediaItem,
    onPlay: () -> Unit,
    onDownload: () -> Unit,
    onDetails: () -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(210.dp)
            .background(StardustyColors.BgCard)
    ) {
        AsyncImage(
            model = hero.backgroundImageUrl.ifBlank { hero.cardImageUrl },
            contentDescription = hero.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            StardustyColors.BgCanvas,
                            StardustyColors.BgCanvas.copy(alpha = 0.78f),
                            Color.Transparent
                        )
                    )
                )
        )
        Column(
            modifier = Modifier
                .align(Alignment.CenterStart)
                .padding(horizontal = 24.dp, vertical = 16.dp)
                .fillMaxWidth(0.68f)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MicroBadge(tabTitle.uppercase(), StardustyColors.AccentRuby, StardustyColors.TextPrimary)
                if (hero.rating.isNotBlank()) {
                    Icon(Icons.Rounded.Star, contentDescription = null, tint = StardustyColors.BadgeGold, modifier = Modifier.size(14.dp))
                }
                Text(
                    text = hero.displayMetadata,
                    style = StardustyType.Caption.copy(color = StardustyColors.TextSecondary)
                )
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = hero.title,
                style = StardustyType.ScreenTitle,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = hero.synopsis,
                style = StardustyType.Caption.copy(color = StardustyColors.TextSecondary),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(Modifier.height(10.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                StardustyPillButton(
                    text = "Play",
                    icon = Icons.Rounded.PlayArrow,
                    isPrimary = true,
                    horizontalPadding = 14.dp,
                    verticalPadding = 7.dp,
                    onClick = onPlay
                )
                StardustyPillButton(
                    text = "Download",
                    icon = Icons.Rounded.Download,
                    horizontalPadding = 14.dp,
                    verticalPadding = 7.dp,
                    onClick = onDownload
                )
                StardustyPillButton(
                    text = "Details",
                    icon = Icons.Rounded.Info,
                    horizontalPadding = 14.dp,
                    verticalPadding = 7.dp,
                    onClick = onDetails
                )
            }
        }
    }
}
