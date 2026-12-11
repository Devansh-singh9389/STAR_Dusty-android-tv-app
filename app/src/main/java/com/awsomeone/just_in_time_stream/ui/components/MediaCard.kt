package com.awsomeone.just_in_time_stream.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Downloading
import androidx.compose.material.icons.rounded.Star
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Icon
import androidx.tv.material3.Surface
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.awsomeone.just_in_time_stream.model.Episode
import com.awsomeone.just_in_time_stream.model.MediaItem
import com.awsomeone.just_in_time_stream.ui.theme.StardustyColors
import com.awsomeone.just_in_time_stream.ui.theme.StardustyDimens
import com.awsomeone.just_in_time_stream.ui.theme.StardustyType

val LocalIsListScrolling = compositionLocalOf<State<Boolean>> { mutableStateOf(false) }

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun LandscapeMediaCard(
    item: MediaItem,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
    onFocused: () -> Unit,
    show4KBadge: Boolean = false,
    isScrolling: Boolean = false,
    modifier: Modifier = Modifier
) {
    var isImageLoaded by remember(item.cardImageUrl) { mutableStateOf(false) }
    val isScrollingState = LocalIsListScrolling.current.value || isScrolling
    val imageModel = if (isImageLoaded || !isScrollingState) item.cardImageUrl else null

    var isFocused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(10.dp)

    Surface(
        onClick = onClick,
        modifier = modifier
            .width(StardustyDimens.CardLandscapeWidth)
            .height(StardustyDimens.CardLandscapeHeight)
            .onFocusChanged {
                isFocused = it.isFocused
                if (it.isFocused) onFocused()
            }
            .dpadLongPressHandler(onLongPress),
        shape = ClickableSurfaceDefaults.shape(shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = StardustyColors.BgCard,
            focusedContainerColor = StardustyColors.BgCardHover
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                BorderStroke(1.dp, StardustyColors.AccentRose.copy(alpha = 0.16f)),
                shape = shape
            ),
            focusedBorder = Border(
                BorderStroke(2.5.dp, StardustyColors.AccentRose),
                shape = shape
            )
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.07f)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            AsyncImage(
                model = imageModel,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                onSuccess = { isImageLoaded = true },
                modifier = Modifier.fillMaxSize()
            )

            // Dual gradient scrim for 10-foot legibility (optimized for overdraw)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .fillMaxWidth()
                    .fillMaxHeight(0.5f)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(
                                Color.Transparent,
                                StardustyColors.BgCanvas.copy(alpha = 0.94f)
                            )
                        )
                    )
            )

            // Top-right status badges
            Row(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                if (item.isDownloaded) {
                    MicroBadge("OFFLINE", StardustyColors.StatusLive, StardustyColors.BgCanvas)
                }
                if (show4KBadge || item.has4K) {
                    MicroBadge("4K", StardustyColors.BadgeGold, StardustyColors.BgCanvas)
                }
            }

            // Top-left status / source badge
            val topLeftBadge = item.badge?.takeIf { it.isNotBlank() }?.uppercase()
                ?: when {
                    item.isComingSoon || item.catalogStatus == "coming-soon" -> "COMING SOON"
                    item.isNewEpisode || item.catalogStatus == "new-episode" -> "NEW EP"
                    else -> null
                }
            if (topLeftBadge != null) {
                MicroBadge(
                    text = topLeftBadge,
                    containerColor = when (topLeftBadge) {
                        "COMING SOON" -> StardustyColors.BadgeGold
                        "VERIFIED STREAM" -> StardustyColors.StatusLive
                        else -> StardustyColors.AccentRuby
                    },
                    contentColor = if (topLeftBadge == "COMING SOON" || topLeftBadge == "VERIFIED STREAM") {
                        StardustyColors.BgCanvas
                    } else {
                        StardustyColors.TextPrimary
                    },
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(6.dp)
                )
            }

            // Bottom title, metadata & progress
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                Text(
                    text = item.title,
                    style = StardustyType.CardTitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (item.rating.isNotBlank()) {
                        Icon(
                            imageVector = Icons.Rounded.Star,
                            contentDescription = null,
                            tint = StardustyColors.BadgeGold,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                    Text(
                        text = item.displayMetadata,
                        style = StardustyType.Caption,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                if (item.watchProgressPercent > 0) {
                    Spacer(Modifier.height(5.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(3.5.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(StardustyColors.BgElevated)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(item.watchProgressPercent.coerceIn(0, 100) / 100f)
                                .fillMaxHeight()
                                .background(StardustyColors.AccentRuby)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun TopTenPosterCard(
    rank: Int,
    item: MediaItem,
    onClick: () -> Unit,
    onLongPress: () -> Unit,
    onFocused: () -> Unit,
    isScrolling: Boolean = false,
    modifier: Modifier = Modifier
) {
    val url = item.posterImageUrl.ifBlank { item.cardImageUrl }
    var isImageLoaded by remember(url) { mutableStateOf(false) }
    val isScrollingState = LocalIsListScrolling.current.value || isScrolling
    val imageModel = if (isImageLoaded || !isScrollingState) url else null

    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = modifier
            .width(StardustyDimens.CardTopTenWidth + 32.dp)
            .height(StardustyDimens.CardTopTenHeight),
        contentAlignment = Alignment.BottomEnd
    ) {
        // Oversized Rank Numeral on left
        Text(
            text = rank.toString(),
            fontSize = 92.sp,
            fontWeight = FontWeight.Black,
            color = StardustyColors.BgElevated.copy(alpha = 0.92f),
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(bottom = 0.dp)
        )

        Surface(
            onClick = onClick,
            modifier = Modifier
                .width(StardustyDimens.CardTopTenWidth)
                .height(StardustyDimens.CardTopTenHeight)
                .onFocusChanged { if (it.isFocused) onFocused() }
                .dpadLongPressHandler(onLongPress),
            shape = ClickableSurfaceDefaults.shape(shape),
            colors = ClickableSurfaceDefaults.colors(
                containerColor = StardustyColors.BgCard,
                focusedContainerColor = StardustyColors.BgCardHover
            ),
            border = ClickableSurfaceDefaults.border(
                border = Border(
                    BorderStroke(1.dp, StardustyColors.AccentRose.copy(alpha = 0.16f)),
                    shape = shape
                ),
                focusedBorder = Border(
                    BorderStroke(2.5.dp, StardustyColors.AccentRose),
                    shape = shape
                )
            ),
            scale = ClickableSurfaceDefaults.scale(focusedScale = 1.07f)
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                AsyncImage(
                    model = imageModel,
                    contentDescription = item.title,
                    contentScale = ContentScale.Crop,
                    onSuccess = { isImageLoaded = true },
                    modifier = Modifier.fillMaxSize()
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .fillMaxHeight(0.5f)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color.Transparent, StardustyColors.BgCanvas.copy(alpha = 0.88f))
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(8.dp)
                ) {
                    Text(
                        text = item.title,
                        style = StardustyType.CardTitle,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = listOfNotNull(
                            item.rating.takeIf { it.isNotBlank() }?.let { "$it ★" },
                            item.year.takeIf { it.isNotBlank() }
                        )
                            .joinToString(" · "),
                        style = StardustyType.Caption,
                        maxLines = 1
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun EpisodeCard(
    episode: Episode,
    isSelectionMode: Boolean,
    isSelectedForBatch: Boolean,
    onClick: () -> Unit,
    isScrolling: Boolean = false,
    modifier: Modifier = Modifier
) {
    var isImageLoaded by remember(episode.thumbnailUrl) { mutableStateOf(false) }
    val isScrollingState = LocalIsListScrolling.current.value || isScrolling
    val imageModel = if (isImageLoaded || !isScrollingState) episode.thumbnailUrl else null

    val shape = RoundedCornerShape(10.dp)
    Surface(
        onClick = onClick,
        modifier = modifier
            .width(340.dp)
            .height(StardustyDimens.CardEpisodeThumbHeight + 16.dp),
        shape = ClickableSurfaceDefaults.shape(shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (isSelectedForBatch) StardustyColors.BgElevated else StardustyColors.BgCard,
            focusedContainerColor = StardustyColors.BgCardHover
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(
                BorderStroke(
                    width = if (isSelectedForBatch) 2.dp else 1.dp,
                    color = if (isSelectedForBatch) StardustyColors.AccentRuby else StardustyColors.AccentRose.copy(alpha = 0.16f)
                ),
                shape = shape
            ),
            focusedBorder = Border(
                BorderStroke(2.5.dp, StardustyColors.AccentRose),
                shape = shape
            )
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.04f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(StardustyDimens.CardEpisodeThumbWidth)
                    .height(StardustyDimens.CardEpisodeThumbHeight)
                    .clip(RoundedCornerShape(8.dp))
                    .background(StardustyColors.BgSurface)
            ) {
                AsyncImage(
                    model = imageModel,
                    contentDescription = episode.title,
                    contentScale = ContentScale.Crop,
                    onSuccess = { isImageLoaded = true },
                    modifier = Modifier.fillMaxSize()
                )
                if (episode.watchProgressPercent > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth()
                            .height(3.dp)
                            .background(StardustyColors.BgElevated)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(episode.watchProgressPercent / 100f)
                                .fillMaxHeight()
                                .background(StardustyColors.AccentRuby)
                        )
                    }
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "E${episode.episodeNumber} · ${episode.title}",
                    style = StardustyType.CardTitle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(4.dp))
                Text(
                    text = episode.synopsis.ifBlank { "Season ${episode.seasonNumber} Episode ${episode.episodeNumber}" },
                    style = StardustyType.Caption,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = episode.duration,
                        style = StardustyType.Caption.copy(color = StardustyColors.TextSecondary)
                    )
                    when {
                        isSelectionMode -> {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = if (isSelectedForBatch) StardustyColors.AccentRuby else StardustyColors.TextMuted,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        episode.isDownloaded -> {
                            Icon(
                                imageVector = Icons.Rounded.DownloadForOffline,
                                contentDescription = null,
                                tint = StardustyColors.StatusLive,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "1080p",
                                style = StardustyType.MicroBadge.copy(color = StardustyColors.StatusLive)
                            )
                        }
                        episode.downloadProgress in 1..99 -> {
                            Icon(
                                imageVector = Icons.Rounded.Downloading,
                                contentDescription = null,
                                tint = StardustyColors.BadgeGold,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "${episode.downloadProgress}%",
                                style = StardustyType.MicroBadge.copy(color = StardustyColors.BadgeGold)
                            )
                        }
                    }
                }
            }
        }
    }
}
