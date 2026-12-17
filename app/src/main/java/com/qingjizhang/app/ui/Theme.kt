package com.qingjizhang.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val Accent = Color(0xFF4F6EF7)
val AccentSoft = Color(0xFFEEF1FE)
val BgColor = Color(0xFFF5F6FA)
val CardColor = Color(0xFFFFFFFF)
val Ink = Color(0xFF1A1D26)
val Ink2 = Color(0xFF6C7385)
val Ink3 = Color(0xFFA3A9B8)
val LineColor = Color(0xFFEEF0F4)
val Green = Color(0xFF1FA971)
val GreenSoft = Color(0xFFE7F6EF)
val Amber = Color(0xFFD98A1F)
val AmberSoft = Color(0xFFFDF1DF)
val Red = Color(0xFFE2564B)
val ChipBg = Color(0xFFF1F2F6)

private val LightColors = lightColorScheme(
    primary = Accent,
    onPrimary = Color.White,
    background = BgColor,
    surface = CardColor,
    onBackground = Ink,
    onSurface = Ink,
    surfaceVariant = BgColor,
    onSurfaceVariant = Ink2
)

@Composable
fun AppTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LightColors,
        typography = Typography(),
        content = content
    )
}
