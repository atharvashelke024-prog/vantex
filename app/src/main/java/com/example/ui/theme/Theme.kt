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

enum class ThemeMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("System"),
}

@Immutable
data class TradeVaultSemanticColors(
    val profit: Color,
    val profitContainer: Color,
    val loss: Color,
    val lossContainer: Color,
    val neutral: Color,
    val forex: Color,
    val indian: Color,
    val crypto: Color,
    val cardBorder: Color,
    val subtleSurface: Color,
    val isDark: Boolean,
)

val LocalTradeVaultColors = staticCompositionLocalOf {
    TradeVaultSemanticColors(
        profit = ProfitDark,
        profitContainer = ProfitContainerDark,
        loss = LossDark,
        lossContainer = LossContainerDark,
        neutral = NeutralDark,
        forex = ForexAccent,
        indian = IndianMarketAccent,
        crypto = CryptoAccent,
        cardBorder = ObsidianOutline,
        subtleSurface = ObsidianSurfaceContainerHigh,
        isDark = true,
    )
}

private val DarkColors = darkColorScheme(
    primary = EmeraldPrimary,
    onPrimary = Color(0xFF002117),
    primaryContainer = ProfitContainerDark,
    onPrimaryContainer = EmeraldGlow,
    secondary = IndigoSecondary,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFF23265A),
    onSecondaryContainer = IndigoSoft,
    tertiary = GoldTertiary,
    onTertiary = Color(0xFF2B1900),
    tertiaryContainer = Color(0xFF3A2808),
    onTertiaryContainer = GoldSoft,
    background = ObsidianBg,
    onBackground = ObsidianTextPrimary,
    surface = ObsidianSurface,
    onSurface = ObsidianTextPrimary,
    surfaceVariant = ObsidianSurfaceContainer,
    onSurfaceVariant = ObsidianTextSecondary,
    surfaceContainerLowest = ObsidianBg,
    surfaceContainerLow = ObsidianSurfaceContainerLow,
    surfaceContainer = ObsidianSurfaceContainer,
    surfaceContainerHigh = ObsidianSurfaceContainerHigh,
    surfaceContainerHighest = ObsidianSurfaceContainerHighest,
    outline = ObsidianOutline,
    outlineVariant = ObsidianOutlineVariant,
    error = LossDark,
    onError = Color(0xFF370007),
    errorContainer = LossContainerDark,
    onErrorContainer = Color(0xFFFFB4B6),
)

private val LightColors = lightColorScheme(
    primary = EmeraldPrimaryLight,
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = ProfitContainerLight,
    onPrimaryContainer = Color(0xFF064E3B),
    secondary = IndigoSecondary,
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE0E7FF),
    onSecondaryContainer = Color(0xFF312E81),
    tertiary = Color(0xFFD97706),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFEF3C7),
    onTertiaryContainer = Color(0xFF78350F),
    background = LightBg,
    onBackground = LightTextPrimary,
    surface = LightSurface,
    onSurface = LightTextPrimary,
    surfaceVariant = LightSurfaceContainer,
    onSurfaceVariant = LightTextSecondary,
    surfaceContainerLowest = LightSurface,
    surfaceContainerLow = LightSurfaceContainerLow,
    surfaceContainer = LightSurfaceContainer,
    surfaceContainerHigh = LightSurfaceContainerHigh,
    surfaceContainerHighest = LightSurfaceContainerHighest,
    outline = LightOutline,
    outlineVariant = LightOutlineVariant,
    error = LossLight,
    onError = Color(0xFFFFFFFF),
    errorContainer = LossContainerLight,
    onErrorContainer = Color(0xFF7F1D1D),
)

val TradeVaultShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp),
)

@Composable
fun TradeVaultTheme(
    themeMode: ThemeMode = ThemeMode.DARK,
    content: @Composable () -> Unit,
) {
    val useDark = when (themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
    }

    val colorScheme = if (useDark) DarkColors else LightColors
    val semanticColors = if (useDark) {
        TradeVaultSemanticColors(
            profit = ProfitDark,
            profitContainer = ProfitContainerDark,
            loss = LossDark,
            lossContainer = LossContainerDark,
            neutral = NeutralDark,
            forex = ForexAccent,
            indian = IndianMarketAccent,
            crypto = CryptoAccent,
            cardBorder = ObsidianOutline,
            subtleSurface = ObsidianSurfaceContainerHigh,
            isDark = true,
        )
    } else {
        TradeVaultSemanticColors(
            profit = ProfitLight,
            profitContainer = ProfitContainerLight,
            loss = LossLight,
            lossContainer = LossContainerLight,
            neutral = NeutralLight,
            forex = Color(0xFF0284C7),
            indian = Color(0xFFD97706),
            crypto = Color(0xFF4F46E5),
            cardBorder = LightOutlineVariant,
            subtleSurface = LightSurfaceContainer,
            isDark = false,
        )
    }

    CompositionLocalProvider(LocalTradeVaultColors provides semanticColors) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = TradeVaultTypography,
            shapes = TradeVaultShapes,
            content = content,
        )
    }
}
