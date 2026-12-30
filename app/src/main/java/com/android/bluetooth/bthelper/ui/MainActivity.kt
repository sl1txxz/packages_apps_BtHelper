package com.android.bluetooth.bthelper.ui

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.android.bluetooth.bthelper.Constants
import com.android.bluetooth.bthelper.ui.screens.SettingsMainScreen
import com.android.bluetooth.bthelper.ui.theme.BtHelperTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BtHelperTheme {
                BtHelperApp()
            }
        }
    }
}

@Composable
private fun BtHelperApp(vm: BtHelperViewModel = viewModel()) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    val podsState by vm.podsState.collectAsStateWithLifecycle()
    val preferences by vm.preferences.collectAsStateWithLifecycle()
    val environment by vm.environment.collectAsStateWithLifecycle()
    val hooks by vm.hooks.collectAsStateWithLifecycle()
    val packets by vm.packets.collectAsStateWithLifecycle()
    val pairedDevices by vm.pairedDevices.collectAsStateWithLifecycle()
    val selectedFilter by vm.selectedPacketFilter.collectAsStateWithLifecycle()
    val isCapturePaused by vm.isCapturePaused.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        vm.snackbarEvents.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) {
        vm.refreshEnvironmentAndDevices()
    }

    val requestPermissions: () -> Unit = {
        val perms = buildList {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                add(Manifest.permission.BLUETOOTH_CONNECT)
                add(Manifest.permission.BLUETOOTH_SCAN)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
        if (perms.isNotEmpty()) {
            permissionLauncher.launch(perms.toTypedArray())
        }
    }

    val openBluetoothSettings: () -> Unit = {
        runCatching {
            context.startActivity(
                Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }.onFailure {
            vm.notifyMessage("Unable to open Bluetooth Settings")
        }
    }

    val copyToClipboard: (String, String, String) -> Unit = { label, text, confirmation ->
        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        cm?.setPrimaryClip(ClipData.newPlainText(label, text))
        vm.notifyMessage(confirmation)
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
        ) {
            SettingsMainScreen(
                podsState = podsState,
                preferences = preferences,
                environment = environment,
                hooks = hooks,
                packets = packets,
                pairedDevices = pairedDevices,
                selectedFilter = selectedFilter,
                isCapturePaused = isCapturePaused,
                onRequestPermissions = requestPermissions,
                onOpenBluetoothSettings = openBluetoothSettings,
                onRefresh = { vm.refreshEnvironmentAndDevices() },
                onSelectDevice = { vm.monitorPairedDevice(it) },
                onSelectListeningMode = { vm.setListeningMode(it) },
                onToggleEarDetection = { vm.setAutomaticEarDetection(it) },
                onToggleOnePodMode = { vm.setOnePodMode(it) },
                onToggleDisconnectWhenNotWearing = { vm.setDisconnectWhenNotWearing(it) },
                onToggleInjectMetadata = { vm.setInjectMetadata(it) },
                onToggleUseAirPodsProIcons = { vm.setUseAirPodsProIcons(it) },
                onToggleAutoInjectSlice = { vm.setAutoInjectSlice(it) },
                onTogglePacketLogging = { vm.setPacketLoggingEnabled(it) },
                onSelectFilter = { vm.setPacketFilter(it) },
                onTogglePause = { vm.toggleCapturePaused() },
                onClearPackets = { vm.clearPackets() },
                onCopyHex = { hex ->
                    copyToClipboard("BtHelper Hex", hex, "Hex frame copied")
                },
                onCopyScope = {
                    copyToClipboard(
                        "LSPosed Scope",
                        Constants.SCOPE_PACKAGES.joinToString("\n"),
                        "LSPosed scope copied",
                    )
                },
            )
        }
    }
}
