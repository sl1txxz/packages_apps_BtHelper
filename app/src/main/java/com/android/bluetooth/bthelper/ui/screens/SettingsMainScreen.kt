package com.android.bluetooth.bthelper.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.outlined.BluetoothConnected
import androidx.compose.material.icons.outlined.BluetoothDisabled
import androidx.compose.material.icons.outlined.BugReport
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DevicesOther
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Headphones
import androidx.compose.material.icons.outlined.Hearing
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.NoiseControlOff
import androidx.compose.material.icons.outlined.Pause
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.SpatialTracking
import androidx.compose.material.icons.outlined.VolumeOff
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.HourglassEmpty
import androidx.compose.material.icons.rounded.NoiseAware
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.android.bluetooth.bthelper.Constants
import com.android.bluetooth.bthelper.R
import com.android.bluetooth.bthelper.data.CapturedPacket
import com.android.bluetooth.bthelper.data.EnvironmentStatus
import com.android.bluetooth.bthelper.data.HookEntry
import com.android.bluetooth.bthelper.data.HookState
import com.android.bluetooth.bthelper.data.ListeningMode
import com.android.bluetooth.bthelper.data.ModulePreferences
import com.android.bluetooth.bthelper.data.PacketSource
import com.android.bluetooth.bthelper.data.PairedDeviceItem
import com.android.bluetooth.bthelper.data.PodsLiveState
import com.android.bluetooth.bthelper.ui.components.BatteryUnitTile
import com.android.bluetooth.bthelper.ui.components.SettingsDivider
import com.android.bluetooth.bthelper.ui.components.SettingsGroupCard
import com.android.bluetooth.bthelper.ui.components.SettingsSectionHeader
import com.android.bluetooth.bthelper.ui.components.SettingsSwitchRow
import com.android.bluetooth.bthelper.ui.components.StatusBadge
import com.android.bluetooth.bthelper.ui.components.amberAccent
import com.android.bluetooth.bthelper.ui.components.emeraldAccent
import com.android.bluetooth.bthelper.ui.components.roseAccent
import com.android.bluetooth.bthelper.ui.theme.JetBrainsMono
import com.android.bluetooth.bthelper.utils.models.AirPodsModelRegistry
import com.android.bluetooth.bthelper.utils.models.IPods
import com.android.bluetooth.bthelper.utils.models.RegularPods
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SettingsMainScreen(
    podsState: PodsLiveState,
    preferences: ModulePreferences,
    environment: EnvironmentStatus,
    hooks: List<HookEntry>,
    packets: List<CapturedPacket>,
    pairedDevices: List<PairedDeviceItem>,
    selectedFilter: PacketSource?,
    isCapturePaused: Boolean,
    onRequestPermissions: () -> Unit,
    onOpenBluetoothSettings: () -> Unit,
    onRefresh: () -> Unit,
    onSelectDevice: (PairedDeviceItem) -> Unit,
    onSelectListeningMode: (ListeningMode) -> Unit,
    onToggleEarDetection: (Boolean) -> Unit,
    onToggleOnePodMode: (Boolean) -> Unit,
    onToggleDisconnectWhenNotWearing: (Boolean) -> Unit,
    onToggleInjectMetadata: (Boolean) -> Unit,
    onToggleUseAirPodsProIcons: (Boolean) -> Unit,
    onToggleAutoInjectSlice: (Boolean) -> Unit,
    onTogglePacketLogging: (Boolean) -> Unit,
    onSelectFilter: (PacketSource?) -> Unit,
    onTogglePause: () -> Unit,
    onClearPackets: () -> Unit,
    onCopyHex: (String) -> Unit,
    onCopyScope: () -> Unit,
) {
    var showHooks by rememberSaveable { mutableStateOf(false) }
    var showPairedDevices by rememberSaveable { mutableStateOf(false) }
    var showSupportedModels by rememberSaveable { mutableStateOf(false) }

    val activeHooks = hooks.count { it.state == HookState.ACTIVE }
    val filteredPackets = remember(packets, selectedFilter) {
        if (selectedFilter == null) packets else packets.filter { it.source == selectedFilter }
    }
    val timeFormatter = remember { SimpleDateFormat("HH:mm:ss.SSS", Locale.US) }

    Column(modifier = Modifier.fillMaxSize()) {
        TopAppBar(
            title = {
                Text(
                    text = stringResource(R.string.app_name),
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            },
            actions = {
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.testTag("refresh_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Refresh,
                        contentDescription = stringResource(R.string.refresh_status),
                    )
                }
                IconButton(
                    onClick = onOpenBluetoothSettings,
                    modifier = Modifier.testTag("open_bt_settings_action"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Bluetooth,
                        contentDescription = stringResource(R.string.open_bt_settings),
                    )
                }
            },
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = MaterialTheme.colorScheme.surface,
                scrolledContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            ),
        )

        Box(
            contentAlignment = Alignment.TopCenter,
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
        ) {
            LazyColumn(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 600.dp),
            ) {
                // 1. LSPosed Hook Status Summary
                item(key = "status_card") {
                    ModuleStatusSummaryCard(
                        environment = environment,
                        activeHooks = activeHooks,
                        totalHooks = hooks.size,
                        onRequestPermissions = onRequestPermissions,
                    )
                }

                // 2. Live AirPods Battery Card
                item(key = "airpods_card") {
                    Spacer(modifier = Modifier.height(4.dp))
                    AirPodsBatteryCard(
                        podsState = podsState,
                        useAirPodsProIcons = preferences.useAirPodsProIcons,
                        onOpenBluetoothSettings = onOpenBluetoothSettings,
                    )
                }

                // 3. Listening Mode (mutually exclusive switches)
                item(key = "listening_mode_section") {
                    SettingsSectionHeader(title = stringResource(R.string.listening_mode_title))
                    SettingsGroupCard {
                        val modes = listOf(
                            Triple(
                                ListeningMode.OFF,
                                R.string.listening_off_summary,
                                Icons.Outlined.VolumeOff,
                            ),
                            Triple(
                                ListeningMode.NOISE_CANCELLATION,
                                R.string.listening_anc_summary,
                                Icons.Outlined.NoiseControlOff,
                            ),
                            Triple(
                                ListeningMode.TRANSPARENCY,
                                R.string.listening_transparency_summary,
                                Icons.Rounded.NoiseAware,
                            ),
                            Triple(
                                ListeningMode.ADAPTIVE,
                                R.string.listening_adaptive_summary,
                                Icons.Outlined.AutoAwesome,
                            ),
                        )
                        modes.forEachIndexed { index, (mode, summaryRes, icon) ->
                            val isActive = podsState.listeningMode == mode
                            SettingsSwitchRow(
                                title = mode.label,
                                summary = stringResource(summaryRes),
                                icon = icon,
                                checked = isActive,
                                onCheckedChange = { checked ->
                                    val next = if (checked) mode else ListeningMode.OFF
                                    onSelectListeningMode(next)
                                },
                                modifier = Modifier.testTag("switch_mode_${mode.name.lowercase()}"),
                            )
                            if (index < modes.lastIndex) {
                                SettingsDivider()
                            }
                        }
                    }
                }

                // 4. Wear Detection & Audio switches
                item(key = "wear_detection_section") {
                    SettingsSectionHeader(title = stringResource(R.string.ear_detection_section))
                    SettingsGroupCard {
                        SettingsSwitchRow(
                            title = stringResource(R.string.automatic_ear_detection_title),
                            summary = stringResource(R.string.automatic_ear_detection_summary),
                            icon = Icons.Outlined.Hearing,
                            checked = preferences.automaticEarDetection,
                            onCheckedChange = onToggleEarDetection,
                            modifier = Modifier.testTag("switch_ear_detection"),
                        )
                        SettingsDivider()
                        SettingsSwitchRow(
                            title = stringResource(R.string.onepod_mode_title),
                            summary = stringResource(R.string.onepod_mode_summary),
                            icon = Icons.Outlined.SpatialTracking,
                            checked = preferences.onePodMode,
                            onCheckedChange = onToggleOnePodMode,
                            modifier = Modifier.testTag("switch_onepod_mode"),
                        )
                        SettingsDivider()
                        SettingsSwitchRow(
                            title = stringResource(R.string.disconnect_when_not_wearing_title),
                            summary = stringResource(R.string.disconnect_when_not_wearing_summary),
                            icon = Icons.Outlined.BluetoothDisabled,
                            checked = preferences.disconnectWhenNotWearing,
                            onCheckedChange = onToggleDisconnectWhenNotWearing,
                            modifier = Modifier.testTag("switch_disconnect_not_wearing"),
                        )
                    }
                }

                // 5. Settings Integration switches
                item(key = "settings_integration_section") {
                    SettingsSectionHeader(title = stringResource(R.string.settings_integration_section))
                    SettingsGroupCard {
                        SettingsSwitchRow(
                            title = stringResource(R.string.inject_metadata_title),
                            summary = stringResource(R.string.inject_metadata_summary),
                            icon = Icons.Outlined.Settings,
                            checked = preferences.injectMetadata,
                            onCheckedChange = onToggleInjectMetadata,
                            modifier = Modifier.testTag("switch_inject_metadata"),
                        )
                        SettingsDivider()
                        SettingsSwitchRow(
                            title = stringResource(R.string.use_airpods_pro_icons_title),
                            summary = stringResource(R.string.use_airpods_pro_icons_summary),
                            icon = Icons.Outlined.Headphones,
                            checked = preferences.useAirPodsProIcons,
                            onCheckedChange = onToggleUseAirPodsProIcons,
                            modifier = Modifier.testTag("switch_use_airpods_pro_icons"),
                        )
                        IconStylePreviewStrip(
                            useAirPodsProIcons = preferences.useAirPodsProIcons,
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp),
                        )
                        SettingsDivider()
                        SettingsSwitchRow(
                            title = stringResource(R.string.auto_inject_slice_title),
                            summary = stringResource(R.string.auto_inject_slice_summary),
                            icon = Icons.Outlined.Widgets,
                            checked = preferences.autoInjectSlice,
                            onCheckedChange = onToggleAutoInjectSlice,
                            modifier = Modifier.testTag("switch_auto_inject_slice"),
                        )
                    }
                }

                // 6. Diagnostics & Devices (switch-controlled inline sections)
                item(key = "diagnostics_section") {
                    SettingsSectionHeader(title = stringResource(R.string.diagnostics_section))
                    SettingsGroupCard {
                        // Hook Status switch + expandable rows
                        SettingsSwitchRow(
                            title = stringResource(R.string.show_hooks_title),
                            summary = stringResource(R.string.show_hooks_summary),
                            icon = Icons.Outlined.Extension,
                            checked = showHooks,
                            onCheckedChange = { showHooks = it },
                            modifier = Modifier.testTag("switch_show_hooks"),
                        )
                        AnimatedVisibility(
                            visible = showHooks,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut(),
                        ) {
                            Column(
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
                            ) {
                                hooks.forEach { entry ->
                                    HookStatusRow(entry = entry)
                                }
                            }
                        }

                        SettingsDivider()

                        // Packet Logging switch + inline inspector
                        SettingsSwitchRow(
                            title = stringResource(R.string.packet_logging_title),
                            summary = stringResource(R.string.packet_logging_summary),
                            icon = Icons.Outlined.BugReport,
                            checked = preferences.packetLoggingEnabled,
                            onCheckedChange = onTogglePacketLogging,
                            modifier = Modifier.testTag("switch_packet_logging"),
                        )
                        AnimatedVisibility(
                            visible = preferences.packetLoggingEnabled,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut(),
                        ) {
                            PacketInspectorInlineSection(
                                packets = filteredPackets,
                                selectedFilter = selectedFilter,
                                isCapturePaused = isCapturePaused,
                                timeFormatter = timeFormatter,
                                onSelectFilter = onSelectFilter,
                                onTogglePause = onTogglePause,
                                onClearPackets = onClearPackets,
                                onCopyHex = onCopyHex,
                            )
                        }

                        SettingsDivider()

                        // Paired Devices switch + inline list
                        SettingsSwitchRow(
                            title = stringResource(R.string.paired_devices_title),
                            summary = stringResource(R.string.paired_devices_summary),
                            icon = Icons.Outlined.BluetoothConnected,
                            checked = showPairedDevices,
                            onCheckedChange = { showPairedDevices = it },
                            modifier = Modifier.testTag("switch_show_paired_devices"),
                        )
                        AnimatedVisibility(
                            visible = showPairedDevices,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut(),
                        ) {
                            PairedDevicesInlineSection(
                                pairedDevices = pairedDevices,
                                onSelectDevice = onSelectDevice,
                            )
                        }

                        SettingsDivider()

                        // Supported Models switch + inline catalog
                        SettingsSwitchRow(
                            title = stringResource(R.string.show_supported_models_title),
                            summary = stringResource(R.string.show_supported_models_summary),
                            icon = Icons.Outlined.DevicesOther,
                            checked = showSupportedModels,
                            onCheckedChange = { showSupportedModels = it },
                            modifier = Modifier.testTag("switch_show_models"),
                        )
                        AnimatedVisibility(
                            visible = showSupportedModels,
                            enter = expandVertically() + fadeIn(),
                            exit = shrinkVertically() + fadeOut(),
                        ) {
                            SupportedModelsInlineSection(models = AirPodsModelRegistry.allModels)
                        }
                    }
                }

                // 7. LSPosed Scope card
                item(key = "scope_section") {
                    SettingsSectionHeader(title = stringResource(R.string.module_scope_title))
                    SettingsGroupCard {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.module_setup_summary),
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Constants.SCOPE_PACKAGES.forEach { pkg ->
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 3.dp),
                                ) {
                                    Text(
                                        text = pkg,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            TextButton(
                                onClick = onCopyScope,
                                modifier = Modifier
                                    .align(Alignment.End)
                                    .testTag("copy_scope_button"),
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.ContentCopy,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp),
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(stringResource(R.string.action_copy_scope))
                            }
                        }
                    }
                }

                item(key = "bottom_spacer") {
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        }
    }
}

