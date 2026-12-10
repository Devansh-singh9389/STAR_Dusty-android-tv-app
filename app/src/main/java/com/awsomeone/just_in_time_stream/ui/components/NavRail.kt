package com.awsomeone.just_in_time_stream.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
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
import com.awsomeone.just_in_time_stream.ui.theme.StardustyColors
import com.awsomeone.just_in_time_stream.ui.theme.StardustyDimens
import com.awsomeone.just_in_time_stream.ui.theme.StardustyType

enum class NavDestination(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    SEARCH("search", "Search", Icons.Rounded.Search),
    HOME("home/ALL", "Home", Icons.Rounded.Home),
    MOVIES("home/MOVIES", "Movies", Icons.Rounded.Movie),
    SERIES("home/SERIES", "Series", Icons.Rounded.Tv),
    ANIME("home/ANIME", "Anime & Regional", Icons.Rounded.AutoAwesome),
    VAULT("vault", "Offline Vault", Icons.Rounded.DownloadForOffline),
    SERVERS("servers", "Servers & Health", Icons.Rounded.Dns),
    SETTINGS("settings", "Settings", Icons.Rounded.Settings)
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun CollapsibleNavRail(
    activeDestination: NavDestination,
    downloadCount: Int,
    primaryLatencyMs: Int,
    railFocusRequester: FocusRequester,
    onSelect: (NavDestination) -> Unit,
    modifier: Modifier = Modifier
) {
    var hasRailFocus by remember { mutableStateOf(false) }

    val railWidth = if (hasRailFocus) StardustyDimens.RailExpandedWidth else StardustyDimens.RailCollapsedWidth

    Column(
        modifier = modifier
            .width(railWidth)
            .fillMaxHeight()
            .background(StardustyColors.BgSurface.copy(alpha = if (hasRailFocus) 0.98f else 0.94f))
            .animateContentSize(animationSpec = tween(durationMillis = 160))
            .onFocusChanged { focusState ->
                hasRailFocus = focusState.hasFocus
            }
            .padding(horizontal = 10.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        // Brand Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(StardustyColors.AccentRuby),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Star,
                    contentDescription = "Stardusty",
                    tint = StardustyColors.TextPrimary,
                    modifier = Modifier.size(20.dp)
                )
            }
            if (hasRailFocus) {
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        text = "STARDUSTY",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 1.4.sp,
                        color = StardustyColors.TextPrimary
                    )
                    Text(
                        text = "CINEMA TV",
                        fontSize = 10.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 1.sp,
                        color = StardustyColors.AccentRose
                    )
                }
            }
        }

        Spacer(Modifier.height(6.dp))

        NavDestination.entries.forEach { dest ->
            val isSelected = dest == activeDestination
            val badgeText = when (dest) {
                NavDestination.VAULT -> if (downloadCount > 0) downloadCount.toString() else null
                NavDestination.SERVERS -> "${primaryLatencyMs}ms"
                else -> null
            }
            val badgeColor = when (dest) {
                NavDestination.SERVERS -> StardustyColors.StatusLive
                else -> StardustyColors.AccentRuby
            }

            val itemModifier = if (isSelected) {
                Modifier.focusRequester(railFocusRequester)
            } else {
                Modifier
            }

            NavRailItemRow(
                destination = dest,
                isSelected = isSelected,
                isExpanded = hasRailFocus,
                badgeText = badgeText,
                badgeColor = badgeColor,
                onClick = { onSelect(dest) },
                modifier = itemModifier
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun NavRailItemRow(
    destination: NavDestination,
    isSelected: Boolean,
    isExpanded: Boolean,
    badgeText: String?,
    badgeColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(12.dp)

    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = ClickableSurfaceDefaults.shape(shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = if (isSelected) StardustyColors.BgElevated else Color.Transparent,
            focusedContainerColor = StardustyColors.AccentRuby.copy(alpha = 0.28f),
            pressedContainerColor = StardustyColors.AccentCrimson,
            contentColor = if (isSelected) StardustyColors.TextPrimary else StardustyColors.TextMuted,
            focusedContentColor = StardustyColors.TextPrimary
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border.None,
            focusedBorder = Border(
                BorderStroke(2.dp, StardustyColors.AccentRose),
                shape = shape
            )
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.03f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left active indicator bar
            Box(
                modifier = Modifier
                    .width(3.dp)
                    .height(18.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (isSelected) StardustyColors.AccentRuby else Color.Transparent)
            )
            Spacer(Modifier.width(6.dp))

            Box {
                Icon(
                    imageVector = destination.icon,
                    contentDescription = destination.label,
                    modifier = Modifier.size(20.dp),
                    tint = if (isSelected) StardustyColors.AccentRose else StardustyColors.TextSecondary
                )
                if (!isExpanded && destination == NavDestination.SERVERS) {
                    Box(
                        modifier = Modifier
                            .size(7.dp)
                            .clip(CircleShape)
                            .background(StardustyColors.StatusLive)
                            .align(Alignment.TopEnd)
                    )
                }
            }

            if (isExpanded) {
                Spacer(Modifier.width(12.dp))
                Text(
                    text = destination.label,
                    style = StardustyType.CardTitle.copy(
                        color = if (isSelected) StardustyColors.TextPrimary else StardustyColors.TextSecondary
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                if (badgeText != null) {
                    MicroBadge(
                        text = badgeText,
                        containerColor = badgeColor,
                        contentColor = if (badgeColor == StardustyColors.StatusLive) StardustyColors.BgCanvas else StardustyColors.TextPrimary
                    )
                }
            }
        }
    }
}
