package com.example.ui.theme

import android.graphics.Color as AndroidColor
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.dp

val PrismShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

private fun parseSafeAccent(hex: String?): Color? {
    if (hex.isNullOrBlank()) return null
    return runCatching {
        val parsed = Color(AndroidColor.parseColor(hex))
        // Keep accent bright enough on obsidian dark glass surfaces
        if (parsed.luminance() < 0.25f) lerp(parsed, ElectricCyan, 0.55f) else parsed
    }.getOrNull()
}

@Composable
fun PrismCanvasTheme(
    mirroredAccentHex: String? = null,
    content: @Composable () -> Unit
) {
    val activeAccent = remember(mirroredAccentHex) {
        parseSafeAccent(mirroredAccentHex) ?: ElectricCyan
    }
    val activeAccentContainer = remember(activeAccent) {
        lerp(ObsidianSurface, activeAccent, 0.2f)
    }

    val colorScheme = remember(activeAccent, activeAccentContainer) {
        darkColorScheme(
            primary = activeAccent,
            onPrimary = ObsidianVoid,
            primaryContainer = activeAccentContainer,
            onPrimaryContainer = FrostText,
            secondary = IndigoPulse,
            onSecondary = ObsidianVoid,
            secondaryContainer = IndigoPulseDim,
            onSecondaryContainer = FrostText,
            tertiary = SyncEmerald,
            onTertiary = ObsidianVoid,
            tertiaryContainer = SyncEmeraldDim,
            onTertiaryContainer = FrostText,
            background = ObsidianVoid,
            onBackground = FrostText,
            surface = ObsidianSurface,
            onSurface = FrostText,
            surfaceVariant = ObsidianSurfaceElevated,
            onSurfaceVariant = SlateText,
            surfaceContainerLowest = ObsidianVoid,
            surfaceContainerLow = ObsidianSurface,
            surfaceContainer = ObsidianSurfaceElevated,
            surfaceContainerHigh = ObsidianSurfaceBright,
            surfaceContainerHighest = ObsidianSurfaceBright,
            outline = ObsidianHairline,
            outlineVariant = ObsidianHairline.copy(alpha = 0.6f),
            error = DangerCoral,
            onError = ObsidianVoid,
            errorContainer = DangerCoralDim,
            onErrorContainer = FrostText
        )
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = PrismShapes,
        content = content
    )
}
