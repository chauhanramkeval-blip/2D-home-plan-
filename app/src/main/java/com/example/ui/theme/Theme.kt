package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val LightColorScheme = lightColorScheme(
    primary = BlueprintNavy,
    onPrimary = Color.White,
    primaryContainer = BlueprintNavyContainer,
    onPrimaryContainer = OnBlueprintNavyContainer,
    secondary = TerracottaAccent,
    onSecondary = Color.White,
    secondaryContainer = TerracottaContainer,
    onSecondaryContainer = OnTerracottaContainer,
    tertiary = DraftingSage,
    onTertiary = Color.White,
    tertiaryContainer = DraftingSageContainer,
    onTertiaryContainer = OnDraftingSageContainer,
    background = DraftingPaperLight,
    onBackground = InkPrimary,
    surface = SurfaceWhite,
    onSurface = InkPrimary,
    surfaceVariant = SurfaceWarmContainer,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = SurfaceWhite,
    surfaceContainerLow = Color(0xFFFAF9F5),
    surfaceContainer = SurfaceWarmContainer,
    surfaceContainerHigh = SurfaceWarmContainerHigh,
    surfaceContainerHighest = Color(0xFFDCD8CE),
    outline = DraftingOutline,
    outlineVariant = DraftingOutlineVariant,
    error = ErrorLight,
    onError = Color.White
)

private val DarkColorScheme = darkColorScheme(
    primary = BlueprintCyan,
    onPrimary = Color(0xFF062038),
    primaryContainer = BlueprintCyanContainer,
    onPrimaryContainer = OnBlueprintCyanContainer,
    secondary = TerracottaGlow,
    onSecondary = Color(0xFF3E1605),
    secondaryContainer = TerracottaDarkContainer,
    onSecondaryContainer = OnTerracottaDarkContainer,
    tertiary = DraftingMint,
    onTertiary = Color(0xFF072E1C),
    background = DraftingDarkBg,
    onBackground = InkLight,
    surface = DraftingDarkSurface,
    onSurface = InkLight,
    surfaceVariant = DraftingDarkContainer,
    onSurfaceVariant = InkLightSecondary,
    surfaceContainerLowest = Color(0xFF0A0F15),
    surfaceContainerLow = DraftingDarkSurface,
    surfaceContainer = DraftingDarkContainer,
    surfaceContainerHigh = DraftingDarkContainerHigh,
    surfaceContainerHighest = Color(0xFF314054),
    outline = DraftingDarkOutline,
    outlineVariant = DraftingDarkOutlineVariant,
    error = ErrorDark,
    onError = Color(0xFF690005)
)

private val NakshaShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun NakshaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = NakshaTypography,
        shapes = NakshaShapes,
        content = content
    )
}
