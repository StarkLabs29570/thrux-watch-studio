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
        expectedBtNameHints = listOf("Smartwatch RP", "Thrux", "Boult", "GOBOULT"),
        widthPx = 360,
        heightPx = 360,
        isCircular = true,
        bluetoothVersion = "Bluetooth 5.2 (Dual-mode: BLE + Calling)",
        directWatchFaceTransferSupported = false,
        notes = "Official customisation path uses GOBOULT Fit gallery photo import (JPEG/PNG). " +
            "No public third-party watch-face API or binary (.bin) SDK is documented."
    )

    val all: List<WatchDeviceProfile> = listOf(GOBOULT_THRUX)
}
