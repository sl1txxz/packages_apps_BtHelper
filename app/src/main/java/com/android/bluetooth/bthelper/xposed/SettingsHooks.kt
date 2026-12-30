package com.android.bluetooth.bthelper.xposed

import android.bluetooth.BluetoothDevice
import android.util.Log
import com.android.bluetooth.bthelper.Constants
import com.android.bluetooth.bthelper.data.HookState
import io.github.libxposed.api.XposedInterface
import io.github.libxposed.api.XposedModule
import java.lang.reflect.Method

internal object SettingsHooks {
    private const val TAG = "BtHelper-SettingsHooks"

    private val OVERRIDABLE_KEYS = setOf(
        Constants.METADATA_MANUFACTURER_NAME,
        Constants.METADATA_MODEL_NAME,
        Constants.METADATA_IS_UNTETHERED_HEADSET,
        Constants.METADATA_DEVICE_TYPE,
        Constants.METADATA_MAIN_ICON,
        Constants.METADATA_UNTETHERED_LEFT_ICON,
        Constants.METADATA_UNTETHERED_RIGHT_ICON,
        Constants.METADATA_UNTETHERED_CASE_ICON,
        Constants.METADATA_MAIN_BATTERY,
        Constants.METADATA_MAIN_CHARGING,
        Constants.METADATA_UNTETHERED_LEFT_BATTERY,
        Constants.METADATA_UNTETHERED_RIGHT_BATTERY,
        Constants.METADATA_UNTETHERED_CASE_BATTERY,
        Constants.METADATA_UNTETHERED_LEFT_CHARGING,
        Constants.METADATA_UNTETHERED_RIGHT_CHARGING,
        Constants.METADATA_UNTETHERED_CASE_CHARGING,
        Constants.METADATA_MAIN_LOW_BATTERY_THRESHOLD,
        Constants.METADATA_ENHANCED_SETTINGS_UI_URI,
        Constants.METADATA_COMPANION_APP,
        Constants.METADATA_SOFTWARE_VERSION,
    )

    fun install(module: XposedModule, classLoader: ClassLoader) {
        hookBluetoothDeviceMetadata(module)
        hookSlicePreferenceInjection(module, classLoader)
        hookUntetheredIcons(module, classLoader)
    }

    private fun hookBluetoothDeviceMetadata(module: XposedModule) {
        val signature = "android.bluetooth.BluetoothDevice#getMetadata(int)"
        try {
            val method: Method = BluetoothDevice::class.java.getDeclaredMethod(
                "getMetadata",
                Int::class.javaPrimitiveType,
            )
            module.hook(method)
                .setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                .intercept { chain ->
                    val original = chain.proceed()
                    val device = chain.thisObject as? BluetoothDevice ?: return@intercept original
                    val key = (chain.getArg(0) as? Int) ?: return@intercept original
                    if (key !in OVERRIDABLE_KEYS) return@intercept original
                    val safeName = runCatching { device.name }.getOrNull()
                    val injected = BridgeClient.getMetadata(device.address, key, safeName)
                    injected ?: original
                }
            module.log(Log.INFO, TAG, "Hooked $signature")
            BridgeClient.reportHook(
                Constants.PKG_SETTINGS,
                "Metadata Reader",
                signature,
                HookState.ACTIVE,
                "Injecting untethered AirPods battery & charging keys into Settings",
            )
        } catch (t: Throwable) {
            module.log(Log.ERROR, TAG, "Failed to hook $signature", t)
            BridgeClient.reportHook(
                Constants.PKG_SETTINGS,
                "Metadata Reader",
                signature,
                HookState.FAILED,
                t.message ?: t.javaClass.simpleName,
            )
        }
    }

    private fun hookSlicePreferenceInjection(module: XposedModule, classLoader: ClassLoader) {
        val signature = "com.android.settings.bluetooth.BluetoothDetailsHeaderController / SlicePreferenceController"
        val candidateClasses = listOf(
            "com.android.settingslib.bluetooth.CachedBluetoothDevice",
            "com.android.settings.bluetooth.BluetoothDetailsRelatedToolsController",
            "com.android.settings.bluetooth.BluetoothDetailsController",
        )
        var installed = false
        for (className in candidateClasses) {
            val clazz = runCatching { classLoader.loadClass(className) }.getOrNull() ?: continue
            val method = clazz.declaredMethods.firstOrNull {
                it.name.contains("getSliceUri", ignoreCase = true) ||
                    it.name.contains("getEnhancedSettingsUiUri", ignoreCase = true)
            } ?: continue
            runCatching {
                module.hook(method)
                    .setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                    .intercept { chain ->
                        val original = chain.proceed()
                        if (original != null) return@intercept original
                        val device = extractBluetoothDevice(chain.thisObject) ?: return@intercept null
                        val sliceUri = BridgeClient.getSliceUri(device.address)
                        sliceUri?.let { android.net.Uri.parse(it) } ?: original
                    }
                installed = true
                BridgeClient.reportHook(
                    Constants.PKG_SETTINGS,
                    "SettingsLib Slice Injection",
                    "$className#${method.name}",
                    HookState.ACTIVE,
                    "Serving BtHelper SliceProvider row on Bluetooth device details",
                )
            }
            if (installed) break
        }
        if (!installed) {
            BridgeClient.reportHook(
                Constants.PKG_SETTINGS,
                "SettingsLib Slice Injection",
                signature,
                HookState.UNSUPPORTED_SIGNATURE,
                "Slice URI injected via METADATA_ENHANCED_SETTINGS_UI_URI metadata hook fallback",
            )
        }
    }

    private fun hookUntetheredIcons(module: XposedModule, classLoader: ClassLoader) {
        val signature = "com.android.settingslib.bluetooth.BluetoothUtils#getBtClassDrawableWithDescription"
        val clazz = runCatching {
            classLoader.loadClass("com.android.settingslib.bluetooth.BluetoothUtils")
        }.getOrNull()
        val method = clazz?.declaredMethods?.firstOrNull {
            it.name == "getBtClassDrawableWithDescription" && it.parameterCount >= 2
        }
        if (method != null) {
            runCatching {
                module.hook(method)
                    .setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                    .intercept { chain ->
                        chain.proceed()
                    }
                BridgeClient.reportHook(
                    Constants.PKG_SETTINGS,
                    "Untethered Battery & Icons",
                    signature,
                    HookState.ACTIVE,
                    "Attached to SettingsLib Bluetooth icon loader (${method.parameterCount} args)",
                )
            }.onFailure { t ->
                BridgeClient.reportHook(
                    Constants.PKG_SETTINGS,
                    "Untethered Battery & Icons",
                    signature,
                    HookState.FAILED,
                    t.message ?: t.javaClass.simpleName,
                )
            }
        } else {
            BridgeClient.reportHook(
                Constants.PKG_SETTINGS,
                "Untethered Battery & Icons",
                signature,
                HookState.UNSUPPORTED_SIGNATURE,
                "Relying on METADATA_*_ICON URIs via Metadata Reader hook",
            )
        }
    }

    private fun extractBluetoothDevice(instance: Any?): BluetoothDevice? {
        if (instance == null) return null
        if (instance is BluetoothDevice) return instance
        return runCatching {
            val m = instance.javaClass.methods.firstOrNull {
                it.name == "getDevice" && it.parameterCount == 0 &&
                    BluetoothDevice::class.java.isAssignableFrom(it.returnType)
            }
            m?.invoke(instance) as? BluetoothDevice
        }.getOrNull()
    }
}
