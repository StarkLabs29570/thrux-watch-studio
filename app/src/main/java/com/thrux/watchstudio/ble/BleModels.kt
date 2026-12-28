package com.thrux.watchstudio.ble

data class ScannedBleDevice(
    val address: String,
    val name: String,
    val rssi: Int,
    val isLikelyThrux: Boolean
)

enum class BleConnectionState(val label: String) {
    DISCONNECTED("Disconnected"),
    CONNECTING("Connecting…"),
    DISCOVERING("Discovering GATT…"),
    CONNECTED("Connected"),
    ERROR("Connection Error")
}

data class DiscoveredCharacteristic(
    val uuid: String,
    val label: String,
    val properties: List<String>,
    val lastReadValue: String? = null
)

data class DiscoveredService(
    val uuid: String,
    val label: String,
    val characteristics: List<DiscoveredCharacteristic>
)

data class WatchDeviceInfo(
    val manufacturer: String? = null,
    val modelNumber: String? = null,
    val serialNumber: String? = null,
    val hardwareRevision: String? = null,
    val firmwareRevision: String? = null,
    val softwareRevision: String? = null,
    val batteryLevelPercent: Int? = null
)

data class BleSessionState(
    val connectionState: BleConnectionState = BleConnectionState.DISCONNECTED,
    val connectedAddress: String? = null,
    val connectedName: String? = null,
    val errorMessage: String? = null,
    val deviceInfo: WatchDeviceInfo = WatchDeviceInfo(),
    val services: List<DiscoveredService> = emptyList(),
    val diagnosticLog: List<String> = emptyList()
)

object KnownGattUuids {
    const val GENERIC_ACCESS = "00001800-0000-1000-8000-00805f9b34fb"
    const val GENERIC_ATTRIBUTE = "00001801-0000-1000-8000-00805f9b34fb"
    const val DEVICE_INFORMATION = "0000180a-0000-1000-8000-00805f9b34fb"
    const val BATTERY_SERVICE = "0000180f-0000-1000-8000-00805f9b34fb"
    const val HEART_RATE_SERVICE = "0000180d-0000-1000-8000-00805f9b34fb"

    const val CHAR_MANUFACTURER = "00002a29-0000-1000-8000-00805f9b34fb"
    const val CHAR_MODEL = "00002a24-0000-1000-8000-00805f9b34fb"
    const val CHAR_SERIAL = "00002a25-0000-1000-8000-00805f9b34fb"
    const val CHAR_HARDWARE_REV = "00002a27-0000-1000-8000-00805f9b34fb"
    const val CHAR_FIRMWARE_REV = "00002a26-0000-1000-8000-00805f9b34fb"
    const val CHAR_SOFTWARE_REV = "00002a28-0000-1000-8000-00805f9b34fb"
    const val CHAR_BATTERY_LEVEL = "00002a19-0000-1000-8000-00805f9b34fb"
    const val CHAR_DEVICE_NAME = "00002a00-0000-1000-8000-00805f9b34fb"

    fun serviceLabel(uuid: String): String = when (uuid.lowercase()) {
        GENERIC_ACCESS -> "Generic Access (0x1800)"
        GENERIC_ATTRIBUTE -> "Generic Attribute (0x1801)"
        DEVICE_INFORMATION -> "Device Information (0x180A)"
        BATTERY_SERVICE -> "Battery Service (0x180F)"
        HEART_RATE_SERVICE -> "Heart Rate (0x180D)"
        else -> "Vendor / Custom Service"
    }

    fun characteristicLabel(uuid: String): String = when (uuid.lowercase()) {
        CHAR_DEVICE_NAME -> "Device Name (0x2A00)"
        CHAR_MANUFACTURER -> "Manufacturer (0x2A29)"
        CHAR_MODEL -> "Model Number (0x2A24)"
        CHAR_SERIAL -> "Serial Number (0x2A25)"
        CHAR_HARDWARE_REV -> "Hardware Revision (0x2A27)"
        CHAR_FIRMWARE_REV -> "Firmware Revision (0x2A26)"
        CHAR_SOFTWARE_REV -> "Software Revision (0x2A28)"
        CHAR_BATTERY_LEVEL -> "Battery Level (0x2A19)"
        else -> "Custom Characteristic"
    }
}
