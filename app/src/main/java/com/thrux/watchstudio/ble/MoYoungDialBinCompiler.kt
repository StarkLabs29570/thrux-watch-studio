package com.thrux.watchstudio.ble

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.Typeface
import com.thrux.watchstudio.core.model.FontChoice
import com.thrux.watchstudio.core.model.LayerType
import com.thrux.watchstudio.core.model.WatchFaceDesign
import com.thrux.watchstudio.core.model.WatchFaceLayer
import java.io.ByteArrayOutputStream
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.roundToInt

/**
 * Compiles a WatchFaceDesign into a real, unencrypted MOYOUNG-V2 / JieLi (JLQFNGCCGNSSOAR1.1)
 * custom watch-face .bin package — verified byte-for-byte against a live 0x74 HCI capture.
 *
 * Binary layout (header = 312 bytes = 0x0138):
 *  - 0x0000 (16 B): Global header (count=18, 0xFFFF, previewOffset, 200, 200, 16, 0x0065)
 *  - 0x0010 (83 B): 01 01 00 + 10x (offset u32LE, w u16LE, h u16LE) — digit glyphs '0'..'9'
 *  - 0x0063 (16 B): 00 00 01 00 00 00 00 00 + (bgOffset u32LE, 360, 360)
 *  - 0x0073 (63 B): 01 04 01 + (x, y) + 7x (offset u32LE, w, h) — weekday/status strip (or blank)
 *  - 0x00B2 (34 B): 01 02 00 00 00 00 + 4x (x, y) for H1, H2, M1, M2 + 12 zero bytes
 *  - 0x00D4 (100 B): 01 12 06 0B + (x, y) + 11x (offset u32LE, w, h) + 4 zero bytes
 *
 * Image encoding (all sprites, background, and 200x200 preview):
 *  - Row offset table: h * 4 bytes -> (u16_le rowOffset, u16_le (rowByteLen << 5))
 *  - PackBits RLE of 3-byte pixels: [Alpha, RGB565_HI, RGB565_LO]
 *      run (1..127):     (0x80 | count), alpha, hi, lo
 *      literal (1..127): count, (alpha, hi, lo) * count
 */
object MoYoungDialBinCompiler {

    const val HEADER_SIZE = 0x0138 // 312 bytes
    const val CANVAS_SIZE = 360
    const val PREVIEW_SIZE = 200

    fun compile(design: WatchFaceDesign, backgroundNoClock360: Bitmap, fullPreview360: Bitmap): ByteArray {
        val clockLayer = design.layers.lastOrNull { it.type == LayerType.DIGITAL_CLOCK && it.visible }
        val dayLayer = design.layers.lastOrNull { it.type == LayerType.DAY_TEXT && it.visible }

        // Digit sprite sizing based on user's chosen font size (clamped for safe flash & dial bounds)
        val rawFontSize = clockLayer?.fontSize ?: 58f
        val digitW = (rawFontSize * 0.62f).roundToInt().coerceIn(20, 64)
        val digitH = (rawFontSize * 1.05f).roundToInt().coerceIn(32, 96)
        val digitGap = (digitW * 0.14f).roundToInt().coerceAtLeast(3)
        val colonGap = (digitW * 0.42f).roundToInt().coerceAtLeast(10)

        val totalClockW = digitW * 4 + digitGap * 2 + colonGap
        val centerX = (clockLayer?.x ?: 180f).roundToInt()
        val centerY = (clockLayer?.y ?: 172f).roundToInt()

        val startX = (centerX - totalClockW / 2).coerceIn(4, (CANVAS_SIZE - totalClockW - 4).coerceAtLeast(4))
        val startY = (centerY - digitH / 2).coerceIn(4, (CANVAS_SIZE - digitH - 4).coerceAtLeast(4))

        val digitCoords = arrayOf(
            startX to startY,
            (startX + digitW + digitGap) to startY,
            (startX + digitW * 2 + digitGap + colonGap) to startY,
            (startX + digitW * 3 + digitGap * 2 + colonGap) to startY
        )

        val clockColor = clockLayer?.colorHex?.toInt() ?: Color.WHITE
        val clockFont = clockLayer?.fontChoice ?: FontChoice.SANS

        // 1. Render & encode 360x360 circular background (with subtle colon drawn at the exact clock position!)
        val bgCircular = createCircularBitmap(backgroundNoClock360, CANVAS_SIZE)
        if (clockLayer != null) {
            val colonCanvas = Canvas(bgCircular)
            val colonPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = clockColor
                alpha = ((clockLayer.opacity.coerceIn(0f, 1f)) * 255).toInt()
            }
            val colonX = (startX + digitW * 2 + digitGap + colonGap / 2f)
            val dotR = (digitW * 0.11f).coerceAtLeast(2.5f)
            colonCanvas.drawCircle(colonX, startY + digitH * 0.34f, dotR, colonPaint)
            colonCanvas.drawCircle(colonX, startY + digitH * 0.66f, dotR, colonPaint)
        }
        val bgEncoded = encodeRleImage(bgCircular)
        bgCircular.recycle()

