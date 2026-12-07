package com.v2ray.ang.ui.mobile.compose

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.v2ray.ang.AppConfig
import com.v2ray.ang.handler.AppNotificationManager
import com.v2ray.ang.handler.MmkvManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private val LightColor = lightColorScheme(
    primary = Color(0xFF8A2946), // Wine
    onPrimary = Color(0xFFFFFFFF), // White
    primaryContainer = Color(0xFFF7D9E2), // Pale Rose
    onPrimaryContainer = Color(0xFF3B0A1B), // Deep Wine
    secondary = Color(0xFFA97328), // Bronze
    onSecondary = Color(0xFFFFFFFF), // White
    secondaryContainer = Color(0xFFF8E6CB), // Champagne
    onSecondaryContainer = Color(0xFF3A2600), // Deep Bronze
    tertiary = Color(0xFF4C6B8A), // Ice Blue
    onTertiary = Color(0xFFFFFFFF), // White
    tertiaryContainer = Color(0xFFD8E9FA), // Pale Blue
    onTertiaryContainer = Color(0xFF0A2438), // Deep Blue
    error = Color(0xFFBA1A1A), // Red
    errorContainer = Color(0xFFFFDAD6), // Light Red
    onError = Color(0xFFFFFFFF), // White
    onErrorContainer = Color(0xFF410002), // Dark Red
    background = Color(0xFFFBF6F5), // Warm Pearl
    onBackground = Color(0xFF211A1E), // Near Black
    surface = Color(0xFFFFFBFA), // Warm White
    onSurface = Color(0xFF211A1E), // Near Black
    surfaceVariant = Color(0xFFEADFE3), // Muted Mauve
    onSurfaceVariant = Color(0xFF5C5058), // Gray Mauve
    outline = Color(0xFF8B7C86), // Mauve Gray
    outlineVariant = Color(0xFFE0D2D8), // Pale Mauve
    inverseSurface = Color(0xFF362F33), // Deep Gray
    inverseOnSurface = Color(0xFFF9EFF1), // Pearl
    inversePrimary = Color(0xFFE7C9A9), // Champagne
    scrim = Color(0xFF000000), // Black
    surfaceTint = Color(0xFF8A2946), // Wine
    surfaceContainerLowest = Color(0xFFFFFFFF), // White
    surfaceContainerLow = Color(0xFFF9F0F1), // Pearl
    surfaceContainer = Color(0xFFF5EAEC), // Pearl Mauve
    surfaceContainerHigh = Color(0xFFF0E3E6), // Mauve
    surfaceContainerHighest = Color(0xFFEADCE0), // Deep Mauve
)

private val DarkColor = darkColorScheme(
    primary = Color(0xFFE7C9A9), // Champagne
    onPrimary = Color(0xFF2A1B10), // Espresso
    primaryContainer = Color(0xFF3A2A3F), // Deep Plum
    onPrimaryContainer = Color(0xFFF6E7D8), // Cream
    secondary = Color(0xFFE9A0B4), // Rose
    onSecondary = Color(0xFF3A1020), // Deep Rose
    secondaryContainer = Color(0xFF4A2233), // Wine Plum
    onSecondaryContainer = Color(0xFFFFD9E2), // Blush
    tertiary = Color(0xFF9DC6E8), // Ice Blue
    onTertiary = Color(0xFF082033), // Deep Blue
    tertiaryContainer = Color(0xFF23405A), // Deep Ice
    onTertiaryContainer = Color(0xFFD6EBFF), // Pale Ice
    error = Color(0xFFFFB4AB), // Light Red
    errorContainer = Color(0xFF93000A), // Dark Red
    onError = Color(0xFF690005), // Deep Red
    onErrorContainer = Color(0xFFFFDAD6), // Light Red
    background = Color(0xFF08060C), // Ink
    onBackground = Color(0xFFF2E9EF), // Pearl
    surface = Color(0xFF0F0A14), // Deep Plum
    onSurface = Color(0xFFF2E9EF), // Pearl
    surfaceVariant = Color(0xFF2A2230), // Mauve Shadow
    onSurfaceVariant = Color(0xFFC6B8C6), // Dusty Mauve
    outline = Color(0xFF8E7F90), // Mauve Gray
    outlineVariant = Color(0xFF3A3140), // Dark Mauve
    inverseSurface = Color(0xFFF2E9EF), // Pearl
    inverseOnSurface = Color(0xFF0F0A14), // Deep Plum
    inversePrimary = Color(0xFF8A2946), // Wine
    scrim = Color(0xFF000000), // Black
    surfaceTint = Color(0xFFE7C9A9), // Champagne
    surfaceContainerLowest = Color(0xFF060409), // Ink
    surfaceContainerLow = Color(0xFF120D18), // Deep Plum
    surfaceContainer = Color(0xFF17111D), // Plum
    surfaceContainerHigh = Color(0xFF201826), // Lifted Plum
    surfaceContainerHighest = Color(0xFF2B2133), // High Plum
)

