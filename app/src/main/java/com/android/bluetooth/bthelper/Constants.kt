package com.android.bluetooth.bthelper

import android.content.Context
import android.content.SharedPreferences
import android.os.ParcelUuid

object Constants {
    const val TAG: String = "BtHelperLSPosed"

    const val PKG_BTHELPER: String = "com.android.bluetooth.bthelper"
    const val PKG_SETTINGS: String = "com.android.settings"
    const val PKG_BLUETOOTH: String = "com.android.bluetooth"
    const val PKG_GOOGLE_BLUETOOTH: String = "com.google.android.bluetooth"
    const val PKG_SYSTEMUI: String = "com.android.systemui"
    const val PKG_ASI: String = "com.google.android.settings.intelligence"

    const val AUTHORITY_BTHELPER: String = "com.android.bluetooth.bthelper"
    val AUTHORITY_FILE: String = "${BuildConfig.APPLICATION_ID}.fileprovider"
    val AUTHORITY_ICONS: String = "${BuildConfig.APPLICATION_ID}.iconprovider"
    val AUTHORITY_SLICE: String = "${BuildConfig.APPLICATION_ID}.sliceprovider"
    val AUTHORITY_BRIDGE: String = "${BuildConfig.APPLICATION_ID}.bridge"

    const val PATH_BTHELPER: String = "bthelper"
    const val SLICE_BTHELPER: String = "/$PATH_BTHELPER"
    const val PARAM_MAC_ADDRESS: String = "address"

    const val ACTION_PENDING_INTENT: String = "$AUTHORITY_BTHELPER.ACTION_PENDING_INTENT"
    const val ACTION_CONNECTED: String = "$AUTHORITY_BTHELPER.CONNECTED"
    const val ACTION_DISCONNECTED: String = "$AUTHORITY_BTHELPER.DISCONNECTED"
    const val ACTION_NAME_CHANGED: String = "$AUTHORITY_BTHELPER.NAME_CHANGED"
    const val ACTION_SET_ANC_MODE: String = "$AUTHORITY_BTHELPER.SET_ANC_MODE"
    const val ACTION_TOGGLE_EAR_DETECTION: String = "$AUTHORITY_BTHELPER.TOGGLE_EAR_DETECTION"
    const val ACTION_TOGGLE_ONEPOD: String = "$AUTHORITY_BTHELPER.TOGGLE_ONEPOD"
    const val ACTION_HOOK_STATUS_REPORT: String = "$AUTHORITY_BTHELPER.HOOK_STATUS_REPORT"
    const val ACTION_ASI_UPDATE_BLUETOOTH_DATA: String = "batterywidget.impl.action.update_bluetooth_data"
    const val ACTION_BATTERY_LEVEL_CHANGED: String = "android.bluetooth.device.action.BATTERY_LEVEL_CHANGED"
    const val ACTION_HF_INDICATORS_VALUE_CHANGED: String =
        "android.bluetooth.headset.action.HF_INDICATORS_VALUE_CHANGED"

    const val EXTRA_MODE: String = "mode"
    const val EXTRA_BATTERY_LEVEL: String = "android.bluetooth.device.extra.BATTERY_LEVEL"
    const val EXTRA_HF_INDICATORS_IND_ID: String = "android.bluetooth.headset.extra.HF_INDICATORS_IND_ID"
    const val EXTRA_HF_INDICATORS_IND_VALUE: String = "android.bluetooth.headset.extra.HF_INDICATORS_IND_VALUE"
    const val HF_INDICATOR_BATTERY_LEVEL_STATUS: Int = 2

    const val EXTRA_HOOK_PACKAGE: String = "hook_package"
    const val EXTRA_HOOK_NAME: String = "hook_name"
    const val EXTRA_HOOK_SIGNATURE: String = "hook_signature"
    const val EXTRA_HOOK_STATUS: String = "hook_status"
    const val EXTRA_HOOK_MESSAGE: String = "hook_message"

    const val PREFERENCES_NAME: String = "${AUTHORITY_BTHELPER}_preferences"

    const val KEY_AUTOMATIC_EAR_DETECTION: String = "automatic_ear_detection"
    const val KEY_ONEPOD_MODE: String = "onepod_mode"
    const val KEY_DISCONNECT_WHEN_NOT_WEARING: String = "disconnect_when_not_wearing"
    const val KEY_DEFAULT_LISTENING_MODE: String = "default_listening_mode"
    const val KEY_AUTO_INJECT_SLICE: String = "auto_inject_slice"
    const val KEY_INJECT_METADATA: String = "inject_metadata"
    const val KEY_USE_AIRPODS_PRO_ICONS: String = "use_airpods_pro_icons"
    const val KEY_PACKET_LOGGING_ENABLED: String = "packet_logging_enabled"
    const val KEY_SELECTED_DEVICE_MAC: String = "selected_device_mac"

