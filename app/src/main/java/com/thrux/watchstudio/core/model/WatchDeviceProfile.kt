package com.thrux.watchstudio.core.model

import kotlinx.serialization.Serializable

/**
 * Multi-device profile abstraction so future smartwatches can be added without refactoring.
 */
@Serializable
data class WatchDeviceProfile(
    val id: String,
    val displayName: String,
    val manufacturer: String,
    val companionApp: String,
    val expectedBtNameHints: List<String>,
    val widthPx: Int,
    val heightPx: Int,
    val isCircular: Boolean,
    val bluetoothVersion: String,
    val directWatchFaceTransferSupported: Boolean,
    val notes: String
)

object SupportedWatchProfiles {
    val GOBOULT_THRUX = WatchDeviceProfile(
        id = "goboult_thrux",
        displayName = "GOBOULT Thrux",
        manufacturer = "GoBoult (Boult)",
        companionApp = "GOBOULT Fit",
        expectedBtNameHints = listOf("GOBOULT Watch RP", "Smartwatch RP", "Thrux", "Boult", "GOBOULT"),
        widthPx = 360,
        heightPx = 360,
        isCircular = true,
        bluetoothVersion = "Bluetooth 5.2 (Dual-mode: BLE + Calling)",
        directWatchFaceTransferSupported = true,
        notes = "Verified via live HCI capture on MOYOUNG-V2 / firmware JLQFNGCCGNSSOAR1.1 (MOY-BT02-2.0.0). " +
            "Supports direct BLE wallpaper push over 0xFEEA (0xFEE2 command / 0xFEE3 notify / 0xFEE5 bulk data, " +
            "360×360 + 200×200 Big-Endian RGB565)."
    )

    val all: List<WatchDeviceProfile> = listOf(GOBOULT_THRUX)
}
