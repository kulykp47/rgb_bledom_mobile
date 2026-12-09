package com.kulykp47.rgbbledom.ui.theme

import android.os.Build
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.kulykp47.rgbbledom.model.ColorMath
import com.kulykp47.rgbbledom.model.RgbColor
import com.kulykp47.rgbbledom.model.ThemePreference

@Immutable
data class LedAccentState(
    val liveColor: Color = Color(0xFFFF9E2C),
    val brightnessFraction: Float = 0.85f,
    val isPowerOn: Boolean = true,
    val isDarkTheme: Boolean = true,
)

val LocalLedAccent = staticCompositionLocalOf { LedAccentState() }

private val ExpressiveShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(28.dp),
    extraLarge = RoundedCornerShape(34.dp),
)

private fun hslToComposeColor(hue: Float, sat: Float, light: Float): Color {
    val h = ((hue % 360f) + 360f) % 360f
    val s = sat.coerceIn(0f, 1f)
    val l = light.coerceIn(0f, 1f)
    val c = (1f - kotlin.math.abs(2f * l - 1f)) * s
    val x = c * (1f - kotlin.math.abs((h / 60f) % 2f - 1f))
    val m = l - c / 2f
    val (r1, g1, b1) = when {
        h < 60f -> Triple(c, x, 0f)
        h < 120f -> Triple(x, c, 0f)
        h < 180f -> Triple(0f, c, x)
        h < 240f -> Triple(0f, x, c)
        h < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return Color(
        red = (r1 + m).coerceIn(0f, 1f),
        green = (g1 + m).coerceIn(0f, 1f),
        blue = (b1 + m).coerceIn(0f, 1f),
    )
}

/**
 * Generates a high-contrast Material 3 Expressive dark ColorScheme harmonized with the active LED hue.
 */
private fun ledSeedDarkColorScheme(seed: RgbColor): ColorScheme {
    val hsv = ColorMath.rgbToHsv(seed.r, seed.g, seed.b)
    // Keep neutral white LED colors warm-indigo tinted instead of muddy grey
    val hue = if (hsv.s < 0.08f) 232f else hsv.h
    val secHue = (hue + 38f) % 360f
    val tertHue = (hue + 175f) % 360f
    val chroma = if (hsv.s < 0.08f) 0.48f else 0.82f

    val primary = hslToComposeColor(hue, chroma.coerceIn(0.45f, 0.85f), 0.76f)
    val onPrimary = hslToComposeColor(hue, 0.65f, 0.14f)
    val primaryContainer = hslToComposeColor(hue, 0.56f, 0.25f)
    val onPrimaryContainer = hslToComposeColor(hue, 0.88f, 0.91f)

    val secondary = hslToComposeColor(secHue, 0.36f, 0.76f)
    val onSecondary = hslToComposeColor(secHue, 0.40f, 0.15f)
    val secondaryContainer = hslToComposeColor(secHue, 0.26f, 0.24f)
    val onSecondaryContainer = hslToComposeColor(secHue, 0.55f, 0.90f)

    val tertiary = hslToComposeColor(tertHue, 0.58f, 0.74f)
    val onTertiary = hslToComposeColor(tertHue, 0.60f, 0.14f)
    val tertiaryContainer = hslToComposeColor(tertHue, 0.42f, 0.23f)
    val onTertiaryContainer = hslToComposeColor(tertHue, 0.75f, 0.90f)

    val surfaceLowest = hslToComposeColor(hue, 0.16f, 0.055f)
    val surface = hslToComposeColor(hue, 0.16f, 0.078f)
    val surfaceLow = hslToComposeColor(hue, 0.16f, 0.105f)
    val surfaceContainer = hslToComposeColor(hue, 0.16f, 0.132f)
    val surfaceHigh = hslToComposeColor(hue, 0.16f, 0.165f)
    val surfaceHighest = hslToComposeColor(hue, 0.17f, 0.205f)

    return darkColorScheme(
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
        background = surface,
        onBackground = Color(0xFFF1F2F7),
        surface = surface,
        onSurface = Color(0xFFF1F2F7),
        surfaceVariant = surfaceHigh,
        onSurfaceVariant = Color(0xFFC3C6D4),
        surfaceContainerLowest = surfaceLowest,
        surfaceContainerLow = surfaceLow,
        surfaceContainer = surfaceContainer,
        surfaceContainerHigh = surfaceHigh,
        surfaceContainerHighest = surfaceHighest,
        outline = Color(0xFF8C90A0),
        outlineVariant = Color(0xFF3E4252),
        error = Color(0xFFFFB4AB),
        onError = Color(0xFF690005),
        errorContainer = Color(0xFF93000A),
        onErrorContainer = Color(0xFFFFDAD6),
    )
}

/**
 * Generates an expressive Material 3 Expressive light ColorScheme (with saturated onContainer tone ~30).
 */
private fun ledSeedLightColorScheme(seed: RgbColor): ColorScheme {
    val hsv = ColorMath.rgbToHsv(seed.r, seed.g, seed.b)
    val hue = if (hsv.s < 0.08f) 232f else hsv.h
    val secHue = (hue + 38f) % 360f
    val tertHue = (hue + 175f) % 360f
    val chroma = if (hsv.s < 0.08f) 0.50f else 0.78f

    val primary = hslToComposeColor(hue, chroma, 0.38f)
    val onPrimary = Color.White
    val primaryContainer = hslToComposeColor(hue, 0.80f, 0.90f)
    val onPrimaryContainer = hslToComposeColor(hue, 0.72f, 0.24f)

    val secondary = hslToComposeColor(secHue, 0.34f, 0.40f)
    val onSecondary = Color.White
    val secondaryContainer = hslToComposeColor(secHue, 0.48f, 0.90f)
    val onSecondaryContainer = hslToComposeColor(secHue, 0.45f, 0.25f)

    val tertiary = hslToComposeColor(tertHue, 0.55f, 0.37f)
    val onTertiary = Color.White
    val tertiaryContainer = hslToComposeColor(tertHue, 0.65f, 0.90f)
    val onTertiaryContainer = hslToComposeColor(tertHue, 0.65f, 0.24f)

    val surfaceLowest = Color(0xFFFFFFFF)
    val surface = hslToComposeColor(hue, 0.25f, 0.975f)
    val surfaceLow = hslToComposeColor(hue, 0.25f, 0.955f)
    val surfaceContainer = hslToComposeColor(hue, 0.24f, 0.932f)
    val surfaceHigh = hslToComposeColor(hue, 0.22f, 0.908f)
    val surfaceHighest = hslToComposeColor(hue, 0.20f, 0.880f)

    return lightColorScheme(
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
        background = surface,
        onBackground = Color(0xFF191B22),
        surface = surface,
        onSurface = Color(0xFF191B22),
        surfaceVariant = surfaceHigh,
        onSurfaceVariant = Color(0xFF454856),
        surfaceContainerLowest = surfaceLowest,
        surfaceContainerLow = surfaceLow,
        surfaceContainer = surfaceContainer,
        surfaceContainerHigh = surfaceHigh,
        surfaceContainerHighest = surfaceHighest,
        outline = Color(0xFF747786),
        outlineVariant = Color(0xFFC5C7D5),
        error = Color(0xFFBA1A1A),
        onError = Color.White,
        errorContainer = Color(0xFFFFDAD6),
        onErrorContainer = Color(0xFF410002),
    )
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RgbBledomTheme(
    seedRgb: RgbColor,
    liveRgb: RgbColor,
    brightnessPercent: Int,
    isPowerOn: Boolean,
    themePreference: ThemePreference,
    useSystemDynamicColor: Boolean,
    content: @Composable () -> Unit,
) {
    val systemDark = isSystemInDarkTheme()
    val darkTheme = when (themePreference) {
        ThemePreference.DARK -> true
        ThemePreference.LIGHT -> false
        ThemePreference.SYSTEM -> systemDark
    }

    val context = LocalContext.current
    val targetScheme = when {
        useSystemDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
        darkTheme -> ledSeedDarkColorScheme(seedRgb)
        else -> ledSeedLightColorScheme(seedRgb)
    }

    val motionScheme = MotionScheme.expressive()
    val colorSpec = motionScheme.defaultEffectsSpec<Color>()

    val primary by animateColorAsState(targetScheme.primary, colorSpec, label = "primary")
    val onPrimary by animateColorAsState(targetScheme.onPrimary, colorSpec, label = "onPrimary")
    val primaryContainer by animateColorAsState(targetScheme.primaryContainer, colorSpec, label = "primaryContainer")
    val onPrimaryContainer by animateColorAsState(targetScheme.onPrimaryContainer, colorSpec, label = "onPrimaryContainer")
    val secondaryContainer by animateColorAsState(targetScheme.secondaryContainer, colorSpec, label = "secondaryContainer")
    val onSecondaryContainer by animateColorAsState(targetScheme.onSecondaryContainer, colorSpec, label = "onSecondaryContainer")
    val tertiary by animateColorAsState(targetScheme.tertiary, colorSpec, label = "tertiary")
    val surface by animateColorAsState(targetScheme.surface, colorSpec, label = "surface")
    val surfaceContainer by animateColorAsState(targetScheme.surfaceContainer, colorSpec, label = "surfaceContainer")
    val surfaceContainerHigh by animateColorAsState(targetScheme.surfaceContainerHigh, colorSpec, label = "surfaceContainerHigh")

    val animatedScheme = targetScheme.copy(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = primaryContainer,
        onPrimaryContainer = onPrimaryContainer,
        secondaryContainer = secondaryContainer,
        onSecondaryContainer = onSecondaryContainer,
        tertiary = tertiary,
        background = surface,
        surface = surface,
        surfaceContainer = surfaceContainer,
        surfaceContainerHigh = surfaceContainerHigh,
    )

    val rawLiveColor = Color(
        red = liveRgb.r.coerceIn(0, 255),
        green = liveRgb.g.coerceIn(0, 255),
        blue = liveRgb.b.coerceIn(0, 255),
    )
    val accent = LedAccentState(
        liveColor = rawLiveColor,
        brightnessFraction = if (isPowerOn) (brightnessPercent.coerceIn(1, 100) / 100f) else 0f,
        isPowerOn = isPowerOn,
        isDarkTheme = darkTheme,
    )

    CompositionLocalProvider(LocalLedAccent provides accent) {
        MaterialExpressiveTheme(
            colorScheme = animatedScheme,
            motionScheme = motionScheme,
            shapes = ExpressiveShapes,
            typography = RgbBledomTypography,
            content = content,
        )
    }
}

fun Color.contrastContentColor(): Color {
    val luminance = 0.299f * red + 0.587f * green + 0.114f * blue
    return if (luminance > 0.58f) Color(0xFF14161D) else Color(0xFFFFFFFF)
}

fun Color.softTint(amount: Float, onto: Color): Color = lerp(onto, this, amount.coerceIn(0f, 1f))
