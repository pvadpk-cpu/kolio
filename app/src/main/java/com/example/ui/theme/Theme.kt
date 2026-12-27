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

private val FolioLightColors = lightColorScheme(
    primary = TerracottaInk,
    onPrimary = WarmIvory,
    primaryContainer = TerracottaBlush,
    onPrimaryContainer = OnTerracottaBlush,
    secondary = SageLeaf,
    onSecondary = WarmIvory,
    secondaryContainer = SageMist,
    onSecondaryContainer = OnSageMist,
    tertiary = WarmOchre,
    onTertiary = WarmIvory,
    tertiaryContainer = PaleHoney,
    onTertiaryContainer = OnPaleHoney,
    background = CreamLinen,
    onBackground = EspressoInk,
    surface = CreamLinen,
    onSurface = EspressoInk,
    surfaceVariant = SoftOat,
    onSurfaceVariant = UmberGray,
    surfaceContainerLowest = WarmIvory,
    surfaceContainerLow = CreamLinenTop,
    surfaceContainer = SoftOat,
    surfaceContainerHigh = WarmSand,
    surfaceContainerHighest = LinenRule,
    outline = SoftStone,
    outlineVariant = LinenRule,
    error = DustyRoseError,
    onError = WarmIvory,
    errorContainer = DustyRoseContainer,
    onErrorContainer = Color(0xFF410E0B)
)

private val FolioDarkColors = darkColorScheme(
    primary = WarmTerracottaDark,
    onPrimary = Color(0xFF3E1305),
    primaryContainer = TerracottaContainerDark,
    onPrimaryContainer = Color(0xFFFFDBD0),
    secondary = SageDark,
    onSecondary = Color(0xFF13261A),
    secondaryContainer = SageContainerDark,
    onSecondaryContainer = Color(0xFFCDE6D3),
    tertiary = OchreDark,
    onTertiary = Color(0xFF372403),
    tertiaryContainer = OchreContainerDark,
    onTertiaryContainer = Color(0xFFFFE5B8),
    background = DeepWalnut,
    onBackground = SoftParchment,
    surface = DeepWalnut,
    onSurface = SoftParchment,
    surfaceVariant = EspressoSurfaceHigh,
    onSurfaceVariant = MutedParchment,
    surfaceContainerLowest = Color(0xFF17120F),
    surfaceContainerLow = EspressoSurface,
    surfaceContainer = EspressoSurface,
    surfaceContainerHigh = EspressoSurfaceHigh,
    surfaceContainerHighest = WalnutRule,
    outline = MutedParchment,
    outlineVariant = WalnutRule,
    error = Color(0xFFF2B8B5),
    onError = Color(0xFF601410),
    errorContainer = Color(0xFF7D241E),
    onErrorContainer = Color(0xFFF9DEDC)
)

val FolioShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun FolioTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) FolioDarkColors else FolioLightColors
    MaterialTheme(
        colorScheme = colorScheme,
        typography = FolioTypography,
        shapes = FolioShapes,
        content = content
    )
}
