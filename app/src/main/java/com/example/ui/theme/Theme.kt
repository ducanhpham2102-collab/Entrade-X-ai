package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.model.ThemeMode

@Immutable
data class MarketColors(
    val up: Color,
    val upContainer: Color,
    val down: Color,
    val downContainer: Color,
    val reference: Color,
    val referenceContainer: Color,
    val ceiling: Color,
    val floor: Color,
    val aiAccent: Color,
    val aiContainer: Color,
    val ma20Line: Color,
    val ma50Line: Color,
    val border: Color,
    val noticeBg: Color,
    val noticeText: Color
)

private val DarkMarketColors = MarketColors(
    up = MarketUpDark,
    upContainer = MarketUpBgDark,
    down = MarketDownDark,
    downContainer = MarketDownBgDark,
    reference = MarketRefDark,
    referenceContainer = MarketRefBgDark,
    ceiling = MarketCeilingDark,
    floor = MarketFloorDark,
    aiAccent = BrandCyanDark,
    aiContainer = BrandCyanContainerDark,
    ma20Line = Color(0xFFFBBF24),
    ma50Line = Color(0xFFA78BFA),
    border = ObsidianBorder,
    noticeBg = Color(0xFF1F2438),
    noticeText = Color(0xFFCBD5E1)
)

private val LightMarketColors = MarketColors(
    up = MarketUpLight,
    upContainer = MarketUpBgLight,
    down = MarketDownLight,
    downContainer = MarketDownBgLight,
    reference = MarketRefLight,
    referenceContainer = MarketRefBgLight,
    ceiling = MarketCeilingLight,
    floor = MarketFloorLight,
    aiAccent = BrandCyanLight,
    aiContainer = BrandCyanContainerLight,
    ma20Line = Color(0xFFD97706),
    ma50Line = Color(0xFF7C3AED),
    border = CrispBorder,
    noticeBg = Color(0xFFE0F2FE),
    noticeText = Color(0xFF0C4A6E)
)

val LocalMarketColors = staticCompositionLocalOf { DarkMarketColors }

private val DarkColorScheme = darkColorScheme(
    primary = BrandCyanDark,
    onPrimary = Color(0xFF031726),
    primaryContainer = BrandCyanContainerDark,
    onPrimaryContainer = Color(0xFFBDE9FF),
    secondary = BrandIndigoDark,
    onSecondary = Color(0xFF0B0D24),
    secondaryContainer = Color(0xFF21264D),
    onSecondaryContainer = Color(0xFFE0E7FF),
    tertiary = MarketUpDark,
    onTertiary = Color(0xFF002110),
    background = ObsidianBackground,
    onBackground = ObsidianOnSurface,
    surface = ObsidianSurface,
    onSurface = ObsidianOnSurface,
    surfaceVariant = ObsidianSurfaceVariant,
    onSurfaceVariant = ObsidianOnSurfaceMuted,
    surfaceContainerLowest = Color(0xFF070A0F),
    surfaceContainerLow = Color(0xFF0E131C),
    surfaceContainer = ObsidianSurface,
    surfaceContainerHigh = ObsidianSurfaceVariant,
    surfaceContainerHighest = ObsidianSurfaceHigh,
    outline = ObsidianBorder,
    outlineVariant = Color(0xFF1D283A),
    error = MarketDownDark,
    onError = Color(0xFF33060A),
    errorContainer = MarketDownBgDark,
    onErrorContainer = Color(0xFFFFD8D8)
)

private val LightColorScheme = lightColorScheme(
    primary = BrandCyanLight,
    onPrimary = Color.White,
    primaryContainer = BrandCyanContainerLight,
    onPrimaryContainer = Color(0xFF082F49),
    secondary = BrandIndigoLight,
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE0E7FF),
    onSecondaryContainer = Color(0xFF1E1B4B),
    tertiary = MarketUpLight,
    onTertiary = Color.White,
    background = CrispBackground,
    onBackground = CrispOnSurface,
    surface = CrispSurface,
    onSurface = CrispOnSurface,
    surfaceVariant = CrispSurfaceVariant,
    onSurfaceVariant = CrispOnSurfaceMuted,
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFF8FAFC),
    surfaceContainer = CrispSurface,
    surfaceContainerHigh = CrispSurfaceVariant,
    surfaceContainerHighest = CrispSurfaceHigh,
    outline = CrispBorder,
    outlineVariant = Color(0xFFE2E8F0),
    error = MarketDownLight,
    onError = Color.White,
    errorContainer = MarketDownBgLight,
    onErrorContainer = Color(0xFF7F1D1D)
)

private val AppShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun EntradeAiTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }
    val colorScheme = if (isDark) DarkColorScheme else LightColorScheme
    val marketColors = if (isDark) DarkMarketColors else LightMarketColors

    CompositionLocalProvider(LocalMarketColors provides marketColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = AppTypography,
            shapes = AppShapes,
            content = content
        )
    }
}
