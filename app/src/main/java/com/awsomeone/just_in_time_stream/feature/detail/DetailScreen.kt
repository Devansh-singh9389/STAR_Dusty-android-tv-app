package com.awsomeone.just_in_time_stream.feature.detail

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import com.awsomeone.just_in_time_stream.ui.components.dpadThrottle
import com.awsomeone.just_in_time_stream.ui.components.LocalIsListScrolling
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.awsomeone.just_in_time_stream.model.Episode
import com.awsomeone.just_in_time_stream.model.MediaItem
import com.awsomeone.just_in_time_stream.model.MediaType
import com.awsomeone.just_in_time_stream.repository.StardustyRepository
import com.awsomeone.just_in_time_stream.ui.components.EpisodeCard
import com.awsomeone.just_in_time_stream.ui.components.LandscapeMediaCard
import com.awsomeone.just_in_time_stream.ui.components.MicroBadge
import com.awsomeone.just_in_time_stream.ui.components.StardustyPillButton
import com.awsomeone.just_in_time_stream.ui.theme.StardustyColors
import com.awsomeone.just_in_time_stream.ui.theme.StardustyDimens
import com.awsomeone.just_in_time_stream.ui.theme.StardustyType
import kotlinx.coroutines.launch

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun DetailScreen(
    mediaId: Long,
    onBack: () -> Unit,
    onPlay: (Long, Boolean, Int, Int) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var item by remember(mediaId) { mutableStateOf(StardustyRepository.findMediaById(mediaId)) }
    var isLoadingDetail by remember(mediaId) { mutableStateOf(true) }
    var isLoadingSeason by remember(mediaId) { mutableStateOf(false) }

    LaunchedEffect(mediaId) {
        isLoadingDetail = true
        item = StardustyRepository.loadFullDetail(mediaId)
        isLoadingDetail = false
    }

    val myListIds by StardustyRepository.myListIds.collectAsState()
    val preferredServerId by StardustyRepository.preferredServerId.collectAsState()
    val catalogItems by StardustyRepository.catalogItems.collectAsState()
    val isInMyList = item.id in myListIds

    val seasons = remember(item.episodes, item.seasonCount) {
        val fromEps = item.episodes.map { it.seasonNumber }.distinct()
        val fromCount = if (item.type == MediaType.SERIES && item.seasonCount > 0) {
            (1..item.seasonCount).toList()
        } else emptyList()
        (fromEps + fromCount).distinct().sorted().ifEmpty { listOf(1) }
    }
    var selectedSeason by remember(mediaId) { mutableIntStateOf(seasons.first()) }
    val seasonEpisodes = remember(item.episodes, selectedSeason) {
        item.episodes.filter { it.seasonNumber == selectedSeason }
    }

    // On-demand season loader (Pn) when user picks a season > 6 not yet fetched
    LaunchedEffect(selectedSeason, item.id) {
        if (item.type == MediaType.SERIES && selectedSeason > 0 && seasonEpisodes.isEmpty() && !isLoadingDetail) {
            isLoadingSeason = true
            item = StardustyRepository.loadSeasonEpisodes(item, selectedSeason)
            isLoadingSeason = false
        }
    }

    var isSelectionMode by remember { mutableStateOf(false) }
    var selectedEpisodeIds by remember { mutableStateOf(setOf<Long>()) }
    var showDownloadModal by remember { mutableStateOf(false) }
    var modalEpisodes by remember { mutableStateOf<List<Episode>?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    val playFocusRequester = remember { FocusRequester() }
    LaunchedEffect(mediaId) {
        runCatching { playFocusRequester.requestFocus() }
    }

    val activeServerName = remember(preferredServerId) {
        StardustyRepository.serversList.firstOrNull { it.serverId == preferredServerId }?.serverName
            ?: "VidQueen Auto"
    }

    var backdropUrl by remember(item.id, item.backgroundImageUrl, item.posterImageUrl) {
        mutableStateOf(item.backgroundImageUrl.ifBlank { item.cardImageUrl }.ifBlank { item.posterImageUrl })
    }
    var triedHeal by remember(item.id) { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(StardustyColors.BgCanvas)
    ) {
        if (backdropUrl.isNotBlank()) {
            AsyncImage(
                model = backdropUrl,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                onError = {
                    val posterFallback = item.posterImageUrl
                    if (posterFallback.isNotBlank() && backdropUrl != posterFallback) {
                        backdropUrl = posterFallback
                    } else if (!triedHeal) {
                        triedHeal = true
                        scope.launch {
                            val healed = StardustyRepository.healBrokenImage(item)
                            item = healed
                            backdropUrl = healed.backgroundImageUrl.ifBlank { healed.posterImageUrl }
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(360.dp)
                    .align(Alignment.TopCenter)
            )
        }
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(360.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            StardustyColors.BgCanvas,
                            StardustyColors.BgCanvas.copy(alpha = 0.72f),
                            Color.Transparent
                        )
                    )
                )
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(360.dp)
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color.Transparent,
                            StardustyColors.BgCanvas.copy(alpha = 0.6f),
                            StardustyColors.BgCanvas
                        )
                    )
                )
        )

        val mainListState = rememberLazyListState()
        val isListScrollingState = remember { derivedStateOf { mainListState.isScrollInProgress } }
        CompositionLocalProvider(LocalIsListScrolling provides isListScrollingState) {
            LazyColumn(
                state = mainListState,
                modifier = Modifier.fillMaxSize().dpadThrottle(150L),
                contentPadding = PaddingValues(
                    top = StardustyDimens.OverscanVertical,
                    bottom = StardustyDimens.OverscanVertical + 24.dp
                )
            ) {
            item(key = "detail_hero") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = StardustyDimens.OverscanHorizontal)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        StardustyPillButton(
                            text = "Back",
                            icon = Icons.AutoMirrored.Rounded.ArrowBack,
                            horizontalPadding = 14.dp,
                            verticalPadding = 8.dp,
                            onClick = onBack
                        )
                        if (isLoadingDetail || isLoadingSeason) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                strokeWidth = 2.dp,
                                color = StardustyColors.AccentRose
                            )
                        }
                        statusMessage?.let { msg ->
                            MicroBadge(msg, StardustyColors.BadgeGold, StardustyColors.BgCanvas)
                        }
                    }

                    Spacer(Modifier.height(16.dp))

                    if (item.logoUrl.isNotBlank()) {
                        AsyncImage(
                            model = item.logoUrl,
                            contentDescription = item.title,
                            contentScale = ContentScale.Fit,
                            modifier = Modifier
                                .height(64.dp)
                                .fillMaxWidth(0.45f)
                        )
                    } else {
                        Text(
                            text = item.title,
                            style = StardustyType.HeroDisplay,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.fillMaxWidth(0.70f)
                        )
                    }

                    Spacer(Modifier.height(8.dp))

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (item.rating.isNotBlank()) {
                            Icon(
                                imageVector = Icons.Rounded.Star,
                                contentDescription = null,
                                tint = StardustyColors.BadgeGold,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        Text(
                            text = listOf(item.displayMetadata, item.genres.joinToString(" · "))
                                .filter { it.isNotBlank() }
                                .joinToString(" · "),
                            style = StardustyType.Caption.copy(color = StardustyColors.TextSecondary)
                        )
                        MicroBadge("${item.matchScore}% MATCH", StardustyColors.StatusLive, StardustyColors.BgCanvas)
                        if (item.has4K) MicroBadge("4K HDR", StardustyColors.BadgeGold, StardustyColors.BgCanvas)
                        if (item.hasHindiDub) MicroBadge("MULTI-DUB", StardustyColors.AccentRuby, StardustyColors.TextPrimary)
                    }

                    Spacer(Modifier.height(10.dp))

                    Text(
                        text = item.synopsis,
                        style = StardustyType.Body,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth(0.62f)
                    )

                    Spacer(Modifier.height(18.dp))

                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        StardustyPillButton(
                            text = if (item.watchProgressPercent > 0) "Resume" else "Play Now",
                            icon = Icons.Rounded.PlayArrow,
                            isPrimary = true,
                            onClick = { onPlay(item.id, item.isDownloaded, selectedSeason, 1) },
                            modifier = Modifier.focusRequester(playFocusRequester)
                        )
                        StardustyPillButton(
                            text = if (item.type == MediaType.SERIES) "Download Season" else "Download",
                            icon = Icons.Rounded.Download,
                            isSelected = true,
                            onClick = {
                                modalEpisodes = if (item.type == MediaType.SERIES) seasonEpisodes else null
                                showDownloadModal = true
                            }
                        )
                        StardustyPillButton(
                            text = "Trailer",
                            icon = Icons.Rounded.Movie,
                            onClick = {
                                statusMessage = "Finding official trailer..."
                                scope.launch {
                                    val key = StardustyRepository.resolveTrailerKey(item)
                                    if (key.isNullOrBlank()) {
                                        statusMessage = "No official trailer is available for this title."
                                    } else {
                                        statusMessage = null
                                        val launched = runCatching {
                                            val intent = Intent(
                                                Intent.ACTION_VIEW,
                                                Uri.parse("https://www.youtube.com/watch?v=$key")
                                            )
                                            context.startActivity(intent)
                                        }.isSuccess
                                        if (!launched) {
                                            statusMessage = "Trailer key: $key (No YouTube/browser app found)"
                                        }
                                    }
                                }
                            }
                        )
                        StardustyPillButton(
                            text = if (isInMyList) "In My List" else "My List",
                            icon = if (isInMyList) Icons.Rounded.Check else Icons.Rounded.Add,
                            isSelected = isInMyList,
                            onClick = { StardustyRepository.toggleMyList(item.id) }
                        )
                        StardustyPillButton(
                            text = activeServerName.substringBefore(" ("),
                            icon = Icons.Rounded.Public,
                            onClick = {
                                val servers = StardustyRepository.serversList
                                val nextIdx = (servers.indexOfFirst { it.serverId == preferredServerId } + 1) % servers.size
                                val next = servers[nextIdx]
                                StardustyRepository.setPreferredServer(next.serverId)
                                statusMessage = "Server: ${next.serverName}"
                            }
                        )
                    }
                }
            }

            if (item.type == MediaType.SERIES && (item.episodes.isNotEmpty() || item.seasonCount > 0)) {
                item(key = "episodes_header") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(
                                start = StardustyDimens.OverscanHorizontal,
                                end = StardustyDimens.OverscanHorizontal,
                                top = 26.dp,
                                bottom = 12.dp
                            )
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Episodes",
                                style = StardustyType.ShelfHeader,
                                modifier = Modifier.padding(end = 8.dp)
                            )
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                items(seasons) { seasonNum ->
                                    StardustyPillButton(
                                        text = "Season $seasonNum",
                                        isSelected = selectedSeason == seasonNum,
                                        horizontalPadding = 14.dp,
                                        verticalPadding = 8.dp,
                                        onClick = {
                                            selectedSeason = seasonNum
                                            selectedEpisodeIds = emptySet()
                                        }
                                    )
                                }
                            }
                            StardustyPillButton(
                                text = if (isSelectionMode) {
                                    if (selectedEpisodeIds.isEmpty()) "Done" else "Download (${selectedEpisodeIds.size})"
                                } else {
                                    "Select Multiple"
                                },
                                icon = Icons.Rounded.Checklist,
                                isSelected = isSelectionMode,
                                horizontalPadding = 14.dp,
                                verticalPadding = 8.dp,
                                onClick = {
                                    if (isSelectionMode && selectedEpisodeIds.isNotEmpty()) {
                                        modalEpisodes = seasonEpisodes.filter { it.id in selectedEpisodeIds }
                                        showDownloadModal = true
                                        isSelectionMode = false
                                    } else {
                                        isSelectionMode = !isSelectionMode
                                        selectedEpisodeIds = emptySet()
                                    }
                                }
                            )
                        }
                    }
                }

                item(key = "episodes_row") {
                    if (seasonEpisodes.isEmpty() && isLoadingSeason) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = StardustyDimens.OverscanHorizontal, vertical = 20.dp)
                        ) {
                            Text("Loading Season $selectedSeason episodes...", style = StardustyType.Caption)
                        }
                    } else {
                        val episodesListState = rememberLazyListState()
                        val parentIsScrollingState = LocalIsListScrolling.current
                        val isEpisodesScrollingState = remember { derivedStateOf { parentIsScrollingState.value || episodesListState.isScrollInProgress } }
                        CompositionLocalProvider(LocalIsListScrolling provides isEpisodesScrollingState) {
                            LazyRow(
                                state = episodesListState,
                                modifier = Modifier.dpadThrottle(150L),
                                contentPadding = PaddingValues(horizontal = StardustyDimens.OverscanHorizontal),
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                itemsIndexed(seasonEpisodes, key = { idx, ep -> "ep_${ep.seasonNumber}_${ep.episodeNumber}_${ep.id}_$idx" }) { _, ep ->
                                    EpisodeCard(
                                        episode = ep,
                                        isSelectionMode = isSelectionMode,
                                        isSelectedForBatch = ep.id in selectedEpisodeIds,
                                        onClick = {
                                            if (isSelectionMode) {
                                                selectedEpisodeIds = if (ep.id in selectedEpisodeIds) {
                                                    selectedEpisodeIds - ep.id
                                                } else {
                                                    selectedEpisodeIds + ep.id
                                                }
                                            } else {
                                                onPlay(item.id, ep.isDownloaded, ep.seasonNumber, ep.episodeNumber)
                                            }
                                        }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "related_header") {
                Text(
                    text = "More Like This",
                    style = StardustyType.ShelfHeader,
                    modifier = Modifier.padding(
                        start = StardustyDimens.OverscanHorizontal,
                        top = 24.dp,
                        bottom = 10.dp
                    )
                )
            }

            item(key = "related_row") {
                val related = remember(item.id, catalogItems) {
                    val itemGenres = item.genres.map { it.lowercase() }.toSet()
                    catalogItems
                        .asSequence()
                        .filter { it.id != item.id && !it.isLive && it.catalogStatus != "coming-soon" }
                        .sortedWith(
                            compareByDescending<MediaItem> { cand ->
                                cand.genres.count { it.lowercase() in itemGenres } +
                                    if (cand.category.isNotBlank() && cand.category == item.category) 2 else 0
                            }
                                .thenByDescending { it.matchScore }
                                .thenByDescending { it.popularity }
                        )
                        .take(12)
                        .toList()
                }
                LazyRow(
                    contentPadding = PaddingValues(horizontal = StardustyDimens.OverscanHorizontal),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    itemsIndexed(related, key = { idx, rel -> "rel_${rel.id}_$idx" }) { _, rel ->
                        LandscapeMediaCard(
                            item = rel,
                            onClick = { onPlay(rel.id, rel.isDownloaded, 1, 1) },
                            onLongPress = {},
                            onFocused = {}
                        )
                    }
                }
            }
        }
    }
}

    if (showDownloadModal) {
        DownloadOptionsModal(
            item = item,
            episodesToDownload = modalEpisodes,
            onDismiss = { showDownloadModal = false }
        )
    }
}
