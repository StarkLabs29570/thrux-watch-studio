package com.thrux.watchstudio.ble

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import java.nio.ByteBuffer
import java.nio.ByteOrder

sealed class DirectTransferProgress {
    data object Idle : DirectTransferProgress()
    data class Preparing(val message: String) : DirectTransferProgress()
    data class Transferring(val percent: Int, val chunk: Int, val totalChunks: Int) : DirectTransferProgress()
    data class Success(val message: String) : DirectTransferProgress()
    data class Failed(val error: String) : DirectTransferProgress()
}

/**
 * Verified MoYoung V2 (0xFEEA) direct wallpaper transfer protocol captured from
 * a real GOBOULT Watch RP (MOYOUNG-V2, firmware JLQFNGCCGNSSOAR1.1, MOY-BT02-2.0.0).
 *
 * Payload format (339,200 bytes = 0x00052D00):
 *  - 360x360 circular-masked RGB565 Big-Endian (259,200 bytes)
 *  - 200x200 circular-masked RGB565 Big-Endian thumbnail (80,000 bytes)
 *
 * Handshake:
 *  1. Negotiate MTU 247 (244-byte ATT payload) & enable NOTIFY on 0xFEE3.
 *  2. Write START to 0xFEE2: FE EA 20 09 6E 00 05 2D 00
 *  3. Wait for ACK on 0xFEE3: FE EA 20 07 6E 00 00
 *  4. Stream 8,192-byte chunks to 0xFEE5 (split into MTU-sized WRITE_NO_RESP packets),
 *     waiting for FE EA 20 07 6E xx xx ACK after each chunk.
 *  5. Wait for completion NTF on 0xFEE3: FE EA 20 09 6E FF FF ...
 *  6. Write FINISH to 0xFEE2: FE EA 20 09 6E 00 00 00 00
 */
object MoYoungWallpaperTransfer {

    const val MAIN_SIZE = 360
    const val THUMB_SIZE = 200
    const val CHUNK_SIZE = 8192
    const val TOTAL_BYTES = (MAIN_SIZE * MAIN_SIZE * 2) + (THUMB_SIZE * THUMB_SIZE * 2) // 339,200

    private const val ACK_TIMEOUT_MS = 10_000L

    /**
     * Builds the exact 339,200-byte payload (360x360 BE RGB565 + 200x200 BE RGB565),
     * circularly masked to pure black (0x0000) outside the dial circle.
     */
    fun encodePayload(source360: Bitmap): ByteArray {
        val mainCircular = createCircularBitmap(source360, MAIN_SIZE)
        val thumbCircular = createCircularBitmap(source360, THUMB_SIZE)

        val out = ByteArray(TOTAL_BYTES)
        var offset = writeRgb565Be(mainCircular, out, 0)
        offset = writeRgb565Be(thumbCircular, out, offset)

        mainCircular.recycle()
        thumbCircular.recycle()
        return out
    }