private val LuxeTypography = Typography().let { base ->
    base.copy(
        headlineSmall = base.headlineSmall.copy(
            fontFamily = FontFamily.Serif,
            letterSpacing = 0.4.sp
        ),
        titleLarge = base.titleLarge.copy(
            fontFamily = FontFamily.Serif,
            letterSpacing = 0.6.sp
        ),
        titleMedium = base.titleMedium.copy(
            fontFamily = FontFamily.Serif,
            letterSpacing = 0.4.sp
        )
    )
}

// Semantic Colors
val colorPing = Color(0xFF009966) // Green
val colorPingRed = Color(0xFFFF0099) // Pink Red
val colorConfigType = Color(0xFFf97910) // Orange
val colorFabActive = Color(0xFFf97910) // Orange
val colorFabInactiveLight = Color(0xFF9C9C9C) // Gray
val colorFabInactiveDark = Color(0xFF646464) // Dark Gray
val dividerColorLight = Color(0xFFE0E0E0) // Light Gray
val dividerColorDark = Color(0xFF424242) // Dark Gray

object ThemeManager {
    private val _themeMode = MutableStateFlow(
        MmkvManager.decodeSettingsString(AppConfig.PREF_UI_MODE_NIGHT, "0") ?: "0"
    )
    val themeMode: StateFlow<String> = _themeMode.asStateFlow()

    private val _dynamicColorEnabled = MutableStateFlow(
        MmkvManager.decodeSettingsBool(AppConfig.PREF_DYNAMIC_COLOR, false)
    )
    val dynamicColorEnabled: StateFlow<Boolean> = _dynamicColorEnabled.asStateFlow()

    fun setThemeMode(mode: String) {
        MmkvManager.encodeSettings(AppConfig.PREF_UI_MODE_NIGHT, mode)
        _themeMode.value = mode
    }

    fun setDynamicColorEnabled(enabled: Boolean) {
        MmkvManager.encodeSettings(AppConfig.PREF_DYNAMIC_COLOR, enabled)
        _dynamicColorEnabled.value = enabled
    }

    fun refresh() {
        _themeMode.value =
            MmkvManager.decodeSettingsString(AppConfig.PREF_UI_MODE_NIGHT, "0") ?: "0"
        _dynamicColorEnabled.value =
            MmkvManager.decodeSettingsBool(AppConfig.PREF_DYNAMIC_COLOR, false)
    }
}

@Composable
fun resolveDarkTheme(): Boolean {
    val mode by ThemeManager.themeMode.collectAsState()
    return when (mode) {
        "1" -> false
        "2" -> true
        else -> isSystemInDarkTheme()
    }
}

val LocalDarkTheme = compositionLocalOf { false }

@Composable
fun AppTheme(
    darkTheme: Boolean = resolveDarkTheme(),
    content: @Composable () -> Unit
) {
    val dynamicColor by ThemeManager.dynamicColorEnabled.collectAsState()
    val context = LocalContext.current
    val colorScheme = when {
        dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        darkTheme -> DarkColor
        else -> LightColor
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context as? Activity ?: return@SideEffect
            val window = activity.window
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    CompositionLocalProvider(
        LocalDarkTheme provides darkTheme,
        LocalAppNotification provides AppNotificationManager
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = LuxeTypography
        ) {
            Box(modifier = Modifier.fillMaxSize()) {
                AppNotificationBridge()
                content()
            }
        }
    }
}
