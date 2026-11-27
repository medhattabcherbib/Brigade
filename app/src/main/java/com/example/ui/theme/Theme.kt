package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

@Immutable
data class BrigadeExtendedColors(
    val success: Color,
    val onSuccess: Color,
    val successContainer: Color,
    val warning: Color,
    val onWarning: Color,
    val warningContainer: Color,
    val passAccent: Color,
    val passInk: Color,
    val kdsOverdue: Color,
    val kdsOverdueContainer: Color,
    val kdsInProgress: Color,
    val kdsInProgressContainer: Color,
    val kdsReady: Color,
    val kdsReadyContainer: Color
)

private val LightExtendedColors = BrigadeExtendedColors(
    success = SageSecondary,
    onSuccess = Color.White,
    successContainer = SageContainer,
    warning = BrassTertiary,
    onWarning = Color.White,
    warningContainer = BrassContainer,
    passAccent = TerracottaPrimary,
    passInk = CastIronInk,
    kdsOverdue = KdsRed,
    kdsOverdueContainer = KdsRedContainer,
    kdsInProgress = KdsOrange,
    kdsInProgressContainer = KdsOrangeContainer,
    kdsReady = KdsGreen,
    kdsReadyContainer = KdsGreenContainer
)

private val DarkExtendedColors = BrigadeExtendedColors(
    success = SageSecondaryDark,
    onSuccess = SageOnSecondaryDark,
    successContainer = SageContainerDark,
    warning = BrassTertiaryDark,
    onWarning = BrassOnTertiaryDark,
    warningContainer = BrassContainerDark,
    passAccent = TerracottaPrimaryDark,
    passInk = CreamInkDark,
    kdsOverdue = KdsRedDark,
    kdsOverdueContainer = KdsRedContainerDark,
    kdsInProgress = KdsOrangeDark,
    kdsInProgressContainer = KdsOrangeContainerDark,
    kdsReady = KdsGreenDark,
    kdsReadyContainer = KdsGreenContainerDark
)

val LocalBrigadeColors = staticCompositionLocalOf { LightExtendedColors }

private val DarkColorScheme = darkColorScheme(
    primary = TerracottaPrimaryDark,
    onPrimary = TerracottaOnPrimaryDark,
    primaryContainer = TerracottaContainerDark,
    onPrimaryContainer = OnTerracottaContainerDark,
    secondary = SageSecondaryDark,
    onSecondary = SageOnSecondaryDark,
    secondaryContainer = SageContainerDark,
    onSecondaryContainer = OnSageContainerDark,
    tertiary = BrassTertiaryDark,
    onTertiary = BrassOnTertiaryDark,
    tertiaryContainer = BrassContainerDark,
    onTertiaryContainer = OnBrassContainerDark,
    background = SlateBackgroundDark,
    onBackground = CreamInkDark,
    surface = SlateSurfaceDark,
    onSurface = CreamInkDark,
    surfaceVariant = SlateSurfaceVariantDark,
    onSurfaceVariant = SteelMutedDark,
    outline = OutlineSteelDark,
    error = CrimsonErrorDark,
    errorContainer = CrimsonContainerDark
)

private val LightColorScheme = lightColorScheme(
    primary = TerracottaPrimary,
    onPrimary = TerracottaOnPrimary,
    primaryContainer = TerracottaContainer,
    onPrimaryContainer = OnTerracottaContainer,
    secondary = SageSecondary,
    onSecondary = SageOnSecondary,
    secondaryContainer = SageContainer,
    onSecondaryContainer = OnSageContainer,
    tertiary = BrassTertiary,
    onTertiary = BrassOnTertiary,
    tertiaryContainer = BrassContainer,
    onTertiaryContainer = OnBrassContainer,
    background = LinenBackground,
    onBackground = CastIronInk,
    surface = LinenSurface,
    onSurface = CastIronInk,
    surfaceVariant = LinenSurfaceVariant,
    onSurfaceVariant = SlateMuted,
    outline = OutlineStone,
    error = CrimsonError,
    errorContainer = CrimsonContainer
)

private val BrigadeShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun BrigadeTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val extendedColors = if (darkTheme) DarkExtendedColors else LightExtendedColors

    CompositionLocalProvider(LocalBrigadeColors provides extendedColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = BrigadeTypography,
            shapes = BrigadeShapes,
            content = content
        )
    }
}
