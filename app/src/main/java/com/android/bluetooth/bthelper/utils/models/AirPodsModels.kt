package com.android.bluetooth.bthelper.utils.models

import com.android.bluetooth.bthelper.Constants.Icons
import com.android.bluetooth.bthelper.R

object ModelConstants {
    const val MODEL_AIRPODS_GEN1 = "AirPods (1st gen)"
    const val MODEL_AIRPODS_GEN2 = "AirPods (2nd gen)"
    const val MODEL_AIRPODS_GEN3 = "AirPods (3rd gen)"
    const val MODEL_AIRPODS_GEN4 = "AirPods 4"
    const val MODEL_AIRPODS_GEN4_ANC = "AirPods 4 (ANC)"
    const val MODEL_AIRPODS_PRO = "AirPods Pro"
    const val MODEL_AIRPODS_PRO_2 = "AirPods Pro 2"
    const val MODEL_AIRPODS_PRO_2_USB_C = "AirPods Pro 2 (USB-C)"
    const val MODEL_AIRPODS_PRO_3 = "AirPods Pro 3"
    const val MODEL_AIRPODS_MAX = "AirPods Max"
    const val MODEL_AIRPODS_MAX_USB_C = "AirPods Max (USB-C)"
    const val UNKNOWN = "Unknown"
    const val MANUFACTURER_APPLE = "Apple Inc."

    enum class Capability {
        LISTENING_MODE,
        ADAPTIVE_AUDIO,
        ADAPTIVE_VOLUME,
        CONVERSATION_AWARENESS,
        STEM_CONFIG,
        HEAD_GESTURES,
        SLEEP_DETECTION,
        HEARING_AID,
        LOUD_SOUND_REDUCTION,
        SWIPE_FOR_VOLUME,
        PPE,
        HRM,
    }
}

open class IPods {
    open var color: Int = 0
    open val modelId: Int = 0
    open val model: String = ModelConstants.UNKNOWN
    open val shortName: String = ModelConstants.UNKNOWN
    open val isSingle: Boolean = false
    open val lowBattThreshold: Int = 20
    open val manufacturer: String = ModelConstants.MANUFACTURER_APPLE
    open val modelNumbers: List<String> = emptyList()
    open val capabilities: Set<ModelConstants.Capability> = emptySet()

    open val mainDrawable: Int
        get() = R.drawable.ic_earbuds

    val supportsListeningModes: Boolean
        get() = ModelConstants.Capability.LISTENING_MODE in capabilities

    val supportsAdaptiveMode: Boolean
        get() = ModelConstants.Capability.ADAPTIVE_AUDIO in capabilities
}

open class RegularPods : IPods() {
    override val isSingle: Boolean = false
    open val leftDrawable: Int get() = R.drawable.ic_earbud_left
    open val rightDrawable: Int get() = R.drawable.ic_earbud_right
    open val caseDrawable: Int get() = R.drawable.ic_earbud_case
}

open class SinglePods : IPods() {
    override val isSingle: Boolean = true
    override val mainDrawable: Int get() = R.drawable.ic_headphones
}

class AirPods1 : RegularPods() {
    override val modelId = 0x0220
    override val modelNumbers = listOf("A1523", "A1722")
    override val model = ModelConstants.MODEL_AIRPODS_GEN1
    override val shortName = "AirPods"
    override val mainDrawable get() = Icons.airpods
    override val leftDrawable get() = Icons.airpodsLeft
    override val rightDrawable get() = Icons.airpodsRight
    override val caseDrawable get() = Icons.airpodsCase
}

class AirPods2 : RegularPods() {
    override val modelId = 0x0F20
    override val modelNumbers = listOf("A2032", "A2031")
    override val model = ModelConstants.MODEL_AIRPODS_GEN2
    override val shortName = "AirPods"
    override val mainDrawable get() = Icons.airpods
    override val leftDrawable get() = Icons.airpodsLeft
    override val rightDrawable get() = Icons.airpodsRight
    override val caseDrawable get() = Icons.airpodsCase
}

