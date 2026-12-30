package com.android.bluetooth.bthelper.data

import com.android.bluetooth.bthelper.Constants
import java.util.concurrent.atomic.AtomicLong
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

object BtHelperStateStore {
    private const val MAX_PACKETS = 120
    private val packetIdSeq = AtomicLong(1L)

    private val _podsState = MutableStateFlow(PodsLiveState())
    val podsState: StateFlow<PodsLiveState> = _podsState.asStateFlow()

    private val _preferences = MutableStateFlow(ModulePreferences())
    val preferences: StateFlow<ModulePreferences> = _preferences.asStateFlow()

    private val _environment = MutableStateFlow(EnvironmentStatus())
    val environment: StateFlow<EnvironmentStatus> = _environment.asStateFlow()

    private val _isCapturePaused = MutableStateFlow(false)
    val isCapturePaused: StateFlow<Boolean> = _isCapturePaused.asStateFlow()

    private val _packets = MutableStateFlow<List<CapturedPacket>>(emptyList())
    val packets: StateFlow<List<CapturedPacket>> = _packets.asStateFlow()

    private val _hooks = MutableStateFlow(defaultHookEntries())
    val hooks: StateFlow<List<HookEntry>> = _hooks.asStateFlow()

    fun updatePodsState(transform: (PodsLiveState) -> PodsLiveState) {
        _podsState.update(transform)
    }

    fun updatePreferences(transform: (ModulePreferences) -> ModulePreferences) {
        _preferences.update(transform)
    }

    fun updateEnvironment(status: EnvironmentStatus) {
        _environment.value = status
    }

    fun setCapturePaused(paused: Boolean) {
        _isCapturePaused.value = paused
    }

    fun clearPackets() {
        _packets.value = emptyList()
    }

    fun recordPacket(
        source: PacketSource,
        direction: PacketDirection,
        bytes: ByteArray,
        summary: String,
        decodedFields: Map<String, String> = emptyMap(),
    ) {
        if (!_preferences.value.packetLoggingEnabled || _isCapturePaused.value) return
        val hex = bytes.joinToString(" ") { "%02X".format(it) }
        val entry = CapturedPacket(
            id = packetIdSeq.getAndIncrement(),
            timestampMs = System.currentTimeMillis(),
            source = source,
            direction = direction,
            hexPayload = hex,
            summary = summary,
            decodedFields = decodedFields,
        )
        _packets.update { current ->
            (listOf(entry) + current).take(MAX_PACKETS)
        }
    }

    fun recordHookEvent(
        targetPackage: String,
        hookName: String,
        signature: String,
        state: HookState,
        message: String,
    ) {
        val now = System.currentTimeMillis()
        _hooks.update { current ->
            val index = current.indexOfFirst {
                it.targetPackage == targetPackage && it.hookName == hookName
            }
            val updated = HookEntry(
                id = "${targetPackage}_$hookName".lowercase().replace(" ", "_"),
                targetPackage = targetPackage,
                hookName = hookName,
                targetSignature = signature,
                state = state,
                message = message,
                updatedAtMs = now,
            )
            if (index >= 0) {
                current.toMutableList().also { it[index] = updated }
            } else {
                current + updated
            }
        }
        recordPacket(
            source = PacketSource.HOOK,
            direction = PacketDirection.SYS,
            bytes = byteArrayOf(),
            summary = "$targetPackage • $hookName: ${state.label}",
            decodedFields = mapOf(
                "signature" to signature,
                "detail" to message,
            ),
        )
    }

