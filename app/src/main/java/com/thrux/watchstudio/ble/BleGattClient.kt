package com.thrux.watchstudio.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.text.SimpleDateFormat
import java.util.ArrayDeque
import java.util.Date
import java.util.Locale

class BleGattClient(private val context: Context) {

    private val bluetoothManager =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager

    private val _session = MutableStateFlow(BleSessionState())
    val session: StateFlow<BleSessionState> = _session.asStateFlow()

    private var gatt: BluetoothGatt? = null
    private val readQueue = ArrayDeque<BluetoothGattCharacteristic>()
    private var isReading = false

    private val timeFmt = SimpleDateFormat("HH:mm:ss", Locale.getDefault())

    private val gattCallback = object : BluetoothGattCallback() {
        @SuppressLint("MissingPermission")
        override fun onConnectionStateChange(gatt: BluetoothGatt, status: Int, newState: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                log("GATT error status=$status while connecting.")
                closeInternal()
                _session.update {
                    it.copy(
                        connectionState = BleConnectionState.ERROR,
                        errorMessage = "GATT connection failed (status $status). Ensure watch is awake and in range."
                    )
                }
                return
            }

            when (newState) {
                BluetoothProfile.STATE_CONNECTED -> {
                    log("Connected to ${gatt.device.address}. Discovering services…")
                    _session.update {
                        it.copy(
                            connectionState = BleConnectionState.DISCOVERING,
                            errorMessage = null
                        )
                    }
                    gatt.discoverServices()
                }

                BluetoothProfile.STATE_DISCONNECTED -> {
                    log("Disconnected from watch.")
                    closeInternal()
                    _session.update {
                        it.copy(
                            connectionState = BleConnectionState.DISCONNECTED,
                            connectedAddress = null,
                            connectedName = null
                        )
                    }
                }
            }
        }

        @SuppressLint("MissingPermission")
        override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
            if (status != BluetoothGatt.GATT_SUCCESS) {
                log("Service discovery failed (status $status).")
                _session.update {
                    it.copy(
                        connectionState = BleConnectionState.ERROR,
                        errorMessage = "GATT service discovery failed (status $status)."
                    )
                }
                return
            }

            val discovered = gatt.services.map { svc ->
                val svcUuid = svc.uuid.toString()
                val chars = svc.characteristics.map { ch ->
                    val chUuid = ch.uuid.toString()
                    DiscoveredCharacteristic(
                        uuid = chUuid,
                        label = KnownGattUuids.characteristicLabel(chUuid),
                        properties = decodeProperties(ch.properties)
                    )
                }
                DiscoveredService(
                    uuid = svcUuid,
                    label = KnownGattUuids.serviceLabel(svcUuid),
                    characteristics = chars
                )
            }

            log("Discovered ${discovered.size} GATT services.")
            _session.update {
                it.copy(
                    connectionState = BleConnectionState.CONNECTED,
                    services = discovered,
                    errorMessage = null
                )
            }

