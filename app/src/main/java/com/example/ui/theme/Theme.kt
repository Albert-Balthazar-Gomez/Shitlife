package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val ShitLifeDarkColorScheme = darkColorScheme(
    primary = AcidLime,
    onPrimary = OnAcidLime,
    primaryContainer = Color(0xFF283300),
    onPrimaryContainer = AcidLime,
    secondary = ElectricCyan,
    onSecondary = ObsidianBg,
    secondaryContainer = CyanContainer,
    onSecondaryContainer = ElectricCyan,
    tertiary = VividViolet,
    onTertiary = ObsidianBg,
    tertiaryContainer = VioletContainer,
    onTertiaryContainer = VividViolet,
    error = HotCrimson,
    onError = OnHotCrimson,
    errorContainer = CrimsonContainer,
    onErrorContainer = HotCrimson,
    background = ObsidianBg,
    onBackground = InkWhite,
    surface = CharcoalSurface,
    onSurface = InkWhite,
    surfaceVariant = SlateCard,
    onSurfaceVariant = InkMuted,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = CharcoalSurface,
    surfaceContainer = SlateCard,
    surfaceContainerHigh = SlateCardHigh,
    outline = HairlineBorder,
    outlineVariant = Color(0xFF232A3A)
)

private val ShitLifeLightColorScheme = lightColorScheme(
    primary = LightPrimary,
    onPrimary = LightOnPrimary,
    primaryContainer = LightPrimaryContainer,
    onPrimaryContainer = Color(0xFF1A2600),
    secondary = Color(0xFF00677A),
    onSecondary = PaperSurface,
    secondaryContainer = Color(0xFFC2F2FF),
    onSecondaryContainer = Color(0xFF001F26),
    tertiary = Color(0xFF6039B5),
    onTertiary = PaperSurface,
    tertiaryContainer = Color(0xFFEBDDFF),
    onTertiaryContainer = Color(0xFF21005D),
    error = Color(0xFFD61F42),
    onError = PaperSurface,
    errorContainer = Color(0xFFFFD9DF),
    onErrorContainer = Color(0xFF41000F),
    background = PaperBg,
    onBackground = LightText,
    surface = PaperSurface,
    onSurface = LightText,
    surfaceVariant = PaperSurfaceVariant,
    onSurfaceVariant = LightTextMuted,
    outline = Color(0xFFCBD2E1),
    outlineVariant = Color(0xFFE1E6F0)
)

private val ShitLifeShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun ShitLifeTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) ShitLifeDarkColorScheme else ShitLifeLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        shapes = ShitLifeShapes,
        content = content
    )
}
