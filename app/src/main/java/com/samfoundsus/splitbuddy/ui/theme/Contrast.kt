package com.samfoundsus.splitbuddy.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import kotlin.math.max
import kotlin.math.min

enum class ContrastLevel(
    val key: String,
    val label: String,
    val subtitle: String
) {
    DEFAULT(
        key = "default",
        label = "Default",
        subtitle = "Balanced colors and surfaces"
    ),
    MEDIUM(
        key = "medium",
        label = "Medium",
        subtitle = "Clearer text, outlines and cards"
    ),
    HIGH(
        key = "high",
        label = "High",
        subtitle = "Maximum readability and borders"
    );

    companion object {
        fun fromKey(key: String?): ContrastLevel =
            entries.firstOrNull { it.key.equals(key, ignoreCase = true) } ?: DEFAULT
    }
}

/**
 * WCAG 2.1 contrast ratio between two opaque colors (1.0 to 21.0).
 */
fun contrastRatio(foreground: Color, background: Color): Double {
    val l1 = foreground.luminance().toDouble()
    val l2 = background.luminance().toDouble()
    val lighter = max(l1, l2)
    val darker = min(l1, l2)
    return (lighter + 0.05) / (darker + 0.05)
}

/**
 * Ensures [foreground] meets at least [minRatio] against [background] by stepping toward
 * pure white or pure black (whichever yields higher contrast) until the threshold is satisfied.
 */
fun ensureContrast(
    foreground: Color,
    background: Color,
    minRatio: Double
): Color {
    if (contrastRatio(foreground, background) >= minRatio) return foreground
    val whiteRatio = contrastRatio(Color.White, background)
    val blackRatio = contrastRatio(Color.Black, background)
    val target = if (whiteRatio >= blackRatio) Color.White else Color.Black

    var low = 0f
    var high = 1f
    var best = target
    repeat(16) {
        val mid = (low + high) * 0.5f
        val candidate = lerp(foreground, target, mid)
        if (contrastRatio(candidate, background) >= minRatio) {
            best = candidate
            high = mid
        } else {
            low = mid
        }
    }
    return best
}

/**
 * Applies app-controlled contrast enhancement independently of system contrast settings
 * so Default, Medium, and High work identically on Android 13 and newer/older devices.
 */