            enqueueStandardReads(gatt)
        }

        @Deprecated("Deprecated in Java")
        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int
        ) {
            handleCharacteristicRead(characteristic, characteristic.value ?: ByteArray(0), status)
        }

        override fun onCharacteristicRead(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray,
            status: Int
        ) {
            handleCharacteristicRead(characteristic, value, status)
        }
    }

    @SuppressLint("MissingPermission")
    fun connect(address: String, displayName: String) {
        if (!BlePermissions.hasConnectPermission(context)) {
            _session.update {
                it.copy(
                    connectionState = BleConnectionState.ERROR,
                    errorMessage = "BLUETOOTH_CONNECT permission is missing."
                )
            }
            return
        }
        val adapter = bluetoothManager?.adapter
        if (adapter == null || !adapter.isEnabled) {
            _session.update {
                it.copy(
                    connectionState = BleConnectionState.ERROR,
                    errorMessage = "Bluetooth adapter is unavailable or disabled."
                )
            }
            return
        }

        disconnect()
        _session.value = BleSessionState(
            connectionState = BleConnectionState.CONNECTING,
            connectedAddress = address,
            connectedName = displayName,
            diagnosticLog = listOf("[${now()}] Connecting to $displayName ($address)…")
        )

        val device = runCatching { adapter.getRemoteDevice(address) }.getOrNull()
        if (device == null) {
            _session.update {
                it.copy(
                    connectionState = BleConnectionState.ERROR,
                    errorMessage = "Invalid Bluetooth address: $address"
                )
            }
            return
        }

        gatt = device.connectGatt(context, false, gattCallback)
    }

    @SuppressLint("MissingPermission")
    fun disconnect() {
        runCatching {
            gatt?.disconnect()
            gatt?.close()
        }
        gatt = null
        readQueue.clear()
        isReading = false
        _session.update {
            it.copy(
                connectionState = BleConnectionState.DISCONNECTED,
                connectedAddress = null,
                connectedName = null
            )
        }
    }

    @SuppressLint("MissingPermission")
    fun readCharacteristic(uuid: String) {
        val activeGatt = gatt ?: return
        val target = activeGatt.services
            .flatMap { it.characteristics }
            .firstOrNull { it.uuid.toString().equals(uuid, ignoreCase = true) }
            ?: return
        readQueue.add(target)
        drainReadQueue(activeGatt)
    }

    private fun enqueueStandardReads(activeGatt: BluetoothGatt) {
        val interestingUuids = setOf(
            KnownGattUuids.CHAR_BATTERY_LEVEL,
            KnownGattUuids.CHAR_MANUFACTURER,
            KnownGattUuids.CHAR_MODEL,
            KnownGattUuids.CHAR_SERIAL,
            KnownGattUuids.CHAR_HARDWARE_REV,
            KnownGattUuids.CHAR_FIRMWARE_REV,
            KnownGattUuids.CHAR_SOFTWARE_REV,
            KnownGattUuids.CHAR_DEVICE_NAME
        )
        activeGatt.services
            .flatMap { it.characteristics }
            .filter { it.uuid.toString().lowercase() in interestingUuids }
            .filter { (it.properties and BluetoothGattCharacteristic.PROPERTY_READ) != 0 }
            .forEach { readQueue.add(it) }

        drainReadQueue(activeGatt)
    }

    @SuppressLint("MissingPermission")
    private fun drainReadQueue(activeGatt: BluetoothGatt) {
        if (isReading) return
        val next = readQueue.pollFirst() ?: return
        isReading = true
        val started = runCatching { activeGatt.readCharacteristic(next) }.getOrDefault(false)
        if (!started) {
            isReading = false
            drainReadQueue(activeGatt)
        }
    }

    private fun handleCharacteristicRead(
        characteristic: BluetoothGattCharacteristic,
        value: ByteArray,
        status: Int
    ) {
        val uuid = characteristic.uuid.toString().lowercase()
        isReading = false

        if (status == BluetoothGatt.GATT_SUCCESS) {
            val readable = if (uuid == KnownGattUuids.CHAR_BATTERY_LEVEL && value.isNotEmpty()) {
                "${value[0].toInt() and 0xFF}%"
            } else {
                val ascii = value.toString(Charsets.UTF_8).trim { it <= ' ' || it == '\u0000' }
                if (ascii.isNotBlank() && ascii.all { it.code in 32..126 }) ascii
                else value.joinToString(" ") { "%02X".format(it) }
            }

            log("Read ${KnownGattUuids.characteristicLabel(uuid)} = $readable")

            _session.update { state ->
                val info = when (uuid) {
                    KnownGattUuids.CHAR_MANUFACTURER -> state.deviceInfo.copy(manufacturer = readable)
                    KnownGattUuids.CHAR_MODEL -> state.deviceInfo.copy(modelNumber = readable)
                    KnownGattUuids.CHAR_SERIAL -> state.deviceInfo.copy(serialNumber = readable)
                    KnownGattUuids.CHAR_HARDWARE_REV -> state.deviceInfo.copy(hardwareRevision = readable)
                    KnownGattUuids.CHAR_FIRMWARE_REV -> state.deviceInfo.copy(firmwareRevision = readable)
                    KnownGattUuids.CHAR_SOFTWARE_REV -> state.deviceInfo.copy(softwareRevision = readable)
                    KnownGattUuids.CHAR_BATTERY_LEVEL -> state.deviceInfo.copy(
                        batteryLevelPercent = value.firstOrNull()?.let { it.toInt() and 0xFF }
                    )
                    else -> state.deviceInfo
                }
                val updatedServices = state.services.map { svc ->
                    svc.copy(
                        characteristics = svc.characteristics.map { ch ->
                            if (ch.uuid.equals(uuid, ignoreCase = true)) ch.copy(lastReadValue = readable)
                            else ch
                        }
                    )
                }
                state.copy(deviceInfo = info, services = updatedServices)
            }
        } else {
            log("Read failed for ${KnownGattUuids.characteristicLabel(uuid)} (status $status).")
        }

        gatt?.let { drainReadQueue(it) }
    }

    @SuppressLint("MissingPermission")
    private fun closeInternal() {
        runCatching { gatt?.close() }
        gatt = null
        readQueue.clear()
        isReading = false
    }

    private fun decodeProperties(props: Int): List<String> = buildList {
        if (props and BluetoothGattCharacteristic.PROPERTY_READ != 0) add("READ")
        if (props and BluetoothGattCharacteristic.PROPERTY_WRITE != 0) add("WRITE")
        if (props and BluetoothGattCharacteristic.PROPERTY_WRITE_NO_RESPONSE != 0) add("WRITE_NO_RESP")
        if (props and BluetoothGattCharacteristic.PROPERTY_NOTIFY != 0) add("NOTIFY")
        if (props and BluetoothGattCharacteristic.PROPERTY_INDICATE != 0) add("INDICATE")
    }

    private fun log(message: String) {
        _session.update { state ->
            state.copy(diagnosticLog = (state.diagnosticLog + "[${now()}] $message").takeLast(60))
        }
    }

    private fun now(): String = timeFmt.format(Date())
}