    suspend fun pushWallpaper(
        gattClient: BleGattClient,
        source360: Bitmap,
        onProgress: (DirectTransferProgress) -> Unit
    ) {
        try {
            if (gattClient.session.value.connectionState != BleConnectionState.CONNECTED) {
                onProgress(DirectTransferProgress.Failed("Watch is not connected over BLE. Open Device Manager and connect first."))
                return
            }

            if (!gattClient.hasMoYoungTransferCharacteristics()) {
                onProgress(
                    DirectTransferProgress.Failed(
                        "Connected device does not expose MoYoung V2 transfer characteristics (0xFEE2 / 0xFEE3 / 0xFEE5)."
                    )
                )
                return
            }

            onProgress(DirectTransferProgress.Preparing("Encoding 360×360 + 200×200 RGB565…"))
            val payload = encodePayload(source360)

            onProgress(DirectTransferProgress.Preparing("Negotiating BLE MTU & notifications…"))
            val packetSize = gattClient.prepareMoYoungTransferChannel()

            onProgress(DirectTransferProgress.Preparing("Sending watch-face config & START…"))
            gattClient.drainFee3Queue()

            // Match captured GOBOULT Fit sequence: send 0x38 config frame ~220ms before START (0x6E)
            val configCmd = byteArrayOf(
                0xFE.toByte(), 0xEA.toByte(), 0x20, 0x2A, 0x38,
                0x00, 0x01, 0x04, 0xFF.toByte(), 0xFF.toByte(),
                0x05, 0x07, 0x0C, 0x08, 0x0F, 0x0F, 0x07, 0x0D,
                0x06, 0x02, 0x08, 0x0D, 0x0C, 0x03, 0x0D, 0x0C,
                0x08, 0x0B, 0x0C, 0x03, 0x05, 0x02, 0x07, 0x00,
                0x06, 0x0A, 0x01, 0x07, 0x07, 0x0F, 0x06, 0x04
            )
            gattClient.writeCommandNoResp(KnownGattUuids.CHAR_MOYOUNG_FEE2, configCmd)
            delay(230L)

            val startCmd = buildStartCommand(payload.size)
            val startSent = gattClient.writeCommandNoResp(KnownGattUuids.CHAR_MOYOUNG_FEE2, startCmd)
            if (!startSent) {
                onProgress(DirectTransferProgress.Failed("Failed to write START command to 0xFEE2."))
                return
            }

            // Wait for initial ACK (FE EA 20 07 6E 00 00) from FIFO channel — cannot be missed!
            onProgress(DirectTransferProgress.Preparing("Waiting for watch ready ACK (0xFEE3)…"))
            val startAck = waitForAck(gattClient, stage = "START ACK (chunk 0)") { pkt -> isWallpaperOpcode(pkt) }
            if (isCompleteAck(startAck)) {
                val hex = startAck.joinToString("") { "%02x".format(it) }
                gattClient.logTransfer("Watch aborted on START: $hex (pktSize=${packetSize}B)")
                onProgress(
                    DirectTransferProgress.Failed(
                        "Watch aborted on START ($hex, pkt=${packetSize}B). Try pushing once more."
                    )
                )
                return
            }
            delay(35L) // Match captured delay between ACK and first 0xFEE5 packet

            val totalChunks = (payload.size + CHUNK_SIZE - 1) / CHUNK_SIZE
            var loggedFirstDataPkt = false
            for (chunkIdx in 0 until totalChunks) {
                val start = chunkIdx * CHUNK_SIZE
                val end = minOf(start + CHUNK_SIZE, payload.size)

                var pos = start
                while (pos < end) {
                    val pktEnd = minOf(pos + packetSize, end)
                    val slice = payload.copyOfRange(pos, pktEnd)
                    val ok = gattClient.writeDataPacketNoResp(KnownGattUuids.CHAR_MOYOUNG_FEE5, slice)
                    if (!loggedFirstDataPkt) {
                        loggedFirstDataPkt = true
                        gattClient.logTransfer("TX 0xFEE5 pkt#0 len=${slice.size}B ok=$ok")
                    }
                    if (!ok) {
                        onProgress(DirectTransferProgress.Failed("BLE write failed at chunk ${chunkIdx + 1}/$totalChunks."))
                        return
                    }
                    pos = pktEnd
                }

                val pct = (((chunkIdx + 1).toFloat() / totalChunks) * 100f).toInt().coerceIn(0, 100)
                onProgress(DirectTransferProgress.Transferring(pct, chunkIdx + 1, totalChunks))

                // After each chunk, wait for watch ACK (0x00xx or 0xFFFF on completion/abort)
                val ack = waitForAck(gattClient, stage = "chunk ${chunkIdx + 1}/$totalChunks ACK") { pkt ->
                    isWallpaperOpcode(pkt)
                }
                if (isCompleteAck(ack)) {
                    if (chunkIdx < totalChunks - 1) {
                        val hex = ack.joinToString("") { "%02x".format(it) }
                        gattClient.logTransfer("ABORTED by watch at chunk ${chunkIdx + 1}/$totalChunks: $hex (pktSize=${packetSize}B)")
                        onProgress(
                            DirectTransferProgress.Failed(
                                "Watch aborted at chunk ${chunkIdx + 1}/$totalChunks ($hex, pkt=${packetSize}B). Check BLE Log."
                            )
                        )
                        return
                    }
                    break
                }
                if (chunkIdx == totalChunks - 1) {
                    runCatching {
                        waitForAck(gattClient, stage = "final completion ACK") { pkt -> isCompleteAck(pkt) }
                    }
                } else {
                    delay(30L)
                }
            }

            // Send FINISH/COMMIT command: FE EA 20 09 6E 00 00 00 00
            onProgress(DirectTransferProgress.Preparing("Applying wallpaper on watch…"))
            val finishCmd = byteArrayOf(
                0xFE.toByte(), 0xEA.toByte(), 0x20, 0x09, 0x6E,
                0x00, 0x00, 0x00, 0x00
            )
            gattClient.writeCommandNoResp(KnownGattUuids.CHAR_MOYOUNG_FEE2, finishCmd)

            onProgress(DirectTransferProgress.Success("Wallpaper sent & applied directly to GOBOULT Watch RP!"))
        } catch (err: Exception) {
            onProgress(
                DirectTransferProgress.Failed(
                    "Direct transfer error: ${err.message ?: "Timed out waiting for watch ACK."}"
                )
            )
        }
    }

