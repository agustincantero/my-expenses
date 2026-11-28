package com.agustincantero.myexpenses.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

// primaryContainer is the total card and tertiary is used for adjustments; in the mockup the card and the green buttons do not change with the theme.
private val LightColors = lightColorScheme(
    primary = BrandGreen,
    onPrimary = Color.White,
    primaryContainer = BrandGreenDark,
    onPrimaryContainer = Color.White,
    secondaryContainer = LightSelectedTab,
    onSecondaryContainer = BrandGreenDark,
    tertiary = LightAdjustment,
    tertiaryContainer = LightAdjustmentContainer,
    onTertiaryContainer = LightAdjustment,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    onSurfaceVariant = LightOnSurfaceVariant,
    surfaceContainer = LightSurfaceContainer,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = LightDanger,
    onError = Color.White,
)

private val DarkColors = darkColorScheme(
    primary = BrandGreen,
    onPrimary = Color.White,
    primaryContainer = BrandGreenDark,
    onPrimaryContainer = Color.White,
    secondaryContainer = DarkSelectedTab,
    onSecondaryContainer = DarkOnSelectedTab,
    tertiary = DarkAdjustment,
    tertiaryContainer = DarkAdjustmentContainer,
    onTertiaryContainer = DarkAdjustment,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    onSurfaceVariant = DarkOnSurfaceVariant,
    surfaceContainer = DarkSurfaceContainer,
    outline = DarkOutline,
    outlineVariant = DarkOutlineVariant,
    error = DarkDanger,
    onError = DarkBackground,
)

// Custom colors that Material 3 has no role for; the button green does not reach enough contrast as text on the dark background.
@Immutable
data class ExtendedColors(val success: Color)

private val LightExtendedColors = ExtendedColors(success = BrandGreenDark)
private val DarkExtendedColors = ExtendedColors(success = DarkSuccess)

private val LocalExtendedColors = staticCompositionLocalOf { LightExtendedColors }

object ExtendedTheme {
    val colors: ExtendedColors
        @Composable
        @ReadOnlyComposable
        get() = LocalExtendedColors.current
}

// On Android 12 or later it takes the colors from the wallpaper (dynamic color); on older versions it uses the green palette from the mockup.
@Composable
fun MyExpensesTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = true,
    content: @Composable () -> Unit,
) {
    val context = LocalContext.current
    val useDynamic = dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val colorScheme = when {
        useDynamic && darkTheme -> dynamicDarkColorScheme(context)
        useDynamic -> dynamicLightColorScheme(context)
        darkTheme -> DarkColors
        else -> LightColors
    }
    // With dynamic color the fixed "success" green would clash; primary is used instead, which Material already computes with good contrast.
    val extendedColors = when {
        useDynamic -> ExtendedColors(success = colorScheme.primary)
        darkTheme -> DarkExtendedColors
        else -> LightExtendedColors
    }

    CompositionLocalProvider(LocalExtendedColors provides extendedColors) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            motionScheme = MotionScheme.expressive(),
            typography = Typography,
            content = content,
        )
    }
}
