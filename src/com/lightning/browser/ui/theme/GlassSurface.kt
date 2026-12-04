package com.lightning.browser.ui.theme

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp

/** Semantic elevation tiers for glassmorphic surfaces, preserving WCAG AA legibility. */
enum class GlassTier {
    /** Grouped list rows, settings items, and secondary tiles. */
    SUBTLE,
    /** Primary content cards, search bars, and tab cards. */
    CARD,
    /** Floating navigation bars, Quick Arc, modal sheets, and overlays. */
    OVERLAY,
}

/**
 * Computes a contrast-safe translucent glass fill color for [tier],
 * optionally tinted by an ambient [accentHint] (e.g. active site favicon).
 */
fun glassFillColor(
    colors: LightningColors,
    isDark: Boolean,
    scrollFactor: Float = 0f,
    accentHint: Color? = null,
    elevated: Boolean = false,
    tier: GlassTier = if (elevated) GlassTier.OVERLAY else GlassTier.CARD,
): Color {
    val clamped = scrollFactor.coerceIn(0f, 1f)
    val base = if (isDark) {
        when (tier) {
            GlassTier.SUBTLE -> lerp(Color(0xFF181920), colors.surfaceContainer, 0.20f)
            GlassTier.CARD -> lerp(Color(0xFF1D1F26), colors.surfaceContainerHigh, 0.24f)
            GlassTier.OVERLAY -> lerp(Color(0xFF22242C), colors.surfaceContainerHighest, 0.28f)
        }
    } else {
        when (tier) {
            GlassTier.SUBTLE -> lerp(Color.White, colors.surfaceContainer, 0.08f)
            GlassTier.CARD -> lerp(Color.White, colors.surfaceContainerHigh, 0.06f)
            GlassTier.OVERLAY -> lerp(Color.White, colors.surfaceContainerHighest, 0.10f)
        }
    }
    val tinted = if (accentHint != null) lerp(base, accentHint, 0.09f) else base
    val baseAlpha = when (tier) {
        GlassTier.SUBTLE -> 0.56f
        GlassTier.CARD -> 0.64f
        GlassTier.OVERLAY -> 0.76f
    }
    val alpha = (baseAlpha + 0.07f * clamped).coerceIn(0.48f, 0.86f)
    return tinted.copy(alpha = alpha)
}

/** Three-stop luminous specular border brush for crisp glass edge definition. */
fun glassBorderBrush(isDark: Boolean, intensity: Float = 1f): Brush {
    val k = intensity.coerceIn(0f, 1.5f)
    return if (isDark) {
        Brush.verticalGradient(
            0f to Color.White.copy(alpha = (0.34f * k).coerceAtMost(0.48f)),
            0.35f to Color.White.copy(alpha = (0.12f * k).coerceAtMost(0.22f)),
            1f to Color.White.copy(alpha = 0.04f * k),
        )
    } else {
        Brush.verticalGradient(
            0f to Color.White.copy(alpha = (0.94f * k).coerceAtMost(0.98f)),
            0.4f to Color.White.copy(alpha = (0.36f * k).coerceAtMost(0.50f)),
            1f to Color.Black.copy(alpha = (0.08f * k).coerceAtMost(0.14f)),
        )
    }
}

/** Subtle diagonal inner sheen brush to give glass panes physical depth. */
fun glassSheenBrush(isDark: Boolean): Brush = if (isDark) {
    Brush.linearGradient(
        listOf(
            Color.White.copy(alpha = 0.08f),
            Color.Transparent,
            Color.Black.copy(alpha = 0.06f),
        ),
    )
} else {
    Brush.linearGradient(
        listOf(
            Color.White.copy(alpha = 0.28f),
            Color.White.copy(alpha = 0.04f),
            Color.Transparent,
        ),
    )
}

/**
 * Applies a smooth, animated glassmorphism surface with luminous rim and optional sheen
 * when [enabled] is true, or falls back cleanly to [fallbackColor] when disabled.
 */
@Composable
fun Modifier.lightningGlass(
    shape: Shape,
    colors: LightningColors,
    isDark: Boolean,
    enabled: Boolean,
    fallbackColor: Color = colors.surfaceContainer,
    accentHint: Color? = null,
    scrollFactor: Float = 0f,
    elevated: Boolean = false,
    tier: GlassTier = if (elevated) GlassTier.OVERLAY else GlassTier.CARD,
): Modifier {
    val targetFill = if (enabled) {
        glassFillColor(colors, isDark, scrollFactor, accentHint, elevated, tier)
    } else {
        fallbackColor
    }
    val fill by animateColorAsState(
        targetValue = targetFill,
        animationSpec = tween(200),
        label = "glassFill",
    )
    val borderIntensity by animateFloatAsState(
        targetValue = if (enabled) 1f + 0.12f * scrollFactor.coerceIn(0f, 1f) else 0f,
        animationSpec = tween(200),
        label = "glassBorder",
    )

    val base = this
        .clip(shape)
        .background(fill, shape)
    return if (borderIntensity > 0.01f) {
        base
            .background(glassSheenBrush(isDark), shape)
            .border(1.dp, glassBorderBrush(isDark, borderIntensity), shape)
    } else {
        base
    }
}
