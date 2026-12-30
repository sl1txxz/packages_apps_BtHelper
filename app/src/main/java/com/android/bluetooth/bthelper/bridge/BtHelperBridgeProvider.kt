package com.android.bluetooth.bthelper.bridge

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.net.Uri
import android.os.Bundle
import com.android.bluetooth.bthelper.Constants
import com.android.bluetooth.bthelper.data.BtHelperStateStore
import com.android.bluetooth.bthelper.data.HookState
import com.android.bluetooth.bthelper.data.PacketDirection
import com.android.bluetooth.bthelper.data.PacketSource
import com.android.bluetooth.bthelper.getDeviceProtectedPrefs
import com.android.bluetooth.bthelper.utils.IconUriHelper

/**
 * Cross-process bridge queried by libxposed hooks inside com.android.settings
 * and com.android.bluetooth to fetch live AirPods metadata, Slice URIs, and
 * record real hook execution status back into the companion app.
 */
class BtHelperBridgeProvider : ContentProvider() {
    override fun onCreate(): Boolean = true

    override fun call(method: String, arg: String?, extras: Bundle?): Bundle? {
        val ctx = context ?: return null
        return when (method) {
            METHOD_GET_METADATA -> {
                val address = arg ?: return null
                val key = extras?.getInt(EXTRA_METADATA_KEY, -1) ?: -1
                val deviceName = extras?.getString(EXTRA_DEVICE_NAME)
                val selectedMac = ctx.getDeviceProtectedPrefs()
                    .getString(Constants.KEY_SELECTED_DEVICE_MAC, null)
                val snapshot = BtHelperStateStore.metadataSnapshotFor(
                    address = address,
                    context = ctx,
                    deviceName = deviceName,
                    selectedMac = selectedMac,
                )
                val result = Bundle()
                if (key >= 0) {
                    val value = snapshot[key]
                    if (value != null) {
                        result.putByteArray(EXTRA_METADATA_VALUE, value)
                        BtHelperStateStore.recordPacket(
                            source = PacketSource.METADATA,
                            direction = PacketDirection.TX,
                            bytes = value,
                            summary = "Hook read metadata[$key] for $address",
                            decodedFields = mapOf(
                                "key" to key.toString(),
                                "value" to value.decodeToString(),
                            ),
                        )
                    }
                } else {
                    val bundle = Bundle()
                    snapshot.forEach { (k, v) -> bundle.putByteArray(k.toString(), v) }
                    result.putBundle(EXTRA_METADATA_MAP, bundle)
                }
                result
            }
            METHOD_GET_SLICE_URI -> {
                val prefs = ctx.getDeviceProtectedPrefs()
                val enabled = prefs.getBoolean(Constants.KEY_AUTO_INJECT_SLICE, true)
                val address = arg.orEmpty()
                Bundle().apply {
                    putBoolean(EXTRA_SLICE_ENABLED, enabled)
                    if (enabled && address.isNotEmpty()) {
                        putString(
                            EXTRA_SLICE_URI,
                            "content://${Constants.AUTHORITY_SLICE}${Constants.SLICE_BTHELPER}?${Constants.PARAM_MAC_ADDRESS}=$address",
                        )
                    }
                }
            }
            METHOD_REPORT_HOOK -> {
                val pkg = extras?.getString(Constants.EXTRA_HOOK_PACKAGE) ?: return Bundle()
                val name = extras.getString(Constants.EXTRA_HOOK_NAME) ?: return Bundle()
                val sig = extras.getString(Constants.EXTRA_HOOK_SIGNATURE).orEmpty()
                val statusName = extras.getString(Constants.EXTRA_HOOK_STATUS) ?: HookState.NOT_LOADED.name
                val message = extras.getString(Constants.EXTRA_HOOK_MESSAGE).orEmpty()
                val state = runCatching { HookState.valueOf(statusName) }.getOrDefault(HookState.NOT_LOADED)
                BtHelperStateStore.recordHookEvent(pkg, name, sig, state, message)
                Bundle().apply { putBoolean("ok", true) }
            }
            METHOD_GET_ICON_BYTES -> {
                val fileName = arg ?: return null
                val bytes = IconUriHelper.getIconBytes(ctx, fileName) ?: return null
                Bundle().apply { putByteArray(EXTRA_ICON_BYTES, bytes) }
            }
            else -> super.call(method, arg, extras)
        }
    }

    override fun query(
        uri: Uri,
        projection: Array<out String>?,
        selection: String?,
        selectionArgs: Array<out String>?,
        sortOrder: String?,
    ): Cursor? = null

    override fun getType(uri: Uri): String? = null
    override fun insert(uri: Uri, values: ContentValues?): Uri? = null
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = 0
    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        selectionArgs: Array<out String>?,
    ): Int = 0

    companion object {
        const val METHOD_GET_METADATA = "get_metadata"
        const val METHOD_GET_SLICE_URI = "get_slice_uri"
        const val METHOD_REPORT_HOOK = "report_hook"
        const val METHOD_GET_ICON_BYTES = "get_icon_bytes"

        const val EXTRA_METADATA_KEY = "metadata_key"
        const val EXTRA_METADATA_VALUE = "metadata_value"
        const val EXTRA_METADATA_MAP = "metadata_map"
        const val EXTRA_DEVICE_NAME = "device_name"
        const val EXTRA_ICON_BYTES = "icon_bytes"
        const val EXTRA_SLICE_ENABLED = "slice_enabled"
        const val EXTRA_SLICE_URI = "slice_uri"

        val BRIDGE_URI: Uri = Uri.parse("content://${Constants.AUTHORITY_BRIDGE}")
    }
}
