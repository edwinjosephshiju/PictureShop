package com.example.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Tier 1: Figma Simple Design System (SDS) primitive tokens.
 */
object SdsPrimitives {
    val Neutral0 = Color(0xFFFFFFFF)
    val Neutral50 = Color(0xFFF5F5F5)
    val Neutral100 = Color(0xFFECECEE)
    val Neutral200 = Color(0xFFE0E0E4)
    val Neutral300 = Color(0xFFD4D4D8)
    val Neutral400 = Color(0xFFC6C6CC)
    val Neutral500 = Color(0xFF76767E)
    val Neutral600 = Color(0xFF63636A)
    val Neutral700 = Color(0xFF43434E)
    val Neutral800 = Color(0xFF2F2F37)
    val Neutral850 = Color(0xFF222228)
    val Neutral900 = Color(0xFF1A1A1E)
    val Neutral950 = Color(0xFF111113)
    val Neutral1000 = Color(0xFF0A0A0C)

    val InkLight = Color(0xFF1E1E1E)
    val InkDark = Color(0xFFF5F5F7)
    val BrandLight = Color(0xFF2C2C2C)
    val TextSecondaryDark = Color(0xFFA1A1AA)
    val TextTertiaryDark = Color(0xFF71717A)

    val BlueDark = Color(0xFF3B82F6)
    val BlueLight = Color(0xFF1D64D8)

    val Green500 = Color(0xFF14AE5C)
    val AmberDark = Color(0xFFE5A00D)
    val AmberLight = Color(0xFFC48400)
    val RedDark = Color(0xFFEC221F)
    val RedLight = Color(0xFFD9201D)
}

object SdsSpace {
    val Space100 = 4.dp
    val Space200 = 8.dp
    val Space300 = 12.dp
    val Space400 = 16.dp
    val Space600 = 24.dp
}

object SdsRadius {
    val Radius100 = 4.dp
    val Radius200 = 8.dp
    val Radius400 = 16.dp
    val RadiusFull = 999.dp
}

/**
 * Tier 2: Semantic SDS tokens with PictureShop studio extensions (canvasBackdrop, studioFocus).
 */
@Immutable
data class SdsColors(
    val bgDefault: Color,
    val bgSecondary: Color,
    val bgTertiary: Color,
    val canvasBackdrop: Color,
    val borderDefault: Color,
    val borderStrong: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textTertiary: Color,
    val brandDefault: Color,
    val onBrand: Color,
    val studioFocus: Color,
    val onStudioFocus: Color,
    val positive: Color,
    val warning: Color,
    val danger: Color,
    val onDanger: Color,
    val isDark: Boolean,
)

val DarkSdsColors = SdsColors(
    bgDefault = SdsPrimitives.Neutral950,
    bgSecondary = SdsPrimitives.Neutral900,
    bgTertiary = SdsPrimitives.Neutral850,
    canvasBackdrop = SdsPrimitives.Neutral1000,
    borderDefault = SdsPrimitives.Neutral800,
    borderStrong = SdsPrimitives.Neutral700,
    textPrimary = SdsPrimitives.InkDark,
    textSecondary = SdsPrimitives.TextSecondaryDark,
    textTertiary = SdsPrimitives.TextTertiaryDark,
    brandDefault = SdsPrimitives.InkDark,
    onBrand = SdsPrimitives.Neutral950,
    studioFocus = SdsPrimitives.BlueDark,
    onStudioFocus = Color(0xFFFFFFFF),
    positive = SdsPrimitives.Green500,
    warning = SdsPrimitives.AmberDark,
    danger = SdsPrimitives.RedDark,
    onDanger = Color(0xFFFFFFFF),
    isDark = true,
)

val LightSdsColors = SdsColors(
    bgDefault = SdsPrimitives.Neutral0,
    bgSecondary = SdsPrimitives.Neutral50,
    bgTertiary = SdsPrimitives.Neutral100,
    canvasBackdrop = SdsPrimitives.Neutral300, // #D4D4D8 neutral mid-gray backdrop
    borderDefault = SdsPrimitives.Neutral200,
    borderStrong = SdsPrimitives.Neutral400,
    textPrimary = SdsPrimitives.InkLight,
    textSecondary = SdsPrimitives.Neutral600,
    textTertiary = SdsPrimitives.Neutral500,
    brandDefault = SdsPrimitives.BrandLight,
    onBrand = SdsPrimitives.Neutral0,
    studioFocus = SdsPrimitives.BlueLight,
    onStudioFocus = Color(0xFFFFFFFF),
    positive = SdsPrimitives.Green500,
    warning = SdsPrimitives.AmberLight,
    danger = SdsPrimitives.RedLight,
    onDanger = Color(0xFFFFFFFF),
    isDark = false,
)

val LocalSdsColors = staticCompositionLocalOf { DarkSdsColors }
