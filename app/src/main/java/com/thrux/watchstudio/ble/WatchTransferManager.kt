package com.thrux.watchstudio.ble

import com.thrux.watchstudio.core.model.SupportedWatchProfiles
import com.thrux.watchstudio.core.model.WatchDeviceProfile
import com.thrux.watchstudio.core.model.WatchFaceDesign

sealed class TransferValidationResult {
    data object Ready : TransferValidationResult()
    data class Blocked(val reason: String, val recommendedAction: String) : TransferValidationResult()
}

/**
 * Validates watch-face compatibility before any transfer attempt.
 * Direct BLE push to GOBOULT Thrux is explicitly blocked until an official/documented
 * protocol exists — never sends blind or undocumented packets to watch flash memory.
 */
object WatchTransferManager {

    fun validate(
        design: WatchFaceDesign,
        bleState: BleSessionState,
        profile: WatchDeviceProfile = SupportedWatchProfiles.GOBOULT_THRUX
    ): TransferValidationResult {
        if (design.widthPx != profile.widthPx || design.heightPx != profile.heightPx) {
            return TransferValidationResult.Blocked(
                reason = "Resolution mismatch: design is ${design.widthPx}×${design.heightPx}, " +
                    "${profile.displayName} requires ${profile.widthPx}×${profile.heightPx}.",
                recommendedAction = "Resize design canvas to ${profile.widthPx}×${profile.heightPx}."
            )
        }

        if (!profile.directWatchFaceTransferSupported) {
            return TransferValidationResult.Blocked(
                reason = "${profile.displayName} uses a closed proprietary BLE watch-face protocol " +
                    "via ${profile.companionApp}. No public developer API or documented .bin SDK is available.",
                recommendedAction = "Export as 360×360 PNG/JPEG Wallpaper and import it via " +
                    "${profile.companionApp} → Dial Library → Custom / DIY Watch Face."
            )
        }

        if (bleState.connectionState != BleConnectionState.CONNECTED) {
            return TransferValidationResult.Blocked(
                reason = "No compatible watch is currently connected over BLE.",
                recommendedAction = "Open Device Manager, scan, and connect your watch first."
            )
        }

        return TransferValidationResult.Ready
    }
}
