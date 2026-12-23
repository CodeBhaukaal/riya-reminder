package com.riya.reminder.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuBook
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.riya.reminder.Category
import com.riya.reminder.R

@OptIn(ExperimentalTextApi::class)
private fun baloo(w: Int) = Font(R.font.baloo2, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))
val Baloo = FontFamily(baloo(400), baloo(500), baloo(600), baloo(700))

private fun style(size: Int, line: Int, w: Int) = TextStyle(fontFamily = Baloo, fontSize = size.sp, lineHeight = line.sp, fontWeight = FontWeight(w))
private val Type = Typography(
    displaySmall = style(34, 42, 700), headlineMedium = style(27, 35, 700), headlineSmall = style(23, 31, 700),
    titleLarge = style(20, 28, 700), titleMedium = style(17, 24, 600), titleSmall = style(15, 21, 600),
    bodyLarge = style(17, 25, 400), bodyMedium = style(15, 22, 400), bodySmall = style(13, 19, 400),
    labelLarge = style(16, 22, 600), labelMedium = style(13, 18, 600), labelSmall = style(12, 17, 500),
)

private val Light = lightColorScheme(
    primary = Color(0xFF2B3A8C), onPrimary = Color.White, primaryContainer = Color(0xFFDDE3FF), onPrimaryContainer = Color(0xFF16225E),
    secondary = Color(0xFFC2542F), onSecondary = Color.White, secondaryContainer = Color(0xFFFFE0D2), onSecondaryContainer = Color(0xFF5E230D),
    tertiary = Color(0xFF1B7F5C), onTertiary = Color.White, tertiaryContainer = Color(0xFFD0F2E1), onTertiaryContainer = Color(0xFF0B4530),
    background = Color(0xFFF4F7FB), onBackground = Color(0xFF1B2136), surface = Color(0xFFF4F7FB), onSurface = Color(0xFF1B2136),
    surfaceVariant = Color(0xFFE5EAF4), onSurfaceVariant = Color(0xFF535C76), surfaceContainerLowest = Color.White, surfaceContainerLow = Color.White,
    surfaceContainer = Color.White, surfaceContainerHigh = Color(0xFFEBEFF7), surfaceContainerHighest = Color(0xFFE2E8F3), outline = Color(0xFF7C86A2), outlineVariant = Color(0xFFD0D7E6),
    error = Color(0xFFB3263A),
)
private val Dark = darkColorScheme(
    primary = Color(0xFFB6C2FF), onPrimary = Color(0xFF16225E), primaryContainer = Color(0xFF34449E), onPrimaryContainer = Color(0xFFE2E7FF),
    secondary = Color(0xFFFFB597), onSecondary = Color(0xFF5E230D), secondaryContainer = Color(0xFF7A3518), onSecondaryContainer = Color(0xFFFFE0D2),
    tertiary = Color(0xFF7FD9B4), onTertiary = Color(0xFF0B4530), tertiaryContainer = Color(0xFF1A5F46), onTertiaryContainer = Color(0xFFD0F2E1),
    background = Color(0xFF11152A), onBackground = Color(0xFFE6E9F5), surface = Color(0xFF11152A), onSurface = Color(0xFFE6E9F5),
    surfaceVariant = Color(0xFF2A304C), onSurfaceVariant = Color(0xFFB4BCD6), surfaceContainerLowest = Color(0xFF1A1F38), surfaceContainerLow = Color(0xFF1A1F38),
    surfaceContainer = Color(0xFF1A1F38), surfaceContainerHigh = Color(0xFF242A47), surfaceContainerHighest = Color(0xFF2D3454), outline = Color(0xFF8C95B2), outlineVariant = Color(0xFF3A4263),
    error = Color(0xFFFFB3B8),
)

@Composable
fun RiyaTheme(dark: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) = MaterialTheme(
    if (dark) Dark else Light, typography = Type,
    shapes = Shapes(small = RoundedCornerShape(12.dp), medium = RoundedCornerShape(18.dp), large = RoundedCornerShape(24.dp), extraLarge = RoundedCornerShape(30.dp)),
    content = content,
)

val Category.icon: ImageVector get() = when (this) {
    Category.MEDICINE -> Icons.Rounded.Medication; Category.WATER -> Icons.Rounded.WaterDrop; Category.FOOD -> Icons.Rounded.Restaurant
    Category.EXERCISE -> Icons.Rounded.SelfImprovement; Category.WORK -> Icons.Rounded.Work; Category.CALL -> Icons.Rounded.Call
    Category.STUDY -> Icons.AutoMirrored.Rounded.MenuBook; Category.BILL -> Icons.Rounded.CurrencyRupee; Category.SLEEP -> Icons.Rounded.Bedtime
    Category.OTHER -> Icons.Rounded.Notifications
}

val Category.tint: Color get() = when (this) {
    Category.MEDICINE -> Color(0xFFD6455D); Category.WATER -> Color(0xFF2583C9); Category.FOOD -> Color(0xFFC46A1B); Category.EXERCISE -> Color(0xFF23875B)
    Category.WORK -> Color(0xFF5561C4); Category.CALL -> Color(0xFF1E8A93); Category.STUDY -> Color(0xFF8651B8); Category.BILL -> Color(0xFF94751A)
    Category.SLEEP -> Color(0xFF4A5AA8); Category.OTHER -> Color(0xFF69738F)
}
