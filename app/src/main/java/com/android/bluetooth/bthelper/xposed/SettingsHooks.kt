package com.android.bluetooth.bthelper.xposed

import android.bluetooth.BluetoothDevice
import android.content.ContentResolver
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import android.util.Log
import com.android.bluetooth.bthelper.Constants
import com.android.bluetooth.bthelper.data.HookState
import io.github.libxposed.api.XposedInterface
import io.github.libxposed.api.XposedModule
import java.io.ByteArrayInputStream
import java.lang.reflect.Method
import java.nio.ByteBuffer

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
        hookIconUriLoading(module)
        hookSlicePreferenceInjection(module, classLoader)
        hookUntetheredIcons(module, classLoader)
    }

    private fun isOurIconUri(uri: Uri?): Boolean =
        uri != null && uri.authority == Constants.AUTHORITY_ICONS && !uri.lastPathSegment.isNullOrBlank()

    private fun hookIconUriLoading(module: XposedModule) {
        // 1. Prevent SecurityException when Settings tries to persist read grants on our icon URIs
        runCatching {
            val takeMethod = ContentResolver::class.java.getDeclaredMethod(
                "takePersistableUriPermission",
                Uri::class.java,
                Int::class.javaPrimitiveType,
            )
            module.hook(takeMethod)
                .setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                .intercept { chain ->
                    val uri = chain.getArg(0) as? Uri
                    if (isOurIconUri(uri)) {
                        return@intercept null
                    }
                    chain.proceed()
                }
            module.log(Log.INFO, TAG, "Hooked ContentResolver#takePersistableUriPermission")
        }.onFailure { t ->
            module.log(Log.WARN, TAG, "Failed to hook takePersistableUriPermission: ${t.message}")
        }

        // 2. Serve decoded Bitmap directly to MediaStore.Images.Media.getBitmap(ContentResolver, Uri)
        runCatching {
            val getBitmapMethod = MediaStore.Images.Media::class.java.getDeclaredMethod(
                "getBitmap",
                ContentResolver::class.java,
                Uri::class.java,
            )
            module.hook(getBitmapMethod)
                .setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                .intercept { chain ->
                    val uri = chain.getArg(1) as? Uri
                    if (isOurIconUri(uri)) {
                        val fileName = uri!!.lastPathSegment!!
                        val bytes = BridgeClient.getIconBytes(fileName)
                        if (bytes != null) {
                            val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                            if (bmp != null) return@intercept bmp
                        }
                    }
                    chain.proceed()
                }
            module.log(Log.INFO, TAG, "Hooked MediaStore.Images.Media#getBitmap")
        }.onFailure { t ->
            module.log(Log.WARN, TAG, "Failed to hook MediaStore.getBitmap: ${t.message}")
        }

        // 3. Serve InputStream directly for ContentResolver#openInputStream(Uri)
        runCatching {
            val openStreamMethod = ContentResolver::class.java.getDeclaredMethod(
                "openInputStream",
                Uri::class.java,
            )
            module.hook(openStreamMethod)
                .setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                .intercept { chain ->
                    val uri = chain.getArg(0) as? Uri
                    if (isOurIconUri(uri)) {
                        val fileName = uri!!.lastPathSegment!!
                        val bytes = BridgeClient.getIconBytes(fileName)
                        if (bytes != null) return@intercept ByteArrayInputStream(bytes)
                    }
                    chain.proceed()
                }
            module.log(Log.INFO, TAG, "Hooked ContentResolver#openInputStream")
        }.onFailure { t ->
            module.log(Log.WARN, TAG, "Failed to hook openInputStream: ${t.message}")
        }

        // 4. Serve ImageDecoder.Source directly from ByteBuffer on API 28+ (Android 15/16 Settings)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            runCatching {
                val createSourceMethod = ImageDecoder::class.java.getDeclaredMethod(
                    "createSource",
                    ContentResolver::class.java,
                    Uri::class.java,
                )
                module.hook(createSourceMethod)
                    .setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                    .intercept { chain ->
                        val uri = chain.getArg(1) as? Uri
                        if (isOurIconUri(uri)) {
                            val fileName = uri!!.lastPathSegment!!
                            val bytes = BridgeClient.getIconBytes(fileName)
                            if (bytes != null) {
                                return@intercept ImageDecoder.createSource(ByteBuffer.wrap(bytes))
                            }
                        }
                        chain.proceed()
                    }
                module.log(Log.INFO, TAG, "Hooked ImageDecoder#createSource")
            }.onFailure { t ->
                module.log(Log.WARN, TAG, "Failed to hook ImageDecoder.createSource: ${t.message}")
            }
        }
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
