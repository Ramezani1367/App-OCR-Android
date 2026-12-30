package com.persianocr.manager.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import com.persianocr.manager.R

/**
 * تنها فونت استفاده‌شده در اپ: وزیرمتن (OFL).
 */
val Vazirmatn = FontFamily(
    Font(R.font.vazirmatn_light, FontWeight.Light),
    Font(R.font.vazirmatn_regular, FontWeight.Normal),
    Font(R.font.vazirmatn_medium, FontWeight.Medium),
    Font(R.font.vazirmatn_bold, FontWeight.Bold)
)

private val LightScheme = lightColorScheme(
    primary = Color(0xFF5B4BD6),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFECE8FF),
    onPrimaryContainer = Color(0xFF1A1060),
    secondary = Color(0xFF5F5B7A),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFE7E3F5),
    onSecondaryContainer = Color(0xFF241F3D),
    tertiary = Color(0xFF1F9D63),
    background = Color(0xFFF4F2FB),
    onBackground = Color(0xFF1C1B22),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1C1B22),
    surfaceVariant = Color(0xFFF7F5FE),
    onSurfaceVariant = Color(0xFF5B586E),
    outline = Color(0xFFE8E5F2),
    outlineVariant = Color(0xFFEFEDF8)
)

private val DarkScheme = darkColorScheme(
    primary = Color(0xFFA497FF),
    onPrimary = Color(0xFF1A1060),
    primaryContainer = Color(0xFF3A2F8F),
    onPrimaryContainer = Color(0xFFE7E1FF),
    secondary = Color(0xFFB6B1CC),
    onSecondary = Color(0xFF241F3D),
    secondaryContainer = Color(0xFF332F47),
    onSecondaryContainer = Color(0xFFE7E3F5),
    tertiary = Color(0xFF4FD39A),
    background = Color(0xFF0D0C14),
    onBackground = Color(0xFFF1EEFC),
    surface = Color(0xFF16151F),
    onSurface = Color(0xFFF1EEFC),
    surfaceVariant = Color(0xFF22202F),
    onSurfaceVariant = Color(0xFFB6B1CC),
    outline = Color(0xFF2A2839),
    outlineVariant = Color(0xFF22202F)
)

val AppTypography = Typography(
    titleLarge = TextStyle(fontFamily = Vazirmatn, fontWeight = FontWeight.Bold, fontSize = 20.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontFamily = Vazirmatn, fontWeight = FontWeight.Bold, fontSize = 16.sp, lineHeight = 24.sp),
    titleSmall = TextStyle(fontFamily = Vazirmatn, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
    bodyLarge = TextStyle(fontFamily = Vazirmatn, fontWeight = FontWeight.Normal, fontSize = 15.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontFamily = Vazirmatn, fontWeight = FontWeight.Normal, fontSize = 13.sp, lineHeight = 20.sp),
    bodySmall = TextStyle(fontFamily = Vazirmatn, fontWeight = FontWeight.Normal, fontSize = 11.5.sp, lineHeight = 17.sp),
    labelLarge = TextStyle(fontFamily = Vazirmatn, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 18.sp),
    labelMedium = TextStyle(fontFamily = Vazirmatn, fontWeight = FontWeight.Medium, fontSize = 11.sp, lineHeight = 16.sp),
    labelSmall = TextStyle(fontFamily = Vazirmatn, fontWeight = FontWeight.Medium, fontSize = 10.sp, lineHeight = 14.sp)
)

@Composable
fun PersianOcrTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = if (darkTheme) DarkScheme else LightScheme,
        typography = AppTypography,
        content = content
    )
}