    fun buildStartCommand(totalBytes: Int, opcode: Int = 0x6E): ByteArray {
        val lenBytes = ByteBuffer.allocate(4).order(ByteOrder.BIG_ENDIAN).putInt(totalBytes).array()
        return byteArrayOf(
            0xFE.toByte(), 0xEA.toByte(), 0x20, 0x09, opcode.toByte(),
            lenBytes[0], lenBytes[1], lenBytes[2], lenBytes[3]
        )
    }

    /**
     * Pushes a compiled custom watch-face .bin (custom font, exact X/Y clock position,
     * optional day/date, and background) via the verified MOYOUNG-V2 0x74 protocol.
     */
    suspend fun pushCustomDialBin(
        gattClient: BleGattClient,
        binPayload: ByteArray,
        onProgress: (DirectTransferProgress) -> Unit
    ) {
        try {
            if (gattClient.session.value.connectionState != BleConnectionState.CONNECTED) {
                onProgress(DirectTransferProgress.Failed("Watch is not connected over BLE. Open Device Manager and connect first."))
                return
            }
            if (!gattClient.hasMoYoungTransferCharacteristics()) {
                onProgress(DirectTransferProgress.Failed("Watch missing 0xFEE2 / 0xFEE3 / 0xFEE5 characteristics."))
                return
            }

            onProgress(DirectTransferProgress.Preparing("Preparing custom dial channel (${binPayload.size / 1024} KB)…"))
            val packetSize = gattClient.prepareMoYoungTransferChannel()
            gattClient.drainFee3Queue()

            // Verified 0x74 preamble from bt_hci_20261228_192843_d.cfa
            val prepCmd = byteArrayOf(0xFE.toByte(), 0xEA.toByte(), 0x20, 0x06, 0xBA.toByte(), 0x01)
            gattClient.writeCommandNoResp(KnownGattUuids.CHAR_MOYOUNG_FEE2, prepCmd)
            delay(180L)

            val startCmd = buildStartCommand(binPayload.size, opcode = 0x74)
            val startSent = gattClient.writeCommandNoResp(KnownGattUuids.CHAR_MOYOUNG_FEE2, startCmd)
            if (!startSent) {
                onProgress(DirectTransferProgress.Failed("Failed to send 0x74 START command."))
                return
            }

            onProgress(DirectTransferProgress.Preparing("Waiting for watch ready ACK (0x74)…"))
            val startAck = waitForAck(gattClient, stage = "0x74 START ACK") { pkt ->
                isOpcode(pkt, 0x74)
            }
            if (isCompleteOpcodeAck(startAck, 0x74)) {
                val hex = startAck.joinToString("") { "%02x".format(it) }
                onProgress(DirectTransferProgress.Failed("Watch rejected 0x74 START ($hex)."))
                return
            }
            delay(35L)

            val totalChunks = (binPayload.size + CHUNK_SIZE - 1) / CHUNK_SIZE
            for (chunkIdx in 0 until totalChunks) {
                val start = chunkIdx * CHUNK_SIZE
                val end = minOf(start + CHUNK_SIZE, binPayload.size)

                var pos = start
                while (pos < end) {
                    val pktEnd = minOf(pos + packetSize, end)
                    val slice = binPayload.copyOfRange(pos, pktEnd)
                    val ok = gattClient.writeDataPacketNoResp(KnownGattUuids.CHAR_MOYOUNG_FEE5, slice)
                    if (!ok) {
                        onProgress(DirectTransferProgress.Failed("BLE write failed at chunk ${chunkIdx + 1}/$totalChunks."))
                        return
                    }
                    pos = pktEnd
                }

                val pct = (((chunkIdx + 1).toFloat() / totalChunks) * 100f).toInt().coerceIn(0, 100)
                onProgress(DirectTransferProgress.Transferring(pct, chunkIdx + 1, totalChunks))

                val ack = waitForAck(gattClient, stage = "0x74 chunk ${chunkIdx + 1}/$totalChunks ACK") { pkt ->
                    isOpcode(pkt, 0x74)
                }
                if (isCompleteOpcodeAck(ack, 0x74)) {
                    if (chunkIdx < totalChunks - 1) {
                        val hex = ack.joinToString("") { "%02x".format(it) }
                        onProgress(DirectTransferProgress.Failed("Watch aborted custom dial at chunk ${chunkIdx + 1}/$totalChunks ($hex)."))
                        return
                    }
                    break
                }
                if (chunkIdx == totalChunks - 1) {
                    runCatching {
                        waitForAck(gattClient, stage = "0x74 completion ACK") { pkt -> isCompleteOpcodeAck(pkt, 0x74) }
                    }
                } else {
                    delay(30L)
                }
            }

            onProgress(DirectTransferProgress.Preparing("Activating custom watch face (slot 7)…"))
            val finishCmd = byteArrayOf(0xFE.toByte(), 0xEA.toByte(), 0x20, 0x09, 0x74, 0x00, 0x00, 0x00, 0x00)
            gattClient.writeCommandNoResp(KnownGattUuids.CHAR_MOYOUNG_FEE2, finishCmd)
            delay(200L)

            val switchSlotCmd = byteArrayOf(0xFE.toByte(), 0xEA.toByte(), 0x20, 0x06, 0x19, 0x07)
            gattClient.writeCommandNoResp(KnownGattUuids.CHAR_MOYOUNG_FEE2, switchSlotCmd)

            onProgress(DirectTransferProgress.Success("Custom watch face (.bin) installed & activated on GOBOULT Watch RP!"))
        } catch (err: Exception) {
            onProgress(DirectTransferProgress.Failed("Custom dial error: ${err.message}"))
        }
    }

