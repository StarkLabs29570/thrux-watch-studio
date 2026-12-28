package com.thrux.watchstudio.core.model

import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
enum class ThemeCategory(val label: String) {
    MINIMALIST("Minimalist"),
    FUTURISTIC("Futuristic"),
    MILITARY("Military"),
    ANALOG("Analog"),
    DIGITAL("Digital"),
    CUSTOM("Custom")
}

@Serializable
enum class LayerType(val label: String) {
    BACKGROUND_IMAGE("Background Image"),
    DIGITAL_CLOCK("Digital Clock"),
    ANALOG_CLOCK("Analog Clock"),
    DATE_TEXT("Date"),
    DAY_TEXT("Day"),
    BATTERY_INDICATOR("Battery"),
    SHAPE_CIRCLE("Circle"),
    SHAPE_RECT("Rectangle"),
    SHAPE_TICK_RING("Dial Ticks"),
    TEXT_LABEL("Custom Text")
}

@Serializable
enum class FontChoice(val label: String) {
    SANS("Sans"),
    MONO("Mono"),
    SERIF("Serif"),
    CONDENSED("Condensed")
}

@Serializable
data class WatchFaceLayer(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val type: LayerType,
    val x: Float = 180f,          // Canvas space 0..360
    val y: Float = 180f,          // Canvas space 0..360
    val width: Float = 160f,
    val height: Float = 60f,
    val rotation: Float = 0f,
    val opacity: Float = 1f,
    val visible: Boolean = true,
    val locked: Boolean = false,
    val colorHex: Long = 0xFFF3F4F6,
    val secondaryColorHex: Long = 0xFF38BDF8,
    val text: String = "",
    val fontSize: Float = 44f,
    val fontChoice: FontChoice = FontChoice.SANS,
    val use24Hour: Boolean = true,
    val showSeconds: Boolean = true,
    val strokeWidth: Float = 3f,
    val filled: Boolean = false,
    val cornerRadius: Float = 12f,
    val imageUri: String? = null,
    val alignment: Int = 1 // 0=start, 1=center, 2=end
)

@Serializable
data class WatchFaceDesign(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val category: ThemeCategory = ThemeCategory.MINIMALIST,
    val targetProfileId: String = SupportedWatchProfiles.GOBOULT_THRUX.id,
    val widthPx: Int = 360,
    val heightPx: Int = 360,
    val isCircular: Boolean = true,
    val backgroundColorHex: Long = 0xFF050506,
    val layers: List<WatchFaceLayer> = emptyList(),
    val createdAt: Long = System.currentTimeMillis(),
    val updatedAt: Long = System.currentTimeMillis(),
    val isAnimatedPreview: Boolean = false,
    val notes: String = ""
)
