package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.model.ThemePreference

private val QrVaultLightColorScheme = lightColorScheme(
    primary = DeepIndigo,
    onPrimary = Color.White,
    primaryContainer = DeepIndigoContainerLight,
    onPrimaryContainer = DeepIndigoDark,
    secondary = ElectricPurple,
    onSecondary = Color.White,
    secondaryContainer = ElectricPurpleContainerLight,
    onSecondaryContainer = Color(0xFF4C1D95),
    tertiary = SoftCyanDark,
    onTertiary = Color.White,
    tertiaryContainer = SoftCyanContainerLight,
    onTertiaryContainer = Color(0xFF0E7490),
    background = BackgroundLight,
    onBackground = OnBackgroundLight,
    surface = SurfaceLight,
    onSurface = OnBackgroundLight,
    surfaceVariant = SurfaceVariantLight,
    onSurfaceVariant = OnSurfaceVariantLight,
    surfaceContainerLowest = SurfaceLight,
    surfaceContainerLow = Color(0xFFF9FBFE),
    surfaceContainer = SurfaceVariantLight,
    surfaceContainerHigh = SurfaceContainerHighLight,
    surfaceContainerHighest = Color(0xFFE2E8F0),
    outline = OutlineLight,
    outlineVariant = OutlineVariantLight,
    error = VaultError,
    onError = Color.White,
    errorContainer = VaultErrorContainerLight,
    onErrorContainer = Color(0xFF991B1B)
)

private val QrVaultDarkColorScheme = darkColorScheme(
    primary = DeepIndigoLight,
    onPrimary = Color.White,
    primaryContainer = DeepIndigoContainerDark,
    onPrimaryContainer = Color(0xFFD8D5FF),
    secondary = ElectricPurple,
    onSecondary = Color.White,
    secondaryContainer = ElectricPurpleContainerDark,
    onSecondaryContainer = Color(0xFFE5DBFF),
    tertiary = SoftCyan,
    onTertiary = Color(0xFF042F3D),
    tertiaryContainer = SoftCyanContainerDark,
    onTertiaryContainer = Color(0xFFCFFAFE),
    background = BackgroundDark,
    onBackground = OnBackgroundDark,
    surface = SurfaceDark,
    onSurface = OnBackgroundDark,
    surfaceVariant = SurfaceVariantDark,
    onSurfaceVariant = OnSurfaceVariantDark,
    surfaceContainerLowest = Color(0xFF090E1C),
    surfaceContainerLow = SurfaceDark,
    surfaceContainer = SurfaceVariantDark,
    surfaceContainerHigh = SurfaceContainerHighDark,
    surfaceContainerHighest = Color(0xFF2D395B),
    outline = OutlineDark,
    outlineVariant = OutlineVariantDark,
    error = Color(0xFFF87171),
    onError = Color(0xFF450A0A),
    errorContainer = VaultErrorContainerDark,
    onErrorContainer = Color(0xFFFECACA)
)

val QrVaultShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun QrVaultTheme(
    themePreference: ThemePreference = ThemePreference.SYSTEM,
    content: @Composable () -> Unit
) {
    val darkTheme = when (themePreference) {
        ThemePreference.SYSTEM -> isSystemInDarkTheme()
        ThemePreference.LIGHT -> false
        ThemePreference.DARK -> true
    }

    val colorScheme = if (darkTheme) QrVaultDarkColorScheme else QrVaultLightColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window
            if (window != null) {
                val controller = WindowCompat.getInsetsController(window, view)
                controller.isAppearanceLightStatusBars = !darkTheme
                controller.isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = QrVaultTypography,
        shapes = QrVaultShapes,
        content = content
    )
}
