package com.awsomeone.just_in_time_stream.ui.components

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Dns
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SortByAlpha
import androidx.compose.material.icons.rounded.SportsCricket
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.TheaterComedy
import androidx.compose.material.icons.rounded.Tv
import androidx.compose.material.icons.rounded.VideoLibrary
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
    val icon: ImageVector,
    val tabId: String = ""
) {
    SEARCH("search", "Search", Icons.Rounded.Search),
    HOME("home", "Home", Icons.Rounded.Home, "home"),
    MOVIES("browse/movies", "Movies", Icons.Rounded.Movie, "movies"),
    SERIES("browse/tv", "Series", Icons.Rounded.Tv, "tv"),
    DISCOVER("browse/discover", "Discover", Icons.Rounded.Explore, "discover"),
    BOLLYWOOD("browse/bollywood", "Bollywood", Icons.Rounded.TheaterComedy, "bollywood"),
    ANIME("browse/anime", "Anime", Icons.Rounded.AutoAwesome, "anime"),
    KDRAMA("browse/kdrama", "Asian Drama", Icons.Rounded.Favorite, "kdrama"),
    PAKISTANI("browse/pakistani", "Pakistani", Icons.Rounded.Public, "pakistani"),
    SPORTS("browse/sports", "Sports", Icons.Rounded.SportsCricket, "sports"),
    POPULAR("browse/popular", "New & Popular", Icons.Rounded.LocalFireDepartment, "popular"),
    ATOZ("browse/atoz", "A–Z", Icons.Rounded.SortByAlpha, "atoz"),
    MYLIST("library/mylist", "My List", Icons.Rounded.Bookmark, "mylist"),
    MYSTARDUSTY("library/mystardusty", "My Stardusty", Icons.Rounded.VideoLibrary, "mystardusty"),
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
            .padding(horizontal = 10.dp, vertical = 16.dp)
    ) {
        // Brand Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 8.dp),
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

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            contentPadding = PaddingValues(bottom = 12.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            items(NavDestination.entries, key = { it.route }) { dest ->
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
            containerColor = if (isSelected) StardustyColors.AccentRuby.copy(alpha = 0.28f) else Color.Transparent,
            focusedContainerColor = StardustyColors.AccentRuby.copy(alpha = 0.42f),
            pressedContainerColor = StardustyColors.AccentCrimson,
            contentColor = if (isSelected) StardustyColors.TextPrimary else StardustyColors.TextMuted,
            focusedContentColor = StardustyColors.TextPrimary
        ),
        border = ClickableSurfaceDefaults.border(
            border = if (isSelected) {
                Border(BorderStroke(1.2.dp, StardustyColors.AccentRuby.copy(alpha = 0.8f)), shape = shape)
            } else {
                Border.None
            },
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
                .padding(horizontal = 10.dp, vertical = 9.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .width(4.dp)
                    .height(20.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(if (isSelected) StardustyColors.AccentRuby else Color.Transparent)
            )
            Spacer(Modifier.width(6.dp))

            Box {
                Icon(
                    imageVector = destination.icon,
                    contentDescription = destination.label,
                    modifier = Modifier.size(20.dp),
                    tint = if (isSelected) StardustyColors.TextPrimary else StardustyColors.TextMuted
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
