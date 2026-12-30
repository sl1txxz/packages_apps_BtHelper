package com.android.bluetooth.bthelper.utils

import com.android.bluetooth.bthelper.Constants
import com.android.bluetooth.bthelper.data.BATTERY_UNKNOWN
import com.android.bluetooth.bthelper.utils.models.AirPodsModelRegistry
import com.android.bluetooth.bthelper.utils.models.IPods

data class AirPodsStatus(
    val address: String = "",
    val lastSeen: Long = System.currentTimeMillis(),
    val paired: Boolean = false,
    val model: IPods? = null,
    val leftBattery: Int = BATTERY_UNKNOWN,
    val rightBattery: Int = BATTERY_UNKNOWN,
    val caseBattery: Int = BATTERY_UNKNOWN,
    val headsetBattery: Int = BATTERY_UNKNOWN,
    val isLeftInEar: Boolean = false,
    val isRightInEar: Boolean = false,
    val isLeftCharging: Boolean = false,
    val isRightCharging: Boolean = false,
    val isCaseCharging: Boolean = false,
    val isHeadsetCharging: Boolean = false,
    val lidOpen: Boolean = false,
    val connectionState: String = Constants.STATE_UNKNOWN,
    val decodedFields: Map<String, String> = emptyMap(),
)

object AirPodsParser {
    fun parseProximityMessage(address: String, data: ByteArray): AirPodsStatus? {
        if (data.size < 11) return null

        val paired = data[2].toInt() == 1
        val color = data[9].toInt() and 0xFF
        val modelId = ((data[3].toInt() and 0xFF) shl 8) or (data[4].toInt() and 0xFF)
        val model = AirPodsModelRegistry.findByModelId(modelId, color)

        val status = data[5].toInt() and 0xFF
        val podsBattery = data[6].toInt() and 0xFF
        val flagsCase = data[7].toInt() and 0xFF
        val lid = data[8].toInt() and 0xFF
        val conn = getConnectionState(data[10].toInt() and 0xFF)

        val primaryLeft = ((status shr 5) and 0x01) == 1
        val thisInCase = ((status shr 6) and 0x01) == 1
        val xorFactor = primaryLeft xor thisInCase

        val isLeftInEar = if (xorFactor) (status and 0x08) != 0 else (status and 0x02) != 0
        val isRightInEar = if (xorFactor) (status and 0x02) != 0 else (status and 0x08) != 0
        val isFlipped = !primaryLeft

        val leftBatteryNibble = if (isFlipped) (podsBattery shr 4) and 0x0F else podsBattery and 0x0F
        val rightBatteryNibble = if (isFlipped) podsBattery and 0x0F else (podsBattery shr 4) and 0x0F

        val caseBatteryNibble = flagsCase and 0x0F
        val flags = (flagsCase shr 4) and 0x0F
        val isLeftCharging = if (isFlipped) (flags and 0x02) != 0 else (flags and 0x01) != 0
        val isRightCharging = if (isFlipped) (flags and 0x01) != 0 else (flags and 0x02) != 0
        val isCaseCharging = (flags and 0x04) != 0
        val lidOpen = ((lid shr 3) and 0x01) == 0

        val left = decodeBatteryNibble(leftBatteryNibble)
        val right = decodeBatteryNibble(rightBatteryNibble)
        val caseBatt = decodeBatteryNibble(caseBatteryNibble)
        val headset = if (model?.isSingle == true) left else BATTERY_UNKNOWN
        val headsetChg = if (model?.isSingle == true) isLeftCharging else false

        return AirPodsStatus(
            address = address,
            paired = paired,
            model = model,
            leftBattery = left,
            rightBattery = right,
            caseBattery = caseBatt,
            headsetBattery = headset,
            isLeftInEar = isLeftInEar,
            isRightInEar = isRightInEar,
            isLeftCharging = isLeftCharging,
            isRightCharging = isRightCharging,
            isCaseCharging = isCaseCharging,
            isHeadsetCharging = headsetChg,
            lidOpen = lidOpen,
            connectionState = conn,
            decodedFields = mapOf(
                "modelId" to "0x%04X".format(modelId),
                "model" to (model?.model ?: "Unknown"),
                "color" to "0x%02X".format(color),
                "left" to if (left >= 0) "$left%${if (isLeftCharging) " ⚡" else ""}" else "—",
                "right" to if (right >= 0) "$right%${if (isRightCharging) " ⚡" else ""}" else "—",
                "case" to if (caseBatt >= 0) "$caseBatt%${if (isCaseCharging) " ⚡" else ""}" else "—",
                "ear" to "L=$isLeftInEar R=$isRightInEar",
                "lid" to if (lidOpen) "Open" else "Closed",
                "state" to conn,
            ),
        )
    }

