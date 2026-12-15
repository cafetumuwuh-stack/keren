package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val EspressoDarkColorScheme = darkColorScheme(
    primary = GoldPrimary,
    onPrimary = GoldDarkText,
    primaryContainer = GoldContainerDark,
    onPrimaryContainer = GoldOnContainer,
    secondary = CopperAmber,
    onSecondary = Color(0xFF291103),
    secondaryContainer = CopperContainerDark,
    onSecondaryContainer = CopperOnContainer,
    tertiary = SageEmerald,
    onTertiary = Color(0xFF042613),
    tertiaryContainer = SageContainerDark,
    onTertiaryContainer = SageOnContainer,
    error = CoralError,
    onError = Color(0xFF3B0808),
    errorContainer = CoralContainerDark,
    onErrorContainer = CoralOnContainer,
    background = EspressoBg,
    onBackground = CremaWhite,
    surface = EspressoSurface,
    onSurface = CremaWhite,
    surfaceVariant = EspressoElevated,
    onSurfaceVariant = LatteMuted,
    outline = EspressoCardBorder,
    outlineVariant = EspressoCardBorder.copy(alpha = 0.75f)
)

private val CremaLightColorScheme = lightColorScheme(
    primary = GoldLightPrimary,
    onPrimary = Color.White,
    primaryContainer = GoldLightContainer,
    onPrimaryContainer = GoldLightOnContainer,
    secondary = CopperAmber,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE5D1),
    onSecondaryContainer = Color(0xFF4F2103),
    tertiary = Color(0xFF157347),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFD1FAE5),
    onTertiaryContainer = Color(0xFF064E3B),
    error = Color(0xFFDC2626),
    onError = Color.White,
    errorContainer = Color(0xFFFEE2E2),
    onErrorContainer = Color(0xFF7F1D1D),
    background = CremaBg,
    onBackground = RoastInk,
    surface = CremaSurface,
    onSurface = RoastInk,
    surfaceVariant = CremaSurfaceAlt,
    onSurfaceVariant = RoastMuted,
    outline = CremaBorder,
    outlineVariant = CremaBorder.copy(alpha = 0.7f)
)

val NiagaShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun NiagaFlowTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) EspressoDarkColorScheme else CremaLightColorScheme

    MaterialTheme(
        colorScheme = colorScheme,
        typography = NiagaTypography,
        shapes = NiagaShapes,
        content = content
    )
}
