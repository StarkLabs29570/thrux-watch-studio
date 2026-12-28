package com.thrux.watchstudio.ui.editor

import android.graphics.BitmapFactory
import android.graphics.Paint
import android.graphics.Typeface
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import com.thrux.watchstudio.core.design.AccentCyan
import com.thrux.watchstudio.core.design.HairlineBorder
import com.thrux.watchstudio.core.model.FontChoice
import com.thrux.watchstudio.core.model.LayerType
import com.thrux.watchstudio.core.model.WatchFaceDesign
import com.thrux.watchstudio.core.model.WatchFaceLayer
import kotlinx.coroutines.delay
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

@Composable
fun WatchFaceCanvas(
    design: WatchFaceDesign,
    modifier: Modifier = Modifier,
    selectedLayerId: String? = null,
    showCircularMask: Boolean = true,
    interactive: Boolean = false,
    liveClock: Boolean = true,
    showDynamicOverlays: Boolean = true,
    batteryPercent: Int? = null,
    onSelectLayer: ((String?) -> Unit)? = null,
    onDragLayer: ((layerId: String, newX: Float, newY: Float) -> Unit)? = null
) {
    val context = LocalContext.current
    var tick by remember { mutableLongStateOf(0L) }

    LaunchedEffect(liveClock) {
        while (liveClock) {
            tick = System.currentTimeMillis()
            delay(1000L)
        }
    }

    // Cache decoded bitmaps keyed by layer URI so we don't decode every frame
    val imageCache = remember(design.layers.map { it.imageUri }) {
        design.layers.mapNotNull { layer ->
            layer.imageUri?.let { uriStr ->
                runCatching {
                    context.contentResolver.openInputStream(Uri.parse(uriStr))?.use { stream ->
                        BitmapFactory.decodeStream(stream)?.asImageBitmap()
                    }
                }.getOrNull()?.let { uriStr to it }
            }
        }.toMap()
    }

    val clipShape = if (showCircularMask && design.isCircular) CircleShape else RoundedCornerShape(16.dp)

    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(clipShape)
            .background(Color(design.backgroundColorHex))
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxSize()
                .then(
                    if (interactive) {
                        Modifier
                            .pointerInput(design.layers) {
                                detectTapGestures { offset ->
                                    val scale = 360f / size.width.toFloat()
                                    val cx = offset.x * scale
                                    val cy = offset.y * scale
                                    val hit = findTopLayerAt(design.layers, cx, cy)
                                    onSelectLayer?.invoke(hit?.id)
                                }
                            }
                            .pointerInput(design.layers, selectedLayerId) {
                                var draggingId: String? = null
                                var dragOffsetX = 0f
                                var dragOffsetY = 0f
                                detectDragGestures(
                                    onDragStart = { offset ->
                                        val scale = 360f / size.width.toFloat()
                                        val cx = offset.x * scale
                                        val cy = offset.y * scale
                                        val hit = findTopLayerAt(design.layers, cx, cy)
                                            ?: design.layers.firstOrNull { it.id == selectedLayerId }
                                        if (hit != null && !hit.locked) {
                                            draggingId = hit.id
                                            dragOffsetX = hit.x - cx
                                            dragOffsetY = hit.y - cy
                                            onSelectLayer?.invoke(hit.id)
                                        }
                                    },
                                    onDrag = { change, _ ->
                                        val id = draggingId ?: return@detectDragGestures
                                        change.consume()
                                        val scale = 360f / size.width.toFloat()
                                        val nx = (change.position.x * scale + dragOffsetX).coerceIn(0f, 360f)
                                        val ny = (change.position.y * scale + dragOffsetY).coerceIn(0f, 360f)
                                        onDragLayer?.invoke(id, nx, ny)
                                    },
                                    onDragEnd = { draggingId = null },
                                    onDragCancel = { draggingId = null }
                                )
                            }
                    } else Modifier
                )
        ) {
            // Read tick so Compose redraws once per second when liveClock is enabled
            @Suppress("UNUSED_EXPRESSION")
            tick

            val scale = size.width / design.widthPx.toFloat()
            val nowTime = LocalTime.now()
            val nowDate = LocalDate.now()

            for (layer in design.layers) {
                if (!layer.visible) continue
                if (!showDynamicOverlays && isDynamicOverlayLayer(layer.type)) continue
                val primary = Color(layer.colorHex).copy(alpha = layer.opacity.coerceIn(0f, 1f))
                val secondary = Color(layer.secondaryColorHex).copy(alpha = layer.opacity.coerceIn(0f, 1f))
                val cx = layer.x * scale
                val cy = layer.y * scale
                val lw = layer.width * scale
                val lh = layer.height * scale

                rotate(degrees = layer.rotation, pivot = Offset(cx, cy)) {
                    when (layer.type) {
                        LayerType.BACKGROUND_IMAGE -> {
                            val bmp = layer.imageUri?.let { imageCache[it] }
                            if (bmp != null) {
                                drawImage(
                                    image = bmp,
                                    dstOffset = IntOffset((cx - lw / 2f).roundToInt(), (cy - lh / 2f).roundToInt()),
                                    dstSize = IntSize(lw.roundToInt().coerceAtLeast(1), lh.roundToInt().coerceAtLeast(1)),
                                    alpha = layer.opacity.coerceIn(0f, 1f)
                                )
                            } else {
                                drawRect(
                                    color = Color(0xFF1F2937),
                                    topLeft = Offset(cx - lw / 2f, cy - lh / 2f),
                                    size = Size(lw, lh)
                                )
                            }
                        }

                        LayerType.DIGITAL_CLOCK -> {
                            val fmt = if (layer.use24Hour) {
                                if (layer.showSeconds) "HH:mm:ss" else "HH:mm"
                            } else {
                                if (layer.showSeconds) "hh:mm:ss" else "hh:mm"
                            }
                            drawLayerText(
                                text = nowTime.format(DateTimeFormatter.ofPattern(fmt, Locale.getDefault())),
                                cx = cx, cy = cy, scale = scale, layer = layer, color = primary
                            )
                        }

                        LayerType.DATE_TEXT -> {
                            val text = nowDate.format(DateTimeFormatter.ofPattern("dd MMM", Locale.getDefault())).uppercase()
                            drawLayerText(text, cx, cy, scale, layer, primary)
                        }

                        LayerType.DAY_TEXT -> {
                            val text = nowDate.format(DateTimeFormatter.ofPattern("EEE", Locale.getDefault())).uppercase()
                            drawLayerText(text, cx, cy, scale, layer, primary)
                        }

                        LayerType.BATTERY_INDICATOR -> {
                            val pct = batteryPercent?.let { "$it%" } ?: "--%"
                            drawLayerText(pct, cx, cy, scale, layer, primary)
                        }

                        LayerType.TEXT_LABEL -> {
                            drawLayerText(layer.text.ifBlank { "LABEL" }, cx, cy, scale, layer, primary)
                        }

                        LayerType.SHAPE_CIRCLE -> {
                            val radius = min(lw, lh) / 2f
                            if (layer.filled) {
                                drawCircle(color = primary, radius = radius, center = Offset(cx, cy))
                            } else {
                                drawCircle(
                                    color = primary,
                                    radius = radius,
                                    center = Offset(cx, cy),
                                    style = Stroke(width = layer.strokeWidth * scale)
                                )
                            }
                        }

                        LayerType.SHAPE_RECT -> {
                            val topLeft = Offset(cx - lw / 2f, cy - lh / 2f)
                            val cr = CornerRadius(layer.cornerRadius * scale, layer.cornerRadius * scale)
                            if (layer.filled) {
                                drawRoundRect(color = primary, topLeft = topLeft, size = Size(lw, lh), cornerRadius = cr)
                            } else {
                                drawRoundRect(
                                    color = primary,
                                    topLeft = topLeft,
                                    size = Size(lw, lh),
                                    cornerRadius = cr,
                                    style = Stroke(width = layer.strokeWidth * scale)
                                )
                            }
                        }

                        LayerType.SHAPE_TICK_RING -> {
                            val radius = min(lw, lh) / 2f
                            for (i in 0 until 60) {
                                val major = i % 5 == 0
                                val angle = Math.toRadians((i * 6 - 90).toDouble())
                                val inner = if (major) radius - 16f * scale else radius - 8f * scale
                                drawLine(
                                    color = if (major) primary else secondary,
                                    start = Offset(
                                        cx + (inner * cos(angle)).toFloat(),
                                        cy + (inner * sin(angle)).toFloat()
                                    ),
                                    end = Offset(
                                        cx + (radius * cos(angle)).toFloat(),
                                        cy + (radius * sin(angle)).toFloat()
                                    ),
                                    strokeWidth = if (major) layer.strokeWidth * scale else (layer.strokeWidth * 0.5f * scale).coerceAtLeast(1f),
                                    cap = StrokeCap.Round
                                )
                            }
                        }

                        LayerType.ANALOG_CLOCK -> {
                            val radius = min(lw, lh) / 2f
                            val hourAngle = Math.toRadians(((nowTime.hour % 12) * 30 + nowTime.minute * 0.5 - 90))
                            val minAngle = Math.toRadians((nowTime.minute * 6 - 90).toDouble())
                            val secAngle = Math.toRadians((nowTime.second * 6 - 90).toDouble())

                            drawLine(
                                color = primary,
                                start = Offset(cx, cy),
                                end = Offset(
                                    cx + (radius * 0.52f * cos(hourAngle)).toFloat(),
                                    cy + (radius * 0.52f * sin(hourAngle)).toFloat()
                                ),
                                strokeWidth = layer.strokeWidth.coerceAtLeast(4f) * scale,
                                cap = StrokeCap.Round
                            )
                            drawLine(
                                color = primary,
                                start = Offset(cx, cy),
                                end = Offset(
                                    cx + (radius * 0.78f * cos(minAngle)).toFloat(),
                                    cy + (radius * 0.78f * sin(minAngle)).toFloat()
                                ),
                                strokeWidth = (layer.strokeWidth * 0.7f).coerceAtLeast(3f) * scale,
                                cap = StrokeCap.Round
                            )
                            if (layer.showSeconds) {
                                drawLine(
                                    color = secondary,
                                    start = Offset(cx, cy),
                                    end = Offset(
                                        cx + (radius * 0.88f * cos(secAngle)).toFloat(),
                                        cy + (radius * 0.88f * sin(secAngle)).toFloat()
                                    ),
                                    strokeWidth = 2f * scale,
                                    cap = StrokeCap.Round
                                )
                            }
                            drawCircle(color = secondary, radius = 6f * scale, center = Offset(cx, cy))
                        }
                    }

                    // Selection reticle in interactive editor mode
                    if (interactive && layer.id == selectedLayerId) {
                        drawRoundRect(
                            color = AccentCyan.copy(alpha = 0.85f),
                            topLeft = Offset(cx - lw / 2f - 4f, cy - lh / 2f - 4f),
                            size = Size(lw + 8f, lh + 8f),
                            cornerRadius = CornerRadius(6f, 6f),
                            style = Stroke(width = 1.5f.dp.toPx())
                        )
                    }
                }
            }

            // Outer bezel hairline
            if (showCircularMask && design.isCircular) {
                drawCircle(
                    color = HairlineBorder,
                    radius = size.width / 2f - 1f,
                    style = Stroke(width = 2f)
                )
            }
        }
    }
}

