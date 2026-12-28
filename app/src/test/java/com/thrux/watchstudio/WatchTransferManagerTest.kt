package com.thrux.watchstudio

import com.thrux.watchstudio.ble.BleConnectionState
import com.thrux.watchstudio.ble.BleSessionState
import com.thrux.watchstudio.ble.MoYoungDialBinCompiler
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

    @Test
    fun encodesExactCustomDial0x74StartCommand() {
        val expected = byteArrayOf(
            0xFE.toByte(), 0xEA.toByte(), 0x20, 0x09, 0x74,
            0x00, 0x01, 0x9A.toByte(), 0x60
        )
        assertArrayEquals(expected, MoYoungWallpaperTransfer.buildStartCommand(105_056, opcode = 0x74))
    }

    @Test
    fun encodesRleRowTableAndMatchesCapturedPixelCount() {
        // 4x2 image: row0 = [transparent, transparent, white, white], row1 = [red, green, blue, white]
        val w = 4
        val h = 2
        val pixels = intArrayOf(
            0x00000000, 0x00000000, 0xFFFFFFFF.toInt(), 0xFFFFFFFF.toInt(),
            0xFFFF0000.toInt(), 0xFF00FF00.toInt(), 0xFF0000FF.toInt(), 0xFFFFFFFF.toInt()
        )
        val enc = MoYoungDialBinCompiler.encodeRlePixels(pixels, w, h)
        // Row table size = 2 * 4 = 8 bytes; row0 offset must be 8
        assertEquals(8, (enc[0].toInt() and 0xFF) or ((enc[1].toInt() and 0xFF) shl 8))
        val row0Meta = (enc[2].toInt() and 0xFF) or ((enc[3].toInt() and 0xFF) shl 8)
        val row0Len = row0Meta ushr 5
        // Verify row0 decodes to exactly 4 pixels
        var i = 8
        var decodedPx = 0
        while (i < 8 + row0Len) {
            val ctrl = enc[i++].toInt() and 0xFF
            if (ctrl and 0x80 != 0) {
                decodedPx += ctrl and 0x7F
                i += 3
            } else {
                decodedPx += ctrl
                i += ctrl * 3
            }
        }
        assertEquals(w, decodedPx)
        assertEquals(8 + row0Len, i)
    }
}
