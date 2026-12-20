package com.example.ui.theme

import android.app.Activity
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

object SdsTheme {
    val colors: SdsColors
        @Composable
        @ReadOnlyComposable
        get() = LocalSdsColors.current
}

private val SdsShapes = Shapes(
    extraSmall = RoundedCornerShape(SdsRadius.Radius100),
    small = RoundedCornerShape(SdsRadius.Radius200),
    medium = RoundedCornerShape(SdsRadius.Radius200),
    large = RoundedCornerShape(SdsRadius.Radius400),
    extraLarge = RoundedCornerShape(SdsRadius.Radius400),
)

@Composable
fun PictureShopTheme(
    darkTheme: Boolean = true,
    content: @Composable () -> Unit,
) {
    val target = if (darkTheme) DarkSdsColors else LightSdsColors
    val animSpec = tween<androidx.compose.ui.graphics.Color>(durationMillis = 220)

    val animatedColors = SdsColors(
        bgDefault = animateColorAsState(target.bgDefault, animSpec, label = "bgDefault").value,
        bgSecondary = animateColorAsState(target.bgSecondary, animSpec, label = "bgSecondary").value,
        bgTertiary = animateColorAsState(target.bgTertiary, animSpec, label = "bgTertiary").value,
        canvasBackdrop = animateColorAsState(target.canvasBackdrop, animSpec, label = "canvasBackdrop").value,
        borderDefault = animateColorAsState(target.borderDefault, animSpec, label = "borderDefault").value,
        borderStrong = animateColorAsState(target.borderStrong, animSpec, label = "borderStrong").value,
        textPrimary = animateColorAsState(target.textPrimary, animSpec, label = "textPrimary").value,
        textSecondary = animateColorAsState(target.textSecondary, animSpec, label = "textSecondary").value,
        textTertiary = animateColorAsState(target.textTertiary, animSpec, label = "textTertiary").value,
        brandDefault = animateColorAsState(target.brandDefault, animSpec, label = "brandDefault").value,
        onBrand = animateColorAsState(target.onBrand, animSpec, label = "onBrand").value,
        studioFocus = animateColorAsState(target.studioFocus, animSpec, label = "studioFocus").value,
        onStudioFocus = target.onStudioFocus,
        positive = target.positive,
        warning = target.warning,
        danger = target.danger,
        onDanger = target.onDanger,
        isDark = target.isDark,
    )

    val m3Scheme = if (darkTheme) {
        darkColorScheme(
            primary = animatedColors.studioFocus,
            onPrimary = animatedColors.onStudioFocus,
            secondary = animatedColors.brandDefault,
            onSecondary = animatedColors.onBrand,
            background = animatedColors.bgDefault,
            onBackground = animatedColors.textPrimary,
            surface = animatedColors.bgSecondary,
            onSurface = animatedColors.textPrimary,
            surfaceVariant = animatedColors.bgTertiary,
            onSurfaceVariant = animatedColors.textSecondary,
            outline = animatedColors.borderStrong,
            outlineVariant = animatedColors.borderDefault,
            error = animatedColors.danger,
            onError = animatedColors.onDanger,
        )
    } else {
        lightColorScheme(
            primary = animatedColors.studioFocus,
            onPrimary = animatedColors.onStudioFocus,
            secondary = animatedColors.brandDefault,
            onSecondary = animatedColors.onBrand,
            background = animatedColors.bgDefault,
            onBackground = animatedColors.textPrimary,
            surface = animatedColors.bgSecondary,
            onSurface = animatedColors.textPrimary,
            surfaceVariant = animatedColors.bgTertiary,
            onSurfaceVariant = animatedColors.textSecondary,
            outline = animatedColors.borderStrong,
            outlineVariant = animatedColors.borderDefault,
            error = animatedColors.danger,
            onError = animatedColors.onDanger,
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !darkTheme
            insetsController.isAppearanceLightNavigationBars = !darkTheme
        }
    }

    CompositionLocalProvider(LocalSdsColors provides animatedColors) {
        MaterialTheme(
            colorScheme = m3Scheme,
            typography = Typography,
            shapes = SdsShapes,
            content = content,
        )
    }
}
