package com.lofifireplace.mobile.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

object FireplaceColors {
    val Background = Color(0xFF18181A)
    val Card = Color(0xFF242427)
    val Button = Color(0xFF2F2F33)
    val Border = Color(0xFF3A3A40)
    val Input = Color(0xFF1F1F23)
    val Accent = Color(0xFFFF9F43)
    val AccentDark = Color(0xFFCC7622)
    val Danger = Color(0xFFD9534F)
    val Ok = Color(0xFF4CAF7D)
    val Muted = Color(0xFFA8A8AE)
    val Text = Color(0xFFFFFFFF)
}

private val FireplaceDarkScheme = darkColorScheme(
    primary = FireplaceColors.Accent,
    onPrimary = Color.Black,
    secondary = FireplaceColors.Accent,
    onSecondary = Color.Black,
    background = FireplaceColors.Background,
    onBackground = FireplaceColors.Text,
    surface = FireplaceColors.Card,
    onSurface = FireplaceColors.Text,
    surfaceVariant = FireplaceColors.Button,
    onSurfaceVariant = FireplaceColors.Muted,
    outline = FireplaceColors.Border,
    error = FireplaceColors.Danger,
    onError = Color.White,
)

@Composable
fun LofiFireplaceTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = FireplaceDarkScheme,
        content = content,
    )
}
