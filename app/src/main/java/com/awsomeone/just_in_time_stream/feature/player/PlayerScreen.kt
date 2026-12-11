package com.awsomeone.just_in_time_stream.feature.player

import android.net.Uri
import android.view.KeyEvent
import android.view.SurfaceView
import android.view.ViewGroup
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Analytics
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Subtitles
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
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
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.C
import androidx.media3.common.MediaItem as Media3Item
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import com.awsomeone.just_in_time_stream.StardustyTvApp
import com.awsomeone.just_in_time_stream.core.media.download.StardustyDownloadRuntime
import com.awsomeone.just_in_time_stream.core.media.player.AudioBoostEngine
import com.awsomeone.just_in_time_stream.core.media.subtitle.SubtitleTimingWrapper
import com.awsomeone.just_in_time_stream.core.model.DeviceTier
import com.awsomeone.just_in_time_stream.core.network.api.DubTrackDto
import com.awsomeone.just_in_time_stream.core.network.api.SubtitleDto
import com.awsomeone.just_in_time_stream.core.network.await
import com.awsomeone.just_in_time_stream.repository.ResolvedPlaybackBundle
import com.awsomeone.just_in_time_stream.repository.StardustyRepository
import com.awsomeone.just_in_time_stream.ui.components.EpisodeCard
import com.awsomeone.just_in_time_stream.ui.components.MicroBadge
import com.awsomeone.just_in_time_stream.ui.components.StardustyPillButton
import com.awsomeone.just_in_time_stream.ui.theme.LocalDeviceTier
import com.awsomeone.just_in_time_stream.ui.theme.StardustyColors
import com.awsomeone.just_in_time_stream.ui.theme.StardustyDimens
import com.awsomeone.just_in_time_stream.ui.theme.StardustyType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import okhttp3.Request
import java.io.File

enum class ProDrawerType {
    SERVERS, DUBS, SUBTITLES, AUDIO_BOOST
}

