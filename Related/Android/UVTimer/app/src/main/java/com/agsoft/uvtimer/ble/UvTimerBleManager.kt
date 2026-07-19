package com.agsoft.uvtimer.ble

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.ParcelUuid
import androidx.core.content.ContextCompat

/** Urządzenie znalezione podczas skanowania BLE. */
data class DiscoveredDevice(val address: String, val name: String)

/**
 * Cienka warstwa nad android.bluetooth.* obsługująca skanowanie, połączenie GATT
 * i protokół UVTimer. Wszystkie zdarzenia raportowane są w górę na wątku głównym
 * przez lambdy przekazane w konstruktorze. Wywołujący musi wcześniej uzyskać
 * uprawnienia Bluetooth (BLUETOOTH_SCAN / BLUETOOTH_CONNECT lub ACCESS_FINE_LOCATION).
 */
@SuppressLint("MissingPermission")
class UvTimerBleManager(
    private val context: Context,
    private val onScanResult: (DiscoveredDevice) -> Unit,
    private val onConnecting: () -> Unit,
    private val onReady: () -> Unit,
    private val onDisconnected: () -> Unit,
    private val onRemainingSeconds: (Int) -> Unit,
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    private val bluetoothManager: BluetoothManager? =
        ContextCompat.getSystemService(context, BluetoothManager::class.java)
    private val adapter: BluetoothAdapter? get() = bluetoothManager?.adapter

    private val scanner get() = adapter?.bluetoothLeScanner
    private var scanning = false
    private val seenAddresses = mutableSetOf<String>()

    private var gatt: BluetoothGatt? = null
    private var setTimeChar: BluetoothGattCharacteristic? = null
    private var controlChar: BluetoothGattCharacteristic? = null
    private var statusChar: BluetoothGattCharacteristic? = null

    /** Kolejka operacji zapisu — GATT dopuszcza tylko jedną operację naraz. */
    private data class WriteOp(val characteristic: BluetoothGattCharacteristic, val value: ByteArray)
    private val writeQueue = ArrayDeque<WriteOp>()
    private var writeInProgress = false

    fun isBluetoothEnabled(): Boolean = adapter?.isEnabled == true

    // ---------------------------------------------------------------- Skanowanie

    fun startScan() {
        if (scanning || !hasScanPermission() || !isBluetoothEnabled()) return
        val bleScanner = scanner ?: return
        seenAddresses.clear()
        scanning = true

        val filters = listOf(
            ScanFilter.Builder()
                .setServiceUuid(ParcelUuid(BleContract.SERVICE_UUID))
                .build()
        )
        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        bleScanner.startScan(filters, settings, scanCallback)
        // Auto-stop po 10 s, aby nie skanować w nieskończoność.
        mainHandler.postDelayed(::stopScan, SCAN_TIMEOUT_MS)
    }

    fun stopScan() {
        if (!scanning) return
        scanning = false
        mainHandler.removeCallbacks(::stopScan)
        if (hasScanPermission()) scanner?.stopScan(scanCallback)
    }

    private val scanCallback = object : ScanCallback() {
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device
            val address = device.address ?: return
            if (!seenAddresses.add(address)) return
            val name = result.scanRecord?.deviceName ?: BleContract.DEVICE_NAME
            mainHandler.post { onScanResult(DiscoveredDevice(address, name)) }
        }
    }

    // ---------------------------------------------------------------- Połączenie

    fun connect(address: String) {
        if (!hasConnectPermission()) return
        val device: BluetoothDevice = adapter?.getRemoteDevice(address) ?: return
        stopScan()
        closeGatt()
        mainHandler.post(onConnecting)
        gatt = device.connectGatt(context, false, gattCallback, BluetoothDevice.TRANSPORT_LE)
    }

    fun disconnect() {
        if (hasConnectPermission()) gatt?.disconnect()
        closeGatt()
        mainHandler.post(onDisconnected)
    }

    private fun closeGatt() {
        writeQueue.clear()
        writeInProgress = false
        setTimeChar = null
        controlChar = null
        statusChar = null
        if (hasConnectPermission()) gatt?.close()
        gatt = null
    }

    private val gattCallback = object : BluetoothGattCallback() {
        override fun onConnectionStateChange(g: BluetoothGatt, status: Int, newState: Int) {
            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> if (hasConnectPermission()) g.discoverServices()
                BluetoothProfile.STATE_DISCONNECTED -> {
                    closeGatt()
                    mainHandler.post(onDisconnected)
                }
            }
        }

        override fun onServicesDiscovered(g: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                disconnect()
                return
            }
            val service = g.getService(BleContract.SERVICE_UUID)
            if (service == null) {
                disconnect()
                return
            }
            setTimeChar = service.getCharacteristic(BleContract.SET_TIME_UUID)
            controlChar = service.getCharacteristic(BleContract.CONTROL_UUID)
            statusChar = service.getCharacteristic(BleContract.STATUS_UUID)

            enableStatusNotifications(g)
            mainHandler.post(onReady)
        }

        override fun onCharacteristicChanged(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
        ) {
            if (characteristic.uuid == BleContract.STATUS_UUID) {
                val remaining = BleContract.leBytesToUint32(value).toInt()
                mainHandler.post { onRemainingSeconds(remaining) }
            }
        }

        // Wariant deprecjonowany (API < 33) — deleguje do wspólnej obsługi.
        @Deprecated("Deprecated in Java")
        @Suppress("DEPRECATION")
        override fun onCharacteristicChanged(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
        ) {
            if (characteristic.uuid == BleContract.STATUS_UUID) {
                val value = characteristic.value ?: return
                val remaining = BleContract.leBytesToUint32(value).toInt()
                mainHandler.post { onRemainingSeconds(remaining) }
            }
        }

        override fun onCharacteristicWrite(
            g: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int,
        ) {
            writeInProgress = false
            processWriteQueue()
        }
    }

    private fun enableStatusNotifications(g: BluetoothGatt) {
        val status = statusChar ?: return
        if (!hasConnectPermission()) return
        g.setCharacteristicNotification(status, true)
        val cccd = status.getDescriptor(BleContract.CCCD_UUID) ?: return
        val enableValue = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            g.writeDescriptor(cccd, enableValue)
        } else {
            @Suppress("DEPRECATION")
            cccd.value = enableValue
            @Suppress("DEPRECATION")
            g.writeDescriptor(cccd)
        }
    }

    // ---------------------------------------------------------------- Sterowanie

    /** Wysyła czas naświetlania (SET_TIME) i sygnał START (CONTROL=0x01). */
    fun startExposure(totalSeconds: Int) {
        val timeChar = setTimeChar ?: return
        val ctrlChar = controlChar ?: return
        enqueueWrite(timeChar, BleContract.uint32ToLeBytes(totalSeconds.toLong()))
        enqueueWrite(ctrlChar, byteArrayOf(BleContract.CONTROL_START))
    }

    /** Wysyła sygnał STOP (CONTROL=0x00). */
    fun stopExposure() {
        val ctrlChar = controlChar ?: return
        enqueueWrite(ctrlChar, byteArrayOf(BleContract.CONTROL_STOP))
    }

    private fun enqueueWrite(characteristic: BluetoothGattCharacteristic, value: ByteArray) {
        writeQueue.addLast(WriteOp(characteristic, value))
        processWriteQueue()
    }

    private fun processWriteQueue() {
        if (writeInProgress) return
        val g = gatt ?: return
        if (!hasConnectPermission()) return
        val op = writeQueue.removeFirstOrNull() ?: return
        writeInProgress = true
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            g.writeCharacteristic(
                op.characteristic,
                op.value,
                BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT,
            )
        } else {
            @Suppress("DEPRECATION")
            op.characteristic.writeType = BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
            @Suppress("DEPRECATION")
            op.characteristic.value = op.value
            @Suppress("DEPRECATION")
            g.writeCharacteristic(op.characteristic)
        }
    }

    // ---------------------------------------------------------------- Uprawnienia

    private fun hasScanPermission(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            granted(Manifest.permission.BLUETOOTH_SCAN)
        } else {
            granted(Manifest.permission.ACCESS_FINE_LOCATION)
        }

    private fun hasConnectPermission(): Boolean =
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            granted(Manifest.permission.BLUETOOTH_CONNECT)
        } else {
            true // Na API < 31 połączenie GATT nie wymaga uprawnienia runtime.
        }

    private fun granted(permission: String): Boolean =
        ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED

    companion object {
        private const val SCAN_TIMEOUT_MS = 10_000L
    }
}
