package com.awsomeone.just_in_time_stream.feature.settings

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.unit.dp
import androidx.tv.material3.Border
import androidx.tv.material3.ClickableSurfaceDefaults
import androidx.tv.material3.ExperimentalTvMaterial3Api
import androidx.tv.material3.Surface
import androidx.tv.material3.SurfaceDefaults
import androidx.tv.material3.Text
import com.awsomeone.just_in_time_stream.repository.StardustyRepository
import com.awsomeone.just_in_time_stream.ui.components.MicroBadge
import com.awsomeone.just_in_time_stream.ui.components.StardustyPillButton
import com.awsomeone.just_in_time_stream.ui.theme.LocalDeviceTier
import com.awsomeone.just_in_time_stream.ui.theme.StardustyColors
import com.awsomeone.just_in_time_stream.ui.theme.StardustyDimens
import com.awsomeone.just_in_time_stream.ui.theme.StardustyType

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
fun ServersAndSettingsScreen(
    initialFocusServers: Boolean
) {
    val haNodes by StardustyRepository.haNodes.collectAsState()
    val smartNextEp by StardustyRepository.smartNextEpisode.collectAsState()
    val autoDelete by StardustyRepository.autoDeletePolicy.collectAsState()
    val networkRule by StardustyRepository.networkRule.collectAsState()
    val storages by StardustyRepository.storageTargets.collectAsState()
    val selectedStorageId by StardustyRepository.selectedStorageId.collectAsState()
    val perfOverride by StardustyRepository.performanceOverride.collectAsState()
    val effectiveTier = LocalDeviceTier.current

    val activeStorage = storages.firstOrNull { it.id == selectedStorageId } ?: storages.first()

    val serversFocus = remember { FocusRequester() }
    val settingsFocus = remember { FocusRequester() }

    LaunchedEffect(initialFocusServers) {
        if (initialFocusServers) {
            runCatching { serversFocus.requestFocus() }
        } else {
            runCatching { settingsFocus.requestFocus() }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(StardustyColors.BgCanvas)
            .padding(horizontal = StardustyDimens.OverscanHorizontal),
        contentPadding = PaddingValues(vertical = StardustyDimens.OverscanVertical),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "header") {
            Column {
                Text("Servers, HA Health & Settings", style = StardustyType.ScreenTitle)
                Text(
                    text = "Manage Express/Cloudflare mirrors, offline automation, and hardware performance tier",
                    style = StardustyType.Caption
                )
            }
        }

        // Section 1: HA Infrastructure
        item(key = "ha_header") {
            Spacer(Modifier.height(6.dp))
            Text(
                text = "HIGH-AVAILABILITY NODE HEALTH & MIRRORS",
                style = StardustyType.MicroBadge.copy(color = StardustyColors.AccentRose)
            )
        }

        item(key = "ha_card") {
            val shape = RoundedCornerShape(14.dp)
            Surface(
                shape = shape,
                colors = SurfaceDefaults.colors(containerColor = StardustyColors.BgCard),
                border = Border(BorderStroke(1.dp, StardustyColors.AccentRose.copy(alpha = 0.2f)), shape = shape),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    haNodes.forEach { node ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(9.dp)
                                    .clip(CircleShape)
                                    .background(if (node.isHealthy) StardustyColors.StatusLive else StardustyColors.BadgeGold)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = node.nodeId,
                                style = StardustyType.CardTitle,
                                modifier = Modifier.width(170.dp)
                            )
                            Text(
                                text = node.mirrorUrl,
                                style = StardustyType.Caption,
                                modifier = Modifier.weight(1f)
                            )
                            MicroBadge(
                                text = "${node.status} · ${node.latencyMs}ms",
                                containerColor = StardustyColors.BgSurface,
                                contentColor = StardustyColors.StatusLive
                            )
                        }
                    }

                    Spacer(Modifier.height(4.dp))
                    StardustyPillButton(
                        text = "Test All Mirrors & Origin Health Now",
                        icon = Icons.Rounded.Refresh,
                        isPrimary = true,
                        onClick = { StardustyRepository.testHANodesHealth() },
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(serversFocus)
                    )
                }
            }
        }

        // Section 2: Download Automation
        item(key = "dl_rules_header") {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "OFFLINE DOWNLOAD AUTOMATION",
                style = StardustyType.MicroBadge.copy(color = StardustyColors.AccentRose)
            )
        }

        item(key = "setting_smart_ep") {
            SettingTileRow(
                title = "Smart Next-Episode Auto-Download",
                description = "Automatically queues E+1 when current episode reaches 70% watched",
                valueText = if (smartNextEp) "ON" else "OFF",
                isHighlight = smartNextEp,
                onClick = { StardustyRepository.toggleSmartNextEpisode() },
                modifier = Modifier.focusRequester(settingsFocus)
            )
        }

        item(key = "setting_auto_delete") {
            SettingTileRow(
                title = "Auto-Delete Watched Episodes",
                description = "Automatically frees storage on TV sticks after finishing episodes",
                valueText = autoDelete.label,
                onClick = { StardustyRepository.cycleAutoDeletePolicy() }
            )
        }

        item(key = "setting_net_rule") {
            SettingTileRow(
                title = "Download Network Rule",
                description = "Control whether batch downloads run on Ethernet + Wi-Fi or Wi-Fi only",
                valueText = networkRule.label,
                onClick = { StardustyRepository.cycleNetworkRule() }
            )
        }

        item(key = "setting_storage") {
            SettingTileRow(
                title = "Default Download Storage Root",
                description = "Target drive for batch season & movie downloads",
                valueText = "${activeStorage.label} (${activeStorage.freeGb} GB Free)",
                isHighlight = activeStorage.isUsb,
                onClick = { StardustyRepository.cycleDefaultStorage() }
            )
        }

        // Section 3: Performance Tier
        item(key = "perf_header") {
            Spacer(Modifier.height(8.dp))
            Text(
                text = "HARDWARE & LOW-RAM OPTIMIZATION",
                style = StardustyType.MicroBadge.copy(color = StardustyColors.AccentRose)
            )
        }

        item(key = "setting_perf_tier") {
            SettingTileRow(
                title = "Performance Tier Override",
                description = "Effective Profile: ${effectiveTier.label} (controls Media3 buffer caps, Coil cache & focus effects)",
                valueText = perfOverride.label,
                isHighlight = true,
                onClick = { StardustyRepository.cyclePerformanceOverride() }
            )
        }
    }
}

