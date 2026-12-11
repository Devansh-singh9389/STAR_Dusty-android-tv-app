package com.awsomeone.just_in_time_stream.feature.downloads

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Eject
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.derivedStateOf
import com.awsomeone.just_in_time_stream.ui.components.dpadThrottle
import androidx.compose.runtime.collectAsState
import com.awsomeone.just_in_time_stream.ui.components.LocalIsListScrolling
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Text
import coil3.compose.AsyncImage
import com.awsomeone.just_in_time_stream.model.DownloadItem
import com.awsomeone.just_in_time_stream.model.DownloadStatus
import com.awsomeone.just_in_time_stream.repository.StardustyRepository
import com.awsomeone.just_in_time_stream.ui.components.MicroBadge
import com.awsomeone.just_in_time_stream.ui.components.StardustyPillButton
import com.awsomeone.just_in_time_stream.ui.theme.StardustyColors
import com.awsomeone.just_in_time_stream.ui.theme.StardustyDimens
import com.awsomeone.just_in_time_stream.ui.theme.StardustyType

private enum class VaultFilter(val label: String) {
    ALL("All"),
    DOWNLOADING("Downloading"),
    READY("Ready"),
    WATCHED("Watched")
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun OfflineVaultScreen(
    onPlayOffline: (Long) -> Unit
) {
    val queue by StardustyRepository.downloadQueue.collectAsState()
    val storages by StardustyRepository.storageTargets.collectAsState()
    var filter by remember { mutableStateOf(VaultFilter.ALL) }

    val activeCount = queue.count { it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.PAUSED }
    val readyCount = queue.count { it.status == DownloadStatus.READY }
    val watchedCount = queue.count { it.status == DownloadStatus.WATCHED }
    val anyDownloading = queue.any { it.status == DownloadStatus.DOWNLOADING }

    val filtered = remember(queue, filter) {
        when (filter) {
            VaultFilter.ALL -> queue
            VaultFilter.DOWNLOADING -> queue.filter { it.status == DownloadStatus.DOWNLOADING || it.status == DownloadStatus.PAUSED }
            VaultFilter.READY -> queue.filter { it.status == DownloadStatus.READY }
            VaultFilter.WATCHED -> queue.filter { it.status == DownloadStatus.WATCHED }
        }
    }

    val usbStorage = storages.firstOrNull { it.isUsb }
    val primaryStorage = storages.firstOrNull { it.isMounted }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StardustyColors.BgCanvas)
            .padding(
                horizontal = StardustyDimens.OverscanHorizontal,
                vertical = StardustyDimens.OverscanVertical
            )
    ) {
        // Header + Storage Meter
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text("Offline Vault", style = StardustyType.ScreenTitle)
                Text(
                    text = "Zero-network playback across Internal & USB storage",
                    style = StardustyType.Caption
                )
            }
            primaryStorage?.let { st ->
                Row(
                    modifier = Modifier
                        .clip(RoundedCornerShape(12.dp))
                        .background(StardustyColors.BgSurface)
                        .padding(horizontal = 14.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    MicroBadge(
                        text = if (st.isUsb) "USB MOUNTED" else "INTERNAL",
                        containerColor = StardustyColors.StatusLive,
                        contentColor = StardustyColors.BgCanvas
                    )
                    Text(
                        text = "${st.label}: ${st.freeGb} GB free",
                        style = StardustyType.CardTitle
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        // Filter Tabs & Quick Batch Actions
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            VaultFilter.entries.forEach { tab ->
                val count = when (tab) {
                    VaultFilter.ALL -> queue.size
                    VaultFilter.DOWNLOADING -> activeCount
                    VaultFilter.READY -> readyCount
                    VaultFilter.WATCHED -> watchedCount
                }
                StardustyPillButton(
                    text = "${tab.label} ($count)",
                    isSelected = filter == tab,
                    horizontalPadding = 14.dp,
                    verticalPadding = 8.dp,
                    onClick = { filter = tab }
                )
            }
            Spacer(Modifier.weight(1f))
            StardustyPillButton(
                text = if (anyDownloading) "Pause All" else "Resume All",
                icon = if (anyDownloading) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                horizontalPadding = 12.dp,
                verticalPadding = 8.dp,
                onClick = { StardustyRepository.togglePauseAll() }
            )
            StardustyPillButton(
                text = "Clean Watched ($watchedCount)",
                icon = Icons.Rounded.CleaningServices,
                horizontalPadding = 12.dp,
                verticalPadding = 8.dp,
                onClick = { StardustyRepository.cleanWatchedDownloads() }
            )
            if (usbStorage?.isMounted == true) {
                StardustyPillButton(
                    text = "Eject USB",
                    icon = Icons.Rounded.Eject,
                    horizontalPadding = 12.dp,
                    verticalPadding = 8.dp,
                    onClick = { StardustyRepository.ejectUsbStorage() }
                )
            }
        }

        Spacer(Modifier.height(18.dp))

        if (filtered.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = "No downloads in this filter.",
                    style = StardustyType.Body.copy(color = StardustyColors.TextMuted)
                )
            }
        } else {
            val listState = rememberLazyListState()
            val isListScrollingState = remember { derivedStateOf { listState.isScrollInProgress } }
            CompositionLocalProvider(LocalIsListScrolling provides isListScrollingState) {
                LazyColumn(
                    state = listState,
                    modifier = Modifier.dpadThrottle(150L),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    contentPadding = PaddingValues(bottom = 24.dp)
                ) {
                    items(filtered, key = { it.id }) { dl ->
                        VaultDownloadRow(
                            item = dl,
                            onPlay = { onPlayOffline(dl.mediaId) },
                            onTogglePause = { StardustyRepository.togglePauseItem(dl.id) },
                            onMoveToTop = { StardustyRepository.moveToTop(dl.id) },
                            onRemove = { StardustyRepository.cancelOrDeleteDownload(dl.id) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun VaultDownloadRow(
    item: DownloadItem,
    onPlay: () -> Unit,
    onTogglePause: () -> Unit,
    onMoveToTop: () -> Unit,
    onRemove: () -> Unit
) {
    var isImageLoaded by remember(item.thumbnailUrl) { mutableStateOf(false) }
    val parentIsScrollingState = LocalIsListScrolling.current
    val imageModel = if (isImageLoaded || !parentIsScrollingState.value) item.thumbnailUrl else null

    val isActive = item.status == DownloadStatus.DOWNLOADING || item.status == DownloadStatus.PAUSED
    val shape = RoundedCornerShape(12.dp)

    Surface(
        shape = shape,
        colors = SurfaceDefaults.colors(containerColor = StardustyColors.BgCard),
        border = Border(BorderStroke(1.dp, StardustyColors.AccentRose.copy(alpha = 0.16f)), shape = shape),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            AsyncImage(
                model = imageModel,
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                onSuccess = { isImageLoaded = true },
                modifier = Modifier
                    .width(144.dp)
                    .height(81.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(StardustyColors.BgSurface)
            )

            Spacer(Modifier.width(16.dp))

            Column(modifier = Modifier.weight(1f)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = item.title,
                        style = StardustyType.ShelfHeader,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    MicroBadge(item.quality, StardustyColors.BadgeGold, StardustyColors.BgCanvas)
                    MicroBadge(
                        text = when (item.status) {
                            DownloadStatus.DOWNLOADING -> "${item.progressPercent}% · ${item.downloadSpeed}"
                            DownloadStatus.PAUSED -> "PAUSED"
                            DownloadStatus.READY -> "OFFLINE READY"
                            DownloadStatus.WATCHED -> "WATCHED"
                        },
                        containerColor = when (item.status) {
                            DownloadStatus.READY -> StardustyColors.StatusLive
                            DownloadStatus.DOWNLOADING -> StardustyColors.AccentRuby
                            else -> StardustyColors.BgElevated
                        },
                        contentColor = if (item.status == DownloadStatus.READY) StardustyColors.BgCanvas else StardustyColors.TextPrimary
                    )
                }

                Spacer(Modifier.height(4.dp))
                Text(
                    text = "${item.subtitle} · ${item.audioDub} · ${item.subtitlesSummary} · ${item.storageTarget} (${item.sizeFormatted})",
                    style = StardustyType.Caption,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                if (isActive) {
                    Spacer(Modifier.height(8.dp))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(5.dp)
                            .clip(RoundedCornerShape(3.dp))
                            .background(StardustyColors.BgElevated)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth(item.progressPercent.coerceIn(0, 100) / 100f)
                                .fillMaxHeight()
                                .background(StardustyColors.AccentRuby)
                        )
                    }
                }
            }

            Spacer(Modifier.width(16.dp))

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (isActive) {
                    StardustyPillButton(
                        text = if (item.status == DownloadStatus.DOWNLOADING) "Pause" else "Resume",
                        icon = if (item.status == DownloadStatus.DOWNLOADING) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        horizontalPadding = 12.dp,
                        verticalPadding = 8.dp,
                        onClick = onTogglePause
                    )
                    StardustyPillButton(
                        text = "Top",
                        icon = Icons.Rounded.ArrowUpward,
                        horizontalPadding = 12.dp,
                        verticalPadding = 8.dp,
                        onClick = onMoveToTop
                    )
                    StardustyPillButton(
                        text = "Cancel",
                        icon = Icons.Rounded.Close,
                        horizontalPadding = 12.dp,
                        verticalPadding = 8.dp,
                        onClick = onRemove
                    )
                } else {
                    StardustyPillButton(
                        text = "Play Offline",
                        icon = Icons.Rounded.PlayArrow,
                        isPrimary = true,
                        horizontalPadding = 14.dp,
                        verticalPadding = 8.dp,
                        onClick = onPlay
                    )
                    StardustyPillButton(
                        text = "Delete",
                        icon = Icons.Rounded.Delete,
                        horizontalPadding = 12.dp,
                        verticalPadding = 8.dp,
                        onClick = onRemove
                    )
                }
            }
        }
    }
}
