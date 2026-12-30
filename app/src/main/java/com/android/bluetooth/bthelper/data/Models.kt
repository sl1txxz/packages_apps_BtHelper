package com.android.bluetooth.bthelper.data

import com.android.bluetooth.bthelper.Constants
import com.android.bluetooth.bthelper.utils.models.IPods

const val BATTERY_UNKNOWN = -1

enum class ListeningMode(val commandValue: Int, val label: String) {
    OFF(1, "Off"),
    NOISE_CANCELLATION(2, "Noise Cancel"),
    TRANSPARENCY(3, "Transparency"),
    ADAPTIVE(4, "Adaptive");

    companion object {
        fun fromCommandValue(value: Int): ListeningMode =
            entries.firstOrNull { it.commandValue == value } ?: OFF
    }
}

enum class HookState(val label: String) {
    ACTIVE("Active"),
    FAILED("Failed"),
    NOT_LOADED("Not loaded"),
    UNSUPPORTED_SIGNATURE("Signature mismatch"),
}

data class HookEntry(
    val id: String,
    val targetPackage: String,
    val hookName: String,
    val targetSignature: String,
    val state: HookState = HookState.NOT_LOADED,
    val message: String = "Waiting for target process load via LSPosed",
    val updatedAtMs: Long = 0L,
)

enum class PacketSource(val label: String) {
    BLE_PROXIMITY("BLE"),
    AACP_L2CAP("AACP"),
    METADATA("Metadata"),
    HOOK("Hooks"),
}

enum class PacketDirection {
    RX,
    TX,
    SYS,
}

data class CapturedPacket(
    val id: Long,
    val timestampMs: Long,
    val source: PacketSource,
    val direction: PacketDirection,
    val hexPayload: String,
    val summary: String,
    val decodedFields: Map<String, String> = emptyMap(),
)

data class PairedDeviceItem(
    val address: String,
    val name: String,
    val isAirPodsCandidate: Boolean,
    val isConnected: Boolean,
)

data class PodsLiveState(
    val address: String = "",
    val deviceName: String = "",
    val isConnected: Boolean = false,
    val model: IPods? = null,
    val leftBattery: Int = BATTERY_UNKNOWN,
    val rightBattery: Int = BATTERY_UNKNOWN,
    val caseBattery: Int = BATTERY_UNKNOWN,
    val headsetBattery: Int = BATTERY_UNKNOWN,
    val isLeftCharging: Boolean = false,
    val isRightCharging: Boolean = false,
    val isCaseCharging: Boolean = false,
    val isHeadsetCharging: Boolean = false,
    val isLeftInEar: Boolean = false,
    val isRightInEar: Boolean = false,
    val lidOpen: Boolean = false,
    val connectionState: String = Constants.STATE_DISCONNECTED,
    val listeningMode: ListeningMode = ListeningMode.OFF,
    val allowOffMode: Boolean = true,
    val lastUpdatedMs: Long = 0L,
    val aacpChannelConnected: Boolean = false,
) {
    val isSingleHeadset: Boolean
        get() = model?.isSingle == true

    val hasAnyBattery: Boolean
        get() = if (isSingleHeadset) {
            headsetBattery in 0..100
        } else {
            leftBattery in 0..100 || rightBattery in 0..100 || caseBattery in 0..100
        }

    val unifiedBattery: Int
        get() = if (isSingleHeadset) {
            headsetBattery
        } else {
            listOf(leftBattery, rightBattery).filter { it in 0..100 }.minOrNull() ?: BATTERY_UNKNOWN
        }
}

data class ModulePreferences(
    val automaticEarDetection: Boolean = true,
    val onePodMode: Boolean = false,
    val disconnectWhenNotWearing: Boolean = false,
    val defaultListeningMode: ListeningMode = ListeningMode.NOISE_CANCELLATION,
    val injectMetadata: Boolean = true,
    val useAirPodsProIcons: Boolean = false,
    val autoInjectSlice: Boolean = true,
    val packetLoggingEnabled: Boolean = true,
)

data class EnvironmentStatus(
    val hasBluetoothPermissions: Boolean = false,
    val hasNotificationPermission: Boolean = false,
    val isBluetoothEnabled: Boolean = false,
    val isLsposedFrameworkLoaded: Boolean = false,
    val installPath: String = "",
    val androidVersion: String = "",
    val romFingerprint: String = "",
)