        // 2. Render & encode 7 weekday frames (or tiny transparent 1x1 frames if user hid Day!)
        val dayNames = listOf("SUN", "MON", "TUE", "WED", "THU", "FRI", "SAT")
        val dayW: Int
        val dayH: Int
        val dayX: Int
        val dayY: Int
        val dayFrames: List<ByteArray>
        if (dayLayer != null) {
            dayW = 92
            dayH = 24
            dayX = (dayLayer.x - dayW / 2f).roundToInt().coerceIn(0, CANVAS_SIZE - dayW)
            dayY = (dayLayer.y - dayH / 2f).roundToInt().coerceIn(0, CANVAS_SIZE - dayH)
            dayFrames = dayNames.map { label ->
                val bmp = renderTextSprite(
                    text = label,
                    w = dayW,
                    h = dayH,
                    color = dayLayer.colorHex.toInt(),
                    textSize = dayLayer.fontSize.coerceIn(12f, 20f),
                    fontChoice = dayLayer.fontChoice
                )
                val enc = encodeRleImage(bmp)
                bmp.recycle()
                enc
            }
        } else {
            val blank = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
            val blankEnc = encodeRleImage(blank)
            blank.recycle()
            dayW = 1; dayH = 1; dayX = 0; dayY = 0
            dayFrames = List(7) { blankEnc }
        }

        // 3. Render & encode 10 custom-font digit sprites '0'..'9'
        val digitEncoded = (0..9).map { d ->
            val bmp = renderDigitSprite(
                digit = d.toString(),
                w = digitW,
                h = digitH,
                color = clockColor,
                fontChoice = clockFont
            )
            val enc = encodeRleImage(bmp)
            bmp.recycle()
            enc
        }

