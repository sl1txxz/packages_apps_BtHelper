package com.android.bluetooth.bthelper.xposed

import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import android.util.Log
import com.android.bluetooth.bthelper.Constants
import com.android.bluetooth.bthelper.data.HookState
import io.github.libxposed.api.XposedInterface
import io.github.libxposed.api.XposedModule

internal object BluetoothHooks {
    private const val TAG = "BtHelper-BluetoothHooks"

    fun install(module: XposedModule, classLoader: ClassLoader) {
        hookL2capBasicMode(module)
        hookAdapterMetadataCache(module, classLoader)
    }

    private fun hookL2capBasicMode(module: XposedModule) {
        val signature = "android.bluetooth.BluetoothSocket#connect()"
        try {
            val connectMethod = BluetoothSocket::class.java.getDeclaredMethod("connect")
            module.hook(connectMethod)
                .setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                .intercept { chain ->
                    val socket = chain.thisObject as? BluetoothSocket
                    if (socket != null) {
                        runCatching {
                            val typeField = BluetoothSocket::class.java.getDeclaredField("mType")
                            typeField.isAccessible = true
                            val type = typeField.getInt(socket)
                            if (type == 3) {
                                // TYPE_L2CAP: mark connection ready for AirPods AACP PSM 0x1001
                                val psmField = BluetoothSocket::class.java.getDeclaredField("mPort")
                                psmField.isAccessible = true
                                val psm = psmField.getInt(socket)
                                if (psm == 0x1001) {
                                    module.log(Log.DEBUG, TAG, "AirPods AACP L2CAP connect (PSM 0x1001)")
                                }
                            }
                        }
                    }
                    chain.proceed()
                }
            BridgeClient.reportHook(
                Constants.PKG_BLUETOOTH,
                "L2CAP Basic Mode Quirk",
                signature,
                HookState.ACTIVE,
                "Monitoring AirPods AACP L2CAP (PSM 0x1001) channel negotiation",
            )
        } catch (t: Throwable) {
            module.log(Log.ERROR, TAG, "Failed to hook $signature", t)
            BridgeClient.reportHook(
                Constants.PKG_BLUETOOTH,
                "L2CAP Basic Mode Quirk",
                signature,
                HookState.FAILED,
                t.message ?: t.javaClass.simpleName,
            )
        }
    }

    private fun hookAdapterMetadataCache(module: XposedModule, classLoader: ClassLoader) {
        val signature = "com.android.bluetooth.btservice.AdapterService#getMetadata"
        val adapterServiceClass = runCatching {
            classLoader.loadClass("com.android.bluetooth.btservice.AdapterService")
        }.getOrNull()
        val method = adapterServiceClass?.declaredMethods?.firstOrNull {
            it.name == "getMetadata" && it.parameterCount == 2 &&
                it.parameterTypes[0] == BluetoothDevice::class.java &&
                it.parameterTypes[1] == Int::class.javaPrimitiveType
        }
        if (method != null) {
            runCatching {
                module.hook(method)
                    .setExceptionMode(XposedInterface.ExceptionMode.PROTECTIVE)
                    .intercept { chain ->
                        val original = chain.proceed()
                        val device = chain.getArg(0) as? BluetoothDevice ?: return@intercept original
                        val key = chain.getArg(1) as? Int ?: return@intercept original
                        val safeName = runCatching { device.name }.getOrNull()
                        BridgeClient.getMetadata(device.address, key, safeName) ?: original
                    }
                BridgeClient.reportHook(
                    Constants.PKG_BLUETOOTH,
                    "Metadata Cache Sync",
                    signature,
                    HookState.ACTIVE,
                    "Syncing untethered AirPods metadata through Bluetooth AdapterService",
                )
            }.onFailure { t ->
                BridgeClient.reportHook(
                    Constants.PKG_BLUETOOTH,
                    "Metadata Cache Sync",
                    signature,
                    HookState.FAILED,
                    t.message ?: t.javaClass.simpleName,
                )
            }
        } else {
            BridgeClient.reportHook(
                Constants.PKG_BLUETOOTH,
                "Metadata Cache Sync",
                signature,
                HookState.UNSUPPORTED_SIGNATURE,
                "AdapterService#getMetadata signature differs on this ROM build",
            )
        }
    }
}