@OptIn(UnstableApi::class, ExperimentalTvMaterial3Api::class)
@Composable
fun PlayerScreen(
    mediaId: Long,
    isOfflineMode: Boolean,
    initialSeason: Int = 1,
    initialEpisode: Int = 1,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val app = context.applicationContext as StardustyTvApp
    val deviceTier = LocalDeviceTier.current
    val scope = rememberCoroutineScope()

    val item = remember(mediaId) { StardustyRepository.findMediaById(mediaId) }
    var currentSeason by remember(initialSeason) { mutableIntStateOf(initialSeason) }
    var currentEpisode by remember(initialEpisode) { mutableIntStateOf(initialEpisode) }

    var activeDrawer by remember { mutableStateOf<ProDrawerType?>(null) }
    var showHud by remember { mutableStateOf(true) }
    var showEpisodeStrip by remember { mutableStateOf(false) }
    var showStatsForNerds by remember { mutableStateOf(false) }

    var isResolving by remember { mutableStateOf(true) }
    var errorBanner by remember { mutableStateOf<String?>(null) }
    var bundle by remember { mutableStateOf<ResolvedPlaybackBundle?>(null) }
    var fallbackIndex by remember { mutableIntStateOf(0) }

    var selectedServerId by remember { mutableStateOf(StardustyRepository.preferredServerId.value) }
    var autoSwitchOnFailure by remember { mutableStateOf(true) }
    var selectedDubLabel by remember { mutableStateOf("Original") }
    var selectedSubLabel by remember { mutableStateOf("Off") }
    var subtitleOffsetMs by remember { mutableIntStateOf(0) }
    var subtitleScale by remember { mutableStateOf("Medium") }
    var boostMultiplier by remember { mutableFloatStateOf(2.2f) }
    var playbackSpeed by remember { mutableFloatStateOf(1.0f) }

    var isPlaying by remember { mutableStateOf(true) }
    var currentPosMs by remember { mutableLongStateOf(0L) }
    var durationMs by remember { mutableLongStateOf(1L) }
    var bufferedPct by remember { mutableIntStateOf(0) }
    var lastInteractionMs by remember { mutableLongStateOf(System.currentTimeMillis()) }

    val audioBoostEngine = remember { AudioBoostEngine() }

    val loadControl = remember(deviceTier) {
        val targetBytes = when (deviceTier) {
            DeviceTier.LOW_RAM -> 24 * 1024 * 1024
            DeviceTier.STANDARD -> 48 * 1024 * 1024
            DeviceTier.FLAGSHIP -> 64 * 1024 * 1024
        }
        DefaultLoadControl.Builder()
            .setBufferDurationsMs(15_000, 30_000, 2_500, 5_000)
            .setTargetBufferBytes(targetBytes)
            .setPrioritizeTimeOverSizeThresholds(false)
            .build()
    }

    val mediaSourceFactory = remember {
        val okHttpFactory = OkHttpDataSource.Factory(app.haNodeManager.okHttpClient)
            .setDefaultRequestProperties(mapOf("Referer" to "https://stardusty.net/"))
        val cacheFactory = CacheDataSource.Factory()
            .setCache(StardustyDownloadRuntime.getCache(context))
            .setUpstreamDataSourceFactory(okHttpFactory)
            .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)
        DefaultMediaSourceFactory(cacheFactory)
    }

    val exoPlayer = remember {
        ExoPlayer.Builder(context)
            .setMediaSourceFactory(mediaSourceFactory)
            .setLoadControl(loadControl)
            .build()
    }

    fun buildMedia3Item(streamUrl: String, subUri: Uri? = null): Media3Item {
        val builder = Media3Item.Builder().setUri(streamUrl)
        if (streamUrl.contains(".m3u8") || streamUrl.contains("hls-proxy") || streamUrl.contains("hls-master")) {
            builder.setMimeType(MimeTypes.APPLICATION_M3U8)
        }
        if (subUri != null) {
            builder.setSubtitleConfigurations(
                listOf(
                    Media3Item.SubtitleConfiguration.Builder(subUri)
                        .setMimeType(MimeTypes.TEXT_VTT)
                        .setLanguage("en")
                        .setSelectionFlags(C.SELECTION_FLAG_DEFAULT)
                        .build()
                )
            )
        }
        return builder.build()
    }

    fun resolveAndPlay(
        season: Int,
        episode: Int,
        serverId: String,
        restorePosMs: Long = 0L
    ) {
        scope.launch {
            isResolving = true
            errorBanner = null
            fallbackIndex = 0
            val resolved = StardustyRepository.resolvePlaybackBundle(item, season, episode, serverId)
            bundle = resolved
            selectedServerId = resolved.activeServer
            isResolving = false

            if (resolved.unavailableReason != null || resolved.primaryStreamUrl.isBlank()) {
                errorBanner = resolved.unavailableReason ?: "No playable stream found."
                return@launch
            }

            val seekTarget = if (restorePosMs > 0L) restorePosMs else resolved.resumePositionMs
            val firstSubUri = resolved.localSubtitlePaths.values.firstOrNull()?.let { Uri.fromFile(File(it)) }
                ?: resolved.subtitles.firstOrNull()?.let { Uri.parse(app.stardustyApi.resolveMediaUrl(it.url)) }

            if (firstSubUri != null) {
                selectedSubLabel = resolved.localSubtitlePaths.keys.firstOrNull()
                    ?: resolved.subtitles.firstOrNull()?.label
                    ?: "English"
            }

            exoPlayer.setMediaItem(buildMedia3Item(resolved.primaryStreamUrl, firstSubUri))
            exoPlayer.prepare()
            if (seekTarget > 0L) exoPlayer.seekTo(seekTarget)
            exoPlayer.playWhenReady = true
        }
    }

    LaunchedEffect(mediaId, currentSeason, currentEpisode) {
        resolveAndPlay(currentSeason, currentEpisode, selectedServerId)
    }

    DisposableEffect(exoPlayer) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(playing: Boolean) {
                isPlaying = playing
            }

            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                audioBoostEngine.attach(audioSessionId, boostMultiplier)
            }

            override fun onPlayerError(error: PlaybackException) {
                val activeBundle = bundle ?: return
                if (autoSwitchOnFailure && fallbackIndex < activeBundle.fallbackStreamUrls.size) {
                    val nextUrl = activeBundle.fallbackStreamUrls[fallbackIndex]
                    fallbackIndex += 1
                    val savedPos = exoPlayer.currentPosition.coerceAtLeast(0L)
                    exoPlayer.setMediaItem(buildMedia3Item(nextUrl))
                    exoPlayer.prepare()
                    if (savedPos > 0L) exoPlayer.seekTo(savedPos)
                    exoPlayer.playWhenReady = true
                } else {
                    errorBanner = "Playback error (${error.errorCodeName}). Try switching server."
                }
            }
        }
        exoPlayer.addListener(listener)
        onDispose {
            StardustyRepository.saveWatchProgress(
                item = item,
                season = currentSeason,
                episode = currentEpisode,
                positionMs = exoPlayer.currentPosition.coerceAtLeast(0L),
                durationMs = exoPlayer.duration.coerceAtLeast(0L)
            )
            audioBoostEngine.release()
            exoPlayer.removeListener(listener)
            exoPlayer.release()
        }
    }

    LaunchedEffect(boostMultiplier) {
        audioBoostEngine.updateBoost(boostMultiplier)
    }

    LaunchedEffect(playbackSpeed) {
        exoPlayer.setPlaybackSpeed(playbackSpeed)
    }

    // Periodic progress persistence + HUD auto-hide
    LaunchedEffect(showHud, activeDrawer, showEpisodeStrip, isPlaying) {
        var tick = 0
        while (true) {
            currentPosMs = exoPlayer.currentPosition.coerceAtLeast(0L)
            durationMs = exoPlayer.duration.coerceAtLeast(1L)
            bufferedPct = exoPlayer.bufferedPercentage
            tick++
            if (tick % 10 == 0 && durationMs > 1000L) {
                StardustyRepository.saveWatchProgress(item, currentSeason, currentEpisode, currentPosMs, durationMs)
            }
            if (showHud && activeDrawer == null && !showEpisodeStrip && isPlaying) {
                if (System.currentTimeMillis() - lastInteractionMs > 4500L) {
                    showHud = false
                }
            }
            delay(500)
        }
    }

    val playPauseFocus = remember { FocusRequester() }
    LaunchedEffect(showHud) {
        if (showHud && activeDrawer == null) {
            runCatching { playPauseFocus.requestFocus() }
        }
    }

    BackHandler {
        when {
            activeDrawer != null -> activeDrawer = null
            showEpisodeStrip -> showEpisodeStrip = false
            showHud -> showHud = false
            else -> onBack()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.type == KeyEventType.KeyDown) {
                    lastInteractionMs = System.currentTimeMillis()
                    val code = event.nativeKeyEvent.keyCode
                    when {
                        event.nativeKeyEvent.isLongPress && (code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER) -> {
                            showStatsForNerds = !showStatsForNerds
                            true
                        }
                        code == KeyEvent.KEYCODE_MENU || code == KeyEvent.KEYCODE_INFO -> {
                            activeDrawer = if (activeDrawer == null) ProDrawerType.SERVERS else null
                            true
                        }
                        code == KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                            if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                            showHud = true
                            true
                        }
                        !showHud && activeDrawer == null && (code == KeyEvent.KEYCODE_DPAD_LEFT || code == KeyEvent.KEYCODE_DPAD_RIGHT) -> {
                            val delta = if (code == KeyEvent.KEYCODE_DPAD_RIGHT) 10_000L else -10_000L
                            exoPlayer.seekTo((exoPlayer.currentPosition + delta).coerceIn(0L, exoPlayer.duration.coerceAtLeast(0L)))
                            showHud = true
                            true
                        }
                        !showHud && activeDrawer == null && code == KeyEvent.KEYCODE_DPAD_DOWN -> {
                            showHud = true
                            if (item.episodes.isNotEmpty()) showEpisodeStrip = true
                            true
                        }
                        !showHud && activeDrawer == null && (code == KeyEvent.KEYCODE_DPAD_UP || code == KeyEvent.KEYCODE_DPAD_CENTER || code == KeyEvent.KEYCODE_ENTER) -> {
                            showHud = true
                            true
                        }
                        else -> false
                    }
                } else false
            }
    ) {
        AndroidView(
            factory = { ctx ->
                PlayerView(ctx).apply {
                    player = exoPlayer
                    useController = false
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    (videoSurfaceView as? SurfaceView)?.setZOrderOnTop(false)
                }
            },
            modifier = Modifier.fillMaxSize()
        )

        if (isResolving) {
            Column(
                modifier = Modifier.align(Alignment.Center),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CircularProgressIndicator(color = StardustyColors.AccentRuby)
                Text("Resolving stream via Stardusty HA...", style = StardustyType.Body)
            }
        }

        errorBanner?.let { err ->
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .width(460.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(StardustyColors.BgSurface.copy(alpha = 0.95f))
                    .border(1.5.dp, StardustyColors.AccentRuby, RoundedCornerShape(16.dp))
                    .padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Stream Unavailable", style = StardustyType.ShelfHeader)
                Text(err, style = StardustyType.Body)
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    StardustyPillButton(
                        text = "Retry",
                        icon = Icons.Rounded.Refresh,
                        isPrimary = true,
                        onClick = { resolveAndPlay(currentSeason, currentEpisode, selectedServerId) },
                        modifier = Modifier.weight(1f)
                    )
                    StardustyPillButton(
                        text = "Switch Server",
                        icon = Icons.Rounded.Public,
                        onClick = { activeDrawer = ProDrawerType.SERVERS },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        if (showStatsForNerds) {
            Column(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(start = StardustyDimens.OverscanHorizontal, top = 76.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(StardustyColors.BgCanvas.copy(alpha = 0.86f))
                    .border(1.dp, StardustyColors.StatusLive.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                    .padding(12.dp)
            ) {
                Text(
                    text = "STATS FOR NERDS · ${deviceTier.label}",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    color = StardustyColors.StatusLive
                )
                Text(
                    text = "SurfaceView HW · Buf $bufferedPct% · Speed ${playbackSpeed}x · Pos ${formatTime(currentPosMs)}",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    color = StardustyColors.TextPrimary
                )
                Text(
                    text = "Server: $selectedServerId | Dub: $selectedDubLabel | Boost: ${boostMultiplier}x | Sub Offset: ${subtitleOffsetMs}ms",
                    fontFamily = FontFamily.Monospace,
                    fontSize = 11.sp,
                    color = StardustyColors.TextSecondary
                )
            }
        }

        AnimatedVisibility(visible = showHud, enter = fadeIn(), exit = fadeOut()) {
            Box(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .background(Brush.verticalGradient(listOf(StardustyColors.BgCanvas.copy(alpha = 0.90f), Color.Transparent)))
                        .padding(horizontal = StardustyDimens.OverscanHorizontal, vertical = StardustyDimens.OverscanVertical),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StardustyPillButton(
                        text = "Back",
                        icon = Icons.AutoMirrored.Rounded.ArrowBack,
                        horizontalPadding = 12.dp,
                        verticalPadding = 8.dp,
                        onClick = onBack
                    )
                    Text(
                        text = if (item.episodes.isNotEmpty()) "${item.title} · S${currentSeason}:E${currentEpisode}" else item.title,
                        style = StardustyType.ShelfHeader,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    if (bundle?.isOffline == true || isOfflineMode) {
                        MicroBadge("OFFLINE · $selectedDubLabel", StardustyColors.StatusLive, StardustyColors.BgCanvas)
                    } else {
                        MicroBadge("HLS/MP4", StardustyColors.AccentRuby, StardustyColors.TextPrimary)
                        MicroBadge(selectedServerId, StardustyColors.BgElevated, StardustyColors.TextPrimary)
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(Brush.verticalGradient(listOf(Color.Transparent, StardustyColors.BgCanvas.copy(alpha = 0.94f))))
                        .padding(horizontal = StardustyDimens.OverscanHorizontal, vertical = StardustyDimens.OverscanVertical)
                ) {
                    AnimatedVisibility(visible = showEpisodeStrip && item.episodes.isNotEmpty()) {
                        Column(modifier = Modifier.padding(bottom = 14.dp)) {
                            Text(
                                text = "Episodes",
                                style = StardustyType.Caption.copy(color = StardustyColors.AccentRose),
                                modifier = Modifier.padding(bottom = 6.dp)
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                                itemsIndexed(item.episodes, key = { idx, ep -> "${ep.id}_$idx" }) { _, ep ->
                                    EpisodeCard(
                                        episode = ep,
                                        isSelectionMode = false,
                                        isSelectedForBatch = false,
                                        onClick = {
                                            currentSeason = ep.seasonNumber
                                            currentEpisode = ep.episodeNumber
                                            showEpisodeStrip = false
                                        }
                                    )
                                }
                            }
                        }
                    }

                    val progress = (currentPosMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Text(formatTime(currentPosMs), style = StardustyType.Caption)
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(StardustyColors.BgElevated)
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(progress)
                                    .fillMaxHeight()
                                    .background(StardustyColors.AccentRuby)
                            )
                        }
                        Text(formatTime(durationMs), style = StardustyType.Caption)
                    }

                    Spacer(Modifier.height(14.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StardustyPillButton(
                            text = "-10s",
                            icon = Icons.Rounded.FastRewind,
                            horizontalPadding = 12.dp,
                            verticalPadding = 8.dp,
                            onClick = {
                                lastInteractionMs = System.currentTimeMillis()
                                exoPlayer.seekTo((exoPlayer.currentPosition - 10_000L).coerceAtLeast(0L))
                            }
                        )
                        StardustyPillButton(
                            text = if (isPlaying) "Pause" else "Play",
                            icon = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                            isPrimary = true,
                            horizontalPadding = 16.dp,
                            verticalPadding = 8.dp,
                            onClick = {
                                lastInteractionMs = System.currentTimeMillis()
                                if (exoPlayer.isPlaying) exoPlayer.pause() else exoPlayer.play()
                            },
                            modifier = Modifier.focusRequester(playPauseFocus)
                        )
                        StardustyPillButton(
                            text = "+10s",
                            icon = Icons.Rounded.FastForward,
                            horizontalPadding = 12.dp,
                            verticalPadding = 8.dp,
                            onClick = {
                                lastInteractionMs = System.currentTimeMillis()
                                exoPlayer.seekTo((exoPlayer.currentPosition + 10_000L).coerceAtMost(durationMs))
                            }
                        )
                        if (item.episodes.isNotEmpty()) {
                            StardustyPillButton(
                                text = "Episodes",
                                icon = Icons.Rounded.Tv,
                                isSelected = showEpisodeStrip,
                                horizontalPadding = 12.dp,
                                verticalPadding = 8.dp,
                                onClick = {
                                    lastInteractionMs = System.currentTimeMillis()
                                    showEpisodeStrip = !showEpisodeStrip
                                }
                            )
                        }

                        Spacer(Modifier.weight(1f))

                        StardustyPillButton(
                            text = "Server",
                            icon = Icons.Rounded.Public,
                            isSelected = activeDrawer == ProDrawerType.SERVERS,
                            horizontalPadding = 12.dp,
                            verticalPadding = 8.dp,
                            onClick = { activeDrawer = ProDrawerType.SERVERS }
                        )
                        StardustyPillButton(
                            text = "Dubs",
                            icon = Icons.Rounded.GraphicEq,
                            isSelected = activeDrawer == ProDrawerType.DUBS,
                            horizontalPadding = 12.dp,
                            verticalPadding = 8.dp,
                            onClick = { activeDrawer = ProDrawerType.DUBS }
                        )
                        StardustyPillButton(
                            text = "CC",
                            icon = Icons.Rounded.Subtitles,
                            isSelected = activeDrawer == ProDrawerType.SUBTITLES,
                            horizontalPadding = 12.dp,
                            verticalPadding = 8.dp,
                            onClick = { activeDrawer = ProDrawerType.SUBTITLES }
                        )
                        StardustyPillButton(
                            text = "${boostMultiplier}x",
                            icon = Icons.AutoMirrored.Rounded.VolumeUp,
                            isSelected = activeDrawer == ProDrawerType.AUDIO_BOOST,
                            horizontalPadding = 12.dp,
                            verticalPadding = 8.dp,
                            onClick = { activeDrawer = ProDrawerType.AUDIO_BOOST }
                        )
                    }
                }
            }
        }

        AnimatedVisibility(
            visible = activeDrawer != null,
            enter = slideInHorizontally(initialOffsetX = { it }),
            exit = slideOutHorizontally(targetOffsetX = { it }),
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            activeDrawer?.let { drawerType ->
                ProPlayerSideDrawer(
                    type = drawerType,
                    selectedServerId = selectedServerId,
                    autoSwitchOnFailure = autoSwitchOnFailure,
                    dubTracks = bundle?.dubTracks.orEmpty(),
                    selectedDubLabel = selectedDubLabel,
                    subtitles = bundle?.subtitles.orEmpty(),
                    selectedSubLabel = selectedSubLabel,
                    subtitleOffsetMs = subtitleOffsetMs,
                    subtitleScale = subtitleScale,
                    boostMultiplier = boostMultiplier,
                    playbackSpeed = playbackSpeed,
                    showStatsForNerds = showStatsForNerds,
                    onSelectServer = { srvId ->
                        activeDrawer = null
                        val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                        resolveAndPlay(currentSeason, currentEpisode, srvId, pos)
                    },
                    onToggleAutoSwitch = { autoSwitchOnFailure = !autoSwitchOnFailure },
                    onSelectDub = { dub ->
                        selectedDubLabel = dub.label.ifBlank { dub.languageName }
                        activeDrawer = null
                        val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                        scope.launch {
                            val dubUrl = dub.streamUrl?.let { app.stardustyApi.resolveMediaUrl(it) }
                                ?: StardustyRepository.resolveDubStreamUrl(item, currentSeason, currentEpisode, dub.lang)
                            if (!dubUrl.isNullOrBlank()) {
                                exoPlayer.setMediaItem(buildMedia3Item(dubUrl))
                                exoPlayer.prepare()
                                if (pos > 0L) exoPlayer.seekTo(pos)
                                exoPlayer.playWhenReady = true
                            }
                        }
                    },
                    onSelectSub = { sub ->
                        selectedSubLabel = sub?.label ?: "Off"
                        val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                        val streamUrl = bundle?.primaryStreamUrl ?: return@ProPlayerSideDrawer
                        if (sub == null) {
                            exoPlayer.setMediaItem(buildMedia3Item(streamUrl, null))
                            exoPlayer.prepare()
                            if (pos > 0L) exoPlayer.seekTo(pos)
                        } else {
                            scope.launch {
                                val shiftedUri = applySubtitleOffsetToTempFile(app, sub, subtitleOffsetMs)
                                exoPlayer.setMediaItem(buildMedia3Item(streamUrl, shiftedUri))
                                exoPlayer.prepare()
                                if (pos > 0L) exoPlayer.seekTo(pos)
                            }
                        }
                    },
                    onAdjustSubOffset = { delta ->
                        subtitleOffsetMs = (subtitleOffsetMs + delta).coerceIn(-5000, 5000)
                        val activeSub = bundle?.subtitles?.firstOrNull { it.label == selectedSubLabel }
                        val streamUrl = bundle?.primaryStreamUrl
                        if (activeSub != null && streamUrl != null) {
                            val pos = exoPlayer.currentPosition.coerceAtLeast(0L)
                            scope.launch {
                                val shiftedUri = applySubtitleOffsetToTempFile(app, activeSub, subtitleOffsetMs)
                                exoPlayer.setMediaItem(buildMedia3Item(streamUrl, shiftedUri))
                                exoPlayer.prepare()
                                if (pos > 0L) exoPlayer.seekTo(pos)
                            }
                        }
                    },
                    onResetSubOffset = { subtitleOffsetMs = 0 },
                    onCycleSubScale = {
                        val scales = listOf("Small", "Medium", "Large", "Boxed")
                        subtitleScale = scales[(scales.indexOf(subtitleScale) + 1) % scales.size]
                    },
                    onSelectBoost = { boostMultiplier = it },
                    onSelectSpeed = { playbackSpeed = it },
                    onToggleStats = { showStatsForNerds = !showStatsForNerds },
                    onClose = { activeDrawer = null }
                )
            }
        }
    }
}

private suspend fun applySubtitleOffsetToTempFile(
    app: StardustyTvApp,
    sub: SubtitleDto,
    offsetMs: Int
): Uri = withContext(Dispatchers.IO) {
    val resolvedUrl = app.stardustyApi.resolveMediaUrl(sub.url)
    if (offsetMs == 0) return@withContext Uri.parse(resolvedUrl)

    return@withContext runCatching {
        val req = Request.Builder().url(resolvedUrl).header("Referer", "https://stardusty.net/").build()
        val body = app.haNodeManager.okHttpClient.newCall(req).await().use { resp ->
            if (resp.isSuccessful) resp.body?.string() else null
        } ?: return@runCatching Uri.parse(resolvedUrl)

        val shifted = SubtitleTimingWrapper.shiftWebVtt(body, offsetMs)
        val tmp = File(app.cacheDir, "sub_sync_${sub.lang}.vtt")
        tmp.writeText(shifted, Charsets.UTF_8)
        Uri.fromFile(tmp)
    }.getOrElse { Uri.parse(resolvedUrl) }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun ProPlayerSideDrawer(
    type: ProDrawerType,
    selectedServerId: String,
    autoSwitchOnFailure: Boolean,
    dubTracks: List<DubTrackDto>,
    selectedDubLabel: String,
    subtitles: List<SubtitleDto>,
    selectedSubLabel: String,
    subtitleOffsetMs: Int,
    subtitleScale: String,
    boostMultiplier: Float,
    playbackSpeed: Float,
    showStatsForNerds: Boolean,
    onSelectServer: (String) -> Unit,
    onToggleAutoSwitch: () -> Unit,
    onSelectDub: (DubTrackDto) -> Unit,
    onSelectSub: (SubtitleDto?) -> Unit,
    onAdjustSubOffset: (Int) -> Unit,
    onResetSubOffset: () -> Unit,
    onCycleSubScale: () -> Unit,
    onSelectBoost: (Float) -> Unit,
    onSelectSpeed: (Float) -> Unit,
    onToggleStats: () -> Unit,
    onClose: () -> Unit
) {
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(type) { runCatching { firstFocus.requestFocus() } }

    Column(
        modifier = Modifier
            .width(360.dp)
            .fillMaxHeight()
            .background(StardustyColors.BgSurface.copy(alpha = 0.97f))
            .border(1.dp, StardustyColors.AccentRose.copy(alpha = 0.28f))
            .padding(24.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = when (type) {
                    ProDrawerType.SERVERS -> "Streaming Servers"
                    ProDrawerType.DUBS -> "Audio & Dubs"
                    ProDrawerType.SUBTITLES -> "Subtitles & Sync"
                    ProDrawerType.AUDIO_BOOST -> "Audio Boost & Speed"
                },
                style = StardustyType.ShelfHeader
            )
            StardustyPillButton(
                text = "Done",
                horizontalPadding = 12.dp,
                verticalPadding = 6.dp,
                onClick = onClose
            )
        }

        Spacer(Modifier.height(14.dp))

        LazyColumn(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 16.dp)
        ) {
            when (type) {
                ProDrawerType.SERVERS -> {
                    item {
                        StardustyPillButton(
                            text = if (autoSwitchOnFailure) "Auto-Switch on Failure: ON" else "Auto-Switch on Failure: OFF",
                            isSelected = autoSwitchOnFailure,
                            onClick = onToggleAutoSwitch,
                            modifier = Modifier.fillMaxWidth().focusRequester(firstFocus)
                        )
                    }
                    items(StardustyRepository.serversList, key = { it.serverId }) { srv ->
                        StardustyPillButton(
                            text = "${srv.serverName} · ${srv.quality}",
                            isSelected = selectedServerId == srv.serverId,
                            onClick = { onSelectServer(srv.serverId) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                ProDrawerType.DUBS -> {
                    if (dubTracks.isEmpty()) {
                        item {
                            Text(
                                text = "Using embedded audio track (no external dubs found for this title).",
                                style = StardustyType.Body,
                                modifier = Modifier.focusRequester(firstFocus)
                            )
                        }
                    } else {
                        items(dubTracks.indices.toList()) { idx ->
                            val dub = dubTracks[idx]
                            val label = dub.label.ifBlank { "${dub.languageName} (${dub.nativeName})" }
                            val mod = if (idx == 0) Modifier.fillMaxWidth().focusRequester(firstFocus) else Modifier.fillMaxWidth()
                            StardustyPillButton(
                                text = "$label · ${dub.provider}",
                                isSelected = selectedDubLabel == label,
                                onClick = { onSelectDub(dub) },
                                modifier = mod
                            )
                        }
                    }
                }

                ProDrawerType.SUBTITLES -> {
                    item {
                        StardustyPillButton(
                            text = "Off",
                            isSelected = selectedSubLabel == "Off",
                            onClick = { onSelectSub(null) },
                            modifier = Modifier.fillMaxWidth().focusRequester(firstFocus)
                        )
                    }
                    items(subtitles.indices.toList()) { idx ->
                        val sub = subtitles[idx]
                        StardustyPillButton(
                            text = sub.label,
                            isSelected = selectedSubLabel == sub.label,
                            onClick = { onSelectSub(sub) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    item {
                        Spacer(Modifier.height(8.dp))
                        Text("LIVE TIMING SYNC", style = StardustyType.MicroBadge.copy(color = StardustyColors.AccentRose))
                        Spacer(Modifier.height(6.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            StardustyPillButton(
                                text = "-0.25s",
                                horizontalPadding = 10.dp,
                                verticalPadding = 8.dp,
                                onClick = { onAdjustSubOffset(-250) },
                                modifier = Modifier.weight(1f)
                            )
                            Text(
                                text = "${if (subtitleOffsetMs >= 0) "+" else ""}${subtitleOffsetMs / 1000.0}s",
                                style = StardustyType.CardTitle
                            )
                            StardustyPillButton(
                                text = "+0.25s",
                                horizontalPadding = 10.dp,
                                verticalPadding = 8.dp,
                                onClick = { onAdjustSubOffset(250) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StardustyPillButton(
                                text = "Reset Sync",
                                horizontalPadding = 10.dp,
                                verticalPadding = 8.dp,
                                onClick = onResetSubOffset,
                                modifier = Modifier.weight(1f)
                            )
                            StardustyPillButton(
                                text = "Style: $subtitleScale",
                                horizontalPadding = 10.dp,
                                verticalPadding = 8.dp,
                                onClick = onCycleSubScale,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                ProDrawerType.AUDIO_BOOST -> {
                    item {
                        Text("DIALOGUE BOOST EQ", style = StardustyType.MicroBadge.copy(color = StardustyColors.AccentRose))
                    }
                    val boosts = listOf(1.0f to "1.0x (Off)", 1.5f to "1.5x Boost", 2.2f to "2.2x Dialogue EQ", 3.2f to "3.2x Max")
                    items(boosts.indices.toList()) { idx ->
                        val (valFloat, label) = boosts[idx]
                        val mod = if (idx == 0) Modifier.fillMaxWidth().focusRequester(firstFocus) else Modifier.fillMaxWidth()
                        StardustyPillButton(
                            text = label,
                            isSelected = boostMultiplier == valFloat,
                            onClick = { onSelectBoost(valFloat) },
                            modifier = mod
                        )
                    }
                    item {
                        Spacer(Modifier.height(6.dp))
                        Text("PLAYBACK SPEED", style = StardustyType.MicroBadge.copy(color = StardustyColors.AccentRose))
                    }
                    val speeds = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
                    item {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            speeds.forEach { spd ->
                                StardustyPillButton(
                                    text = "${spd}x",
                                    isSelected = playbackSpeed == spd,
                                    horizontalPadding = 8.dp,
                                    verticalPadding = 8.dp,
                                    onClick = { onSelectSpeed(spd) },
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                    item {
                        Spacer(Modifier.height(8.dp))
                        StardustyPillButton(
                            text = if (showStatsForNerds) "Stats for Nerds: ON" else "Stats for Nerds: OFF",
                            icon = Icons.Rounded.Analytics,
                            isSelected = showStatsForNerds,
                            onClick = onToggleStats,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }
            }
        }
    }
}

private fun formatTime(ms: Long): String {
    val totalSec = (ms / 1000).coerceAtLeast(0)
    val h = totalSec / 3600
    val m = (totalSec % 3600) / 60
    val s = totalSec % 60
    return if (h > 0) String.format("%02d:%02d:%02d", h, m, s) else String.format("%02d:%02d", m, s)
}
