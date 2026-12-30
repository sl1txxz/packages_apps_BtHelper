package com.android.bluetooth.bthelper

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothProfile
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import com.android.bluetooth.bthelper.data.BtHelperStateStore
import com.android.bluetooth.bthelper.data.HookState
import com.android.bluetooth.bthelper.pods.PodsService

class StartupReceiver : BroadcastReceiver() {
    @SuppressLint("MissingPermission")
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        when (action) {
            Constants.ACTION_HOOK_STATUS_REPORT -> {
                val pkg = intent.getStringExtra(Constants.EXTRA_HOOK_PACKAGE) ?: return
                val hookName = intent.getStringExtra(Constants.EXTRA_HOOK_NAME) ?: return
                val sig = intent.getStringExtra(Constants.EXTRA_HOOK_SIGNATURE).orEmpty()
                val stateStr = intent.getStringExtra(Constants.EXTRA_HOOK_STATUS) ?: HookState.NOT_LOADED.name
                val msg = intent.getStringExtra(Constants.EXTRA_HOOK_MESSAGE).orEmpty()
                val state = runCatching { HookState.valueOf(stateStr) }.getOrDefault(HookState.NOT_LOADED)
                BtHelperStateStore.recordHookEvent(pkg, hookName, sig, state, msg)
            }
            Constants.ACTION_SET_ANC_MODE -> {
                val svc = Intent(context, PodsService::class.java).apply {
                    this.action = Constants.ACTION_SET_ANC_MODE
                    if (intent.hasExtra(Constants.EXTRA_MODE)) {
                        putExtra(Constants.EXTRA_MODE, intent.getIntExtra(Constants.EXTRA_MODE, -1))
                    }
                }
                context.startService(svc)
            }
            Constants.ACTION_TOGGLE_EAR_DETECTION -> {
                val prefs = context.getDeviceProtectedPrefs()
                val next = !prefs.getBoolean(Constants.KEY_AUTOMATIC_EAR_DETECTION, true)
                prefs.edit().putBoolean(Constants.KEY_AUTOMATIC_EAR_DETECTION, next).apply()
                BtHelperStateStore.updatePreferences { it.copy(automaticEarDetection = next) }
                context.contentResolver.notifyChange(
                    Uri.parse("content://${Constants.AUTHORITY_SLICE}${Constants.SLICE_BTHELPER}"),
                    null,
                )
            }
            Constants.ACTION_TOGGLE_ONEPOD -> {
                val prefs = context.getDeviceProtectedPrefs()
                val next = !prefs.getBoolean(Constants.KEY_ONEPOD_MODE, false)
                prefs.edit().putBoolean(Constants.KEY_ONEPOD_MODE, next).apply()
                BtHelperStateStore.updatePreferences { it.copy(onePodMode = next) }
                context.contentResolver.notifyChange(
                    Uri.parse("content://${Constants.AUTHORITY_SLICE}${Constants.SLICE_BTHELPER}"),
                    null,
                )
            }
            BluetoothAdapter.ACTION_CONNECTION_STATE_CHANGED,
            "android.bluetooth.a2dp.profile.action.CONNECTION_STATE_CHANGED",
            "android.bluetooth.headset.profile.action.CONNECTION_STATE_CHANGED" -> {
                val device = extractDevice(intent) ?: return
                val state = intent.getIntExtra(BluetoothProfile.EXTRA_STATE, -1)
                if (!isAirPodsDevice(device)) return
                val svc = Intent(context, PodsService::class.java).apply {
                    putExtra(BluetoothDevice.EXTRA_DEVICE, device)
                    this.action = when (state) {
                        BluetoothProfile.STATE_CONNECTED -> Constants.ACTION_CONNECTED
                        BluetoothProfile.STATE_DISCONNECTED -> Constants.ACTION_DISCONNECTED
                        else -> return
                    }
                }
                runCatching { context.startService(svc) }
            }
        }
    }

    private fun extractDevice(intent: Intent): BluetoothDevice? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        }
    }

    @SuppressLint("MissingPermission")
    private fun isAirPodsDevice(device: BluetoothDevice): Boolean {
        val uuids = runCatching { device.uuids }.getOrNull()
        if (uuids != null && uuids.any { it == Constants.PODS_UUID }) return true
        val name = runCatching { device.name }.getOrNull().orEmpty()
        return name.contains("airpods", ignoreCase = true)
    }
}
