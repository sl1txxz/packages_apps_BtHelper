package com.android.bluetooth.bthelper.xposed

import android.app.Application
import android.os.Bundle
import android.os.SystemClock
import com.android.bluetooth.bthelper.Constants
import com.android.bluetooth.bthelper.bridge.BtHelperBridgeProvider
import com.android.bluetooth.bthelper.data.HookState
import java.util.concurrent.ConcurrentHashMap

/**
 * Lightweight cached IPC client executed inside hooked target processes
 * (com.android.settings, com.android.bluetooth).
 */
internal object BridgeClient {
    private const val CACHE_TTL_MS = 500L

    private data class CachedEntry(val value: ByteArray?, val timestampMs: Long)

    private val metadataCache = ConcurrentHashMap<String, CachedEntry>()
    private val iconBytesCache = ConcurrentHashMap<String, ByteArray>()

    fun currentApplication(): Application? {
        return runCatching {
            val atClass = Class.forName("android.app.ActivityThread")
            val method = atClass.getDeclaredMethod("currentApplication")
            method.invoke(null) as? Application
        }.getOrNull()
    }

    fun getMetadata(address: String, key: Int, deviceName: String? = null): ByteArray? {
        val cacheKey = "${address}_$key"
        val now = SystemClock.elapsedRealtime()
        metadataCache[cacheKey]?.let { entry ->
            if (now - entry.timestampMs < CACHE_TTL_MS) return entry.value
        }

        val app = currentApplication() ?: return null
        val extras = Bundle().apply {
            putInt(BtHelperBridgeProvider.EXTRA_METADATA_KEY, key)
            if (!deviceName.isNullOrBlank()) {
                putString(BtHelperBridgeProvider.EXTRA_DEVICE_NAME, deviceName)
            }
        }
        val result = runCatching {
            app.contentResolver.call(
                BtHelperBridgeProvider.BRIDGE_URI,
                BtHelperBridgeProvider.METHOD_GET_METADATA,
                address,
                extras,
            )
        }.getOrNull()
        val bytes = result?.getByteArray(BtHelperBridgeProvider.EXTRA_METADATA_VALUE)
        metadataCache[cacheKey] = CachedEntry(bytes, now)
        return bytes
    }

    fun getIconBytes(fileName: String): ByteArray? {
        iconBytesCache[fileName]?.let { return it }
        val app = currentApplication() ?: return null
        val result = runCatching {
            app.contentResolver.call(
                BtHelperBridgeProvider.BRIDGE_URI,
                BtHelperBridgeProvider.METHOD_GET_ICON_BYTES,
                fileName,
                null,
            )
        }.getOrNull()
        val bytes = result?.getByteArray(BtHelperBridgeProvider.EXTRA_ICON_BYTES) ?: return null
        if (bytes.isNotEmpty()) {
            iconBytesCache[fileName] = bytes
        }
        return bytes
    }

    fun getSliceUri(address: String): String? {
        val app = currentApplication() ?: return null
        val result = runCatching {
            app.contentResolver.call(
                BtHelperBridgeProvider.BRIDGE_URI,
                BtHelperBridgeProvider.METHOD_GET_SLICE_URI,
                address,
                null,
            )
        }.getOrNull() ?: return null
        if (!result.getBoolean(BtHelperBridgeProvider.EXTRA_SLICE_ENABLED, true)) return null
        return result.getString(BtHelperBridgeProvider.EXTRA_SLICE_URI)
    }

    fun reportHook(
        targetPackage: String,
        hookName: String,
        signature: String,
        state: HookState,
        message: String,
    ) {
        val app = currentApplication() ?: return
        val extras = Bundle().apply {
            putString(Constants.EXTRA_HOOK_PACKAGE, targetPackage)
            putString(Constants.EXTRA_HOOK_NAME, hookName)
            putString(Constants.EXTRA_HOOK_SIGNATURE, signature)
            putString(Constants.EXTRA_HOOK_STATUS, state.name)
            putString(Constants.EXTRA_HOOK_MESSAGE, message)
        }
        runCatching {
            app.contentResolver.call(
                BtHelperBridgeProvider.BRIDGE_URI,
                BtHelperBridgeProvider.METHOD_REPORT_HOOK,
                targetPackage,
                extras,
            )
        }
    }
}
