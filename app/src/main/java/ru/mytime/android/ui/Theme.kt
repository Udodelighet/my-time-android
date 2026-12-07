package ru.mytime.android.ui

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

private val dark = darkColorScheme(
    primary = Color(0xFFA8CBFF), onPrimary = Color(0xFF132D49),
    primaryContainer = Color(0xFF344F70), onPrimaryContainer = Color(0xFFE0EEFF),
    background = Color(0xFF192B3D), onBackground = Color.White,
    surface = Color(0xFF213950), onSurface = Color.White,
    surfaceContainerLowest = Color(0xFF192B3D), surfaceContainerLow = Color(0xFF1E344A),
    surfaceContainer = Color(0xFF213950), surfaceContainerHigh = Color(0xFF27415A),
    surfaceContainerHighest = Color(0xFF2C465F),
    surfaceVariant = Color(0xFF2C465F), onSurfaceVariant = Color(0xFFB4C8DB),
    outline = Color(0xFF809BB5), outlineVariant = Color(0xFF405A73),
)

private val light = lightColorScheme(
    primary = Color(0xFF285A93), onPrimary = Color.White,
    primaryContainer = Color(0xFFDCEAFF), onPrimaryContainer = Color(0xFF1E4373),
    background = Color(0xFFEDF3FA), onBackground = Color(0xFF192B3D),
    surface = Color(0xFFF9FBFF), onSurface = Color(0xFF192B3D),
    surfaceContainerLowest = Color.White, surfaceContainerLow = Color(0xFFF5F9FE),
    surfaceContainer = Color(0xFFEDF3FA), surfaceContainerHigh = Color(0xFFE7EFF8),
    surfaceContainerHighest = Color(0xFFDCE8F5),
    surfaceVariant = Color(0xFFE7EFF8), onSurfaceVariant = Color(0xFF425974),
    outline = Color(0xFF627C97), outlineVariant = Color(0xFFC9D8E9),
)

private fun style(size: Int, line: Int, weight: FontWeight = FontWeight.Normal) = TextStyle(
    fontFamily = FontFamily.SansSerif, fontWeight = weight, fontSize = size.sp, lineHeight = line.sp,
)

private val typography = Typography(
    displayLarge = style(51, 57, FontWeight.Bold).copy(letterSpacing = (-1.6).sp),
    displayMedium = style(38, 44, FontWeight.Bold).copy(letterSpacing = (-1).sp),
    headlineLarge = style(31, 37, FontWeight.Bold).copy(letterSpacing = (-0.5).sp),
    headlineSmall = style(22, 28, FontWeight.Bold),
    titleLarge = style(19, 25, FontWeight.SemiBold),
    titleMedium = style(16, 22, FontWeight.SemiBold),
    bodyLarge = style(16, 23),
    bodyMedium = style(14, 20),
    bodySmall = style(12, 17),
    labelLarge = style(14, 20, FontWeight.SemiBold),
    labelMedium = style(12, 17, FontWeight.Medium),
)

@Composable
fun MyTimeTheme(isDark: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = if (isDark) dark else light,
        typography = typography,
        shapes = Shapes(medium = RoundedCornerShape(16.dp), large = RoundedCornerShape(24.dp), extraLarge = RoundedCornerShape(30.dp)),
        content = content,
    )
}
