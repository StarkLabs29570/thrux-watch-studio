package com.thrux.watchstudio.data.presets

import com.thrux.watchstudio.core.model.FontChoice
import com.thrux.watchstudio.core.model.LayerType
import com.thrux.watchstudio.core.model.ThemeCategory
import com.thrux.watchstudio.core.model.WatchFaceDesign
import com.thrux.watchstudio.core.model.WatchFaceLayer

object ThemePresets {

    fun defaultPresets(): List<WatchFaceDesign> = listOf(
        minimalistObsidian(),
        futuristicTelemetry(),
        militaryField(),
        analogChrono(),
        digitalMono()
    )

    private fun minimalistObsidian(): WatchFaceDesign = WatchFaceDesign(
        id = "preset-minimalist-obsidian",
        name = "Obsidian Minimal",
        category = ThemeCategory.MINIMALIST,
        backgroundColorHex = 0xFF050506,
        notes = "Pure black OLED-friendly minimalist dial with subtle hairline ring.",
        layers = listOf(
            WatchFaceLayer(
                id = "min-ring",
                name = "Outer Ring",
                type = LayerType.SHAPE_CIRCLE,
                x = 180f, y = 180f, width = 332f, height = 332f,
                colorHex = 0xFF2C313A, strokeWidth = 2f, filled = false
            ),
            WatchFaceLayer(
                id = "min-time",
                name = "Time",
                type = LayerType.DIGITAL_CLOCK,
                x = 180f, y = 166f, width = 260f, height = 84f,
                colorHex = 0xFFF3F4F6, fontSize = 68f, fontChoice = FontChoice.SANS,
                use24Hour = true, showSeconds = false
            ),
            WatchFaceLayer(
                id = "min-date",
                name = "Date",
                type = LayerType.DATE_TEXT,
                x = 180f, y = 232f, width = 180f, height = 30f,
                colorHex = 0xFF9CA3AF, fontSize = 18f, fontChoice = FontChoice.MONO
            ),
            WatchFaceLayer(
                id = "min-batt",
                name = "Battery",
                type = LayerType.BATTERY_INDICATOR,
                x = 180f, y = 282f, width = 92f, height = 28f,
                colorHex = 0xFFE5E7EB, secondaryColorHex = 0xFF22C55E,
                fontSize = 14f, fontChoice = FontChoice.MONO
            )
        )
    )

    private fun futuristicTelemetry(): WatchFaceDesign = WatchFaceDesign(
        id = "preset-futuristic-telemetry",
        name = "Aether Telemetry",
        category = ThemeCategory.FUTURISTIC,
        backgroundColorHex = 0xFF070A0F,
        isAnimatedPreview = true,
        notes = "High-contrast technical readout with cyan accent ticks.",
        layers = listOf(
            WatchFaceLayer(
                id = "fut-ticks",
                name = "Precision Ticks",
                type = LayerType.SHAPE_TICK_RING,
                x = 180f, y = 180f, width = 340f, height = 340f,
                colorHex = 0xFF38BDF8, secondaryColorHex = 0xFF1F2937, strokeWidth = 2f
            ),
            WatchFaceLayer(
                id = "fut-brand",
                name = "Header Label",
                type = LayerType.TEXT_LABEL,
                x = 180f, y = 92f, width = 160f, height = 24f,
                text = "THRUX // 360", colorHex = 0xFF38BDF8,
                fontSize = 13f, fontChoice = FontChoice.MONO
            ),
            WatchFaceLayer(
                id = "fut-time",
                name = "Digital Time",
                type = LayerType.DIGITAL_CLOCK,
                x = 180f, y = 172f, width = 280f, height = 80f,
                colorHex = 0xFFF3F4F6, fontSize = 60f, fontChoice = FontChoice.MONO,
                use24Hour = true, showSeconds = false
            ),
            WatchFaceLayer(
                id = "fut-day",
                name = "Weekday",
                type = LayerType.DAY_TEXT,
                x = 128f, y = 236f, width = 100f, height = 28f,
                colorHex = 0xFF9CA3AF, fontSize = 15f, fontChoice = FontChoice.MONO
            ),
            WatchFaceLayer(
                id = "fut-date",
                name = "Date",
                type = LayerType.DATE_TEXT,
                x = 232f, y = 236f, width = 100f, height = 28f,
                colorHex = 0xFFE5E7EB, fontSize = 15f, fontChoice = FontChoice.MONO
            ),
            WatchFaceLayer(
                id = "fut-batt",
                name = "Power Level",
                type = LayerType.BATTERY_INDICATOR,
                x = 180f, y = 286f, width = 110f, height = 28f,
                colorHex = 0xFF38BDF8, secondaryColorHex = 0xFF0EA5E9,
                fontSize = 14f, fontChoice = FontChoice.MONO
            )
        )
    )

