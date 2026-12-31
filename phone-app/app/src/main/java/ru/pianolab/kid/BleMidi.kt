package ru.pianolab.kid

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.Build
import android.os.Handler
import android.os.Looper
import java.util.UUID

/**
 * Минимальный BLE-MIDI central: сканирует устройство с сервисом BLE MIDI
 * (или с именем SMK/M-VAVE/MIDI), подключается, подписывается на уведомления
 * характеристики и отдаёт разобранные MIDI-сообщения.
 */
class BleMidi(private val context: Context, private val listener: Listener) {

    interface Listener {
        fun onMidiMessage(bytes: ByteArray)
        fun onState(state: String, name: String)
    }

    companion object {
        val SERVICE_UUID: UUID = UUID.fromString("03B80E5A-EDE8-4B33-A751-6CE34EC4C700")
        val CHAR_UUID: UUID = UUID.fromString("7772E5DB-3868-4112-A1A9-F2669D106BF3")
        val CCCD_UUID: UUID = UUID.fromString("00002902-0000-1000-8000-00805F9B34FB")
        private const val SCAN_TIMEOUT_MS = 15_000L
    }

    private val handler = Handler(Looper.getMainLooper())
    private val parser = BleMidiParser()
    private val adapter: BluetoothAdapter? =
        (context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager)?.adapter

    private var scanner: android.bluetooth.le.BluetoothLeScanner? = null
    private var scanning = false
    private var gatt: BluetoothGatt? = null
    private var midiChar: BluetoothGattCharacteristic? = null
    private var deviceName: String = ""
    private var manualDisconnect = false

    private val scanTimeout = Runnable {
        if (scanning) {
            stopScan()
            listener.onState("not_found", "")
        }
    }

    private val scanCallback = object : ScanCallback() {
        override fun onScanFailed(errorCode: Int) {
            scanning = false
            handler.removeCallbacks(scanTimeout)
            listener.onState("not_found", "")
        }

        override fun onScanResult(callbackType: Int, result: ScanResult) {
            if (!scanning) return
            val dev = result.device ?: return
            val rec = result.scanRecord
            val name = asc(rec?.deviceName ?: run { try { dev.name } catch (e: SecurityException) { null } } ?: "")
            val uuids = rec?.serviceUuids?.map { it.uuid } ?: emptyList()
            val isMidi = uuids.contains(SERVICE_UUID) ||
                name.contains("SMK", true) || name.contains("M-VAVE", true) || name.contains("MIDI", true)
            if (!isMidi) return
            stopScan()
            connectDevice(dev, name.ifBlank { "Клавиатура" })
        }
    }

    private fun asc(s: String) = s.trim()

    fun connect() {
        if (scanning || gatt != null) return
        val a = adapter
        if (a == null || !a.isEnabled) {
            listener.onState("bt_off", "")
            return
        }
        manualDisconnect = false
        parser.reset()
        val sc = try { a.bluetoothLeScanner } catch (e: SecurityException) { null }
        if (sc == null) {
            listener.onState("unsupported", "")
            return
        }
        scanner = sc
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()
        try {
            sc.startScan(null, settings, scanCallback)
            scanning = true
            listener.onState("scanning", "")
            handler.postDelayed(scanTimeout, SCAN_TIMEOUT_MS)
        } catch (e: SecurityException) {
            listener.onState("permission_denied", "")
        } catch (e: Exception) {
            listener.onState("not_found", "")
        }
    }

    private fun stopScan() {
        scanning = false
        handler.removeCallbacks(scanTimeout)
        try { scanner?.stopScan(scanCallback) } catch (e: Exception) {}
    }

    @SuppressLint("MissingPermission")
    private fun connectDevice(device: BluetoothDevice, name: String) {
        if (Build.VERSION.SDK_INT >= 31) {
            try {
                if (context.checkSelfPermission(android.Manifest.permission.BLUETOOTH_CONNECT) !=
                    android.content.pm.PackageManager.PERMISSION_GRANTED) {
                    listener.onState("permission_denied", "")
                    return
                }
            } catch (e: Exception) {}
        }
        deviceName = name
        listener.onState("connecting", name)
        try {
            gatt = device.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
        } catch (e: Exception) {
            listener.onState("disconnected", "")
        }
    }

    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            if (newState == BluetoothGatt.STATE_CONNECTED) {
                try { g.requestConnectionPriority(BluetoothGatt.CONNECTION_PRIORITY_HIGH) } catch (e: Exception) {}
                try { g.discoverServices() } catch (e: Exception) { listener.onState("disconnected", "") }
            } else if (newState == BluetoothGatt.STATE_DISCONNECTED) {
                closeGatt()
                if (!manualDisconnect) listener.onState("disconnected", "")
            }
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            val service = g.getService(SERVICE_UUID)
            val ch = service?.getCharacteristic(CHAR_UUID)
            if (ch == null) {
                closeGatt()
                if (!manualDisconnect) listener.onState("not_found", "")
                return
            }
            midiChar = ch
            try { g.setCharacteristicNotification(ch, true) } catch (e: Exception) {}
            val cccd = ch.getDescriptor(CCCD_UUID)
            if (cccd == null) {
                listener.onState("connected", deviceName)
                return
            }
            @Suppress("DEPRECATION")
            cccd.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
            @Suppress("DEPRECATION")
            try { g.writeDescriptor(cccd) } catch (e: Exception) {
                listener.onState("connected", deviceName)
            }
        }

        override fun onDescriptorWrite(g: BluetoothGatt, descriptor: BluetoothGattDescriptor, status: Int) {
            if (descriptor.uuid == CCCD_UUID) {
                listener.onState("connected", deviceName.ifBlank { "SMK25" })
            }
        }

        // Android <= 12
        @Deprecated("Deprecated in Java")
        override fun onCharacteristicChanged(g: BluetoothGatt, characteristic: BluetoothGattCharacteristic) {
            if (characteristic.uuid == CHAR_UUID) {
                @Suppress("DEPRECATION")
                handlePacket(characteristic.value)
            }
        }

        // Android 13+
        override fun onCharacteristicChanged(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            if (characteristic.uuid == CHAR_UUID) handlePacket(value)
        }
    }

    private fun handlePacket(value: ByteArray?) {
        if (value == null) return
        try {
            for (msg in parser.feed(value)) listener.onMidiMessage(msg)
        } catch (e: Exception) {
            // не роняем приложение из-за странного пакета
        }
    }

    fun disconnect() {
        manualDisconnect = true
        stopScan()
        closeGatt()
        listener.onState("disconnected", "")
    }

    private fun closeGatt() {
        try { gatt?.disconnect() } catch (e: Exception) {}
        try { gatt?.close() } catch (e: Exception) {}
        gatt = null
        midiChar = null
        handler.removeCallbacks(scanTimeout)
    }

    fun close() {
        manualDisconnect = true
        stopScan()
        closeGatt()
    }
}
