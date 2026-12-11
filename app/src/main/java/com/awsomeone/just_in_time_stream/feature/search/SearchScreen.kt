package com.awsomeone.just_in_time_stream.feature.search

import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import com.awsomeone.just_in_time_stream.ui.components.dpadThrottle
import com.awsomeone.just_in_time_stream.ui.components.LocalIsListScrolling
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.FilterList
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Mic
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import com.awsomeone.just_in_time_stream.core.network.api.CatalogTaxonomy
import com.awsomeone.just_in_time_stream.core.network.api.SearchSortOption
import com.awsomeone.just_in_time_stream.feature.detail.DownloadOptionsModal
import com.awsomeone.just_in_time_stream.model.MediaItem
import com.awsomeone.just_in_time_stream.repository.StardustyRepository
import com.awsomeone.just_in_time_stream.ui.components.LandscapeMediaCard
import com.awsomeone.just_in_time_stream.ui.components.QuickContextMenuDialog
import com.awsomeone.just_in_time_stream.ui.components.StardustyPillButton
import com.awsomeone.just_in_time_stream.ui.theme.StardustyColors
import com.awsomeone.just_in_time_stream.ui.theme.StardustyDimens
import com.awsomeone.just_in_time_stream.ui.theme.StardustyType
import kotlinx.coroutines.delay

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun SearchScreen(
    onOpenDetail: (Long) -> Unit,
    onPlayMedia: (Long) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var selectedType by remember { mutableStateOf("All") }
    var selectedGenre by remember { mutableStateOf("All") }
    var selectedSort by remember { mutableStateOf(SearchSortOption.RELEVANCE) }
    var inputFocused by remember { mutableStateOf(false) }
    var voiceStatus by remember { mutableStateOf<String?>(null) }

    var results by remember { mutableStateOf<List<MediaItem>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }

    var contextTarget by remember { mutableStateOf<MediaItem?>(null) }
    var downloadTarget by remember { mutableStateOf<MediaItem?>(null) }
    val myListIds by StardustyRepository.myListIds.collectAsState()
    val recentSearches by StardustyRepository.recentSearches.collectAsState()
    val catalogItems by StardustyRepository.catalogItems.collectAsState()

    // Exact 260 ms debounce + instant local + 3-source parallel remote search
    LaunchedEffect(query, selectedType, selectedGenre, selectedSort, catalogItems.size) {
        if (query.trim().length >= 2) {
            delay(260L)
        }
        isSearching = true
        results = StardustyRepository.searchCatalog(
            query = query,
            typeFilter = selectedType,
            genreFilter = selectedGenre,
            sort = selectedSort
        )
        isSearching = false
    }

    val voiceLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
            if (!spoken.isNullOrBlank()) {
                query = spoken
                StardustyRepository.recordRecentSearch(spoken)
                voiceStatus = null
            }
        }
    }

    val types = remember {
        listOf("All", "Movies", "Series", "Sports", "Anime", "K-Drama", "Bollywood", "Pakistani", "Downloaded Only")
    }
    val genres = CatalogTaxonomy.movieGenreFilterPills

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StardustyColors.BgCanvas)
            .padding(
                horizontal = StardustyDimens.OverscanHorizontal,
                vertical = StardustyDimens.OverscanVertical
            )
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            StardustyPillButton(
                text = "Voice Search",
                icon = Icons.Rounded.Mic,
                isPrimary = true,
                onClick = {
                    runCatching {
                        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                            putExtra(RecognizerIntent.EXTRA_PROMPT, "Say a movie, series, or anime...")
                        }
                        voiceLauncher.launch(intent)
                    }.onFailure {
                        voiceStatus = "Voice recognizer unavailable on this device — use D-pad keyboard"
                    }
                }
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .height(44.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(if (inputFocused) StardustyColors.BgCardHover else StardustyColors.BgCard)
                    .border(
                        width = if (inputFocused) 2.5.dp else 1.dp,
                        color = if (inputFocused) StardustyColors.AccentRose else StardustyColors.AccentRose.copy(alpha = 0.25f),
                        shape = RoundedCornerShape(22.dp)
                    )
                    .padding(horizontal = 18.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = "Search TMDB, Cinemeta & live catalog (fuzzy & Roman numerals)...",
                        style = StardustyType.Body.copy(color = StardustyColors.TextMuted)
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = StardustyType.Body.copy(color = StardustyColors.TextPrimary),
                    cursorBrush = SolidColor(StardustyColors.AccentRuby),
                    modifier = Modifier
                        .fillMaxWidth()
                        .onFocusChanged { inputFocused = it.isFocused }
                )
            }

            if (query.isNotEmpty()) {
                StardustyPillButton(
                    text = "Clear",
                    icon = Icons.Rounded.Clear,
                    horizontalPadding = 12.dp,
                    verticalPadding = 8.dp,
                    onClick = { query = "" }
                )
            }
        }

        voiceStatus?.let { msg ->
            Spacer(Modifier.height(6.dp))
            Text(text = msg, style = StardustyType.Caption.copy(color = StardustyColors.BadgeGold))
        }

        if (recentSearches.isNotEmpty() && query.isBlank()) {
            Spacer(Modifier.height(10.dp))
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                item(key = "recent_label") {
                    Text("Recent:", style = StardustyType.Caption.copy(color = StardustyColors.TextMuted))
                }
                items(recentSearches, key = { it }) { item ->
                    StardustyPillButton(
                        text = item,
                        icon = Icons.Rounded.History,
                        horizontalPadding = 12.dp,
                        verticalPadding = 6.dp,
                        onClick = { query = item }
                    )
                }
                item(key = "clear_recent") {
                    StardustyPillButton(
                        text = "Clear History",
                        icon = Icons.Rounded.Clear,
                        horizontalPadding = 10.dp,
                        verticalPadding = 6.dp,
                        onClick = { StardustyRepository.clearRecentSearches() }
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))

        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(types) { t ->
                StardustyPillButton(
                    text = t,
                    isSelected = selectedType == t,
                    horizontalPadding = 14.dp,
                    verticalPadding = 7.dp,
                    onClick = {
                        selectedType = when (t) {
                            "K-Drama" -> "K-Drama"
                            else -> t
                        }
                    }
                )
            }
        }

        Spacer(Modifier.height(8.dp))

        Row(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StardustyPillButton(
                text = "Sort: ${selectedSort.label}",
                icon = Icons.AutoMirrored.Rounded.Sort,
                horizontalPadding = 12.dp,
                verticalPadding = 6.dp,
                onClick = {
                    val vals = SearchSortOption.entries
                    selectedSort = vals[(vals.indexOf(selectedSort) + 1) % vals.size]
                }
            )
            StardustyPillButton(
                text = "Genre: $selectedGenre",
                icon = Icons.Rounded.FilterList,
                horizontalPadding = 12.dp,
                verticalPadding = 6.dp,
                onClick = {
                    val idx = genres.indexOf(selectedGenre)
                    selectedGenre = genres[(idx + 1) % genres.size]
                }
            )
        }

        Spacer(Modifier.height(12.dp))

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.padding(bottom = 10.dp)
        ) {
            Text(
                text = "RESULTS (${results.size})",
                style = StardustyType.MicroBadge.copy(color = StardustyColors.AccentRose)
            )
            if (isSearching) {
                CircularProgressIndicator(
                    modifier = Modifier.size(14.dp),
                    strokeWidth = 2.dp,
                    color = StardustyColors.AccentRose
                )
            }
        }

        if (!isSearching && results.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No matching titles for \"$query\" in $selectedType.",
                    style = StardustyType.Body.copy(color = StardustyColors.TextMuted)
                )
            }
        } else {
            val gridState = rememberLazyGridState()
            val isListScrollingState = remember { derivedStateOf { gridState.isScrollInProgress } }
            CompositionLocalProvider(LocalIsListScrolling provides isListScrollingState) {
                LazyVerticalGrid(
                    state = gridState,
                    modifier = Modifier.fillMaxSize().dpadThrottle(150L),
                    columns = GridCells.Adaptive(minSize = StardustyDimens.CardLandscapeWidth),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    itemsIndexed(results, key = { idx, item -> "search_${item.id}_$idx" }) { _, item ->
                        LandscapeMediaCard(
                            item = item,
                            onClick = {
                                if (query.trim().length >= 2) {
                                    StardustyRepository.recordRecentSearch(query)
                                }
                                onOpenDetail(item.id)
                            },
                            onLongPress = { contextTarget = item },
                            onFocused = {}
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
