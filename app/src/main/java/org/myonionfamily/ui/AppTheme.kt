// SPDX-License-Identifier: GPL-3.0-only
package org.myonionfamily.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

internal object Spacing {
    val tiny = 4.dp
    val small = 8.dp
    val medium = 12.dp
    val large = 16.dp
    val extraLarge = 24.dp
    val spacious = 32.dp
}

private val LightColors = lightColorScheme(
    primary = Color(0xFF684687), onPrimary = Color.White,
    primaryContainer = Color(0xFFEFDEF9), onPrimaryContainer = Color(0xFF342047),
    secondary = Color(0xFF665D70), onSecondary = Color.White,
    secondaryContainer = Color(0xFFECE5F0), onSecondaryContainer = Color(0xFF494052),
    tertiary = Color(0xFF37664F), onTertiary = Color.White,
    tertiaryContainer = Color(0xFFDCEFE3), onTertiaryContainer = Color(0xFF214E38),
    background = Color(0xFFF8F6FA), onBackground = Color(0xFF211C26),
    surface = Color(0xFFFEFCFF), onSurface = Color(0xFF211C26),
    surfaceVariant = Color(0xFFEAE4EE), onSurfaceVariant = Color(0xFF625A69),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF3EFF6),
    surfaceContainer = Color(0xFFEEE9F2), surfaceContainerHigh = Color(0xFFE8E3ED),
    surfaceContainerHighest = Color(0xFFE2DCE8),
    outline = Color(0xFF7C7384), outlineVariant = Color(0xFFDED6E5),
    error = Color(0xFFA33436), onError = Color.White,
    errorContainer = Color(0xFFFFE5E3), onErrorContainer = Color(0xFF752326)
)

private val DarkColors = darkColorScheme(
    primary = Color(0xFFD8B8F3), onPrimary = Color(0xFF3C2453),
    primaryContainer = Color(0xFF503569), onPrimaryContainer = Color(0xFFEFDEF9),
    secondary = Color(0xFFCEC2D8), onSecondary = Color(0xFF352D3E),
    secondaryContainer = Color(0xFF453A4F), onSecondaryContainer = Color(0xFFECE5F0),
    tertiary = Color(0xFFA5D5B8), onTertiary = Color(0xFF123925),
    tertiaryContainer = Color(0xFF254D37), onTertiaryContainer = Color(0xFFDCEFE3),
    background = Color(0xFF151219), onBackground = Color(0xFFECE5F0),
    surface = Color(0xFF1C1822), onSurface = Color(0xFFECE5F0),
    surfaceVariant = Color(0xFF473F50), onSurfaceVariant = Color(0xFFC9BED2),
    surfaceContainerLowest = Color(0xFF110E15), surfaceContainerLow = Color(0xFF211C28),
    surfaceContainer = Color(0xFF27212E), surfaceContainerHigh = Color(0xFF312A38),
    surfaceContainerHighest = Color(0xFF3B3343),
    outline = Color(0xFF998DA3), outlineVariant = Color(0xFF4D4358),
    error = Color(0xFFFFB4AF), onError = Color(0xFF59191C),
    errorContainer = Color(0xFF6D292C), onErrorContainer = Color(0xFFFFDAD6)
)

private val AppTypography = Typography(
    headlineMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Bold, fontSize = 28.sp, lineHeight = 36.sp),
    titleLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.SemiBold, fontSize = 18.sp, lineHeight = 26.sp),
    titleSmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 24.sp),
    bodyLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 14.sp, lineHeight = 22.sp),
    bodySmall = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Normal, fontSize = 12.sp, lineHeight = 18.sp),
    labelLarge = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontFamily = FontFamily.SansSerif, fontWeight = FontWeight.Medium, fontSize = 12.sp, lineHeight = 18.sp)
)

@Composable
fun MyOnionFamilyTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkColors else LightColors,
        typography = AppTypography,
        shapes = Shapes(
            extraSmall = RoundedCornerShape(8.dp), small = RoundedCornerShape(12.dp),
            medium = RoundedCornerShape(16.dp), large = RoundedCornerShape(24.dp),
            extraLarge = RoundedCornerShape(28.dp)
        ),
        content = content
    )
}
