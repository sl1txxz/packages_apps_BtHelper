package com.android.bluetooth.bthelper.ui

import android.Manifest
import android.annotation.SuppressLint
import android.app.Application
import android.bluetooth.BluetoothManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import com.android.bluetooth.bthelper.Constants
import com.android.bluetooth.bthelper.data.BtHelperStateStore
import com.android.bluetooth.bthelper.data.CapturedPacket
import com.android.bluetooth.bthelper.data.EnvironmentStatus
import com.android.bluetooth.bthelper.data.HookEntry
import com.android.bluetooth.bthelper.data.ListeningMode
import com.android.bluetooth.bthelper.data.ModulePreferences
import com.android.bluetooth.bthelper.data.PacketSource
import com.android.bluetooth.bthelper.data.PairedDeviceItem
import com.android.bluetooth.bthelper.data.PodsLiveState
import com.android.bluetooth.bthelper.getDeviceProtectedPrefs
import com.android.bluetooth.bthelper.pods.PodsService
import com.android.bluetooth.bthelper.utils.IconUriHelper
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow

class BtHelperViewModel(application: Application) : AndroidViewModel(application) {
    private val appContext = application.applicationContext

    val podsState: StateFlow<PodsLiveState> = BtHelperStateStore.podsState
    val preferences: StateFlow<ModulePreferences> = BtHelperStateStore.preferences
    val environment: StateFlow<EnvironmentStatus> = BtHelperStateStore.environment
    val hooks: StateFlow<List<HookEntry>> = BtHelperStateStore.hooks
    val packets: StateFlow<List<CapturedPacket>> = BtHelperStateStore.packets
    val isCapturePaused: StateFlow<Boolean> = BtHelperStateStore.isCapturePaused

    private val _pairedDevices = MutableStateFlow<List<PairedDeviceItem>>(emptyList())
    val pairedDevices: StateFlow<List<PairedDeviceItem>> = _pairedDevices.asStateFlow()

    private val _selectedPacketFilter = MutableStateFlow<PacketSource?>(null)
    val selectedPacketFilter: StateFlow<PacketSource?> = _selectedPacketFilter.asStateFlow()

    private val _snackbarEvents = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val snackbarEvents: SharedFlow<String> = _snackbarEvents.asSharedFlow()

    init {
        refreshEnvironmentAndDevices()
    }

