package com.thrux.watchstudio

import com.thrux.watchstudio.ble.BleConnectionState
import com.thrux.watchstudio.ble.BleSessionState
import com.thrux.watchstudio.ble.MoYoungWallpaperTransfer
import com.thrux.watchstudio.ble.TransferValidationResult
import com.thrux.watchstudio.ble.WatchTransferManager
import com.thrux.watchstudio.core.model.SupportedWatchProfiles
import com.thrux.watchstudio.core.model.WatchFaceDesign
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WatchTransferManagerTest {

    @Test
    fun readyWhenConnectedForVerifiedGoboultThrux() {
        val design = WatchFaceDesign(name = "Test", widthPx = 360, heightPx = 360)
        val bleState = BleSessionState(connectionState = BleConnectionState.CONNECTED)
        val result = WatchTransferManager.validate(design, bleState, SupportedWatchProfiles.GOBOULT_THRUX)
        assertTrue(result is TransferValidationResult.Ready)
    }

    @Test
    fun blocksWhenDisconnected() {
        val design = WatchFaceDesign(name = "Test", widthPx = 360, heightPx = 360)
        val bleState = BleSessionState(connectionState = BleConnectionState.DISCONNECTED)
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

    @Test
    fun encodesExactMoYoungStartCommandFromCapturedLog() {
        assertEquals(339_200, MoYoungWallpaperTransfer.TOTAL_BYTES)
        val expected = byteArrayOf(
            0xFE.toByte(), 0xEA.toByte(), 0x20, 0x09, 0x6E,
            0x00, 0x05, 0x2D, 0x00
        )
        assertArrayEquals(expected, MoYoungWallpaperTransfer.buildStartCommand(MoYoungWallpaperTransfer.TOTAL_BYTES))
    }
}