    fun metadataSnapshotFor(address: String): Map<Int, ByteArray> {
        if (!_preferences.value.injectMetadata) return emptyMap()
        val state = _podsState.value
        if (state.address.isEmpty() || !state.address.equals(address, ignoreCase = true)) {
            return emptyMap()
        }
        val map = mutableMapOf<Int, ByteArray>()
        state.model?.let { model ->
            map[Constants.METADATA_MANUFACTURER_NAME] = model.manufacturer.toByteArray()
            map[Constants.METADATA_MODEL_NAME] = model.shortName.toByteArray()
            map[Constants.METADATA_DEVICE_TYPE] = Constants.DEVICE_TYPE_UNTETHERED_HEADSET.toByteArray()
            map[Constants.METADATA_IS_UNTETHERED_HEADSET] = "TRUE".toByteArray()
            map[Constants.METADATA_MAIN_LOW_BATTERY_THRESHOLD] = model.lowBattThreshold.toString().toByteArray()
        }
        if (state.isSingleHeadset) {
            if (state.headsetBattery in 0..100) {
                map[Constants.METADATA_MAIN_BATTERY] = state.headsetBattery.toString().toByteArray()
                map[Constants.METADATA_MAIN_CHARGING] = state.isHeadsetCharging.toString().uppercase().toByteArray()
            }
        } else {
            if (state.leftBattery in 0..100) {
                map[Constants.METADATA_UNTETHERED_LEFT_BATTERY] = state.leftBattery.toString().toByteArray()
                map[Constants.METADATA_UNTETHERED_LEFT_CHARGING] = state.isLeftCharging.toString().uppercase().toByteArray()
            }
            if (state.rightBattery in 0..100) {
                map[Constants.METADATA_UNTETHERED_RIGHT_BATTERY] = state.rightBattery.toString().toByteArray()
                map[Constants.METADATA_UNTETHERED_RIGHT_CHARGING] = state.isRightCharging.toString().uppercase().toByteArray()
            }
            if (state.caseBattery in 0..100) {
                map[Constants.METADATA_UNTETHERED_CASE_BATTERY] = state.caseBattery.toString().toByteArray()
                map[Constants.METADATA_UNTETHERED_CASE_CHARGING] = state.isCaseCharging.toString().uppercase().toByteArray()
            }
            if (state.unifiedBattery in 0..100) {
                map[Constants.METADATA_MAIN_BATTERY] = state.unifiedBattery.toString().toByteArray()
                map[Constants.METADATA_MAIN_CHARGING] = (state.isLeftCharging && state.isRightCharging).toString().uppercase().toByteArray()
            }
        }
        if (_preferences.value.autoInjectSlice) {
            val sliceUri = "content://${Constants.AUTHORITY_SLICE}${Constants.SLICE_BTHELPER}?${Constants.PARAM_MAC_ADDRESS}=$address"
            map[Constants.METADATA_ENHANCED_SETTINGS_UI_URI] = sliceUri.toByteArray()
        }
        map[Constants.METADATA_COMPANION_APP] = Constants.AUTHORITY_BTHELPER.toByteArray()
        map[Constants.METADATA_SOFTWARE_VERSION] = Constants.COMPANION_TYPE_NONE.toByteArray()
        return map
    }

    private fun defaultHookEntries(): List<HookEntry> = listOf(
        HookEntry(
            id = "settings_metadata_reader",
            targetPackage = Constants.PKG_SETTINGS,
            hookName = "Metadata Reader",
            targetSignature = "android.bluetooth.BluetoothDevice#getMetadata(int)",
        ),
        HookEntry(
            id = "settings_slice_inject",
            targetPackage = Constants.PKG_SETTINGS,
            hookName = "SettingsLib Slice Injection",
            targetSignature = "com.android.settings.bluetooth.BluetoothDetailsHeaderController / SlicePreferenceController",
        ),
        HookEntry(
            id = "settings_battery_icons",
            targetPackage = Constants.PKG_SETTINGS,
            hookName = "Untethered Battery & Icons",
            targetSignature = "com.android.settingslib.bluetooth.BluetoothUtils#getBtClassDrawableWithDescription",
        ),
        HookEntry(
            id = "bt_l2cap_basic_mode",
            targetPackage = Constants.PKG_BLUETOOTH,
            hookName = "L2CAP Basic Mode Quirk",
            targetSignature = "android.bluetooth.BluetoothSocket#connect / l2cap",
        ),
        HookEntry(
            id = "bt_metadata_bridge",
            targetPackage = Constants.PKG_BLUETOOTH,
            hookName = "Metadata Cache Sync",
            targetSignature = "com.android.bluetooth.btservice.AdapterService#getMetadata",
        ),
    )
}
