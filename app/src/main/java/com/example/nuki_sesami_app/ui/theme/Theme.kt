package com.example.nuki_sesami_app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext

@Immutable
data class SesamiSemanticColors(
    val actionOpen: Color,
    val onActionOpen: Color,
    val actionClose: Color,
    val onActionClose: Color,
    val statusOk: Color,
    val statusOkContainer: Color,
    val onStatusOkContainer: Color,
    val statusWarn: Color,
    val statusWarnContainer: Color,
    val onStatusWarnContainer: Color,
    val statusError: Color,
    val statusErrorContainer: Color,
    val onStatusErrorContainer: Color,
    val cardBorder: Color,
    val tileBackground: Color
)

private val LightSemanticColors = SesamiSemanticColors(
    actionOpen = Blue600,
    onActionOpen = Color.White,
    actionClose = Red600,
    onActionClose = Color.White,
    statusOk = Green600,
    statusOkContainer = Green100,
    onStatusOkContainer = Color(0xFF166534),
    statusWarn = Amber600,
    statusWarnContainer = Amber100,
    onStatusWarnContainer = Color(0xFF92400E),
    statusError = Red600,
    statusErrorContainer = Red100,
    onStatusErrorContainer = Color(0xFF991B1B),
    cardBorder = Slate200,
    tileBackground = Slate100
)

private val DarkSemanticColors = SesamiSemanticColors(
    actionOpen = Blue600,
    onActionOpen = Color.White,
    actionClose = Red600,
    onActionClose = Color.White,
    statusOk = Green400,
    statusOkContainer = Green950,
    onStatusOkContainer = Green400,
    statusWarn = Amber400,
    statusWarnContainer = Amber950,
    onStatusWarnContainer = Amber400,
    statusError = Red400,
    statusErrorContainer = Red950,
    onStatusErrorContainer = Red100,
    cardBorder = Slate700,
    tileBackground = Slate900
)

val LocalSesamiColors = staticCompositionLocalOf { LightSemanticColors }

private val DarkColorScheme = darkColorScheme(
    primary = Blue400,
    onPrimary = Slate900,
    primaryContainer = Blue950,
    onPrimaryContainer = Blue100,
    secondary = Slate400,
    onSecondary = Slate900,
    secondaryContainer = Slate700,
    onSecondaryContainer = Slate100,
    tertiary = Green400,
    onTertiary = Slate900,
    background = Slate900,
    onBackground = Slate50,
    surface = Slate800,
    onSurface = Slate50,
    surfaceVariant = Slate700,
    onSurfaceVariant = Slate400,
    outline = Slate700,
    error = Red400,
    onError = Slate900,
    errorContainer = Red950,
    onErrorContainer = Red100
)

private val LightColorScheme = lightColorScheme(
    primary = Blue600,
    onPrimary = Color.White,
    primaryContainer = Blue100,
    onPrimaryContainer = Blue950,
    secondary = Slate500,
    onSecondary = Color.White,
    secondaryContainer = Slate200,
    onSecondaryContainer = Slate900,
    tertiary = Green600,
    onTertiary = Color.White,
    background = Slate50,
    onBackground = Slate900,
    surface = Color.White,
    onSurface = Slate900,
    surfaceVariant = Slate100,
    onSurfaceVariant = Slate500,
    outline = Slate300,
    error = Red600,
    onError = Color.White,
    errorContainer = Red100,
    onErrorContainer = Color(0xFF991B1B)
)

@Composable
fun NukiSesamiAppTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val colorScheme = when {
        dynamicColor -> {
            val context = LocalContext.current
            if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }

        darkTheme -> DarkColorScheme
        else -> LightColorScheme
    }

    val semanticColors = if (darkTheme) DarkSemanticColors else LightSemanticColors

    CompositionLocalProvider(LocalSesamiColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