class AirPods3 : RegularPods() {
    override val modelId = 0x1320
    override val modelNumbers = listOf("A2565", "A2564")
    override val model = ModelConstants.MODEL_AIRPODS_GEN3
    override val shortName = "AirPods"
    override val mainDrawable get() = Icons.airpodsGen3
    override val leftDrawable get() = Icons.airpodsGen3Left
    override val rightDrawable get() = Icons.airpodsGen3Right
    override val caseDrawable get() = Icons.airpodsGen3Case
    override val capabilities = setOf(ModelConstants.Capability.HEAD_GESTURES)
}

class AirPods4 : RegularPods() {
    override val modelId = 0x1920
    override val modelNumbers = listOf("A3053", "A3050", "A3054")
    override val model = ModelConstants.MODEL_AIRPODS_GEN4
    override val shortName = "AirPods"
    override val mainDrawable get() = Icons.airpodsGen4
    override val leftDrawable get() = Icons.airpodsGen4Left
    override val rightDrawable get() = Icons.airpodsGen4Right
    override val caseDrawable get() = Icons.airpodsGen4Case
    override val capabilities = setOf(
        ModelConstants.Capability.HEAD_GESTURES,
        ModelConstants.Capability.SLEEP_DETECTION,
        ModelConstants.Capability.ADAPTIVE_VOLUME,
    )
}

class AirPods4Anc : RegularPods() {
    override val modelId = 0x1B20
    override val modelNumbers = listOf("A3056", "A3055", "A3057")
    override val model = ModelConstants.MODEL_AIRPODS_GEN4_ANC
    override val shortName = "AirPods"
    override val mainDrawable get() = Icons.airpodsGen4
    override val leftDrawable get() = Icons.airpodsGen4Left
    override val rightDrawable get() = Icons.airpodsGen4Right
    override val caseDrawable get() = Icons.airpodsGen4Case
    override val capabilities = setOf(
        ModelConstants.Capability.LISTENING_MODE,
        ModelConstants.Capability.ADAPTIVE_AUDIO,
        ModelConstants.Capability.CONVERSATION_AWARENESS,
        ModelConstants.Capability.HEAD_GESTURES,
        ModelConstants.Capability.SLEEP_DETECTION,
        ModelConstants.Capability.ADAPTIVE_VOLUME,
    )
}

class AirPodsPro : RegularPods() {
    override val modelId = 0x0E20
    override val modelNumbers = listOf("A2084", "A2083")
    override val model = ModelConstants.MODEL_AIRPODS_PRO
    override val shortName = "AirPods Pro"
    override val mainDrawable get() = Icons.airpodsPro
    override val leftDrawable get() = Icons.airpodsProLeft
    override val rightDrawable get() = Icons.airpodsProRight
    override val caseDrawable get() = Icons.airpodsProCase
    override val capabilities = setOf(ModelConstants.Capability.LISTENING_MODE)
}

class AirPodsPro2 : RegularPods() {
    override val modelId = 0x1420
    override val modelNumbers = listOf("A2931", "A2699", "A2698")
    override val model = ModelConstants.MODEL_AIRPODS_PRO_2
    override val shortName = "AirPods Pro"
    override val mainDrawable get() = Icons.airpodsPro
    override val leftDrawable get() = Icons.airpodsProLeft
    override val rightDrawable get() = Icons.airpodsProRight
    override val caseDrawable get() = Icons.airpodsProCase
    override val capabilities = setOf(
        ModelConstants.Capability.LISTENING_MODE,
        ModelConstants.Capability.ADAPTIVE_AUDIO,
        ModelConstants.Capability.CONVERSATION_AWARENESS,
        ModelConstants.Capability.STEM_CONFIG,
        ModelConstants.Capability.LOUD_SOUND_REDUCTION,
        ModelConstants.Capability.SLEEP_DETECTION,
        ModelConstants.Capability.HEARING_AID,
        ModelConstants.Capability.ADAPTIVE_VOLUME,
        ModelConstants.Capability.SWIPE_FOR_VOLUME,
        ModelConstants.Capability.HEAD_GESTURES,
    )
}

