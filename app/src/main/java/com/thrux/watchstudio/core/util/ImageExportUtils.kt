package com.thrux.watchstudio.core.util

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import com.thrux.watchstudio.core.model.FontChoice
import com.thrux.watchstudio.core.model.LayerType
import com.thrux.watchstudio.core.model.WatchFaceDesign
import com.thrux.watchstudio.core.model.WatchFaceLayer
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

object ImageExportUtils {

    /**
     * Renders the watch face design onto an exact 360x360 Bitmap (or target profile dimensions).
     * When [includeTimeOverlays] is false, renders only background & decorative layers — useful
     * for importing into GOBOULT Fit's Custom Photo Watch Face where the watch overlays its own clock.
     */
    fun renderToBitmap(
        context: Context,
        design: WatchFaceDesign,
        includeTimeOverlays: Boolean = true,
        applyCircularMask: Boolean = false
    ): Bitmap {
        val width = design.widthPx
        val height = design.heightPx
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)

        if (applyCircularMask && design.isCircular) {
            val clipPath = Path().apply {
                addCircle(width / 2f, height / 2f, min(width, height) / 2f, Path.Direction.CW)
            }
            canvas.clipPath(clipPath)
        }

        // Background color
        canvas.drawColor(design.backgroundColorHex.toInt())

        val nowTime = LocalTime.now()
        val nowDate = LocalDate.now()

        for (layer in design.layers) {
            if (!layer.visible) continue
            if (!includeTimeOverlays && isTimeOrDynamicLayer(layer.type)) continue

            canvas.save()
            canvas.rotate(layer.rotation, layer.x, layer.y)

            val alpha = (layer.opacity.coerceIn(0f, 1f) * 255).toInt()
            val primaryColor = applyAlpha(layer.colorHex.toInt(), alpha)
            val secondaryColor = applyAlpha(layer.secondaryColorHex.toInt(), alpha)

            when (layer.type) {
                LayerType.BACKGROUND_IMAGE -> {
                    layer.imageUri?.let { uriStr ->
                        loadBitmapFromUri(context, Uri.parse(uriStr))?.let { src ->
                            val dst = RectF(
                                layer.x - layer.width / 2f,
                                layer.y - layer.height / 2f,
                                layer.x + layer.width / 2f,
                                layer.y + layer.height / 2f
                            )
                            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG).apply {
                                this.alpha = alpha
                            }
                            canvas.drawBitmap(src, null, dst, paint)
                            src.recycle()
                        }
                    }
                }

                LayerType.DIGITAL_CLOCK -> {
                    val fmt = if (layer.use24Hour) {
                        if (layer.showSeconds) "HH:mm:ss" else "HH:mm"
                    } else {
                        if (layer.showSeconds) "hh:mm:ss" else "hh:mm"
                    }
                    drawCenteredText(
                        canvas,
                        nowTime.format(DateTimeFormatter.ofPattern(fmt, Locale.getDefault())),
                        layer,
                        primaryColor
                    )
                }

                LayerType.DATE_TEXT -> {
                    val dateText = nowDate.format(DateTimeFormatter.ofPattern("dd MMM", Locale.getDefault())).uppercase()
                    drawCenteredText(canvas, dateText, layer, primaryColor)
                }

                LayerType.DAY_TEXT -> {
                    val dayText = nowDate.format(DateTimeFormatter.ofPattern("EEE", Locale.getDefault())).uppercase()
                    drawCenteredText(canvas, dayText, layer, primaryColor)
                }

                LayerType.BATTERY_INDICATOR -> {
                    drawCenteredText(canvas, "84%", layer, primaryColor)
                }

                LayerType.TEXT_LABEL -> {
                    drawCenteredText(canvas, layer.text.ifBlank { "LABEL" }, layer, primaryColor)
                }

                LayerType.SHAPE_CIRCLE -> {
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = primaryColor
                        strokeWidth = layer.strokeWidth
                        style = if (layer.filled) Paint.Style.FILL else Paint.Style.STROKE
                    }
                    canvas.drawCircle(layer.x, layer.y, min(layer.width, layer.height) / 2f, paint)
                }

