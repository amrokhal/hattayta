package com.wainhattayta.app.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import com.wainhattayta.app.R

/** Tajawal (OFL): the app's Arabic-first typeface, bundled so it works offline. */
private val Tajawal = FontFamily(
    Font(R.font.tajawal_regular, FontWeight.Normal),
    Font(R.font.tajawal_medium, FontWeight.Medium),
    Font(R.font.tajawal_bold, FontWeight.Bold),
)

private fun tajawalTypography(): Typography {
    val base = Typography()
    return Typography(
        displayLarge = base.displayLarge.copy(fontFamily = Tajawal),
        displayMedium = base.displayMedium.copy(fontFamily = Tajawal),
        displaySmall = base.displaySmall.copy(fontFamily = Tajawal),
        headlineLarge = base.headlineLarge.copy(fontFamily = Tajawal),
        headlineMedium = base.headlineMedium.copy(fontFamily = Tajawal),
        headlineSmall = base.headlineSmall.copy(fontFamily = Tajawal),
        titleLarge = base.titleLarge.copy(fontFamily = Tajawal),
        titleMedium = base.titleMedium.copy(fontFamily = Tajawal),
        titleSmall = base.titleSmall.copy(fontFamily = Tajawal),
        bodyLarge = base.bodyLarge.copy(fontFamily = Tajawal),
        bodyMedium = base.bodyMedium.copy(fontFamily = Tajawal),
        bodySmall = base.bodySmall.copy(fontFamily = Tajawal),
        labelLarge = base.labelLarge.copy(fontFamily = Tajawal),
        labelMedium = base.labelMedium.copy(fontFamily = Tajawal),
        labelSmall = base.labelSmall.copy(fontFamily = Tajawal),
    )
}

/**
 * Fixed brand palette (no dynamic color): deep navy primary, dark green
 * secondary, muted gold accent, soft neutral background. Same look on
 * every phone, light and dark.
 */
private val LightColors = lightColorScheme(
    primary = Color(0xFF1C2E4A),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD8E2F3),
    onPrimaryContainer = Color(0xFF0F1D33),
    secondary = Color(0xFF2F6B5C),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD2E7DE),
    onSecondaryContainer = Color(0xFF0E2E25),
    tertiary = Color(0xFF9A7B2D),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFF1E4BC),
    onTertiaryContainer = Color(0xFF3A2E08),
    background = Color(0xFFF7F5F0),
    onBackground = Color(0xFF1B1A18),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1B1A18),
    surfaceVariant = Color(0xFFEDEAE3),
    onSurfaceVariant = Color(0xFF4A463F),
    outline = Color(0xFFC9C4B8),
    error = Color(0xFFB3261E),
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFA9C2E8),
    onPrimary = Color(0xFF0F1D33),
    primaryContainer = Color(0xFF2A3F5F),
    onPrimaryContainer = Color(0xFFD8E2F3),
    secondary = Color(0xFF8FC7B5),
    onSecondary = Color(0xFF0E2E25),
    secondaryContainer = Color(0xFF1E4A3E),
    onSecondaryContainer = Color(0xFFD2E7DE),
    tertiary = Color(0xFFD9BE6C),
    onTertiary = Color(0xFF3A2E08),
    tertiaryContainer = Color(0xFF5C4D1A),
    onTertiaryContainer = Color(0xFFF1E4BC),
    background = Color(0xFF121417),
    onBackground = Color(0xFFEDEBE6),
    surface = Color(0xFF1B1E24),
    onSurface = Color(0xFFEDEBE6),
    surfaceVariant = Color(0xFF2A2E37),
    onSurfaceVariant = Color(0xFFC4BFB4),
    outline = Color(0xFF4A4F59),
    error = Color(0xFFF2B8B5),
)

@Composable
fun WainHattaytaTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit,
) {
    val colors = if (darkTheme) DarkColors else LightColors
    MaterialTheme(colorScheme = colors, typography = tajawalTypography(), content = content)
}