        // 4. 11 minimal transparent frames for bottom decorative bar slot (keeps exact header layout)
        val tinyBmp = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888)
        val tinyEnc = encodeRleImage(tinyBmp)
        tinyBmp.recycle()

        // 5. Render & encode 200x200 circular preview thumbnail
        val prevCircular = createCircularBitmap(fullPreview360, PREVIEW_SIZE)
        val previewEncoded = encodeRleImage(prevCircular)
        prevCircular.recycle()

        // 6. Compute exact sequential offsets matching captured_dial.bin order:
        //    bg -> day[0..6] -> digits[0..9] -> bar[0..10] -> preview
        var cursor = HEADER_SIZE
        val bgOffset = cursor
        cursor += bgEncoded.size

        val dayOffsets = IntArray(7)
        for (i in 0 until 7) {
            dayOffsets[i] = cursor
            cursor += dayFrames[i].size
        }

        val digitOffsets = IntArray(10)
        for (d in 0..9) {
            digitOffsets[d] = cursor
            cursor += digitEncoded[d].size
        }

        val barOffsets = IntArray(11)
        for (i in 0 until 11) {
            barOffsets[i] = cursor
            cursor += tinyEnc.size
        }

        val previewOffset = cursor
        val totalSize = cursor + previewEncoded.size

        // 7. Write exact 312-byte header (Little-Endian)
        val out = ByteBuffer.allocate(totalSize).order(ByteOrder.LITTLE_ENDIAN)

        // 0x0000: Global header (16 bytes)
        out.putShort(18.toShort())
        out.putShort(0xFFFF.toShort())
        out.putInt(previewOffset)
        out.putShort(PREVIEW_SIZE.toShort())
        out.putShort(PREVIEW_SIZE.toShort())
        out.putShort(16.toShort())
        out.putShort(0x0065.toShort())

        // 0x0010: Digit sprites header (3 + 10*8 = 83 bytes)
        out.put(0x01.toByte())
        out.put(0x01.toByte())
        out.put(0x00.toByte())
        for (d in 0..9) {
            out.putInt(digitOffsets[d])
            out.putShort(digitW.toShort())
            out.putShort(digitH.toShort())
        }

        // 0x0063: Background entry (16 bytes)
        out.put(0x00.toByte())
        out.put(0x00.toByte())
        out.put(0x01.toByte())
        out.put(0x00.toByte())
        out.putShort(0.toShort()) // x
        out.putShort(0.toShort()) // y
        out.putInt(bgOffset)
        out.putShort(CANVAS_SIZE.toShort())
        out.putShort(CANVAS_SIZE.toShort())

        // 0x0073: Day strip entry (7 + 7*8 = 63 bytes)
        out.put(0x01.toByte())
        out.put(0x04.toByte())
        out.put(0x01.toByte())
        out.putShort(dayX.toShort())
        out.putShort(dayY.toShort())
        for (i in 0 until 7) {
            out.putInt(dayOffsets[i])
            out.putShort(dayW.toShort())
            out.putShort(dayH.toShort())
        }

        // 0x00B2: Time digit X/Y coordinates (6 + 4*4 + 12 = 34 bytes)
        out.put(0x01.toByte())
        out.put(0x02.toByte())
        out.put(0x00.toByte())
        out.put(0x00.toByte())
        out.put(0x00.toByte())
        out.put(0x00.toByte())
        for ((tx, ty) in digitCoords) {
            out.putShort(tx.toShort())
            out.putShort(ty.toShort())
        }
        repeat(12) { out.put(0x00.toByte()) }

        // 0x00D4: Bottom bar slot (8 + 11*8 + 4 = 100 bytes) -> ends at 0x0138!
        out.put(0x01.toByte())
        out.put(0x12.toByte())
        out.put(0x06.toByte())
        out.put(0x0B.toByte())
        out.putShort(0.toShort())
        out.putShort(0.toShort())
        for (i in 0 until 11) {
            out.putInt(barOffsets[i])
            out.putShort(1.toShort())
            out.putShort(1.toShort())
        }
        repeat(4) { out.put(0x00.toByte()) }

        check(out.position() == HEADER_SIZE) {
            "Header mismatch: expected $HEADER_SIZE bytes, wrote ${out.position()}"
        }

        // 8. Append image payloads in exact offset order
        out.put(bgEncoded)
        dayFrames.forEach { out.put(it) }
        digitEncoded.forEach { out.put(it) }
        repeat(11) { out.put(tinyEnc) }
        out.put(previewEncoded)

        return out.array()
    }

    /**
     * Encodes an ARGB_8888 Bitmap into the verified MoYoung V2 PackBits RLE format:
     *  - Row table: h * 4 bytes -> (u16_le rowOffset, u16_le (rowByteLen << 5))
     *  - Pixel stream: 3-byte [Alpha, RGB565_HI, RGB565_LO]
     */
    fun encodeRleImage(bmp: Bitmap): ByteArray {
        val w = bmp.width
        val h = bmp.height
        val pixels = IntArray(w * h)
        bmp.getPixels(pixels, 0, w, 0, 0, w, h)
        return encodeRlePixels(pixels, w, h)
    }

    fun encodeRlePixels(argbPixels: IntArray, w: Int, h: Int): ByteArray {
        val rowDataStream = ByteArrayOutputStream()
        val rowOffsets = IntArray(h)
        val rowLengths = IntArray(h)
        val tableSize = h * 4

        val rowBytes = ByteArray(w * 3)
        for (y in 0 until h) {
            val base = y * w
            for (x in 0 until w) {
                val px = argbPixels[base + x]
                val a = (px ushr 24) and 0xFF
                val r = (px ushr 16) and 0xFF
                val g = (px ushr 8) and 0xFF
                val b = px and 0xFF
                val o = x * 3
                if (a == 0) {
                    rowBytes[o] = 0
                    rowBytes[o + 1] = 0
                    rowBytes[o + 2] = 0
                } else {
                    val rgb565 = ((r and 0xF8) shl 8) or ((g and 0xFC) shl 3) or (b ushr 3)
                    rowBytes[o] = a.toByte()
                    rowBytes[o + 1] = ((rgb565 ushr 8) and 0xFF).toByte()
                    rowBytes[o + 2] = (rgb565 and 0xFF).toByte()
                }
            }

            rowOffsets[y] = tableSize + rowDataStream.size()
            val encodedRow = packBits3(rowBytes, w)
            rowLengths[y] = encodedRow.size
            rowDataStream.write(encodedRow)
        }

        val dataBytes = rowDataStream.toByteArray()
        val result = ByteBuffer.allocate(tableSize + dataBytes.size).order(ByteOrder.LITTLE_ENDIAN)
        for (y in 0 until h) {
            result.putShort(rowOffsets[y].toShort())
            result.putShort(((rowLengths[y] shl 5) and 0xFFFF).toShort())
        }
        result.put(dataBytes)
        return result.array()
    }

    private fun packBits3(row: ByteArray, width: Int): ByteArray {
        val out = ByteArrayOutputStream()
        var i = 0
        while (i < width) {
            // Check for run of identical 3-byte pixels
            var run = 1
            while (i + run < width && run < 127 && samePixel3(row, i, i + run)) {
                run++
            }
            if (run >= 2) {
                out.write(0x80 or run)
                val o = i * 3
                out.write(row[o].toInt() and 0xFF)
                out.write(row[o + 1].toInt() and 0xFF)
                out.write(row[o + 2].toInt() and 0xFF)
                i += run
            } else {
                // Collect literal pixels until a run of >=2 starts or limit 127
                val litStart = i
                var lit = 0
                while (i < width && lit < 127) {
                    if (i + 1 < width && samePixel3(row, i, i + 1)) break
                    i++
                    lit++
                }
                if (lit == 0) {
                    lit = 1
                    i++
                }
                out.write(lit)
                out.write(row, litStart * 3, lit * 3)
            }
        }
        return out.toByteArray()
    }

    private fun samePixel3(row: ByteArray, a: Int, b: Int): Boolean {
        val oa = a * 3
        val ob = b * 3
        return row[oa] == row[ob] && row[oa + 1] == row[ob + 1] && row[oa + 2] == row[ob + 2]
    }

    private fun renderDigitSprite(
        digit: String,
        w: Int,
        h: Int,
        color: Int,
        fontChoice: FontChoice
    ): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            typeface = typefaceFor(fontChoice)
            textAlign = Paint.Align.CENTER
            textSize = h * 0.92f
        }
        val fm = paint.fontMetrics
        val baseline = h / 2f - (fm.ascent + fm.descent) / 2f
        canvas.drawText(digit, w / 2f, baseline, paint)
        return bmp
    }

    private fun renderTextSprite(
        text: String,
        w: Int,
        h: Int,
        color: Int,
        textSize: Float,
        fontChoice: FontChoice
    ): Bitmap {
        val bmp = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            typeface = typefaceFor(fontChoice)
            textAlign = Paint.Align.CENTER
            this.textSize = textSize
        }
        val fm = paint.fontMetrics
        val baseline = h / 2f - (fm.ascent + fm.descent) / 2f
        canvas.drawText(text, w / 2f, baseline, paint)
        return bmp
    }

    private fun typefaceFor(choice: FontChoice): Typeface = when (choice) {
        FontChoice.SANS -> Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        FontChoice.MONO -> Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        FontChoice.SERIF -> Typeface.create(Typeface.SERIF, Typeface.NORMAL)
        FontChoice.CONDENSED -> Typeface.create("sans-serif-condensed", Typeface.BOLD)
    }

    private fun createCircularBitmap(src: Bitmap, targetSize: Int): Bitmap {
        val out = Bitmap.createBitmap(targetSize, targetSize, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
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
}