    private fun militaryField(): WatchFaceDesign = WatchFaceDesign(
        id = "preset-military-field",
        name = "Tactical Sector",
        category = ThemeCategory.MILITARY,
        backgroundColorHex = 0xFF0B0D0B,
        notes = "Utilitarian stencil-inspired field dial with amber indices.",
        layers = listOf(
            WatchFaceLayer(
                id = "mil-ticks",
                name = "Compass Ticks",
                type = LayerType.SHAPE_TICK_RING,
                x = 180f, y = 180f, width = 344f, height = 344f,
                colorHex = 0xFFD97706, secondaryColorHex = 0xFF3F3F46, strokeWidth = 3f
            ),
            WatchFaceLayer(
                id = "mil-rect",
                name = "Data Frame",
                type = LayerType.SHAPE_RECT,
                x = 180f, y = 238f, width = 196f, height = 40f,
                colorHex = 0xFF3F3F46, strokeWidth = 2f, cornerRadius = 8f, filled = false
            ),
            WatchFaceLayer(
                id = "mil-time",
                name = "24H Time",
                type = LayerType.DIGITAL_CLOCK,
                x = 180f, y = 160f, width = 270f, height = 78f,
                colorHex = 0xFFFDE68A, fontSize = 58f, fontChoice = FontChoice.CONDENSED,
                use24Hour = true, showSeconds = false
            ),
            WatchFaceLayer(
                id = "mil-date",
                name = "Field Date",
                type = LayerType.DATE_TEXT,
                x = 180f, y = 238f, width = 180f, height = 28f,
                colorHex = 0xFFE5E7EB, fontSize = 15f, fontChoice = FontChoice.MONO
            ),
            WatchFaceLayer(
                id = "mil-tag",
                name = "Sector Tag",
                type = LayerType.TEXT_LABEL,
                x = 180f, y = 96f, width = 140f, height = 24f,
                text = "24H • OPS", colorHex = 0xFFD97706,
                fontSize = 13f, fontChoice = FontChoice.MONO
            )
        )
    )

    private fun analogChrono(): WatchFaceDesign = WatchFaceDesign(
        id = "preset-analog-chrono",
        name = "Monolith Chrono",
        category = ThemeCategory.ANALOG,
        backgroundColorHex = 0xFF0A0B0E,
        isAnimatedPreview = true,
        notes = "Classic analog hands over dark metallic dial markers.",
        layers = listOf(
            WatchFaceLayer(
                id = "ana-ticks",
                name = "Hour Markers",
                type = LayerType.SHAPE_TICK_RING,
                x = 180f, y = 180f, width = 336f, height = 336f,
                colorHex = 0xFFE5E7EB, secondaryColorHex = 0xFF374151, strokeWidth = 3f
            ),
            WatchFaceLayer(
                id = "ana-day",
                name = "Day Window",
                type = LayerType.DAY_TEXT,
                x = 246f, y = 180f, width = 62f, height = 24f,
                colorHex = 0xFF9CA3AF, fontSize = 13f, fontChoice = FontChoice.MONO
            ),
            WatchFaceLayer(
                id = "ana-batt",
                name = "Reserve",
                type = LayerType.BATTERY_INDICATOR,
                x = 180f, y = 258f, width = 92f, height = 26f,
                colorHex = 0xFFD1D5DB, secondaryColorHex = 0xFFE5E7EB,
                fontSize = 13f, fontChoice = FontChoice.MONO
            ),
            WatchFaceLayer(
                id = "ana-clock",
                name = "Analog Hands",
                type = LayerType.ANALOG_CLOCK,
                x = 180f, y = 180f, width = 280f, height = 280f,
                colorHex = 0xFFF3F4F6, secondaryColorHex = 0xFF38BDF8,
                showSeconds = true, strokeWidth = 5f
            )
        )
    )

    private fun digitalMono(): WatchFaceDesign = WatchFaceDesign(
        id = "preset-digital-mono",
        name = "Graphite Grid",
        category = ThemeCategory.DIGITAL,
        backgroundColorHex = 0xFF101216,
        notes = "Bold digital layout designed for fast glance legibility.",
        layers = listOf(
            WatchFaceLayer(
                id = "dig-ring",
                name = "Inner Bezel",
                type = LayerType.SHAPE_CIRCLE,
                x = 180f, y = 180f, width = 326f, height = 326f,
                colorHex = 0xFF374151, strokeWidth = 3f, filled = false
            ),
            WatchFaceLayer(
                id = "dig-day",
                name = "Day",
                type = LayerType.DAY_TEXT,
                x = 180f, y = 104f, width = 160f, height = 26f,
                colorHex = 0xFF9CA3AF, fontSize = 16f, fontChoice = FontChoice.SANS
            ),
            WatchFaceLayer(
                id = "dig-time",
                name = "Clock",
                type = LayerType.DIGITAL_CLOCK,
                x = 180f, y = 178f, width = 290f, height = 86f,
                colorHex = 0xFFFFFFFF, fontSize = 66f, fontChoice = FontChoice.MONO,
                use24Hour = false, showSeconds = false
            ),
            WatchFaceLayer(
                id = "dig-date",
                name = "Date",
                type = LayerType.DATE_TEXT,
                x = 180f, y = 248f, width = 180f, height = 26f,
                colorHex = 0xFFD1D5DB, fontSize = 16f, fontChoice = FontChoice.SANS
            )
        )
    )
}
