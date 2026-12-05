package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import com.example.data.model.AppLanguage
import com.example.data.model.AppTextSize
import com.example.data.model.AppThemeMode
import com.example.data.model.UserSettings

data class AccessibilityUiConfig(
    val textSize: AppTextSize = AppTextSize.NORMAL,
    val highContrast: Boolean = false,
    val reducedMotion: Boolean = false,
    val simplifiedInterface: Boolean = false,
    val voiceAssistantEnabled: Boolean = true,
    val spokenNotificationsEnabled: Boolean = false,
    val soundEnabled: Boolean = true,
    val use24HourTime: Boolean = false,
    val dateFormatPattern: String = "dd MMM yyyy",
    val language: AppLanguage = AppLanguage.ENGLISH
) {
    companion object {
        fun fromUserSettings(settings: UserSettings): AccessibilityUiConfig = AccessibilityUiConfig(
            textSize = settings.parsedTextSize,
            highContrast = settings.highContrast,
            reducedMotion = settings.reducedMotion,
            simplifiedInterface = settings.simplifiedInterface,
            voiceAssistantEnabled = settings.voiceAssistantEnabled,
            spokenNotificationsEnabled = settings.spokenNotificationsEnabled,
            soundEnabled = settings.soundEnabled,
            use24HourTime = settings.use24HourTime,
            dateFormatPattern = settings.dateFormatPattern.ifBlank { "dd MMM yyyy" },
            language = settings.parsedLanguage
        )
    }
}

val LocalAccessibilityPreferences = compositionLocalOf { AccessibilityUiConfig() }

private val MemoryBridgeLightColorScheme = lightColorScheme(
    primary = TealPrimaryLight,
    onPrimary = OnTealPrimaryLight,
    primaryContainer = AquaContainerLight,
    onPrimaryContainer = OnAquaContainerLight,
    secondary = SerenityBlueSecondaryLight,
    onSecondary = OnSerenityBlueLight,
    secondaryContainer = SkyMistContainerLight,
    onSecondaryContainer = OnSkyMistContainerLight,
    tertiary = MintTealTertiaryLight,
    onTertiary = OnMintTealTertiaryLight,
    tertiaryContainer = SeafoamContainerLight,
    onTertiaryContainer = OnSeafoamContainerLight,
    background = PureWhiteBackground,
    onBackground = DeepSlateInk,
    surface = PureWhiteBackground,
    onSurface = DeepSlateInk,
    surfaceVariant = SoftCloudSurfaceVariant,
    onSurfaceVariant = SlateMuted,
    surfaceContainerLowest = PureWhiteBackground,
    surfaceContainerLow = SoftCoolMistCard,
    surfaceContainer = SoftCoolMistCard,
    surfaceContainerHigh = SoftCloudSurfaceVariant,
    outline = IceDividerOutline,
    outlineVariant = IceSubtleOutline,
    error = AccessibleRedErrorLight,
    onError = OnAccessibleRedLight,
    errorContainer = SoftErrorContainerLight,
    onErrorContainer = OnSoftErrorContainerLight
)

private val MemoryBridgeDarkColorScheme = darkColorScheme(
    primary = TealPrimaryDark,
    onPrimary = OnTealPrimaryDark,
    primaryContainer = AquaContainerDark,
    onPrimaryContainer = OnAquaContainerDark,
    secondary = SerenityBlueSecondaryDark,
    onSecondary = OnSerenityBlueDark,
    secondaryContainer = SkyMistContainerDark,
    onSecondaryContainer = OnSkyMistContainerDark,
    tertiary = MintTealTertiaryDark,
    onTertiary = OnMintTealTertiaryDark,
    tertiaryContainer = SeafoamContainerDark,
    onTertiaryContainer = OnSeafoamContainerDark,
    background = NightSlateBackground,
    onBackground = NightInk,
    surface = NightSlateBackground,
    onSurface = NightInk,
    surfaceVariant = NightSurfaceVariant,
    onSurfaceVariant = NightMuted,
    surfaceContainerLowest = NightSlateBackground,
    surfaceContainerLow = NightCardSurface,
    surfaceContainer = NightCardSurface,
    surfaceContainerHigh = NightSurfaceVariant,
    outline = NightOutline,
    outlineVariant = NightOutlineVariant,
    error = AccessibleRedErrorDark,
    onError = OnAccessibleRedDark,
    errorContainer = SoftErrorContainerDark,
    onErrorContainer = OnSoftErrorContainerDark
)