@OptIn(ExperimentalTvMaterial3Api::class)
@Composable
private fun SettingTileRow(
    title: String,
    description: String,
    valueText: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isHighlight: Boolean = false
) {
    val shape = RoundedCornerShape(12.dp)
    Surface(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        shape = ClickableSurfaceDefaults.shape(shape),
        colors = ClickableSurfaceDefaults.colors(
            containerColor = StardustyColors.BgCard,
            focusedContainerColor = StardustyColors.BgCardHover,
            pressedContainerColor = StardustyColors.BgElevated
        ),
        border = ClickableSurfaceDefaults.border(
            border = Border(BorderStroke(1.dp, StardustyColors.AccentRose.copy(alpha = 0.16f)), shape = shape),
            focusedBorder = Border(BorderStroke(2.5.dp, StardustyColors.AccentRose), shape = shape)
        ),
        scale = ClickableSurfaceDefaults.scale(focusedScale = 1.02f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = StardustyType.CardTitle)
                Spacer(Modifier.height(2.dp))
                Text(text = description, style = StardustyType.Caption)
            }
            Spacer(Modifier.width(16.dp))
            MicroBadge(
                text = valueText,
                containerColor = if (isHighlight) StardustyColors.AccentRuby else StardustyColors.BgElevated,
                contentColor = StardustyColors.TextPrimary
            )
        }
    }
}