    @SuppressLint("MissingPermission")
    fun refreshEnvironmentAndDevices() {
        val hasBtConnect = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.BLUETOOTH_CONNECT) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        val hasBtScan = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.BLUETOOTH_SCAN) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
        val hasNotif = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(appContext, Manifest.permission.POST_NOTIFICATIONS) ==
                PackageManager.PERMISSION_GRANTED
        } else {
            true
        }

        val btManager = appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val adapter = btManager?.adapter
        val btEnabled = runCatching { adapter?.isEnabled == true }.getOrDefault(false)

        val sourceDir = appContext.applicationInfo.sourceDir.orEmpty()
        val anyHookLoaded = hooks.value.any { it.updatedAtMs > 0L }

        BtHelperStateStore.updateEnvironment(
            EnvironmentStatus(
                hasBluetoothPermissions = hasBtConnect && hasBtScan,
                hasNotificationPermission = hasNotif,
                isBluetoothEnabled = btEnabled,
                isLsposedFrameworkLoaded = anyHookLoaded,
                installPath = sourceDir,
                androidVersion = "Android ${Build.VERSION.RELEASE} (API ${Build.VERSION.SDK_INT})",
                romFingerprint = Build.DISPLAY.ifEmpty { Build.FINGERPRINT },
            )
        )

        if (hasBtConnect && btEnabled && adapter != null) {
            val bonded = runCatching { adapter.bondedDevices }.getOrNull().orEmpty()
            val currentAddr = podsState.value.address
            _pairedDevices.value = bonded.map { device ->
                val name = runCatching { device.name }.getOrNull().orEmpty().ifEmpty { "Bluetooth Device" }
                val uuids = runCatching { device.uuids }.getOrNull()
                val isPods = (uuids != null && uuids.any { it == Constants.PODS_UUID }) ||
                    name.contains("airpods", ignoreCase = true)
                PairedDeviceItem(
                    address = device.address,
                    name = name,
                    isAirPodsCandidate = isPods,
                    isConnected = device.address.equals(currentAddr, ignoreCase = true) && podsState.value.isConnected,
                )
            }.sortedByDescending { it.isAirPodsCandidate }
        } else {
            _pairedDevices.value = emptyList()
        }
    }

    @SuppressLint("MissingPermission")
    fun monitorPairedDevice(item: PairedDeviceItem) {
        val btManager = appContext.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager
        val device = runCatching { btManager?.adapter?.getRemoteDevice(item.address) }.getOrNull()
        if (device == null) {
            _snackbarEvents.tryEmit("Unable to attach ${item.name} — check Bluetooth permissions.")
            return
        }
        val intent = Intent(appContext, PodsService::class.java).apply {
            action = Constants.ACTION_CONNECTED
            putExtra(android.bluetooth.BluetoothDevice.EXTRA_DEVICE, device)
        }
        runCatching { appContext.startService(intent) }
        appContext.getDeviceProtectedPrefs().edit()
            .putString(Constants.KEY_SELECTED_DEVICE_MAC, item.address)
            .apply()
        _snackbarEvents.tryEmit("Monitoring ${item.name}")
    }

    fun setListeningMode(mode: ListeningMode) {
        BtHelperStateStore.updatePodsState {
            it.copy(listeningMode = mode, lastUpdatedMs = System.currentTimeMillis())
        }
        appContext.getDeviceProtectedPrefs().edit()
            .putInt(Constants.KEY_DEFAULT_LISTENING_MODE, mode.commandValue)
            .apply()
        BtHelperStateStore.updatePreferences { it.copy(defaultListeningMode = mode) }

        val intent = Intent(appContext, PodsService::class.java).apply {
            action = Constants.ACTION_SET_ANC_MODE
            putExtra(Constants.EXTRA_MODE, mode.commandValue)
        }
        runCatching { appContext.startService(intent) }
        notifySliceChanged()
    }

    fun setAutomaticEarDetection(enabled: Boolean) {
        appContext.getDeviceProtectedPrefs().edit()
            .putBoolean(Constants.KEY_AUTOMATIC_EAR_DETECTION, enabled)
            .apply()
        BtHelperStateStore.updatePreferences { it.copy(automaticEarDetection = enabled) }
        notifySliceChanged()
    }

    fun setOnePodMode(enabled: Boolean) {
        appContext.getDeviceProtectedPrefs().edit()
            .putBoolean(Constants.KEY_ONEPOD_MODE, enabled)
            .apply()
        BtHelperStateStore.updatePreferences { it.copy(onePodMode = enabled) }
        notifySliceChanged()
    }

    fun setDisconnectWhenNotWearing(enabled: Boolean) {
        appContext.getDeviceProtectedPrefs().edit()
            .putBoolean(Constants.KEY_DISCONNECT_WHEN_NOT_WEARING, enabled)
            .apply()
        BtHelperStateStore.updatePreferences { it.copy(disconnectWhenNotWearing = enabled) }
    }

    fun setInjectMetadata(enabled: Boolean) {
        appContext.getDeviceProtectedPrefs().edit()
            .putBoolean(Constants.KEY_INJECT_METADATA, enabled)
            .apply()
        BtHelperStateStore.updatePreferences { it.copy(injectMetadata = enabled) }
    }

    fun setUseAirPodsProIcons(enabled: Boolean) {
        appContext.getDeviceProtectedPrefs().edit()
            .putBoolean(Constants.KEY_USE_AIRPODS_PRO_ICONS, enabled)
            .apply()
        BtHelperStateStore.updatePreferences { it.copy(useAirPodsProIcons = enabled) }
        if (enabled) {
            IconUriHelper.airPodsProIconMetadata(appContext)
            _snackbarEvents.tryEmit("AirPods Pro icons enabled — reopen Device details in Settings to refresh.")
        } else {
            _snackbarEvents.tryEmit("Default earbud icons restored — reopen Device details in Settings to refresh.")
        }
        notifySliceChanged()
    }

    fun setAutoInjectSlice(enabled: Boolean) {
        appContext.getDeviceProtectedPrefs().edit()
            .putBoolean(Constants.KEY_AUTO_INJECT_SLICE, enabled)
            .apply()
        BtHelperStateStore.updatePreferences { it.copy(autoInjectSlice = enabled) }
        notifySliceChanged()
    }

    fun setPacketLoggingEnabled(enabled: Boolean) {
        appContext.getDeviceProtectedPrefs().edit()
            .putBoolean(Constants.KEY_PACKET_LOGGING_ENABLED, enabled)
            .apply()
        BtHelperStateStore.updatePreferences { it.copy(packetLoggingEnabled = enabled) }
    }

    fun setPacketFilter(source: PacketSource?) {
        _selectedPacketFilter.value = source
    }

    fun toggleCapturePaused() {
        BtHelperStateStore.setCapturePaused(!BtHelperStateStore.isCapturePaused.value)
    }

    fun clearPackets() {
        BtHelperStateStore.clearPackets()
        _snackbarEvents.tryEmit("Packet buffer cleared")
    }

    fun notifyMessage(message: String) {
        _snackbarEvents.tryEmit(message)
    }

    private fun notifySliceChanged() {
        runCatching {
            appContext.contentResolver.notifyChange(
                Uri.parse("content://${Constants.AUTHORITY_SLICE}${Constants.SLICE_BTHELPER}"),
                null,
            )
        }
    }
}