@Composable
private fun ModuleStatusSummaryCard(
    environment: EnvironmentStatus,
    activeHooks: Int,
    totalHooks: Int,
    onRequestPermissions: () -> Unit,
) {
    val allActive = totalHooks > 0 && activeHooks == totalHooks
    val partialActive = activeHooks in 1 until totalHooks
    val statusText = when {
        allActive -> stringResource(R.string.status_lsposed_active)
        partialActive -> stringResource(R.string.status_lsposed_partial)
        else -> stringResource(R.string.status_lsposed_inactive)
    }
    val statusTint = when {
        allActive -> emeraldAccent()
        partialActive -> amberAccent()
        else -> MaterialTheme.colorScheme.onSurfaceVariant
    }
    val statusContainer = when {
        allActive -> emeraldAccent().copy(alpha = 0.14f)
        partialActive -> amberAccent().copy(alpha = 0.14f)
        else -> MaterialTheme.colorScheme.surfaceContainerHighest
    }

    SettingsGroupCard {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(MaterialTheme.colorScheme.primaryContainer),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Memory,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = statusText,
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = "$activeHooks / $totalHooks hooks • ${stringResource(R.string.status_xposed_api)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                StatusBadge(
                    label = if (allActive) "Active" else if (partialActive) "Partial" else "Standby",
                    tint = statusTint,
                    containerColor = statusContainer,
                )
            }
            if (environment.androidVersion.isNotBlank()) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = buildString {
                        append(environment.androidVersion)
                        if (environment.romFingerprint.isNotBlank()) {
                            append(" • ")
                            append(environment.romFingerprint)
                        }
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (!environment.hasBluetoothPermissions) {
                Spacer(modifier = Modifier.height(12.dp))
                FilledTonalButton(
                    onClick = onRequestPermissions,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("grant_permissions_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Bluetooth,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.grant_permissions))
                }
            }
        }
    }
}