                LayerType.SHAPE_RECT -> {
                    val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = primaryColor
                        strokeWidth = layer.strokeWidth
                        style = if (layer.filled) Paint.Style.FILL else Paint.Style.STROKE
                    }
                    val rect = RectF(
                        layer.x - layer.width / 2f,
                        layer.y - layer.height / 2f,
                        layer.x + layer.width / 2f,
                        layer.y + layer.height / 2f
                    )
                    canvas.drawRoundRect(rect, layer.cornerRadius, layer.cornerRadius, paint)
                }

                LayerType.SHAPE_TICK_RING -> {
                    val radius = min(layer.width, layer.height) / 2f
                    val majorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = primaryColor
                        strokeWidth = layer.strokeWidth
                        strokeCap = Paint.Cap.ROUND
                    }
                    val minorPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = secondaryColor
                        strokeWidth = (layer.strokeWidth * 0.5f).coerceAtLeast(1f)
                        strokeCap = Paint.Cap.ROUND
                    }
                    for (i in 0 until 60) {
                        val isMajor = i % 5 == 0
                        val angle = Math.toRadians((i * 6 - 90).toDouble())
                        val inner = if (isMajor) radius - 16f else radius - 8f
                        val x1 = layer.x + (inner * cos(angle)).toFloat()
                        val y1 = layer.y + (inner * sin(angle)).toFloat()
                        val x2 = layer.x + (radius * cos(angle)).toFloat()
                        val y2 = layer.y + (radius * sin(angle)).toFloat()
                        canvas.drawLine(x1, y1, x2, y2, if (isMajor) majorPaint else minorPaint)
                    }
                }

                LayerType.ANALOG_CLOCK -> {
                    val radius = min(layer.width, layer.height) / 2f
                    val hourAngle = Math.toRadians(((nowTime.hour % 12) * 30 + nowTime.minute * 0.5 - 90))
                    val minAngle = Math.toRadians((nowTime.minute * 6 - 90).toDouble())
                    val secAngle = Math.toRadians((nowTime.second * 6 - 90).toDouble())

                    val hourPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = primaryColor
                        strokeWidth = layer.strokeWidth.coerceAtLeast(4f)
                        strokeCap = Paint.Cap.ROUND
                    }
                    val minPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = primaryColor
                        strokeWidth = (layer.strokeWidth * 0.7f).coerceAtLeast(3f)
                        strokeCap = Paint.Cap.ROUND
                    }
                    val secPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                        color = secondaryColor
                        strokeWidth = 2f
                        strokeCap = Paint.Cap.ROUND
                    }

                    canvas.drawLine(
                        layer.x, layer.y,
                        layer.x + (radius * 0.52f * cos(hourAngle)).toFloat(),
                        layer.y + (radius * 0.52f * sin(hourAngle)).toFloat(),
                        hourPaint
                    )
                    canvas.drawLine(
                        layer.x, layer.y,
                        layer.x + (radius * 0.78f * cos(minAngle)).toFloat(),
                        layer.y + (radius * 0.78f * sin(minAngle)).toFloat(),
                        minPaint
                    )
                    if (layer.showSeconds) {
                        canvas.drawLine(
                            layer.x, layer.y,
                            layer.x + (radius * 0.88f * cos(secAngle)).toFloat(),
                            layer.y + (radius * 0.88f * sin(secAngle)).toFloat(),
                            secPaint
                        )
                    }
                    val capPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = secondaryColor }
                    canvas.drawCircle(layer.x, layer.y, 6f, capPaint)
                }
            }

            canvas.restore()
        }

        return bitmap
    }

    private fun isTimeOrDynamicLayer(type: LayerType): Boolean {
        return type == LayerType.DIGITAL_CLOCK ||
            type == LayerType.ANALOG_CLOCK ||
            type == LayerType.DATE_TEXT ||
            type == LayerType.DAY_TEXT ||
            type == LayerType.BATTERY_INDICATOR
    }

    private fun drawCenteredText(
        canvas: Canvas,
        text: String,
        layer: WatchFaceLayer,
        color: Int
    ) {
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = color
            textSize = layer.fontSize
            typeface = when (layer.fontChoice) {
                FontChoice.SANS -> Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
                FontChoice.MONO -> Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
                FontChoice.SERIF -> Typeface.create(Typeface.SERIF, Typeface.NORMAL)
                FontChoice.CONDENSED -> Typeface.create("sans-serif-condensed", Typeface.BOLD)
            }
            textAlign = when (layer.alignment) {
                0 -> Paint.Align.LEFT
                2 -> Paint.Align.RIGHT
                else -> Paint.Align.CENTER
            }
        }
        val fm = paint.fontMetrics
        val baseline = layer.y - (fm.ascent + fm.descent) / 2f
        canvas.drawText(text, layer.x, baseline, paint)
    }

    private fun applyAlpha(color: Int, alpha: Int): Int {
        return (color and 0x00FFFFFF) or ((alpha and 0xFF) shl 24)
    }

    private fun loadBitmapFromUri(context: Context, uri: Uri): Bitmap? {
        return runCatching {
            context.contentResolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream)
            }
        }.getOrNull()
    }
}
