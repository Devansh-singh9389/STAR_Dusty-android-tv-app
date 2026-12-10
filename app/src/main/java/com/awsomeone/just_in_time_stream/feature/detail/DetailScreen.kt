package com.awsomeone.just_in_time_stream.feature.detail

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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.awsomeone.just_in_time_stream.model.Episode
import com.awsomeone.just_in_time_stream.model.MediaType
import com.awsomeone.just_in_time_stream.repository.StardustyRepository
import com.awsomeone.just_in_time_stream.ui.components.EpisodeCard
import com.awsomeone.just_in_time_stream.ui.components.LandscapeMediaCard
import com.awsomeone.just_in_time_stream.ui.components.MicroBadge
import com.awsomeone.just_in_time_stream.ui.components.StardustyPillButton
import com.awsomeone.just_in_time_stream.ui.theme.StardustyColors
import com.awsomeone.just_in_time_stream.ui.theme.StardustyDimens
import com.awsomeone.just_in_time_stream.ui.theme.StardustyType

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun DetailScreen(
    mediaId: Long,
    onBack: () -> Unit,
    onPlay: (Long, Boolean, Int, Int) -> Unit
) {
    var item by remember(mediaId) { mutableStateOf(StardustyRepository.findMediaById(mediaId)) }
    var isLoadingDetail by remember(mediaId) { mutableStateOf(true) }

    LaunchedEffect(mediaId) {
        isLoadingDetail = true
        item = StardustyRepository.loadFullDetail(mediaId)
        isLoadingDetail = false
    }

    val myListIds by StardustyRepository.myListIds.collectAsState()
    val preferredServerId by StardustyRepository.preferredServerId.collectAsState()
    val homeBundle by StardustyRepository.homeCatalog.collectAsState()
    val isInMyList = item.id in myListIds

    val seasons = remember(item.episodes) {
        item.episodes.map { it.seasonNumber }.distinct().sorted().ifEmpty { listOf(1) }
    }
    var selectedSeason by remember(seasons) { mutableIntStateOf(seasons.first()) }
    val seasonEpisodes = remember(item.episodes, selectedSeason) {
        item.episodes.filter { it.seasonNumber == selectedSeason }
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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(StardustyColors.BgCanvas)
    ) {
        AsyncImage(
            model = item.backgroundImageUrl.ifBlank { item.cardImageUrl },
            contentDescription = item.title,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxWidth()
                .height(360.dp)
                .align(Alignment.TopCenter)
        )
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

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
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
                        if (isLoadingDetail) {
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
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = StardustyColors.BadgeGold,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "${item.rating}  ·  ${item.year}  ·  ${item.duration}  ·  ${item.ageRating}  ·  ${item.genres.joinToString(" · ")}",
                            style = StardustyType.Caption.copy(color = StardustyColors.TextSecondary)
                        )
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
                                statusMessage = "Trailers have not been implemented yet"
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

            if (item.type == MediaType.SERIES && item.episodes.isNotEmpty()) {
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
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = StardustyDimens.OverscanHorizontal),
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        items(seasonEpisodes, key = { it.id }) { ep ->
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
                val related = remember(item.id, homeBundle) {
                    (homeBundle.popularMovies + homeBundle.topRatedSeries)
                        .filter { it.id != item.id }
                        .take(12)
                }
                LazyRow(
                    contentPadding = PaddingValues(horizontal = StardustyDimens.OverscanHorizontal),
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    items(related, key = { it.id }) { rel ->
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

    if (showDownloadModal) {
        DownloadOptionsModal(
            item = item,
            episodesToDownload = modalEpisodes,
            onDismiss = { showDownloadModal = false }
        )
    }
}