    fun parseProximityMessageWithDecryption(
        address: String,
        data: ByteArray,
        decrypted: ByteArray,
    ): AirPodsStatus? {
        if (data.size < 11 || decrypted.size < 4) return null

        val paired = data[2].toInt() == 1
        val color = data[9].toInt() and 0xFF
        val modelId = ((data[3].toInt() and 0xFF) shl 8) or (data[4].toInt() and 0xFF)
        val model = AirPodsModelRegistry.findByModelId(modelId, color)

        val status = data[5].toInt() and 0xFF
        val lid = data[8].toInt() and 0xFF
        val conn = getConnectionState(data[10].toInt() and 0xFF)

        val primaryLeft = ((status shr 5) and 0x01) == 1
        val thisInCase = ((status shr 6) and 0x01) == 1
        val xorFactor = primaryLeft xor thisInCase

        val isLeftInEar = if (xorFactor) (status and 0x08) != 0 else (status and 0x02) != 0
        val isRightInEar = if (xorFactor) (status and 0x02) != 0 else (status and 0x08) != 0
        val isFlipped = !primaryLeft

        val leftByte = decrypted[if (isFlipped) 2 else 1].toInt() and 0xFF
        val rightByte = decrypted[if (isFlipped) 1 else 2].toInt() and 0xFF
        val caseByte = decrypted[3].toInt() and 0xFF

        val (isLeftCharging, leftLevel) = decodeEncryptedBattery(leftByte)
        val (isRightCharging, rightLevel) = decodeEncryptedBattery(rightByte)
        val (isCaseCharging, caseLevel) = decodeEncryptedBattery(caseByte)
        val lidOpen = ((lid shr 3) and 0x01) == 0

        return AirPodsStatus(
            address = address,
            paired = paired,
            model = model,
            leftBattery = leftLevel,
            rightBattery = rightLevel,
            caseBattery = caseLevel,
            headsetBattery = if (model?.isSingle == true) leftLevel else BATTERY_UNKNOWN,
            isLeftInEar = isLeftInEar,
            isRightInEar = isRightInEar,
            isLeftCharging = isLeftCharging,
            isRightCharging = isRightCharging,
            isCaseCharging = isCaseCharging,
            isHeadsetCharging = if (model?.isSingle == true) isLeftCharging else false,
            lidOpen = lidOpen,
            connectionState = conn,
            decodedFields = mapOf(
                "modelId" to "0x%04X".format(modelId),
                "model" to (model?.model ?: "Unknown"),
                "decrypted" to "true",
                "left" to if (leftLevel >= 0) "$leftLevel%${if (isLeftCharging) " ⚡" else ""}" else "—",
                "right" to if (rightLevel >= 0) "$rightLevel%${if (isRightCharging) " ⚡" else ""}" else "—",
                "case" to if (caseLevel >= 0) "$caseLevel%${if (isCaseCharging) " ⚡" else ""}" else "—",
                "lid" to if (lidOpen) "Open" else "Closed",
            ),
        )
    }

    private fun decodeBatteryNibble(nibble: Int): Int = when (nibble) {
        in 0x0..0x9 -> nibble * 10
        in 0xA..0xE -> 100
        else -> BATTERY_UNKNOWN
    }

    private fun decodeEncryptedBattery(byteVal: Int): Pair<Boolean, Int> {
        val charging = (byteVal and 0x80) != 0
        val level = byteVal and 0x7F
        return if (byteVal == 0xFF || (charging && level == 127)) {
            Pair(false, BATTERY_UNKNOWN)
        } else {
            Pair(charging, level.coerceIn(0, 100))
        }
    }

    private fun getConnectionState(data: Int): String = when (data) {
        0x00 -> Constants.STATE_DISCONNECTED
        0x04 -> Constants.STATE_IDLE
        0x05 -> Constants.STATE_MUSIC
        0x06 -> Constants.STATE_CALL
        0x07 -> Constants.STATE_RINGING
        0x09 -> Constants.STATE_HANGING_UP
        else -> Constants.STATE_UNKNOWN
    }
}
