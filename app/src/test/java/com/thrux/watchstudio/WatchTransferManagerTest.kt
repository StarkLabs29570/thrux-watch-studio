package com.thrux.watchstudio

import com.thrux.watchstudio.ble.BleConnectionState
import com.thrux.watchstudio.ble.BleSessionState
import com.thrux.watchstudio.ble.TransferValidationResult
import com.thrux.watchstudio.ble.WatchTransferManager
import com.thrux.watchstudio.core.model.SupportedWatchProfiles
import com.thrux.watchstudio.core.model.WatchFaceDesign
import org.junit.Assert.assertTrue
import org.junit.Test

class WatchTransferManagerTest {

    @Test
    fun blocksDirectTransferForGoboultThrux() {
        val design = WatchFaceDesign(name = "Test", widthPx = 360, heightPx = 360)
        val bleState = BleSessionState(connectionState = BleConnectionState.CONNECTED)
        val result = WatchTransferManager.validate(design, bleState, SupportedWatchProfiles.GOBOULT_THRUX)
        assertTrue(result is TransferValidationResult.Blocked)
    }

    @Test
    fun blocksResolutionMismatch() {
        val design = WatchFaceDesign(name = "Wrong Size", widthPx = 240, heightPx = 240)
        val bleState = BleSessionState(connectionState = BleConnectionState.CONNECTED)
        val result = WatchTransferManager.validate(design, bleState, SupportedWatchProfiles.GOBOULT_THRUX)
        assertTrue(result is TransferValidationResult.Blocked)
    }
}
