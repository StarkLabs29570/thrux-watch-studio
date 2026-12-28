package com.thrux.watchstudio.core.design

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable

private val ThruxDarkColorScheme = darkColorScheme(
    primary = AccentPlatinum,
    onPrimary = VoidBlack,
    primaryContainer = SlateSurface,
    onPrimaryContainer = TextPrimary,
    secondary = AccentCyan,
    onSecondary = VoidBlack,
    secondaryContainer = CharcoalElevated,
    onSecondaryContainer = TextPrimary,
    background = VoidBlack,
    onBackground = TextPrimary,
    surface = Obsidian,
    onSurface = TextPrimary,
    surfaceVariant = Charcoal,
    onSurfaceVariant = TextSecondary,
    outline = HairlineBorder,
    error = StatusUnsupported,
    onError = TextPrimary
)

@Composable
fun ThruxWatchStudioTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = ThruxDarkColorScheme,
        typography = ThruxTypography,
        content = content
    )
}