class AirPodsPro2UsbC : RegularPods() {
    override val modelId = 0x2420
    override val modelNumbers = listOf("A3047", "A3048", "A3049")
    override val model = ModelConstants.MODEL_AIRPODS_PRO_2_USB_C
    override val shortName = "AirPods Pro"
    override val mainDrawable get() = Icons.airpodsPro
    override val leftDrawable get() = Icons.airpodsProLeft
    override val rightDrawable get() = Icons.airpodsProRight
    override val caseDrawable get() = Icons.airpodsProCase
    override val capabilities = setOf(
        ModelConstants.Capability.LISTENING_MODE,
        ModelConstants.Capability.ADAPTIVE_AUDIO,
        ModelConstants.Capability.CONVERSATION_AWARENESS,
        ModelConstants.Capability.STEM_CONFIG,
        ModelConstants.Capability.LOUD_SOUND_REDUCTION,
        ModelConstants.Capability.SLEEP_DETECTION,
        ModelConstants.Capability.HEARING_AID,
        ModelConstants.Capability.ADAPTIVE_VOLUME,
        ModelConstants.Capability.SWIPE_FOR_VOLUME,
        ModelConstants.Capability.HEAD_GESTURES,
    )
}

class AirPodsPro3 : RegularPods() {
    override val modelId = 0x2720
    override val modelNumbers = listOf("A3063", "A3064", "A3065")
    override val model = ModelConstants.MODEL_AIRPODS_PRO_3
    override val shortName = "AirPods Pro"
    override val mainDrawable get() = Icons.airpodsPro
    override val leftDrawable get() = Icons.airpodsProLeft
    override val rightDrawable get() = Icons.airpodsProRight
    override val caseDrawable get() = Icons.airpodsProCase
    override val capabilities = setOf(
        ModelConstants.Capability.LISTENING_MODE,
        ModelConstants.Capability.ADAPTIVE_AUDIO,
        ModelConstants.Capability.CONVERSATION_AWARENESS,
        ModelConstants.Capability.HEAD_GESTURES,
        ModelConstants.Capability.STEM_CONFIG,
        ModelConstants.Capability.LOUD_SOUND_REDUCTION,
        ModelConstants.Capability.PPE,
        ModelConstants.Capability.SLEEP_DETECTION,
        ModelConstants.Capability.HEARING_AID,
        ModelConstants.Capability.ADAPTIVE_VOLUME,
        ModelConstants.Capability.SWIPE_FOR_VOLUME,
        ModelConstants.Capability.HRM,
    )
}

class AirPodsMax : SinglePods() {
    override val modelId = 0x0A20
    override val modelNumbers = listOf("A2096")
    override val model = ModelConstants.MODEL_AIRPODS_MAX
    override val shortName = "AirPods Max"
    override val capabilities = setOf(ModelConstants.Capability.LISTENING_MODE)
    override val mainDrawable: Int
        get() = when (color) {
            0x03 -> Icons.airpodsMaxSkyBlue
            0x04 -> Icons.airpodsMaxPink
            0x06 -> Icons.airpodsMaxSilver
            0x09 -> Icons.airpodsMaxSpaceGray
            0x10 -> Icons.airpodsMaxGreen
            else -> Icons.airpodsMaxSilver
        }
}

class AirPodsMaxUsbC : SinglePods() {
    override val modelId = 0x1F20
    override val modelNumbers = listOf("A3184")
    override val model = ModelConstants.MODEL_AIRPODS_MAX_USB_C
    override val shortName = "AirPods Max"
    override val capabilities = setOf(ModelConstants.Capability.LISTENING_MODE)
    override val mainDrawable: Int
        get() = when (color) {
            0x01 -> Icons.airpodsMaxMidnight
            0x03 -> Icons.airpodsMaxBlue
            0x04 -> Icons.airpodsMaxPurple
            0x0C -> Icons.airpodsMaxStarlight
            else -> Icons.airpodsMaxOrange
        }
}

object AirPodsModelRegistry {
    val allModels: List<IPods> = listOf(
        AirPods1(),
        AirPods2(),
        AirPods3(),
        AirPods4(),
        AirPods4Anc(),
        AirPodsPro(),
        AirPodsPro2(),
        AirPodsPro2UsbC(),
        AirPodsPro3(),
        AirPodsMax(),
        AirPodsMaxUsbC(),
    )

    fun findByModelId(modelId: Int, color: Int = 0): IPods? {
        return allModels.firstOrNull { it.modelId == modelId }?.also { it.color = color }
    }
}
