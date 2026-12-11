package com.awsomeone.just_in_time_stream.feature.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Subtitles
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import com.awsomeone.just_in_time_stream.model.DubTrack
import com.awsomeone.just_in_time_stream.model.Episode
import com.awsomeone.just_in_time_stream.model.MediaItem
import com.awsomeone.just_in_time_stream.model.SubtitleTrack
import com.awsomeone.just_in_time_stream.repository.StardustyRepository
import com.awsomeone.just_in_time_stream.ui.components.StardustyPillButton
import com.awsomeone.just_in_time_stream.ui.theme.StardustyColors
import com.awsomeone.just_in_time_stream.ui.theme.StardustyType

private data class QualityChoice(val height: Int, val label: String, val perItemGb: Double)

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun DownloadOptionsModal(
    item: MediaItem,
    episodesToDownload: List<Episode>? = null,
    onDismiss: () -> Unit
) {
    val storageTargets by StardustyRepository.storageTargets.collectAsState()
    val defaultStorageId by StardustyRepository.selectedStorageId.collectAsState()

    val qualities = remember {
        listOf(
            QualityChoice(2160, "4K UHD", 4.2),
            QualityChoice(1080, "1080p Full HD", 1.1),
            QualityChoice(720, "720p HD", 0.6),
            QualityChoice(480, "480p SD", 0.32)
        )
    }
    var selectedQuality by remember { mutableStateOf(qualities[1]) }
    var dubIndex by remember { mutableIntStateOf(0) }
    var selectedSubs by remember { mutableStateOf<Set<String>>(emptySet()) }
    var serverIndex by remember { mutableIntStateOf(0) }
    var selectedStorageId by remember(defaultStorageId) { mutableStateOf(defaultStorageId) }
    var skipDownloaded by remember { mutableStateOf(true) }
    var autoDelete24h by remember { mutableStateOf(true) }

    var liveDubs by remember(item.id) {
        mutableStateOf(listOf(DubTrack("default", "Auto / Original Audio", "Resolving live tracks...", isEmbeddedHls = true)))
    }
    var liveSubs by remember(item.id) { mutableStateOf<List<SubtitleTrack>>(emptyList()) }
    var isLoadingOptions by remember(item.id) { mutableStateOf(true) }

    LaunchedEffect(item.id) {
        isLoadingOptions = true
        val firstEp = episodesToDownload?.firstOrNull()
        val (dubs, subs) = StardustyRepository.fetchDownloadOptionsForMedia(
            item = item,
            season = firstEp?.seasonNumber ?: 1,
            episode = firstEp?.episodeNumber ?: 1
        )
        liveDubs = dubs
        liveSubs = subs
        selectedSubs = subs.take(2).map { it.langCode }.toSet()
        dubIndex = 0
        isLoadingOptions = false
    }

    val count = (episodesToDownload?.size ?: 1).coerceAtLeast(1)
    val estimatedGb = String.format("%.1f", selectedQuality.perItemGb * count)
    val dub = liveDubs[dubIndex % liveDubs.size]
    val server = StardustyRepository.serversList[serverIndex % StardustyRepository.serversList.size]
    val activeStorage = storageTargets.firstOrNull { it.id == selectedStorageId && it.isMounted }
        ?: storageTargets.first { it.isMounted }

    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { runCatching { firstFocus.requestFocus() } }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Column(
            modifier = Modifier
                .width(740.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(StardustyColors.BgSurface)
                .border(1.5.dp, StardustyColors.AccentRose.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(text = "Download Options — ${item.title}", style = StardustyType.ShelfHeader)
                    Text(
                        text = if (episodesToDownload != null) {
                            "${episodesToDownload.size} Episode(s) Selected · Media3 Offline Queue"
                        } else {
                            "Movie · Media3 Offline Queue"
                        },
                        style = StardustyType.Caption
                    )
                }
                StardustyPillButton(
                    text = "Close",
                    icon = Icons.Rounded.Close,
                    horizontalPadding = 12.dp,
                    verticalPadding = 6.dp,
                    onClick = onDismiss
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(1.dp)
                    .background(StardustyColors.BgElevated)
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("QUALITY RESOLUTION", style = StardustyType.MicroBadge.copy(color = StardustyColors.AccentRose))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        qualities.chunked(2).forEachIndexed { rowIdx, row ->
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                row.forEachIndexed { colIdx, q ->
                                    val mod = if (rowIdx == 0 && colIdx == 1) {
                                        Modifier.weight(1f).focusRequester(firstFocus)
                                    } else Modifier.weight(1f)
                                    StardustyPillButton(
                                        text = q.label,
                                        isSelected = selectedQuality == q,
                                        horizontalPadding = 10.dp,
                                        verticalPadding = 8.dp,
                                        onClick = { selectedQuality = q },
                                        modifier = mod
                                    )
                                }
                            }
                        }
                    }

                    Text("AUDIO / DUB PROVIDER", style = StardustyType.MicroBadge.copy(color = StardustyColors.AccentRose))
                    StardustyPillButton(
                        text = "${dub.langName} · ${dub.providerName}",
                        icon = Icons.Rounded.GraphicEq,
                        isSelected = true,
                        onClick = { dubIndex = (dubIndex + 1) % liveDubs.size },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("SUBTITLES TO BUNDLE (.VTT)", style = StardustyType.MicroBadge.copy(color = StardustyColors.AccentRose))
                    if (isLoadingOptions) {
                        Text(
                            text = "Fetching live subtitles for ${item.title}...",
                            style = StardustyType.Caption
                        )
                    } else if (liveSubs.isEmpty()) {
                        Text(
                            text = "No external subtitles returned for this title",
                            style = StardustyType.Caption
                        )
                    } else {
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            liveSubs.take(3).forEach { sub ->
                                val checked = sub.langCode in selectedSubs
                                StardustyPillButton(
                                    text = sub.langName,
                                    icon = if (checked) Icons.Rounded.Check else Icons.Rounded.Subtitles,
                                    isSelected = checked,
                                    horizontalPadding = 10.dp,
                                    verticalPadding = 8.dp,
                                    onClick = {
                                        selectedSubs = if (checked) selectedSubs - sub.langCode else selectedSubs + sub.langCode
                                    },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("STREAMING SERVER", style = StardustyType.MicroBadge.copy(color = StardustyColors.AccentRose))
                    StardustyPillButton(
                        text = server.serverName,
                        icon = Icons.Rounded.Public,
                        isSelected = true,
                        onClick = { serverIndex = (serverIndex + 1) % StardustyRepository.serversList.size },
                        modifier = Modifier.fillMaxWidth()
                    )

                    Text("SAVE TO STORAGE", style = StardustyType.MicroBadge.copy(color = StardustyColors.AccentRose))
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        storageTargets.filter { it.isMounted }.forEach { target ->
                            val usedFraction = if (target.totalGb > 0) {
                                ((target.totalGb - target.freeGb) / target.totalGb).toFloat().coerceIn(0f, 1f)
                            } else 0f
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                StardustyPillButton(
                                    text = "${target.label} · ${target.freeGb} GB Free",
                                    icon = Icons.Rounded.Storage,
                                    isSelected = activeStorage.id == target.id,
                                    onClick = { selectedStorageId = target.id },
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(StardustyColors.BgCard)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(usedFraction)
                                            .fillMaxHeight()
                                            .background(if (target.isUsb) StardustyColors.StatusLive else StardustyColors.AccentRose)
                                    )
                                }
                            }
                        }
                    }

                    Text("AUTOMATION", style = StardustyType.MicroBadge.copy(color = StardustyColors.AccentRose))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        StardustyPillButton(
                            text = if (skipDownloaded) "Skip Existing: ON" else "Skip Existing: OFF",
                            isSelected = skipDownloaded,
                            horizontalPadding = 10.dp,
                            verticalPadding = 8.dp,
                            onClick = { skipDownloaded = !skipDownloaded },
                            modifier = Modifier.weight(1f)
                        )
                        StardustyPillButton(
                            text = if (autoDelete24h) "Auto-Del 24h: ON" else "Auto-Del: OFF",
                            isSelected = autoDelete24h,
                            horizontalPadding = 10.dp,
                            verticalPadding = 8.dp,
                            onClick = { autoDelete24h = !autoDelete24h },
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }

            Spacer(Modifier.height(4.dp))

            StardustyPillButton(
                text = "Start Batch Download ($count ${if (count == 1) "Item" else "Episodes"} · ~$estimatedGb GB)",
                icon = Icons.Rounded.Download,
                isPrimary = true,
                onClick = {
                    val filteredEps = episodesToDownload?.filterNot { skipDownloaded && it.isDownloaded }
                    StardustyRepository.enqueueEpisodesDownload(
                        item = item,
                        episodes = filteredEps,
                        qualityHeight = selectedQuality.height,
                        qualityLabel = selectedQuality.label,
                        audioLang = dub.langCode,
                        audioLabel = "${dub.langName} · ${dub.providerName}",
                        selectedSubLangs = selectedSubs,
                        serverId = server.serverId,
                        storageId = activeStorage.id
                    )
                    onDismiss()
                },
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
