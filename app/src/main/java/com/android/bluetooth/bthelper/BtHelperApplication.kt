package com.android.bluetooth.bthelper

import android.app.Application
import com.android.bluetooth.bthelper.data.BtHelperStateStore
import com.android.bluetooth.bthelper.data.ListeningMode
import com.android.bluetooth.bthelper.data.ModulePreferences
import com.android.bluetooth.bthelper.utils.IconUriHelper

class BtHelperApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        loadPreferences()
    }

    private fun loadPreferences() {
        val prefs = getDeviceProtectedPrefs()
        val modeValue = prefs.getInt(
            Constants.KEY_DEFAULT_LISTENING_MODE,
            ListeningMode.NOISE_CANCELLATION.commandValue,
        )
        val useProIcons = prefs.getBoolean(Constants.KEY_USE_AIRPODS_PRO_ICONS, false)
        BtHelperStateStore.updatePreferences {
            ModulePreferences(
                automaticEarDetection = prefs.getBoolean(Constants.KEY_AUTOMATIC_EAR_DETECTION, true),
                onePodMode = prefs.getBoolean(Constants.KEY_ONEPOD_MODE, false),
                disconnectWhenNotWearing = prefs.getBoolean(Constants.KEY_DISCONNECT_WHEN_NOT_WEARING, false),
                defaultListeningMode = ListeningMode.fromCommandValue(modeValue),
                injectMetadata = prefs.getBoolean(Constants.KEY_INJECT_METADATA, true),
                useAirPodsProIcons = useProIcons,
                autoInjectSlice = prefs.getBoolean(Constants.KEY_AUTO_INJECT_SLICE, true),
                packetLoggingEnabled = prefs.getBoolean(Constants.KEY_PACKET_LOGGING_ENABLED, true),
            )
        }
        if (useProIcons) {
            IconUriHelper.warmAirPodsProCache(this)
        }
    }
}
