package com.awsomeone.just_in_time_stream.feature.library

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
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
import androidx.compose.ui.unit.dp
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import com.awsomeone.just_in_time_stream.feature.detail.DownloadOptionsModal
import com.awsomeone.just_in_time_stream.model.MediaItem
import com.awsomeone.just_in_time_stream.repository.StardustyRepository
import com.awsomeone.just_in_time_stream.ui.components.LandscapeMediaCard
import com.awsomeone.just_in_time_stream.ui.components.QuickContextMenuDialog
import com.awsomeone.just_in_time_stream.ui.theme.StardustyColors
import com.awsomeone.just_in_time_stream.ui.theme.StardustyDimens
import com.awsomeone.just_in_time_stream.ui.theme.StardustyType

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun MyLibraryScreen(
    tabId: String,
    onOpenDetail: (Long) -> Unit,
    onPlayMedia: (Long) -> Unit
) {
    val myListIds by StardustyRepository.myListIds.collectAsState()
    val myListItems by StardustyRepository.myListItems.collectAsState()
    val continueWatching by StardustyRepository.continueWatching.collectAsState()
    val trailerHistory by StardustyRepository.trailerHistory.collectAsState()
    val watchHistory by StardustyRepository.watchHistory.collectAsState()

    var contextTarget by remember { mutableStateOf<MediaItem?>(null) }
    var downloadTarget by remember { mutableStateOf<MediaItem?>(null) }

    val isMyList = tabId.equals("mylist", ignoreCase = true)

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(StardustyColors.BgCanvas)
            .padding(top = StardustyDimens.OverscanVertical)
    ) {
        Text(
            text = if (isMyList) "My List (${myListItems.size})" else "My Stardusty",
            style = StardustyType.ScreenTitle,
            modifier = Modifier.padding(horizontal = StardustyDimens.OverscanHorizontal)
        )
        Spacer(Modifier.height(14.dp))

        if (isMyList) {
            if (myListItems.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Text(
                        text = "Your My List is empty. Long-press OK on any title or click '+ My List' in Detail.",
                        style = StardustyType.Body.copy(color = StardustyColors.TextMuted)
                    )
                }
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(minSize = StardustyDimens.CardLandscapeWidth),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    contentPadding = PaddingValues(
                        horizontal = StardustyDimens.OverscanHorizontal,
                        vertical = 12.dp
                    ),
                    modifier = Modifier.fillMaxSize()
                ) {
                    itemsIndexed(myListItems, key = { idx, item -> "mylist_${item.id}_$idx" }) { _, item ->
                        LandscapeMediaCard(
                            item = item,
                            onClick = { onOpenDetail(item.id) },
                            onLongPress = { contextTarget = item },
                            onFocused = {}
                        )
                    }
                }
            }
        } else {
            val rows = listOf(
                "Continue Watching" to continueWatching,
                "My List" to myListItems,
                "Trailers You've Watched" to trailerHistory,
                "Watch It Again" to watchHistory
            )
            val columnState = rememberLazyListState()
            val isListScrollingState = remember { derivedStateOf { columnState.isScrollInProgress } }
            CompositionLocalProvider(LocalIsListScrolling provides isListScrollingState) {
                LazyColumn(
                    state = columnState,
                    modifier = Modifier.fillMaxSize().dpadThrottle(150L),
                    contentPadding = PaddingValues(bottom = StardustyDimens.OverscanVertical + 24.dp),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    items(rows, key = { it.first }) { (title, items) ->
                        Column(modifier = Modifier.fillMaxWidth()) {
                            Text(
                                text = title,
                                style = StardustyType.ShelfHeader,
                                modifier = Modifier.padding(
                                    start = StardustyDimens.OverscanHorizontal,
                                    bottom = 10.dp
                                )
                            )
                            if (items.isEmpty()) {
                                Text(
                                    text = "Nothing here yet.",
                                    style = StardustyType.Caption.copy(color = StardustyColors.TextMuted),
                                    modifier = Modifier.padding(start = StardustyDimens.OverscanHorizontal)
                                )
                            } else {
                                val rowState = rememberLazyListState()
                                val parentIsScrollingState = LocalIsListScrolling.current
                                val isRowScrollingState = remember { derivedStateOf { parentIsScrollingState.value || rowState.isScrollInProgress } }
                                CompositionLocalProvider(LocalIsListScrolling provides isRowScrollingState) {
                                    LazyRow(
                                        state = rowState,
                                        modifier = Modifier.dpadThrottle(150L),
                                        contentPadding = PaddingValues(horizontal = StardustyDimens.OverscanHorizontal),
                                        horizontalArrangement = Arrangement.spacedBy(16.dp)
                                    ) {
                                        itemsIndexed(items, key = { idx, item -> "${title}_${item.id}_$idx" }) { _, item ->
                                            LandscapeMediaCard(
                                                item = item,
                                                onClick = {
                                                    if (title == "Continue Watching") onPlayMedia(item.id)
                                                    else onOpenDetail(item.id)
                                                },
                                                onLongPress = { contextTarget = item },
                                                onFocused = {}
                                            )
                                        }
                                    }
                                }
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
