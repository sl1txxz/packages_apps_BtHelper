package com.android.bluetooth.bthelper.utils

import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothSocket
import java.util.UUID

object MetadataHelper {
    private val setMetadataMethod by lazy {
        runCatching {
            BluetoothDevice::class.java.getMethod(
                "setMetadata",
                Int::class.javaPrimitiveType,
                ByteArray::class.java,
            )
        }.getOrNull()
    }

    private val getMetadataMethod by lazy {
        runCatching {
            BluetoothDevice::class.java.getMethod("getMetadata", Int::class.javaPrimitiveType)
        }.getOrNull()
    }

    fun safeSetMetadata(device: BluetoothDevice, key: Int, value: ByteArray): Boolean {
        return runCatching {
            val current = getMetadataMethod?.invoke(device, key) as? ByteArray
            if (current != null && current.contentEquals(value)) {
                return true
            }
            (setMetadataMethod?.invoke(device, key, value) as? Boolean) ?: false
        }.getOrDefault(false)
    }

    fun safeGetMetadata(device: BluetoothDevice, key: Int): ByteArray? {
        return runCatching {
            getMetadataMethod?.invoke(device, key) as? ByteArray
        }.getOrNull()
    }

    /**
     * Attempts to create an AACP L2CAP socket (PSM 0x1001) using hidden constructor reflection
     * when running as a privileged app or paired with the Bluetooth L2CAP basic-mode LSPosed hook.
     */
    fun createAacpL2capSocket(device: BluetoothDevice): BluetoothSocket? {
        return runCatching {
            val ctor = BluetoothSocket::class.java.getDeclaredConstructor(
                Int::class.javaPrimitiveType,
                Int::class.javaPrimitiveType,
                Boolean::class.javaPrimitiveType,
                Boolean::class.javaPrimitiveType,
                BluetoothDevice::class.java,
                Int::class.javaPrimitiveType,
                android.os.ParcelUuid::class.java,
            )
            ctor.isAccessible = true
            // TYPE_L2CAP = 3, PSM = 0x1001 (4097)
            ctor.newInstance(3, -1, false, false, device, 0x1001, null) as BluetoothSocket
        }.getOrElse {
            runCatching {
                device.createInsecureRfcommSocketToServiceRecord(
                    UUID.fromString("74ec2172-0bad-4d01-8f77-997b2be0722a")
                )
            }.getOrNull()
        }
    }
}