    private fun isOpcode(pkt: ByteArray, opcode: Int): Boolean {
        return pkt.size >= 5 &&
            (pkt[0].toInt() and 0xFF) == 0xFE &&
            (pkt[1].toInt() and 0xFF) == 0xEA &&
            (pkt[4].toInt() and 0xFF) == (opcode and 0xFF)
    }

    private fun isCompleteOpcodeAck(pkt: ByteArray, opcode: Int): Boolean {
        return isOpcode(pkt, opcode) &&
            pkt.size >= 7 &&
            (pkt[5].toInt() and 0xFF) == 0xFF &&
            (pkt[6].toInt() and 0xFF) == 0xFF
    }

    private fun isWallpaperOpcode(pkt: ByteArray): Boolean {
        return pkt.size >= 5 &&
            (pkt[0].toInt() and 0xFF) == 0xFE &&
            (pkt[1].toInt() and 0xFF) == 0xEA &&
            (pkt[4].toInt() and 0xFF) == 0x6E
    }

    private fun isCompleteAck(pkt: ByteArray): Boolean {
        return isWallpaperOpcode(pkt) &&
            pkt.size >= 7 &&
            (pkt[5].toInt() and 0xFF) == 0xFF &&
            (pkt[6].toInt() and 0xFF) == 0xFF
    }

    private suspend fun waitForAck(
        gattClient: BleGattClient,
        stage: String,
        predicate: (ByteArray) -> Boolean
    ): ByteArray {
        return try {
            withTimeout(ACK_TIMEOUT_MS) {
                while (true) {
                    val pkt = gattClient.fee3Channel.receive()
                    if (predicate(pkt)) return@withTimeout pkt
                }
                @Suppress("UNREACHABLE_CODE")
                ByteArray(0)
            }
        } catch (err: Exception) {
            gattClient.logTransfer("TIMEOUT waiting for $stage")
            throw IllegalStateException("Timed out waiting for watch $stage (check BLE Diagnostic Log).")
        }
    }

    private fun createCircularBitmap(src: Bitmap, targetSize: Int): Bitmap {
        val out = Bitmap.createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawColor(Color.BLACK)
        val clip = Path().apply {
            addCircle(targetSize / 2f, targetSize / 2f, targetSize / 2f, Path.Direction.CW)
        }
        canvas.clipPath(clip)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        canvas.drawBitmap(
            src,
            Rect(0, 0, src.width, src.height),
            Rect(0, 0, targetSize, targetSize),
            paint
        )
        return out
    }

    private fun writeRgb565Be(bmp: Bitmap, dest: ByteArray, startOffset: Int): Int {
        val w = bmp.width
        val h = bmp.height
        val pixels = IntArray(w * h)
        bmp.getPixels(pixels, 0, w, 0, 0, w, h)
        var off = startOffset
        for (px in pixels) {
            val r = (px shr 16) and 0xFF
            val g = (px shr 8) and 0xFF
            val b = px and 0xFF
            val rgb565 = ((r and 0xF8) shl 8) or ((g and 0xFC) shl 3) or (b ushr 3)
            dest[off++] = ((rgb565 ushr 8) and 0xFF).toByte() // Big-Endian high byte
            dest[off++] = (rgb565 and 0xFF).toByte()          // Big-Endian low byte
        }
        return off
    }
}
