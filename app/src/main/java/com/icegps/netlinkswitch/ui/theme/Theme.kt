package com.icegps.netlinkswitch.ui.theme

import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

private val LightColors = lightColorScheme(
    primary = Color(0xFF0B6E6A),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFB7EBE6),
    onPrimaryContainer = Color(0xFF00201E),
    secondary = Color(0xFF4A6070),
    secondaryContainer = Color(0xFFD3E4F1),
    onSecondaryContainer = Color(0xFF071E2B),
    tertiary = Color(0xFF8A4F2B),
    tertiaryContainer = Color(0xFFFFDBC8),
    onTertiaryContainer = Color(0xFF321200),
    background = Color(0xFFF4F7F7),
    surface = Color(0xFFF7FBFA),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFF8ED4CE),
    onPrimary = Color(0xFF003734),
    primaryContainer = Color(0xFF00504C),
    onPrimaryContainer = Color(0xFFB7EBE6),
    secondary = Color(0xFFB4CAD8),
    secondaryContainer = Color(0xFF334956),
    onSecondaryContainer = Color(0xFFD3E4F1),
    tertiary = Color(0xFFFFB68A),
    tertiaryContainer = Color(0xFF6D390F),
    onTertiaryContainer = Color(0xFFFFDBC8),
)

@Composable
fun NetLinkTheme(content: @Composable () -> Unit) {
    val dark = isSystemInDarkTheme()
    val context = LocalContext.current
    val dynamic = Build.VERSION.SDK_INT >= 31
    val scheme = when {
        dynamic && dark -> dynamicDarkColorScheme(context)
        dynamic -> dynamicLightColorScheme(context)
        dark -> DarkColors
        else -> LightColors
    }
    MaterialTheme(colorScheme = scheme, content = content)
}
