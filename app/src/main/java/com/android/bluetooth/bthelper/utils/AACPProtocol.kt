package com.android.bluetooth.bthelper.utils

import android.bluetooth.BluetoothSocket
import com.android.bluetooth.bthelper.data.BATTERY_UNKNOWN
import com.android.bluetooth.bthelper.data.BtHelperStateStore
import com.android.bluetooth.bthelper.data.ListeningMode
import com.android.bluetooth.bthelper.data.PacketDirection
import com.android.bluetooth.bthelper.data.PacketSource

object AACPProtocol {
    val HEADER = byteArrayOf(0x04, 0x00, 0x04, 0x00)

    object Opcodes {
        const val BATTERY_INFO: Byte = 0x04
        const val EAR_DETECTION: Byte = 0x06
        const val CONTROL_COMMAND: Byte = 0x09
        const val REQUEST_NOTIFICATIONS: Byte = 0x0F
        const val PROXIMITY_KEYS_REQ: Byte = 0x30
        const val PROXIMITY_KEYS_RSP: Byte = 0x31
        const val SET_FEATURE_FLAGS: Byte = 0x4D
    }

    object ControlIds {
        const val EAR_DETECTION_CONFIG: Byte = 0x0A
        const val LISTENING_MODE: Byte = 0x0D
        const val ONE_BUD_ANC_MODE: Byte = 0x1B
        const val ALLOW_OFF_OPTION: Byte = 0x34
    }

    object BatteryComponent {
        const val HEADSET = 1
        const val RIGHT = 2
        const val LEFT = 4
        const val CASE = 8
    }

    object BatteryStatus {
        const val CHARGING = 1
        const val NOT_CHARGING = 2
        const val DISCONNECTED = 4
    }

    @Volatile
    var activeSocket: BluetoothSocket? = null

    data class BatteryReading(
        val component: Int,
        val level: Int,
        val isCharging: Boolean,
        val isConnected: Boolean,
    )

    fun createHandshakePacket(): ByteArray = byteArrayOf(
        0x00, 0x00, 0x04, 0x00, 0x01, 0x00, 0x02, 0x00,
        0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00,
    )

    fun createRequestNotificationsPacket(): ByteArray =
        HEADER + byteArrayOf(
            Opcodes.REQUEST_NOTIFICATIONS, 0x00,
            0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(), 0xFF.toByte(),
        )

    fun createSetFeatureFlagsPacket(): ByteArray =
        HEADER + byteArrayOf(
            Opcodes.SET_FEATURE_FLAGS, 0x00,
            0xD7.toByte(), 0x00, 0x00, 0x00, 0x00, 0x00, 0x00, 0x00,
        )

    fun createRequestProximityKeysPacket(): ByteArray =
        HEADER + byteArrayOf(Opcodes.PROXIMITY_KEYS_REQ, 0x00, 0x05, 0x00)

    fun createControlCommandPacket(identifier: Byte, value: Byte): ByteArray =
        HEADER + byteArrayOf(Opcodes.CONTROL_COMMAND, 0x00, identifier, value, 0x00, 0x00, 0x00)

    fun sendListeningMode(mode: ListeningMode): Boolean {
        val packet = createControlCommandPacket(ControlIds.LISTENING_MODE, mode.commandValue.toByte())
        return sendRaw(
            packet,
            summary = "Set ListeningMode → ${mode.label}",
            fields = mapOf("cmd" to "0x0D", "mode" to mode.commandValue.toString()),
        )
    }

    fun sendOneBudAnc(enabled: Boolean): Boolean {
        val value: Byte = if (enabled) 0x01 else 0x02
        val packet = createControlCommandPacket(ControlIds.ONE_BUD_ANC_MODE, value)
        return sendRaw(
            packet,
            summary = "Set OneBud ANC → ${if (enabled) "On" else "Off"}",
            fields = mapOf("cmd" to "0x1B", "enabled" to enabled.toString()),
        )
    }

    fun sendRaw(
        packet: ByteArray,
        summary: String,
        fields: Map<String, String> = emptyMap(),
    ): Boolean {
        BtHelperStateStore.recordPacket(
            source = PacketSource.AACP_L2CAP,
            direction = PacketDirection.TX,
            bytes = packet,
            summary = summary,
            decodedFields = fields,
        )
        return try {
            val socket = activeSocket
            if (socket?.isConnected == true) {
                socket.outputStream.write(packet)
                socket.outputStream.flush()
                true
            } else {
                false
            }
        } catch (_: Throwable) {
            false
        }
    }

    fun parseBatteryReadings(packet: ByteArray): List<BatteryReading> {
        if (packet.size < 12 || packet[4] != Opcodes.BATTERY_INFO) return emptyList()
        if (packet.size == 12) {
            val status = packet[10].toInt() and 0xFF
            val level = packet[9].toInt() and 0xFF
            return listOf(
                BatteryReading(
                    component = BatteryComponent.HEADSET,
                    level = if (status == BatteryStatus.DISCONNECTED) BATTERY_UNKNOWN else level.coerceIn(0, 100),
                    isCharging = status == BatteryStatus.CHARGING,
                    isConnected = status != BatteryStatus.DISCONNECTED,
                )
            )
        }
        if (packet.size < 22) return emptyList()
        val offsets = listOf(7, 12, 17)
        return offsets.map { offset ->
            val comp = packet[offset].toInt() and 0xFF
            val level = packet[offset + 2].toInt() and 0xFF
            val status = packet[offset + 3].toInt() and 0xFF
            BatteryReading(
                component = comp,
                level = if (status == BatteryStatus.DISCONNECTED) BATTERY_UNKNOWN else level.coerceIn(0, 100),
                isCharging = status == BatteryStatus.CHARGING,
                isConnected = status != BatteryStatus.DISCONNECTED,
            )
        }
    }

    fun parseEarDetection(packet: ByteArray): Pair<Boolean, Boolean>? {
        if (packet.size < 8 || packet[4] != Opcodes.EAR_DETECTION) return null
        val leftInEar = packet[6] == 0x00.toByte()
        val rightInEar = packet[7] == 0x00.toByte()
        return Pair(leftInEar, rightInEar)
    }

    fun parseListeningMode(packet: ByteArray): ListeningMode? {
        if (packet.size < 8 || packet[4] != Opcodes.CONTROL_COMMAND) return null
        if (packet[6] != ControlIds.LISTENING_MODE) return null
        val raw = packet[7].toInt() and 0xFF
        return ListeningMode.fromCommandValue(raw)
    }

    fun parseAllowOffOption(packet: ByteArray): Boolean? {
        if (packet.size < 8 || packet[4] != Opcodes.CONTROL_COMMAND) return null
        if (packet[6] != ControlIds.ALLOW_OFF_OPTION) return null
        return packet[7] == 0x01.toByte()
    }

    fun parseProximityKeys(packet: ByteArray): Map<Byte, ByteArray> {
        if (packet.size < 8 || packet[4] != Opcodes.PROXIMITY_KEYS_RSP) return emptyMap()
        val count = packet[6].toInt() and 0xFF
        val result = mutableMapOf<Byte, ByteArray>()
        var offset = 7
        repeat(count) {
            if (offset + 4 > packet.size) return result
            val keyType = packet[offset]
            val keyLen = packet[offset + 2].toInt() and 0xFF
            offset += 4
            if (offset + keyLen > packet.size) return result
            result[keyType] = packet.copyOfRange(offset, offset + keyLen)
            offset += keyLen
        }
        return result
    }
}
