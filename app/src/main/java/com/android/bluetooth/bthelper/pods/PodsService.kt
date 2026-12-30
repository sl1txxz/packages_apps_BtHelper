package com.android.bluetooth.bthelper.pods

import android.annotation.SuppressLint
import android.app.Service
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothAssignedNumbers
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothManager
import android.bluetooth.le.BluetoothLeScanner
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.net.Uri
import android.os.IBinder
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import androidx.core.graphics.drawable.toBitmap
import com.android.bluetooth.bthelper.Constants
import com.android.bluetooth.bthelper.data.BtHelperStateStore
import com.android.bluetooth.bthelper.data.ListeningMode
import com.android.bluetooth.bthelper.data.PacketDirection
import com.android.bluetooth.bthelper.data.PacketSource
import com.android.bluetooth.bthelper.getDeviceProtectedPrefs
import com.android.bluetooth.bthelper.getUriAllowlist
import com.android.bluetooth.bthelper.utils.AACPProtocol
import com.android.bluetooth.bthelper.utils.AirPodsParser
import com.android.bluetooth.bthelper.utils.AirPodsStatus
import com.android.bluetooth.bthelper.utils.BluetoothCryptography
import com.android.bluetooth.bthelper.utils.KeyStorageManager
import com.android.bluetooth.bthelper.utils.MetadataHelper
import com.android.bluetooth.bthelper.utils.models.IPods
import com.android.bluetooth.bthelper.utils.models.RegularPods
import java.io.File
import java.io.FileOutputStream
import javax.crypto.Cipher
import javax.crypto.spec.SecretKeySpec
import kotlin.io.encoding.Base64
import kotlin.io.encoding.ExperimentalEncodingApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

@OptIn(ExperimentalEncodingApi::class)
class PodsService : Service() {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var socketJob: Job? = null
    private var bleScanner: BluetoothLeScanner? = null
    private var scanCallback: ScanCallback? = null
    private var currentDevice: BluetoothDevice? = null
    private var keyStorageManager: KeyStorageManager? = null
    private var earController: EarDetectionController? = null
    private val verifiedAddresses = mutableSetOf<String>()