    // Standard Android BluetoothDevice hidden metadata keys (int constants used by AOSP SettingsLib)
    const val METADATA_MANUFACTURER_NAME: Int = 0
    const val METADATA_MODEL_NAME: Int = 1
    const val METADATA_SOFTWARE_VERSION: Int = 2
    const val METADATA_COMPANION_APP: Int = 4
    const val METADATA_MAIN_ICON: Int = 5
    const val METADATA_IS_UNTETHERED_HEADSET: Int = 6
    const val METADATA_UNTETHERED_LEFT_ICON: Int = 7
    const val METADATA_UNTETHERED_RIGHT_ICON: Int = 8
    const val METADATA_UNTETHERED_CASE_ICON: Int = 9
    const val METADATA_UNTETHERED_LEFT_BATTERY: Int = 10
    const val METADATA_UNTETHERED_RIGHT_BATTERY: Int = 11
    const val METADATA_UNTETHERED_CASE_BATTERY: Int = 12
    const val METADATA_UNTETHERED_LEFT_CHARGING: Int = 13
    const val METADATA_UNTETHERED_RIGHT_CHARGING: Int = 14
    const val METADATA_UNTETHERED_CASE_CHARGING: Int = 15
    const val METADATA_ENHANCED_SETTINGS_UI_URI: Int = 16
    const val METADATA_DEVICE_TYPE: Int = 17
    const val METADATA_MAIN_BATTERY: Int = 18
    const val METADATA_MAIN_CHARGING: Int = 19
    const val METADATA_MAIN_LOW_BATTERY_THRESHOLD: Int = 20
    const val METADATA_UNTETHERED_LEFT_LOW_BATTERY_THRESHOLD: Int = 21
    const val METADATA_UNTETHERED_RIGHT_LOW_BATTERY_THRESHOLD: Int = 22
    const val METADATA_UNTETHERED_CASE_LOW_BATTERY_THRESHOLD: Int = 23
    const val METADATA_FAST_PAIR_CUSTOMIZED_FIELDS: Int = 25

    const val DEVICE_TYPE_UNTETHERED_HEADSET: String = "Untethered Headset"
    const val COMPANION_TYPE_NONE: String = "COMPANION_NONE"

    const val STATE_UNKNOWN: String = "Unknown"
    const val STATE_DISCONNECTED: String = "Disconnected"
    const val STATE_CONNECTED: String = "Connected"
    const val STATE_IDLE: String = "Idle"
    const val STATE_MUSIC: String = "Music"
    const val STATE_CALL: String = "Call"
    const val STATE_RINGING: String = "Ringing"
    const val STATE_HANGING_UP: String = "Hanging Up"

    const val CRYPTO_AES_ECB_NO_PADDING: String = "AES/ECB/NoPadding"

    val PODS_UUID: ParcelUuid = ParcelUuid.fromString("74ec2172-0bad-4d01-8f77-997b2be0722a")
    val SCOPE_PACKAGES: List<String> = listOf(PKG_SETTINGS, PKG_BLUETOOTH)

    object Icons {
        val airpods: Int = R.drawable.airpods
        val airpodsLeft: Int = R.drawable.airpods_left
        val airpodsRight: Int = R.drawable.airpods_right
        val airpodsCase: Int = R.drawable.airpods_case
        val airpodsGen3: Int = R.drawable.airpods_gen3
        val airpodsGen3Left: Int = R.drawable.airpods_gen3_left
        val airpodsGen3Right: Int = R.drawable.airpods_gen3_right
        val airpodsGen3Case: Int = R.drawable.airpods_gen3_case
        val airpodsGen4: Int = R.drawable.airpods_gen4
        val airpodsGen4Left: Int = R.drawable.airpods_gen4_left
        val airpodsGen4Right: Int = R.drawable.airpods_gen4_right
        val airpodsGen4Case: Int = R.drawable.airpods_gen4_case
        val airpodsPro: Int = R.drawable.airpods_pro
        val airpodsProLeft: Int = R.drawable.airpods_pro_left
        val airpodsProRight: Int = R.drawable.airpods_pro_right
        val airpodsProCase: Int = R.drawable.airpods_pro_case
        val airpodsMaxBlue: Int = R.drawable.airpods_max_blue
        val airpodsMaxGreen: Int = R.drawable.airpods_max_green
        val airpodsMaxMidnight: Int = R.drawable.airpods_max_midnight
        val airpodsMaxOrange: Int = R.drawable.airpods_max_orange
        val airpodsMaxPink: Int = R.drawable.airpods_max_pink
        val airpodsMaxPurple: Int = R.drawable.airpods_max_purple
        val airpodsMaxSilver: Int = R.drawable.airpods_max_silver
        val airpodsMaxSkyBlue: Int = R.drawable.airpods_max_skyblue
        val airpodsMaxSpaceGray: Int = R.drawable.airpods_max_spacegray
        val airpodsMaxStarlight: Int = R.drawable.airpods_max_starlight
    }
}

fun Context.getDeviceProtectedPrefs(): SharedPreferences {
    val dpsContext = createDeviceProtectedStorageContext() ?: this
    return dpsContext.getSharedPreferences(Constants.PREFERENCES_NAME, Context.MODE_PRIVATE)
}

fun Context.getUriAllowlist(): Array<String> =
    resources.getStringArray(R.array.config_uri_access_allow_list)
