package com.lightning.browser.ui.theme

import android.app.Activity
import android.app.UiModeManager
import android.content.Context
import android.content.ContextWrapper
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

val LocalLightningColors = staticCompositionLocalOf { lightColors }
val LocalLightningDark = staticCompositionLocalOf { false }
val LocalLightningFrostedGlass = staticCompositionLocalOf { false }

enum class ThemeMode { LIGHT, DARK, AMOLED, SYSTEM }

fun lightningColorsFor(themeMode: ThemeMode, systemDark: Boolean): LightningColors = when (themeMode) {
    ThemeMode.LIGHT -> lightColors
    ThemeMode.DARK -> darkColors
    ThemeMode.AMOLED -> amoledColors
    ThemeMode.SYSTEM -> if (systemDark) darkColors else lightColors
}

@Composable
fun LightningTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    frostedGlass: Boolean = false,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val dark = when (themeMode) {
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.AMOLED -> true
        ThemeMode.SYSTEM -> systemDark
    }
    val colors = lightningColorsFor(themeMode, systemDark)
    val colorScheme = if (dark) {
        darkColorScheme(
            surface = colors.surface,
            surfaceContainer = colors.surfaceContainer,
            surfaceContainerHigh = colors.surfaceContainerHigh,
            onSurface = colors.onSurface,
            onSurfaceVariant = colors.onSurfaceVariant,
            primary = colors.primary,
            onPrimary = colors.onPrimary,
            primaryContainer = colors.primaryContainer,
            onPrimaryContainer = colors.onPrimaryContainer,
            secondaryContainer = colors.secondaryContainer,
            onSecondaryContainer = colors.onSecondaryContainer,
            tertiaryContainer = colors.tertiaryContainer,
            onTertiaryContainer = colors.onTertiaryContainer,
            outline = colors.outline,
            surfaceContainerLow = colors.surfaceContainerLow,
            surfaceContainerHighest = colors.surfaceContainerHighest,
            secondary = colors.secondary,
            onSecondary = colors.onSecondary,
            tertiary = colors.tertiary,
            onTertiary = colors.onTertiary,
        )
    } else {
        lightColorScheme(
            surface = colors.surface,
            surfaceContainer = colors.surfaceContainer,
            surfaceContainerHigh = colors.surfaceContainerHigh,
            onSurface = colors.onSurface,
            onSurfaceVariant = colors.onSurfaceVariant,
            primary = colors.primary,
            onPrimary = colors.onPrimary,
            primaryContainer = colors.primaryContainer,
            onPrimaryContainer = colors.onPrimaryContainer,
            secondaryContainer = colors.secondaryContainer,
            onSecondaryContainer = colors.onSecondaryContainer,
            tertiaryContainer = colors.tertiaryContainer,
            onTertiaryContainer = colors.onTertiaryContainer,
            outline = colors.outline,
            surfaceContainerLow = colors.surfaceContainerLow,
            surfaceContainerHighest = colors.surfaceContainerHighest,
            secondary = colors.secondary,
            onSecondary = colors.onSecondary,
            tertiary = colors.tertiary,
            onTertiary = colors.onTertiary,
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        LaunchedEffect(themeMode) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val uiModeManager = view.context.getSystemService(UiModeManager::class.java)
                val targetMode = when (themeMode) {
                    ThemeMode.LIGHT -> UiModeManager.MODE_NIGHT_NO
                    ThemeMode.DARK, ThemeMode.AMOLED -> UiModeManager.MODE_NIGHT_YES
                    ThemeMode.SYSTEM -> UiModeManager.MODE_NIGHT_AUTO
                }
                uiModeManager?.setApplicationNightMode(targetMode)
            }
        }
        SideEffect {
            val window = view.context.findActivity()?.window ?: return@SideEffect
            val barColor = colors.surface.toArgb()
            @Suppress("DEPRECATION")
            window.statusBarColor = barColor
            @Suppress("DEPRECATION")
            window.navigationBarColor = barColor
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !dark
            controller.isAppearanceLightNavigationBars = !dark
        }
    }

    CompositionLocalProvider(
        LocalLightningColors provides colors,
        LocalLightningDark provides dark,
        LocalLightningFrostedGlass provides frostedGlass,
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = LightningTypography,
            shapes = LightningShapes,
            content = content,
        )
    }
}

object LightningTheme {
    val colors: LightningColors
        @Composable get() = LocalLightningColors.current
    val isDark: Boolean
        @Composable get() = LocalLightningDark.current
    val frostedGlass: Boolean
        @Composable get() = LocalLightningFrostedGlass.current
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}