@Composable
private fun IconStylePreviewStrip(
    useAirPodsProIcons: Boolean,
    modifier: Modifier = Modifier,
) {
    val leftRes = if (useAirPodsProIcons) R.drawable.airpods_pro_left else R.drawable.ic_earbud_left
    val caseRes = if (useAirPodsProIcons) R.drawable.airpods_pro_case else R.drawable.ic_earbud_case
    val rightRes = if (useAirPodsProIcons) R.drawable.airpods_pro_right else R.drawable.ic_earbud_right
    val caption = stringResource(
        if (useAirPodsProIcons) R.string.icon_preview_airpods_pro else R.string.icon_preview_default
    )

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier
            .fillMaxWidth()
            .testTag("icon_style_preview"),
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
        ) {
            Row(
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                IconPreviewCircle(label = stringResource(R.string.battery_left), iconRes = leftRes)
                IconPreviewCircle(label = stringResource(R.string.battery_case), iconRes = caseRes)
                IconPreviewCircle(label = stringResource(R.string.battery_right), iconRes = rightRes)
            }
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = caption,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun IconPreviewCircle(
    label: String,
    iconRes: Int,
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(24.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        ) {
            Image(
                painter = painterResource(id = iconRes),
                contentDescription = label,
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(32.dp),
            )
        }
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun AirPodsBatteryCard(
    podsState: PodsLiveState,
    useAirPodsProIcons: Boolean,
    onOpenBluetoothSettings: () -> Unit,
) {
    val model = podsState.model
    val showTelemetry = podsState.isConnected || podsState.hasAnyBattery
    val mainRes = if (useAirPodsProIcons) R.drawable.airpods_pro else model?.mainDrawable

    SettingsGroupCard {
        if (showTelemetry) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    if (mainRes != null) {
                        Image(
                            painter = painterResource(id = mainRes),
                            contentDescription = model?.model ?: "AirPods Pro",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.size(56.dp),
                        )
                    } else {
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Headphones,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = podsState.deviceName.ifBlank { model?.model ?: "AirPods" },
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        val subtitle = buildString {
                            append(model?.model ?: "Apple AirPods")
                            if (podsState.lidOpen) {
                                append(" • ")
                                append(stringResource(R.string.lid_open))
                            }
                        }
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    StatusBadge(
                        label = podsState.listeningMode.label,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                    )
                }

                Spacer(modifier = Modifier.height(14.dp))
                if (podsState.isSingleHeadset) {
                    BatteryUnitTile(
                        label = stringResource(R.string.battery_headset),
                        level = podsState.headsetBattery,
                        isCharging = podsState.isHeadsetCharging,
                        isInEar = null,
                        imageRes = mainRes ?: R.drawable.ic_headphones,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    val regular = model as? RegularPods
                    val leftRes = if (useAirPodsProIcons) R.drawable.airpods_pro_left
                    else regular?.leftDrawable ?: R.drawable.ic_earbud_left
                    val rightRes = if (useAirPodsProIcons) R.drawable.airpods_pro_right
                    else regular?.rightDrawable ?: R.drawable.ic_earbud_right
                    val caseRes = if (useAirPodsProIcons) R.drawable.airpods_pro_case
                    else regular?.caseDrawable ?: R.drawable.ic_earbud_case
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        BatteryUnitTile(
                            label = stringResource(R.string.battery_left),
                            level = podsState.leftBattery,
                            isCharging = podsState.isLeftCharging,
                            isInEar = podsState.isLeftInEar,
                            imageRes = leftRes,
                            modifier = Modifier.weight(1f),
                        )
                        BatteryUnitTile(
                            label = stringResource(R.string.battery_right),
                            level = podsState.rightBattery,
                            isCharging = podsState.isRightCharging,
                            isInEar = podsState.isRightInEar,
                            imageRes = rightRes,
                            modifier = Modifier.weight(1f),
                        )
                        BatteryUnitTile(
                            label = stringResource(R.string.battery_case),
                            level = podsState.caseBattery,
                            isCharging = podsState.isCaseCharging,
                            isInEar = null,
                            imageRes = caseRes,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
        } else {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Headphones,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.no_airpods_title),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = stringResource(R.string.no_airpods_subtitle),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
                OutlinedButton(
                    onClick = onOpenBluetoothSettings,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_bt_settings_button"),
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Bluetooth,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp),
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.open_bt_settings))
                }
            }
        }
    }
}

