package com.thrux.watchstudio.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothManager
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import com.thrux.watchstudio.core.model.SupportedWatchProfiles
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class BleScanner(private val context: Context) {

    private val bluetoothManager =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager

    private val _isScanning = MutableStateFlow(false)
    val isScanning: StateFlow<Boolean> = _isScanning.asStateFlow()

    private val _devices = MutableStateFlow<List<ScannedBleDevice>>(emptyList())
    val devices: StateFlow<List<ScannedBleDevice>> = _devices.asStateFlow()

    private val _scanError = MutableStateFlow<String?>(null)
    val scanError: StateFlow<String?> = _scanError.asStateFlow()

    private val deviceMap = linkedMapOf<String, ScannedBleDevice>()
    private val hints = SupportedWatchProfiles.GOBOULT_THRUX.expectedBtNameHints

    private val callback = object : ScanCallback() {
        @SuppressLint("MissingPermission")
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            val device = result.device ?: return
            val address = device.address ?: return
            val rawName = runCatching {
                device.name ?: result.scanRecord?.deviceName
            }.getOrNull()?.takeIf { it.isNotBlank() } ?: "Unnamed BLE Device"

            val likelyThrux = hints.any { rawName.contains(it, ignoreCase = true) }
            deviceMap[address] = ScannedBleDevice(
                address = address,
                name = rawName,
                rssi = result.rssi,
                isLikelyThrux = likelyThrux
            )
            _devices.value = deviceMap.values.sortedWith(
                compareByDescending<ScannedBleDevice> { it.isLikelyThrux }
                    .thenByDescending { it.rssi }
            )
        }

        override fun onScanFailed(errorCode: Int) {
            _isScanning.value = false
            _scanError.value = when (errorCode) {
                SCAN_FAILED_ALREADY_STARTED -> "Scan already in progress."
                SCAN_FAILED_APPLICATION_REGISTRATION_FAILED -> "BLE registration failed. Toggle Bluetooth and retry."
                SCAN_FAILED_FEATURE_UNSUPPORTED -> "This Android device does not support BLE scanning."
                SCAN_FAILED_INTERNAL_ERROR -> "Internal Bluetooth stack error."
                else -> "BLE scan failed (code $errorCode)."
            }
        }
    }

    @SuppressLint("MissingPermission")
    fun startScan(): Boolean {
        _scanError.value = null
        if (!BlePermissions.hasAllPermissions(context)) {
            _scanError.value = "Bluetooth permissions are required before scanning."
            return false
        }
        val adapter = bluetoothManager?.adapter
        if (adapter == null) {
            _scanError.value = "No Bluetooth adapter available on this device."
            return false
        }
        if (!adapter.isEnabled) {
            _scanError.value = "Bluetooth is turned off. Enable Bluetooth to scan."
            return false
        }
        val scanner = adapter.bluetoothLeScanner
        if (scanner == null) {
            _scanError.value = "BLE scanner unavailable."
            return false
        }

        deviceMap.clear()
        _devices.value = emptyList()

        val settings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        return runCatching {
            scanner.startScan(null, settings, callback)
            _isScanning.value = true
            true
        }.getOrElse { err ->
            _scanError.value = "Failed to start BLE scan: ${err.message}"
            false
        }
    }

    @SuppressLint("MissingPermission")
    fun stopScan() {
        if (!_isScanning.value) return
        val scanner = bluetoothManager?.adapter?.bluetoothLeScanner
        runCatching { scanner?.stopScan(callback) }
        _isScanning.value = false
    }
}
