package com.thrux.watchstudio.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.os.Build
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.withTimeoutOrNull
import java.text.SimpleDateFormat
import java.util.ArrayDeque
import java.util.Date
import java.util.Locale
import java.util.UUID

class BleGattClient(private val context: Context) {

    private val bluetoothManager =
        context.getSystemService(Context.BLUETOOTH_SERVICE) as? BluetoothManager

    private val _session = MutableStateFlow(BleSessionState())
    val session: StateFlow<BleSessionState> = _session.asStateFlow()

    // Unbounded FIFO channel prevents ever dropping fast 0xFEE3 ACKs between TX and receive
    val fee3Channel = Channel<ByteArray>(capacity = Channel.UNLIMITED)

    private var gatt: BluetoothGatt? = null
    private val readQueue = ArrayDeque<BluetoothGattCharacteristic>()
    private var isReading = false
    private var negotiatedMtu = 23
    private var mtuDeferred: CompletableDeferred<Int>? = null
    private var descriptorWriteDeferred: CompletableDeferred<Boolean>? = null
    private var charWriteDeferred: CompletableDeferred<Boolean>? = null

    private val cccdUuid: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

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

        @Deprecated("Deprecated in Java")
        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic
        ) {
            handleCharacteristicChanged(characteristic, characteristic.value ?: ByteArray(0))
        }

        override fun onCharacteristicChanged(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            value: ByteArray
        ) {
            handleCharacteristicChanged(characteristic, value)
        }

        override fun onMtuChanged(gatt: BluetoothGatt, mtu: Int, status: Int) {
            if (status == BluetoothGatt.GATT_SUCCESS) {
                negotiatedMtu = mtu
                log("Negotiated MTU=$mtu (status=OK, max payload=${(mtu - 3).coerceAtLeast(20)} B)")
            } else if (status == 14) {
                // Watch already negotiated MTU=517 on connect; Android returns status=14 on duplicate requestMtu()
                negotiatedMtu = 247
                log("MTU already set by watch (status=14); using 244 B payload packets")
            } else {
                log("MTU request failed (status=$status, keeping MTU=$negotiatedMtu)")
            }
            mtuDeferred?.complete(negotiatedMtu)
        }

        override fun onDescriptorWrite(
            gatt: BluetoothGatt,
            descriptor: BluetoothGattDescriptor,
            status: Int
        ) {
            descriptorWriteDeferred?.complete(status == BluetoothGatt.GATT_SUCCESS)
        }

        override fun onCharacteristicWrite(
            gatt: BluetoothGatt,
            characteristic: BluetoothGattCharacteristic,
            status: Int
        ) {
            charWriteDeferred?.complete(status == BluetoothGatt.GATT_SUCCESS)
        }
    }

    private fun handleCharacteristicChanged(
        characteristic: BluetoothGattCharacteristic,
        value: ByteArray
    ) {
        val uuid = characteristic.uuid.toString().lowercase()
        if (uuid == KnownGattUuids.CHAR_MOYOUNG_FEE3) {
            val copy = value.copyOf()
            val isNoisyKeepalive = copy.size == 7 &&
                (copy[4].toInt() and 0xFF) in listOf(0xF9, 0xFA)
            if (!isNoisyKeepalive) {
                log("RX 0xFEE3: ${copy.joinToString("") { "%02x".format(it) }}")
            }
            fee3Channel.trySend(copy)
        } else if (uuid == KnownGattUuids.CHAR_BATTERY_LEVEL && value.isNotEmpty()) {
            val pct = value[0].toInt() and 0xFF
            _session.update { it.copy(deviceInfo = it.deviceInfo.copy(batteryLevelPercent = pct)) }
        }
    }

    fun drainFee3Queue() {
        while (fee3Channel.tryReceive().isSuccess) {
            // discard stale notifications before starting a new transfer
        }
    }

    fun logTransfer(message: String) {
        log(message)
    }

    fun hasMoYoungTransferCharacteristics(): Boolean {
        val activeGatt = gatt ?: return false
        val uuids = activeGatt.services
            .flatMap { it.characteristics }
            .map { it.uuid.toString().lowercase() }
            .toSet()
        return KnownGattUuids.CHAR_MOYOUNG_FEE2 in uuids &&
            KnownGattUuids.CHAR_MOYOUNG_FEE3 in uuids &&
            KnownGattUuids.CHAR_MOYOUNG_FEE5 in uuids
    }

    @SuppressLint("MissingPermission")
    suspend fun prepareMoYoungTransferChannel(): Int {
        val activeGatt = gatt ?: error("GATT not connected.")

        // 0. Drain any stale notifications & boost connection interval for bulk transfer
        drainFee3Queue()
        runCatching { activeGatt.requestConnectionPriority(BluetoothGatt.CONNECTION_PRIORITY_HIGH) }

        // 1. Request MTU 517 (matches Android 14+ & GOBOULT Fit HCI capture)
        mtuDeferred = CompletableDeferred()
        val mtuReqStarted = runCatching { activeGatt.requestMtu(517) }.getOrDefault(false)
        if (mtuReqStarted) {
            val result = withTimeoutOrNull(3000L) { mtuDeferred?.await() }
            if (result == null) {
                log("MTU request timed out (using MTU=$negotiatedMtu)")
            }
        } else {
            log("requestMtu(517) returned false (using MTU=$negotiatedMtu)")
        }

        // 2. Enable NOTIFY on 0xFEE3 (ACK channel) and wait for CCCD write confirmation
        val fee3 = findCharacteristic(KnownGattUuids.CHAR_MOYOUNG_FEE3)
            ?: error("0xFEE3 notification characteristic missing.")
        activeGatt.setCharacteristicNotification(fee3, true)
        val cccd = fee3.getDescriptor(cccdUuid)
        if (cccd != null) {
            descriptorWriteDeferred = CompletableDeferred()
            val ok = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                activeGatt.writeDescriptor(cccd, BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE) ==
                    android.bluetooth.BluetoothStatusCodes.SUCCESS
            } else {
                @Suppress("DEPRECATION")
                cccd.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                @Suppress("DEPRECATION")
                activeGatt.writeDescriptor(cccd)
            }
            if (ok) {
                withTimeoutOrNull(3000L) { descriptorWriteDeferred?.await() }
            }
        }
        delay(200L)
        val packetSize = (negotiatedMtu - 3).coerceIn(20, 244)
        log("Transfer channel ready: MTU=$negotiatedMtu, packetSize=$packetSize B")
        return packetSize
    }

    @SuppressLint("MissingPermission")
    fun writeCommandNoResp(uuid: String, data: ByteArray): Boolean {
        val activeGatt = gatt ?: return false
        val ch = findCharacteristic(uuid) ?: return false
        log("TX $uuid: ${data.joinToString("") { "%02x".format(it) }}")
        return writeBytesNoResp(activeGatt, ch, data)
    }

    @SuppressLint("MissingPermission")
    suspend fun writeDataPacketNoResp(uuid: String, data: ByteArray): Boolean {
        val activeGatt = gatt ?: return false
        val ch = findCharacteristic(uuid) ?: return false
        var attempt = 0
        while (attempt < 25) {
            charWriteDeferred = CompletableDeferred()
            if (writeBytesNoResp(activeGatt, ch, data)) {
                // Match captured GOBOULT Fit pacing (~28ms per 244B packet on JieLi BLE controller)
                withTimeoutOrNull(120L) { charWriteDeferred?.await() }
                delay(28L)
                return true
            }
            attempt++
            delay(20L)
        }
        return false
    }

    @SuppressLint("MissingPermission")
    private fun writeBytesNoResp(
        activeGatt: BluetoothGatt,
        ch: BluetoothGattCharacteristic,
        data: ByteArray
    ): Boolean {
        return runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val res = activeGatt.writeCharacteristic(
                    ch,
                    data,
                    BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
                )
                res == android.bluetooth.BluetoothStatusCodes.SUCCESS
            } else {
                @Suppress("DEPRECATION")
                ch.writeType = BluetoothGattCharacteristic.WRITE_TYPE_NO_RESPONSE
                @Suppress("DEPRECATION")
                ch.value = data
                @Suppress("DEPRECATION")
                activeGatt.writeCharacteristic(ch)
            }
        }.getOrDefault(false)
    }

    private fun findCharacteristic(uuid: String): BluetoothGattCharacteristic? {
        return gatt?.services
            ?.flatMap { it.characteristics }
            ?.firstOrNull { it.uuid.toString().equals(uuid, ignoreCase = true) }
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
