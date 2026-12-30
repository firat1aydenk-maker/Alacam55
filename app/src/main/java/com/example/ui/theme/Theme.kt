package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val AlacamDarkColorScheme = darkColorScheme(
    primary = SamsunYellow,
    onPrimary = AsphaltNight,
    primaryContainer = SamsunYellowContainer,
    onPrimaryContainer = SamsunYellowSoft,
    secondary = TelemetryTeal,
    onSecondary = AsphaltNight,
    secondaryContainer = TelemetryTealContainer,
    onSecondaryContainer = TelemetryTeal,
    tertiary = FlagCrimson,
    onTertiary = SlateInk,
    tertiaryContainer = FlagCrimsonContainer,
    onTertiaryContainer = FlagCrimsonSoft,
    background = AsphaltNight,
    onBackground = SlateInk,
    surface = MarineSlate,
    onSurface = SlateInk,
    surfaceVariant = ElevatedSlate,
    onSurfaceVariant = SlateMuted,
    surfaceContainerLowest = AsphaltNight,
    surfaceContainerLow = MarineSlate,
    surfaceContainer = ElevatedSlate,
    surfaceContainerHigh = CardSlateHigh,
    outline = SlateBorder,
    outlineVariant = SlateBorderSubtle
)

private val AlacamLightColorScheme = lightColorScheme(
    primary = DaylightYellow,
    onPrimary = DaylightSurface,
    primaryContainer = SamsunYellowSoft,
    onPrimaryContainer = DaylightInk,
    secondary = DaylightTeal,
    onSecondary = DaylightSurface,
    tertiary = FlagCrimson,
    onTertiary = DaylightSurface,
    background = DaylightCanvas,
    onBackground = DaylightInk,
    surface = DaylightSurface,
    onSurface = DaylightInk,
    surfaceVariant = DaylightSurfaceVariant,
    onSurfaceVariant = DaylightMuted,
    outline = SlateMuted
)

val AlacamShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun Alacam55Theme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) AlacamDarkColorScheme else AlacamLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = AlacamTypography,
        shapes = AlacamShapes,
        content = content
    )
}
