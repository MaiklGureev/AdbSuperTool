package ru.gureev.workbench

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import ru.gureev.shared.components.UiDimensions

private val light = lightColorScheme(
    primary = Color(0xFF17644E),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFDAEFE5),
    onPrimaryContainer = Color(0xFF13523F),
    secondary = Color(0xFF466258),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE1EEE7),
    onSecondaryContainer = Color(0xFF24493C),
    background = Color(0xFFF4F6F5),
    onBackground = Color(0xFF152421),
    surface = Color.White,
    onSurface = Color(0xFF152421),
    surfaceVariant = Color(0xFFEAF0ED),
    onSurfaceVariant = Color(0xFF4F635C),
    surfaceContainer = Color(0xFFF0F4F2),
    surfaceContainerHigh = Color(0xFFE7EEEA),
    outline = Color(0xFF73867E),
    outlineVariant = Color(0xFFD8E1DC),
    error = Color(0xFFA72D28),
    errorContainer = Color(0xFFFFE6E2),
    onErrorContainer = Color(0xFF85231D),
)

private val dark = darkColorScheme(
    primary = Color(0xFF9CDDCA),
    onPrimary = Color(0xFF103A2D),
    primaryContainer = Color(0xFF203F36),
    onPrimaryContainer = Color(0xFFB6E9D7),
    secondary = Color(0xFFA9C9BE),
    onSecondary = Color(0xFF203D34),
    secondaryContainer = Color(0xFF253E37),
    onSecondaryContainer = Color(0xFFD1E7DE),
    background = Color(0xFF11191B),
    onBackground = Color(0xFFE7EFEC),
    surface = Color(0xFF182224),
    onSurface = Color(0xFFE7EFEC),
    surfaceVariant = Color(0xFF223132),
    onSurfaceVariant = Color(0xFFB0C4BD),
    surfaceContainer = Color(0xFF1D2A2C),
    surfaceContainerHigh = Color(0xFF283839),
    outline = Color(0xFF829B92),
    outlineVariant = Color(0xFF314644),
    error = Color(0xFFFFB4AA),
    errorContainer = Color(0xFF532923),
    onErrorContainer = Color(0xFFFFD6CE),
)

private val baselineType = Typography()
private val desktopType = Typography(
    headlineLarge = baselineType.headlineLarge.copy(
        fontSize = UiDimensions.headlineFontSize,
        lineHeight = UiDimensions.headlineLineHeight,
        fontWeight = FontWeight.SemiBold,
    ),
    titleMedium = baselineType.titleMedium.copy(fontWeight = FontWeight.SemiBold),
    labelSmall = baselineType.labelSmall.copy(
        fontSize = UiDimensions.labelSmallFontSize,
        letterSpacing = UiDimensions.labelSmallLetterSpacing,
    ),
)
private val desktopShapes = Shapes(
    extraSmall = RoundedCornerShape(UiDimensions.shapeExtraSmall),
    small = RoundedCornerShape(UiDimensions.shapeSmall),
    medium = RoundedCornerShape(UiDimensions.shapeMedium),
    large = RoundedCornerShape(UiDimensions.shapeLarge),
)

@Composable
internal fun DesktopTheme(isDark: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isDark) dark else light,
        typography = desktopType,
        shapes = desktopShapes,
        content = content,
    )
}
