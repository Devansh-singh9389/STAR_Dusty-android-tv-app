package com.awsomeone.just_in_time_stream.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Public
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Text
import com.awsomeone.just_in_time_stream.model.MediaItem
import com.awsomeone.just_in_time_stream.ui.theme.StardustyColors
import com.awsomeone.just_in_time_stream.ui.theme.StardustyType

/**
 * Long-Press OK (450ms) Quick Power Action Menu saving 2-3 D-pad clicks.
 */
@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun QuickContextMenuDialog(
    item: MediaItem,
    isInMyList: Boolean,
    onDismiss: () -> Unit,
    onPlayNow: () -> Unit,
    onDownloadOptions: () -> Unit,
    onOpenDetails: () -> Unit,
    onToggleMyList: () -> Unit
) {
    val firstFocus = remember { FocusRequester() }
    LaunchedEffect(Unit) { firstFocus.requestFocus() }

    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .width(380.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(StardustyColors.BgSurface)
                .border(1.5.dp, StardustyColors.AccentRose.copy(alpha = 0.5f), RoundedCornerShape(16.dp))
                .padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = item.title,
                style = StardustyType.ShelfHeader,
                maxLines = 1
            )
            Text(
                text = "${item.year} · ${item.duration} · ★ ${item.rating}",
                style = StardustyType.Caption
            )
            Spacer(Modifier.height(4.dp))

            StardustyPillButton(
                text = "Play Now",
                icon = Icons.Rounded.PlayArrow,
                isPrimary = true,
                onClick = { onDismiss(); onPlayNow() },
                modifier = Modifier.fillMaxWidth().focusRequester(firstFocus)
            )
            StardustyPillButton(
                text = "Download Options",
                icon = Icons.Rounded.Download,
                onClick = { onDismiss(); onDownloadOptions() },
                modifier = Modifier.fillMaxWidth()
            )
            StardustyPillButton(
                text = "Title Details & Episodes",
                icon = Icons.Rounded.Movie,
                onClick = { onDismiss(); onOpenDetails() },
                modifier = Modifier.fillMaxWidth()
            )
            StardustyPillButton(
                text = if (isInMyList) "Remove from My List" else "Add to My List",
                icon = if (isInMyList) Icons.Rounded.Check else Icons.Rounded.Add,
                onClick = { onToggleMyList(); onDismiss() },
                modifier = Modifier.fillMaxWidth()
            )
            StardustyPillButton(
                text = "Close",
                icon = Icons.Rounded.Public,
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            )
        }
    }
}