    override fun onCreate() {
        super.onCreate()
        keyStorageManager = KeyStorageManager()
        earController = EarDetectionController(this)
    }

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val action = intent?.action ?: return START_STICKY
        val device = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE, BluetoothDevice::class.java)
        } else {
            @Suppress("DEPRECATION")
            intent.getParcelableExtra(BluetoothDevice.EXTRA_DEVICE)
        }

        when (action) {
            Constants.ACTION_CONNECTED -> {
                if (device != null) {
                    attachDevice(device)
                }
            }
            Constants.ACTION_DISCONNECTED -> {
                detachDevice()
                stopSelf()
            }
            Constants.ACTION_SET_ANC_MODE -> {
                val modeVal = intent.getIntExtra(Constants.EXTRA_MODE, -1)
                val nextMode = if (modeVal in 1..4) {
                    ListeningMode.fromCommandValue(modeVal)
                } else {
                    cycleMode(
                        BtHelperStateStore.podsState.value.listeningMode,
                        BtHelperStateStore.podsState.value.allowOffMode,
                    )
                }
                applyListeningMode(nextMode)
            }
        }
        return START_STICKY
    }

    private fun cycleMode(current: ListeningMode, allowOff: Boolean): ListeningMode = when (current) {
        ListeningMode.OFF -> ListeningMode.NOISE_CANCELLATION
        ListeningMode.NOISE_CANCELLATION -> ListeningMode.TRANSPARENCY
        ListeningMode.TRANSPARENCY -> ListeningMode.ADAPTIVE
        ListeningMode.ADAPTIVE -> if (allowOff) ListeningMode.OFF else ListeningMode.NOISE_CANCELLATION
    }

    private fun applyListeningMode(mode: ListeningMode) {
        BtHelperStateStore.updatePodsState { it.copy(listeningMode = mode, lastUpdatedMs = System.currentTimeMillis()) }
        scope.launch {
            AACPProtocol.sendListeningMode(mode)
        }
        notifySliceChanged()
    }

    @SuppressLint("MissingPermission")
    private fun attachDevice(device: BluetoothDevice) {
        currentDevice = device
        val safeName = runCatching { device.name }.getOrNull().orEmpty().ifEmpty { "AirPods" }
        BtHelperStateStore.updatePodsState {
            it.copy(
                address = device.address,
                deviceName = safeName,
                isConnected = true,
                connectionState = Constants.STATE_CONNECTED,
                lastUpdatedMs = System.currentTimeMillis(),
            )
        }
        startBleScanning()
        startAacpSocket(device)
    }

    private fun detachDevice() {
        stopBleScanning()
        socketJob?.cancel()
        runCatching { AACPProtocol.activeSocket?.close() }
        AACPProtocol.activeSocket = null
        currentDevice = null
        BtHelperStateStore.updatePodsState {
            it.copy(
                isConnected = false,
                aacpChannelConnected = false,
                connectionState = Constants.STATE_DISCONNECTED,
                lastUpdatedMs = System.currentTimeMillis(),
            )
        }
        notifySliceChanged()
    }

    @SuppressLint("MissingPermission")
    private fun startBleScanning() {
        stopBleScanning()
        runCatching {
            val adapter: BluetoothAdapter =
                (getSystemService(BLUETOOTH_SERVICE) as BluetoothManager).adapter ?: return
            if (!adapter.isEnabled) return
            bleScanner = adapter.bluetoothLeScanner ?: return

            val settings = ScanSettings.Builder()
                .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
                .build()

            val data = ByteArray(27).apply {
                this[0] = 7
                this[1] = 25
            }
            val mask = ByteArray(27).apply {
                this[0] = -1
                this[1] = -1
            }
            val filter = ScanFilter.Builder()
                .setManufacturerData(BluetoothAssignedNumbers.APPLE, data, mask)
                .build()

            scanCallback = object : ScanCallback() {
                override fun onScanResult(callbackType: Int, result: ScanResult) {
                    handleScanResult(result)
                }
            }
            bleScanner?.startScan(listOf(filter), settings, scanCallback)
        }
    }

    @SuppressLint("MissingPermission")
    private fun stopBleScanning() {
        runCatching {
            val cb = scanCallback
            if (cb != null) bleScanner?.stopScan(cb)
        }
        scanCallback = null
    }

    private fun handleScanResult(result: ScanResult) {
        val mfg = result.scanRecord?.getManufacturerSpecificData(76) ?: return
        if (mfg.size <= 20) return
        val address = result.device.address
        val irk = readKey("IRK")
        if (irk != null && !verifiedAddresses.contains(address)) {
            if (!BluetoothCryptography.verifyRPA(address, irk)) return
            verifiedAddresses.add(address)
        }

        val encKey = readKey("ENC_KEY")
        val decrypted = encKey?.let { decryptLastBlock(mfg, it) }
        val status: AirPodsStatus = if (decrypted != null) {
            AirPodsParser.parseProximityMessageWithDecryption(address, mfg, decrypted)
        } else {
            AirPodsParser.parseProximityMessage(address, mfg)
        } ?: return

        BtHelperStateStore.recordPacket(
            source = PacketSource.BLE_PROXIMITY,
            direction = PacketDirection.RX,
            bytes = mfg,
            summary = "${status.model?.model ?: "AirPods"} proximity frame (${if (status.lidOpen) "lid open" else "lid closed"})",
            decodedFields = status.decodedFields,
        )

        BtHelperStateStore.updatePodsState { prev ->
            prev.copy(
                model = status.model ?: prev.model,
                leftBattery = if (status.leftBattery >= 0) status.leftBattery else prev.leftBattery,
                rightBattery = if (status.rightBattery >= 0) status.rightBattery else prev.rightBattery,
                caseBattery = if (status.caseBattery >= 0) status.caseBattery else prev.caseBattery,
                headsetBattery = if (status.headsetBattery >= 0) status.headsetBattery else prev.headsetBattery,
                isLeftCharging = status.isLeftCharging,
                isRightCharging = status.isRightCharging,
                isCaseCharging = status.isCaseCharging,
                isHeadsetCharging = status.isHeadsetCharging,
                isLeftInEar = status.isLeftInEar,
                isRightInEar = status.isRightInEar,
                lidOpen = status.lidOpen,
                connectionState = status.connectionState,
                lastUpdatedMs = System.currentTimeMillis(),
            )
        }

        currentDevice?.let { pushMetadata(it, status.model) }
        notifySliceChanged()
    }

    @SuppressLint("MissingPermission")
    private fun startAacpSocket(device: BluetoothDevice) {
        socketJob?.cancel()
        socketJob = scope.launch {
            val socket = MetadataHelper.createAacpL2capSocket(device) ?: return@launch
            try {
                socket.connect()
                AACPProtocol.activeSocket = socket
                BtHelperStateStore.updatePodsState { it.copy(aacpChannelConnected = true) }
                AACPProtocol.sendRaw(AACPProtocol.createHandshakePacket(), "AACP Handshake")
                AACPProtocol.sendRaw(AACPProtocol.createSetFeatureFlagsPacket(), "AACP Set Feature Flags")
                AACPProtocol.sendRaw(AACPProtocol.createRequestNotificationsPacket(), "AACP Request Notifications")
                AACPProtocol.sendRaw(AACPProtocol.createRequestProximityKeysPacket(), "AACP Request Proximity Keys")

                val buffer = ByteArray(1024)
                val input = socket.inputStream
                while (socket.isConnected) {
                    val read = input.read(buffer)
                    if (read <= 0) break
                    handleAacpPacket(buffer.copyOfRange(0, read))
                }
            } catch (_: Throwable) {
                BtHelperStateStore.updatePodsState { it.copy(aacpChannelConnected = false) }
            } finally {
                runCatching { socket.close() }
                if (AACPProtocol.activeSocket === socket) AACPProtocol.activeSocket = null
            }
        }
    }

    private fun handleAacpPacket(packet: ByteArray) {
        if (packet.size < 6) return
        when (packet[4]) {
            AACPProtocol.Opcodes.BATTERY_INFO -> {
                val readings = AACPProtocol.parseBatteryReadings(packet)
                BtHelperStateStore.updatePodsState { prev ->
                    var left = prev.leftBattery
                    var right = prev.rightBattery
                    var caseBatt = prev.caseBattery
                    var headset = prev.headsetBattery
                    var lChg = prev.isLeftCharging
                    var rChg = prev.isRightCharging
                    var cChg = prev.isCaseCharging
                    var hChg = prev.isHeadsetCharging
                    readings.forEach { r ->
                        when (r.component) {
                            AACPProtocol.BatteryComponent.LEFT -> {
                                if (r.level >= 0) left = r.level
                                lChg = r.isCharging
                            }
                            AACPProtocol.BatteryComponent.RIGHT -> {
                                if (r.level >= 0) right = r.level
                                rChg = r.isCharging
                            }
                            AACPProtocol.BatteryComponent.CASE -> {
                                if (r.level >= 0) caseBatt = r.level
                                cChg = r.isCharging
                            }
                            AACPProtocol.BatteryComponent.HEADSET -> {
                                if (r.level >= 0) headset = r.level
                                hChg = r.isCharging
                            }
                        }
                    }
                    prev.copy(
                        leftBattery = left,
                        rightBattery = right,
                        caseBattery = caseBatt,
                        headsetBattery = headset,
                        isLeftCharging = lChg,
                        isRightCharging = rChg,
                        isCaseCharging = cChg,
                        isHeadsetCharging = hChg,
                        lastUpdatedMs = System.currentTimeMillis(),
                    )
                }
                BtHelperStateStore.recordPacket(
                    source = PacketSource.AACP_L2CAP,
                    direction = PacketDirection.RX,
                    bytes = packet,
                    summary = "AACP Battery Info (${readings.size} components)",
                    decodedFields = readings.associate {
                        val name = when (it.component) {
                            AACPProtocol.BatteryComponent.LEFT -> "left"
                            AACPProtocol.BatteryComponent.RIGHT -> "right"
                            AACPProtocol.BatteryComponent.CASE -> "case"
                            else -> "headset"
                        }
                        name to "${it.level}%${if (it.isCharging) " ⚡" else ""}"
                    },
                )
                currentDevice?.let { pushMetadata(it, BtHelperStateStore.podsState.value.model) }
                notifySliceChanged()
            }
            AACPProtocol.Opcodes.EAR_DETECTION -> {
                val (leftIn, rightIn) = AACPProtocol.parseEarDetection(packet) ?: return
                BtHelperStateStore.updatePodsState {
                    it.copy(isLeftInEar = leftIn, isRightInEar = rightIn, lastUpdatedMs = System.currentTimeMillis())
                }
                val prefs = BtHelperStateStore.preferences.value
                earController?.onEarStateChanged(
                    leftInEar = leftIn,
                    rightInEar = rightIn,
                    earDetectionEnabled = prefs.automaticEarDetection,
                    onePodMode = prefs.onePodMode,
                    onDisconnectAudio = { detachDevice() },
                    disconnectWhenNotWearing = prefs.disconnectWhenNotWearing,
                )
                BtHelperStateStore.recordPacket(
                    source = PacketSource.AACP_L2CAP,
                    direction = PacketDirection.RX,
                    bytes = packet,
                    summary = "AACP Ear Detection (L=$leftIn, R=$rightIn)",
                )
            }
            AACPProtocol.Opcodes.CONTROL_COMMAND -> {
                AACPProtocol.parseListeningMode(packet)?.let { mode ->
                    BtHelperStateStore.updatePodsState {
                        it.copy(listeningMode = mode, lastUpdatedMs = System.currentTimeMillis())
                    }
                    BtHelperStateStore.recordPacket(
                        source = PacketSource.AACP_L2CAP,
                        direction = PacketDirection.RX,
                        bytes = packet,
                        summary = "AACP Listening Mode → ${mode.label}",
                    )
                    notifySliceChanged()
                }
                AACPProtocol.parseAllowOffOption(packet)?.let { allowOff ->
                    BtHelperStateStore.updatePodsState { it.copy(allowOffMode = allowOff) }
                }
            }
            AACPProtocol.Opcodes.PROXIMITY_KEYS_RSP -> {
                val keys = AACPProtocol.parseProximityKeys(packet)
                keys[0x01]?.let { saveKey("IRK", it) }
                keys[0x04]?.let { saveKey("ENC_KEY", it) }
                BtHelperStateStore.recordPacket(
                    source = PacketSource.AACP_L2CAP,
                    direction = PacketDirection.RX,
                    bytes = packet,
                    summary = "AACP Proximity Keys stored (${keys.size} keys)",
                )
            }
        }
    }

    private fun pushMetadata(device: BluetoothDevice, model: IPods?) {
        val snapshot = BtHelperStateStore.metadataSnapshotFor(device.address)
        snapshot.forEach { (key, value) ->
            MetadataHelper.safeSetMetadata(device, key, value)
        }
        model?.let { m ->
            getIconUri(m.mainDrawable)?.let { uri ->
                MetadataHelper.safeSetMetadata(device, Constants.METADATA_MAIN_ICON, uri.toString().toByteArray())
            }
            if (m is RegularPods) {
                getIconUri(m.leftDrawable)?.let { uri ->
                    MetadataHelper.safeSetMetadata(device, Constants.METADATA_UNTETHERED_LEFT_ICON, uri.toString().toByteArray())
                }
                getIconUri(m.rightDrawable)?.let { uri ->
                    MetadataHelper.safeSetMetadata(device, Constants.METADATA_UNTETHERED_RIGHT_ICON, uri.toString().toByteArray())
                }
                getIconUri(m.caseDrawable)?.let { uri ->
                    MetadataHelper.safeSetMetadata(device, Constants.METADATA_UNTETHERED_CASE_ICON, uri.toString().toByteArray())
                }
            }
        }
        val unified = BtHelperStateStore.podsState.value.unifiedBattery
        if (unified in 0..100) {
            runCatching {
                val batteryIntent = Intent(Constants.ACTION_BATTERY_LEVEL_CHANGED).apply {
                    putExtra(BluetoothDevice.EXTRA_DEVICE, device)
                    putExtra(Constants.EXTRA_BATTERY_LEVEL, unified)
                }
                sendBroadcast(batteryIntent)
                val asiIntent = Intent(Constants.ACTION_ASI_UPDATE_BLUETOOTH_DATA).apply {
                    setPackage(Constants.PKG_ASI)
                    putExtra(Constants.ACTION_BATTERY_LEVEL_CHANGED, batteryIntent)
                }
                sendBroadcast(asiIntent)
            }
        }
    }

    private fun getIconUri(resId: Int): Uri? {
        return runCatching {
            val drawable = ContextCompat.getDrawable(this, resId) ?: return null
            val iconDir = File(filesDir, "icons").apply { mkdirs() }
            val iconFile = File(iconDir, "${resources.getResourceEntryName(resId)}.png")
            if (!iconFile.exists()) {
                val w = drawable.intrinsicWidth.coerceAtLeast(1)
                val h = drawable.intrinsicHeight.coerceAtLeast(1)
                val size = maxOf(w, h)
                val bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
                val canvas = Canvas(bitmap)
                canvas.drawColor(Color.TRANSPARENT)
                drawable.setBounds((size - w) / 2, (size - h) / 2, (size + w) / 2, (size + h) / 2)
                drawable.draw(canvas)
                FileOutputStream(iconFile).use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                bitmap.recycle()
            }
            val uri = FileProvider.getUriForFile(this, Constants.AUTHORITY_FILE, iconFile)
            getUriAllowlist().forEach { pkg ->
                runCatching { grantUriPermission(pkg, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
            }
            uri
        }.getOrNull()
    }

    private fun notifySliceChanged() {
        runCatching {
            contentResolver.notifyChange(
                Uri.parse("content://${Constants.AUTHORITY_SLICE}${Constants.SLICE_BTHELPER}"),
                null,
            )
        }
    }

    private fun decryptLastBlock(data: ByteArray, key: ByteArray): ByteArray? = runCatching {
        if (data.size < 16) return null
        val block = data.copyOfRange(data.size - 16, data.size)
        val cipher = Cipher.getInstance(Constants.CRYPTO_AES_ECB_NO_PADDING)
        cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"))
        cipher.doFinal(block)
    }.getOrNull()

    private fun saveKey(name: String, raw: ByteArray) {
        val (iv, enc) = keyStorageManager?.encrypt(raw) ?: return
        getDeviceProtectedPrefs().edit()
            .putString("${name}_encrypted", Base64.encode(enc))
            .putString("${name}_iv", Base64.encode(iv))
            .apply()
    }

    private fun readKey(name: String): ByteArray? {
        val prefs = getDeviceProtectedPrefs()
        val enc = prefs.getString("${name}_encrypted", null) ?: return null
        val iv = prefs.getString("${name}_iv", null) ?: return null
        return runCatching {
            keyStorageManager?.decrypt(Base64.decode(iv), Base64.decode(enc))
        }.getOrNull()
    }

    override fun onDestroy() {
        detachDevice()
        scope.cancel()
        super.onDestroy()
    }
}