private fun androidx.compose.ui.graphics.drawscope.DrawScope.drawLayerText(
    text: String,
    cx: Float,
    cy: Float,
    scale: Float,
    layer: WatchFaceLayer,
    color: Color
) {
    val argb = android.graphics.Color.argb(
        (color.alpha * 255).toInt(),
        (color.red * 255).toInt(),
        (color.green * 255).toInt(),
        (color.blue * 255).toInt()
    )
    drawIntoCanvas { canvas ->
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            this.color = argb
            textSize = layer.fontSize * scale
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
        val baseline = cy - (fm.ascent + fm.descent) / 2f
        canvas.nativeCanvas.drawText(text, cx, baseline, paint)
    }
}

private fun isDynamicOverlayLayer(type: LayerType): Boolean {
    return type == LayerType.DIGITAL_CLOCK ||
        type == LayerType.ANALOG_CLOCK ||
        type == LayerType.DATE_TEXT ||
        type == LayerType.DAY_TEXT ||
        type == LayerType.BATTERY_INDICATOR
}

private fun findTopLayerAt(layers: List<WatchFaceLayer>, x: Float, y: Float): WatchFaceLayer? {
    for (layer in layers.asReversed()) {
        if (!layer.visible || layer.locked) continue
        if (layer.type == LayerType.SHAPE_TICK_RING || layer.type == LayerType.BACKGROUND_IMAGE) continue
        val halfW = (layer.width / 2f).coerceAtLeast(24f)
        val halfH = (layer.height / 2f).coerceAtLeast(24f)
        if (hypot(x - layer.x, y - layer.y) <= min(halfW, halfH) + 18f ||
            (x in (layer.x - halfW)..(layer.x + halfW) && y in (layer.y - halfH)..(layer.y + halfH))
        ) {
            return layer
        }
    }
    return null
}
