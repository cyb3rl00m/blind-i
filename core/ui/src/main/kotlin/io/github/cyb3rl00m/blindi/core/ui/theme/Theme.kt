package io.github.cyb3rl00m.blindi.core.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** BLIND-I brand palette. Dark only: the product is designed around black surfaces. */
object BlindiColors {
    val Background = Color(0xFF000000)
    val Surface = Color(0xFF111111)
    val SurfaceElevated = Color(0xFF1A1A1A)
    val TextPrimary = Color(0xFFFFFFFF)
    val TextSecondary = Color(0xFF999999)
    val Border = Color(0xFF292929)
    val Success = Color(0xFF6FA57E)
    val Warning = Color(0xFFC9A44F)
    val Critical = Color(0xFFC45E57)
}

private val colorScheme = darkColorScheme(
    primary = BlindiColors.TextPrimary,
    onPrimary = BlindiColors.Background,
    primaryContainer = BlindiColors.SurfaceElevated,
    onPrimaryContainer = BlindiColors.TextPrimary,
    secondary = BlindiColors.TextSecondary,
    onSecondary = BlindiColors.Background,
    background = BlindiColors.Background,
    onBackground = BlindiColors.TextPrimary,
    surface = BlindiColors.Background,
    onSurface = BlindiColors.TextPrimary,
    surfaceVariant = BlindiColors.Surface,
    onSurfaceVariant = BlindiColors.TextSecondary,
    surfaceContainerLowest = BlindiColors.Background,
    surfaceContainerLow = BlindiColors.Surface,
    surfaceContainer = BlindiColors.Surface,
    surfaceContainerHigh = BlindiColors.SurfaceElevated,
    surfaceContainerHighest = BlindiColors.SurfaceElevated,
    outline = BlindiColors.Border,
    outlineVariant = BlindiColors.Border,
    error = BlindiColors.Critical,
    onError = BlindiColors.Background,
)

private val base = Typography()

/** Monospace is reserved for labels and machine values: status tags, package names, hostnames. */
val MonoLabel = TextStyle(
    fontFamily = FontFamily.Monospace,
    fontWeight = FontWeight.Medium,
    fontSize = 11.sp,
    letterSpacing = 1.sp,
)

private val typography = base.copy(
    headlineSmall = base.headlineSmall.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
    titleLarge = base.titleLarge.copy(fontWeight = FontWeight.SemiBold),
    titleMedium = base.titleMedium.copy(fontWeight = FontWeight.Medium),
    titleSmall = base.titleSmall.copy(fontWeight = FontWeight.Medium, fontSize = 15.sp),
    labelSmall = MonoLabel,
)

private val shapes = Shapes(
    extraSmall = RoundedCornerShape(2.dp),
    small = RoundedCornerShape(4.dp),
    medium = RoundedCornerShape(4.dp),
    large = RoundedCornerShape(6.dp),
    extraLarge = RoundedCornerShape(8.dp),
)

@Composable
fun BlindiTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = colorScheme, typography = typography, shapes = shapes) {
        // Screens without a Scaffold or Surface (splash, setup wizard) would otherwise get black text.
        CompositionLocalProvider(LocalContentColor provides BlindiColors.TextPrimary, content = content)
    }
}