private val MemoryBridgeHighContrastLightColorScheme = lightColorScheme(
    primary = HcLightPrimary,
    onPrimary = HcLightOnPrimary,
    primaryContainer = HcLightPrimaryContainer,
    onPrimaryContainer = HcLightOnPrimaryContainer,
    secondary = HcLightSecondary,
    onSecondary = HcLightOnSecondary,
    secondaryContainer = HcLightSecondaryContainer,
    onSecondaryContainer = HcLightOnSecondaryContainer,
    tertiary = HcLightTertiary,
    onTertiary = HcLightOnPrimary,
    tertiaryContainer = SeafoamContainerLight,
    onTertiaryContainer = HcLightOnBackground,
    background = HcLightBackground,
    onBackground = HcLightOnBackground,
    surface = HcLightBackground,
    onSurface = HcLightOnBackground,
    surfaceVariant = HcLightSurfaceVariant,
    onSurfaceVariant = HcLightOnSurfaceVariant,
    surfaceContainerLowest = HcLightBackground,
    surfaceContainerLow = HcLightBackground,
    surfaceContainer = HcLightSurfaceVariant,
    surfaceContainerHigh = HcLightSurfaceVariant,
    outline = HcLightOutline,
    outlineVariant = HcLightOutline,
    error = HcLightError,
    onError = HcLightOnPrimary,
    errorContainer = HcLightErrorContainer,
    onErrorContainer = HcLightOnErrorContainer
)

private val MemoryBridgeHighContrastDarkColorScheme = darkColorScheme(
    primary = HcDarkPrimary,
    onPrimary = HcDarkOnPrimary,
    primaryContainer = HcDarkPrimaryContainer,
    onPrimaryContainer = HcDarkOnPrimaryContainer,
    secondary = HcDarkSecondary,
    onSecondary = HcDarkOnSecondary,
    secondaryContainer = HcDarkSecondaryContainer,
    onSecondaryContainer = HcDarkOnSecondaryContainer,
    tertiary = HcDarkTertiary,
    onTertiary = HcDarkOnPrimary,
    tertiaryContainer = SeafoamContainerDark,
    onTertiaryContainer = HcDarkOnBackground,
    background = HcDarkBackground,
    onBackground = HcDarkOnBackground,
    surface = HcDarkBackground,
    onSurface = HcDarkOnBackground,
    surfaceVariant = HcDarkSurfaceVariant,
    onSurfaceVariant = HcDarkOnSurfaceVariant,
    surfaceContainerLowest = HcDarkBackground,
    surfaceContainerLow = HcDarkSurfaceCard,
    surfaceContainer = HcDarkSurfaceCard,
    surfaceContainerHigh = HcDarkSurfaceVariant,
    outline = HcDarkOutline,
    outlineVariant = HcDarkOutline,
    error = HcDarkError,
    onError = HcDarkOnError,
    errorContainer = HcDarkErrorContainer,
    onErrorContainer = HcDarkOnErrorContainer
)

val MemoryBridgeShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun MemoryBridgeTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    themeMode: AppThemeMode? = null,
    accessibilityConfig: AccessibilityUiConfig = AccessibilityUiConfig(),
    content: @Composable () -> Unit
) {
    val resolvedDark = when (themeMode) {
        AppThemeMode.LIGHT -> false
        AppThemeMode.DARK -> true
        AppThemeMode.SYSTEM, null -> darkTheme
    }
    val colorScheme = when {
        accessibilityConfig.highContrast && resolvedDark -> MemoryBridgeHighContrastDarkColorScheme
        accessibilityConfig.highContrast && !resolvedDark -> MemoryBridgeHighContrastLightColorScheme
        resolvedDark -> MemoryBridgeDarkColorScheme
        else -> MemoryBridgeLightColorScheme
    }

    val baseDensity = LocalDensity.current
    val scaledDensity = Density(
        density = baseDensity.density,
        fontScale = (baseDensity.fontScale * accessibilityConfig.textSize.scaleFactor).coerceIn(0.85f, 2.0f)
    )

    CompositionLocalProvider(
        LocalDensity provides scaledDensity,
        LocalAccessibilityPreferences provides accessibilityConfig
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = MemoryBridgeTypography,
            shapes = MemoryBridgeShapes,
            content = content
        )
    }
}