fun applyContrastLevel(
    base: ColorScheme,
    level: ContrastLevel,
    isDark: Boolean
): ColorScheme {
    val textBoost = when (level) {
        ContrastLevel.DEFAULT -> 0f
        ContrastLevel.MEDIUM -> 0.42f
        ContrastLevel.HIGH -> 0.85f
    }
    val outlineBoost = when (level) {
        ContrastLevel.DEFAULT -> 0f
        ContrastLevel.MEDIUM -> 0.45f
        ContrastLevel.HIGH -> 0.88f
    }
    val minTextRatio = when (level) {
        ContrastLevel.DEFAULT -> 4.5
        ContrastLevel.MEDIUM -> 6.0
        ContrastLevel.HIGH -> 8.5
    }
    val minMutedTextRatio = when (level) {
        ContrastLevel.DEFAULT -> 4.5
        ContrastLevel.MEDIUM -> 5.5
        ContrastLevel.HIGH -> 7.5
    }
    val minOutlineRatio = when (level) {
        ContrastLevel.DEFAULT -> 3.0
        ContrastLevel.MEDIUM -> 4.0
        ContrastLevel.HIGH -> 5.5
    }

    val extremeFg = if (isDark) Color.White else Color.Black
    val extremeBg = if (isDark) Color.Black else Color.White

    // Increase container separation for Medium/High while keeping calm tonal hierarchy
    val background = when (level) {
        ContrastLevel.DEFAULT -> base.background
        ContrastLevel.MEDIUM -> lerp(base.background, extremeBg, if (isDark) 0.35f else 0.12f)
        ContrastLevel.HIGH -> lerp(base.background, extremeBg, if (isDark) 0.72f else 0.35f)
    }
    val surface = when (level) {
        ContrastLevel.DEFAULT -> base.surface
        ContrastLevel.MEDIUM -> lerp(base.surface, extremeBg, if (isDark) 0.35f else 0.12f)
        ContrastLevel.HIGH -> lerp(base.surface, extremeBg, if (isDark) 0.72f else 0.35f)
    }
    val surfaceContainerLowest = when (level) {
        ContrastLevel.DEFAULT -> base.surfaceContainerLowest
        ContrastLevel.MEDIUM -> lerp(base.surfaceContainerLowest, extremeBg, 0.35f)
        ContrastLevel.HIGH -> extremeBg
    }
    val surfaceContainerLow = when (level) {
        ContrastLevel.DEFAULT -> base.surfaceContainerLow
        ContrastLevel.MEDIUM -> lerp(base.surfaceContainerLow, extremeFg, if (isDark) 0.04f else 0.02f)
        ContrastLevel.HIGH -> lerp(base.surfaceContainerLow, extremeFg, if (isDark) 0.08f else 0.04f)
    }
    val surfaceContainer = when (level) {
        ContrastLevel.DEFAULT -> base.surfaceContainer
        ContrastLevel.MEDIUM -> lerp(base.surfaceContainer, extremeFg, if (isDark) 0.06f else 0.03f)
        ContrastLevel.HIGH -> lerp(base.surfaceContainer, extremeFg, if (isDark) 0.11f else 0.05f)
    }
    val surfaceContainerHigh = when (level) {
        ContrastLevel.DEFAULT -> base.surfaceContainerHigh
        ContrastLevel.MEDIUM -> lerp(base.surfaceContainerHigh, extremeFg, if (isDark) 0.08f else 0.04f)
        ContrastLevel.HIGH -> lerp(base.surfaceContainerHigh, extremeFg, if (isDark) 0.14f else 0.07f)
    }
    val surfaceContainerHighest = when (level) {
        ContrastLevel.DEFAULT -> base.surfaceContainerHighest
        ContrastLevel.MEDIUM -> lerp(base.surfaceContainerHighest, extremeFg, if (isDark) 0.10f else 0.05f)
        ContrastLevel.HIGH -> lerp(base.surfaceContainerHighest, extremeFg, if (isDark) 0.18f else 0.09f)
    }

    val rawOnSurface = lerp(base.onSurface, extremeFg, textBoost)
    val onSurface = ensureContrast(rawOnSurface, surfaceContainerHigh, minTextRatio)
        .let { ensureContrast(it, surface, minTextRatio) }
    val onBackground = ensureContrast(lerp(base.onBackground, extremeFg, textBoost), background, minTextRatio)

    val rawOnSurfaceVariant = lerp(base.onSurfaceVariant, extremeFg, textBoost)
    val onSurfaceVariant = ensureContrast(rawOnSurfaceVariant, surfaceContainerHigh, minMutedTextRatio)
        .let { ensureContrast(it, surfaceContainerLow, minMutedTextRatio) }
        .let { ensureContrast(it, surface, minMutedTextRatio) }

    val primary = ensureContrast(
        lerp(base.primary, if (isDark) Color.White else Color.Black, textBoost * 0.35f),
        surfaceContainerLow,
        if (level == ContrastLevel.HIGH) 6.0 else 4.5
    ).let {
        ensureContrast(it, surface, if (level == ContrastLevel.HIGH) 6.0 else 4.5)
    }
    val onPrimary = ensureContrast(
        lerp(base.onPrimary, if (primary.luminance() > 0.45f) Color.Black else Color.White, textBoost * 0.6f),
        primary,
        if (level == ContrastLevel.HIGH) 7.0 else 4.5
    )

    val primaryContainer = when (level) {
        ContrastLevel.DEFAULT -> base.primaryContainer
        ContrastLevel.MEDIUM -> lerp(base.primaryContainer, if (isDark) primary else base.onPrimaryContainer, 0.08f)
        ContrastLevel.HIGH -> lerp(base.primaryContainer, if (isDark) Color.Black else Color.White, 0.12f)
    }
    val onPrimaryContainer = ensureContrast(
        lerp(base.onPrimaryContainer, extremeFg, textBoost * 0.7f),
        primaryContainer,
        minTextRatio
    )

    val secondary = ensureContrast(
        lerp(base.secondary, extremeFg, textBoost * 0.3f),
        surface,
        4.5
    )
    val onSecondary = ensureContrast(base.onSecondary, secondary, 4.5)
    val secondaryContainer = base.secondaryContainer
    val onSecondaryContainer = ensureContrast(
        lerp(base.onSecondaryContainer, extremeFg, textBoost * 0.7f),
        secondaryContainer,
        minTextRatio
    )

    val tertiary = ensureContrast(
        lerp(base.tertiary, extremeFg, textBoost * 0.3f),
        surface,
        4.5
    )
    val onTertiary = ensureContrast(base.onTertiary, tertiary, 4.5)
    val tertiaryContainer = base.tertiaryContainer
    val onTertiaryContainer = ensureContrast(
        lerp(base.onTertiaryContainer, extremeFg, textBoost * 0.7f),
        tertiaryContainer,
        minTextRatio
    )

    val error = ensureContrast(
        lerp(base.error, if (isDark) Color.White else Color.Black, textBoost * 0.25f),
        surfaceContainerLow,
        4.5
    )
    val onError = ensureContrast(base.onError, error, 4.5)
    val errorContainer = base.errorContainer
    val onErrorContainer = ensureContrast(
        lerp(base.onErrorContainer, extremeFg, textBoost * 0.6f),
        errorContainer,
        minTextRatio
    )

    val rawOutline = lerp(base.outline, extremeFg, outlineBoost)
    val outline = ensureContrast(rawOutline, surfaceContainerLow, minOutlineRatio)
        .let { ensureContrast(it, surface, minOutlineRatio) }

    val outlineVariant = when (level) {
        ContrastLevel.DEFAULT -> base.outlineVariant
        ContrastLevel.MEDIUM -> ensureContrast(lerp(base.outlineVariant, outline, 0.55f), surfaceContainerLow, 3.0)
        ContrastLevel.HIGH -> ensureContrast(lerp(base.outlineVariant, extremeFg, 0.65f), surfaceContainerLow, 4.5)
    }

    return base.copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondary = secondary,
        onSecondary = onSecondary,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        tertiary = tertiary,
        onTertiary = onTertiary,
        tertiaryContainer = tertiaryContainer,
        onTertiaryContainer = onTertiaryContainer,
        error = error,
        onError = onError,
        errorContainer = errorContainer,
        onErrorContainer = onErrorContainer,
        background = background,
        onBackground = onBackground,
        surface = surface,
        onSurface = onSurface,
        onSurfaceVariant = onSurfaceVariant,
        outline = outline,
        outlineVariant = outlineVariant,
        surfaceContainerLowest = surfaceContainerLowest,
        surfaceContainerLow = surfaceContainerLow,
        surfaceContainer = surfaceContainer,
        surfaceContainerHigh = surfaceContainerHigh,
        surfaceContainerHighest = surfaceContainerHighest
    )
}