@Composable
private fun HookStatusRow(entry: HookEntry) {
    val (icon, tint, container) = when (entry.state) {
        HookState.ACTIVE -> Triple(
            Icons.Rounded.CheckCircle,
            emeraldAccent(),
            emeraldAccent().copy(alpha = 0.14f),
        )
        HookState.FAILED -> Triple(
            Icons.Rounded.ErrorOutline,
            roseAccent(),
            roseAccent().copy(alpha = 0.14f),
        )
        HookState.UNSUPPORTED_SIGNATURE -> Triple(
            Icons.Rounded.WarningAmber,
            amberAccent(),
            amberAccent().copy(alpha = 0.14f),
        )
        HookState.NOT_LOADED -> Triple(
            Icons.Rounded.HourglassEmpty,
            MaterialTheme.colorScheme.onSurfaceVariant,
            MaterialTheme.colorScheme.surfaceContainerHighest,
        )
    }

    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = entry.state.label,
                    tint = tint,
                    modifier = Modifier.size(18.dp),
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = entry.hookName,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                StatusBadge(
                    label = entry.state.label,
                    tint = tint,
                    containerColor = container,
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${entry.targetPackage} • ${entry.targetSignature}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.primary,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = entry.message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PacketInspectorInlineSection(
    packets: List<CapturedPacket>,
    selectedFilter: PacketSource?,
    isCapturePaused: Boolean,
    timeFormatter: SimpleDateFormat,
    onSelectFilter: (PacketSource?) -> Unit,
    onTogglePause: () -> Unit,
    onClearPackets: () -> Unit,
    onCopyHex: (String) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
        ) {
            FilterChip(
                selected = selectedFilter == null,
                onClick = { onSelectFilter(null) },
                label = { Text("All") },
                modifier = Modifier.testTag("filter_all"),
            )
            PacketSource.entries.forEach { source ->
                FilterChip(
                    selected = selectedFilter == source,
                    onClick = { onSelectFilter(source) },
                    label = { Text(source.label) },
                    modifier = Modifier.testTag("filter_${source.name.lowercase()}"),
                )
            }
        }

        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Text(
                text = "${packets.size} frames",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.weight(1f),
            )
            TextButton(
                onClick = onTogglePause,
                contentPadding = PaddingValues(horizontal = 10.dp),
                modifier = Modifier.testTag("pause_capture_button"),
            ) {
                Icon(
                    imageVector = if (isCapturePaused) Icons.Outlined.PlayArrow else Icons.Outlined.Pause,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(
                    stringResource(
                        if (isCapturePaused) R.string.action_resume_capture else R.string.action_pause_capture
                    )
                )
            }
            TextButton(
                onClick = onClearPackets,
                colors = ButtonDefaults.textButtonColors(contentColor = roseAccent()),
                contentPadding = PaddingValues(horizontal = 10.dp),
                modifier = Modifier.testTag("clear_packets_button"),
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp),
                )
                Spacer(modifier = Modifier.width(4.dp))
                Text(stringResource(R.string.action_clear_logs))
            }
        }

        if (packets.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.diagnostics_empty_packets),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp),
                )
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                packets.take(25).forEach { pkt ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Text(
                                    text = "${pkt.source.label} • ${pkt.direction.name}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.weight(1f),
                                )
                                Text(
                                    text = timeFormatter.format(Date(pkt.timestampMs)),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                IconButton(
                                    onClick = { onCopyHex(pkt.hexPayload) },
                                ) {
                                    Icon(
                                        imageVector = Icons.Outlined.ContentCopy,
                                        contentDescription = stringResource(R.string.action_copy_hex),
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(16.dp),
                                    )
                                }
                            }
                            Text(
                                text = pkt.summary,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            if (pkt.hexPayload.isNotBlank()) {
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = pkt.hexPayload,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 3,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun PairedDevicesInlineSection(
    pairedDevices: List<PairedDeviceItem>,
    onSelectDevice: (PairedDeviceItem) -> Unit,
) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
    ) {
        if (pairedDevices.isEmpty()) {
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = stringResource(R.string.paired_devices_empty),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(12.dp),
                )
            }
        } else {
            pairedDevices.forEach { device ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectDevice(device) }
                        .testTag("paired_device_${device.address}"),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                    ) {
                        Icon(
                            imageVector = if (device.isAirPodsCandidate) {
                                Icons.Outlined.Headphones
                            } else {
                                Icons.Outlined.Bluetooth
                            },
                            contentDescription = null,
                            tint = if (device.isAirPodsCandidate) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            modifier = Modifier.size(20.dp),
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = device.name,
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                            )
                            Text(
                                text = device.address,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        if (device.isConnected) {
                            StatusBadge(
                                label = "Active",
                                tint = emeraldAccent(),
                                containerColor = emeraldAccent().copy(alpha = 0.14f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SupportedModelsInlineSection(models: List<IPods>) {
    Column(
        verticalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, bottom = 12.dp),
    ) {
        models.forEach { model ->
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surfaceContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                ) {
                    Image(
                        painter = painterResource(id = model.mainDrawable),
                        contentDescription = model.model,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier.size(38.dp),
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = model.model,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = "0x%04X • %s".format(
                                model.modelId,
                                model.modelNumbers.joinToString(", "),
                            ),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (model.supportsListeningModes) {
                        StatusBadge(
                            label = if (model.supportsAdaptiveMode) "Adaptive" else "ANC",
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            containerColor = MaterialTheme.colorScheme.primaryContainer,
                        )
                    }
                }
            }
        }
    }
}
