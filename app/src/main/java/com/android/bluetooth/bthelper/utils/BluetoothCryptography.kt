package com.android.bluetooth.bthelper.utils

import com.android.bluetooth.bthelper.Constants
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec

object BluetoothCryptography {
    fun verifyRPA(addr: String, irk: ByteArray): Boolean {
        return try {
            if (irk.size != 16) return false
            val rpa = addr.split(":").map { it.toInt(16).toByte() }.reversed().toByteArray()
            if (rpa.size != 6) return false
            val prand = rpa.copyOfRange(3, 6)
            val hash = rpa.copyOfRange(0, 3)
            val computedHash = ah(irk, prand)
            hash.contentEquals(computedHash)
        } catch (_: Throwable) {
            false
        }
    }

    fun e(key: ByteArray, data: ByteArray): ByteArray {
        val swappedKey = key.reversedArray()
        val swappedData = data.reversedArray()
        val cipher = Cipher.getInstance(Constants.CRYPTO_AES_ECB_NO_PADDING)
        val secretKey = SecretKeySpec(swappedKey, "AES")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey)
        return cipher.doFinal(swappedData).reversedArray()
    }

    fun ah(k: ByteArray, r: ByteArray): ByteArray {
        val rPadded = ByteArray(16)
        r.copyInto(rPadded, 0, 0, minOf(3, r.size))
        return e(k, rPadded).copyOfRange(0, 3)
    }
}
