package com.example.aioffline.ui

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.example.aioffline.StatusLight

/** Monochrome palette in the style of the ChatGPT Android app. No purple anywhere. */
@Immutable
internal data class ChatColors(
    val background: Color,
    val text: Color,
    val textSecondary: Color,
    val userBubble: Color,
    val composer: Color,
    val drawer: Color,
    val selected: Color,
    val codeBackground: Color,
    val codeHeader: Color,
    val border: Color,
    val accent: Color,
    val onAccent: Color,
    val disabled: Color
)

internal val DarkChat = ChatColors(
    background = Color(0xFF000000),
    text = Color(0xFFFFFFFF),
    textSecondary = Color(0xFFAFAFAF),
    userBubble = Color(0xFF2F2F2F),
    composer = Color(0xFF2F2F2F),
    drawer = Color(0xFF121212),
    selected = Color(0xFF262626),
    codeBackground = Color(0xFF171717),
    codeHeader = Color(0xFF242424),
    border = Color(0xFF333333),
    accent = Color(0xFFFFFFFF),
    onAccent = Color(0xFF000000),
    disabled = Color(0xFF5A5A5A)
)

internal val LightChat = ChatColors(
    background = Color(0xFFFFFFFF),
    text = Color(0xFF0D0D0D),
    textSecondary = Color(0xFF5D5D5D),
    userBubble = Color(0xFFF0F0F0),
    composer = Color(0xFFF4F4F4),
    drawer = Color(0xFFF9F9F9),
    selected = Color(0xFFECECEC),
    codeBackground = Color(0xFFF7F7F7),
    codeHeader = Color(0xFFEDEDED),
    border = Color(0xFFE3E3E3),
    accent = Color(0xFF0D0D0D),
    onAccent = Color(0xFFFFFFFF),
    disabled = Color(0xFFC4C4C4)
)

internal val LocalChatColors = staticCompositionLocalOf { LightChat }

internal fun StatusLight.color(): Color = when (this) {
    StatusLight.GREEN -> Color(0xFF22C55E)
    StatusLight.YELLOW -> Color(0xFFEAB308)
    StatusLight.RED -> Color(0xFFEF4444)
}

private val AppTypography = Typography().let { base ->
    val sans = FontFamily.SansSerif
    base.copy(
        titleLarge = TextStyle(fontFamily = sans, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 28.sp),
        titleMedium = TextStyle(fontFamily = sans, fontWeight = FontWeight.SemiBold, fontSize = 17.sp, lineHeight = 24.sp),
        titleSmall = TextStyle(fontFamily = sans, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 22.sp),
        bodyLarge = TextStyle(fontFamily = sans, fontSize = 16.sp, lineHeight = 25.sp),
        bodyMedium = TextStyle(fontFamily = sans, fontSize = 15.sp, lineHeight = 22.sp),
        bodySmall = TextStyle(fontFamily = sans, fontSize = 13.sp, lineHeight = 18.sp),
        labelLarge = TextStyle(fontFamily = sans, fontWeight = FontWeight.Medium, fontSize = 15.sp, lineHeight = 20.sp),
        labelMedium = TextStyle(fontFamily = sans, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 18.sp),
        labelSmall = TextStyle(fontFamily = sans, fontSize = 12.sp, lineHeight = 16.sp)
    )
}

@Composable
internal fun AppTheme(dark: Boolean, content: @Composable () -> Unit) {
    val c = if (dark) DarkChat else LightChat
    val scheme = if (dark) darkColorScheme(
        primary = c.accent, onPrimary = c.onAccent, primaryContainer = c.selected, onPrimaryContainer = c.text,
        inversePrimary = c.onAccent, secondary = c.textSecondary, onSecondary = c.background,
        secondaryContainer = c.selected, onSecondaryContainer = c.text, tertiary = c.textSecondary,
        onTertiary = c.background, tertiaryContainer = c.selected, onTertiaryContainer = c.text,
        background = c.background, onBackground = c.text, surface = c.background, onSurface = c.text,
        surfaceVariant = c.composer, onSurfaceVariant = c.textSecondary, surfaceTint = Color.Transparent,
        inverseSurface = c.text, inverseOnSurface = c.background, outline = c.border, outlineVariant = c.border,
        scrim = Color(0x99000000), surfaceBright = c.selected, surfaceDim = c.background,
        surfaceContainer = c.drawer, surfaceContainerHigh = c.composer, surfaceContainerHighest = c.composer,
        surfaceContainerLow = c.drawer, surfaceContainerLowest = c.background
    ) else lightColorScheme(
        primary = c.accent, onPrimary = c.onAccent, primaryContainer = c.selected, onPrimaryContainer = c.text,
        inversePrimary = c.onAccent, secondary = c.textSecondary, onSecondary = c.background,
        secondaryContainer = c.selected, onSecondaryContainer = c.text, tertiary = c.textSecondary,
        onTertiary = c.background, tertiaryContainer = c.selected, onTertiaryContainer = c.text,
        background = c.background, onBackground = c.text, surface = c.background, onSurface = c.text,
        surfaceVariant = c.composer, onSurfaceVariant = c.textSecondary, surfaceTint = Color.Transparent,
        inverseSurface = c.text, inverseOnSurface = c.background, outline = c.border, outlineVariant = c.border,
        scrim = Color(0x66000000), surfaceBright = c.background, surfaceDim = c.selected,
        surfaceContainer = c.drawer, surfaceContainerHigh = c.background, surfaceContainerHighest = c.composer,
        surfaceContainerLow = c.drawer, surfaceContainerLowest = c.background
    )
    CompositionLocalProvider(LocalChatColors provides c) {
        MaterialTheme(colorScheme = scheme, typography = AppTypography, content = content)
    }
}
