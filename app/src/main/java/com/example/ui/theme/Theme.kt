package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val JarvisColorScheme = darkColorScheme(
    primary = ArcCyan,
    onPrimary = ObsidianDeep,
    primaryContainer = ReactorGlowDim,
    onPrimaryContainer = IceCore,
    secondary = ArcBlue,
    onSecondary = ObsidianDeep,
    secondaryContainer = HudSurfaceElevated,
    onSecondaryContainer = TextPrimary,
    tertiary = AlertAmber,
    onTertiary = ObsidianDeep,
    tertiaryContainer = AlertAmberContainer,
    onTertiaryContainer = AlertAmber,
    background = ObsidianDeep,
    onBackground = TextPrimary,
    surface = HudNavy,
    onSurface = TextPrimary,
    surfaceVariant = HudSurface,
    onSurfaceVariant = TextSecondary,
    outline = HudOutlineSubtle,
    outlineVariant = ReactorGlowDim,
    error = DangerCoral,
    onError = ObsidianDeep,
)

private val JarvisShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun JarvisTheme(
    content: @Composable () -> Unit,
) {
    MaterialTheme(
        colorScheme = JarvisColorScheme,
        typography = JarvisTypography,
        shapes = JarvisShapes,
        content = content,
    )
}
