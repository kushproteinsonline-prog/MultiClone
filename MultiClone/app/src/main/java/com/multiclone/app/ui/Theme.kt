package com.multiclone.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

private val Light = lightColorScheme(
    primary = Color(0xFF5B3FD6), onPrimary = Color.White,
    primaryContainer = Color(0xFFE6DEFF), onPrimaryContainer = Color(0xFF1E0A63),
    secondary = Color(0xFF2F6BFF), onSecondary = Color.White,
    secondaryContainer = Color(0xFFDCE6FF), onSecondaryContainer = Color(0xFF00205C),
    background = Color(0xFFFBF9FF), surface = Color(0xFFFBF9FF),
    surfaceVariant = Color(0xFFEDE8F7)
)
private val Dark = darkColorScheme(
    primary = Color(0xFFC9BDFF), onPrimary = Color(0xFF2D1A8F),
    primaryContainer = Color(0xFF433AA8), onPrimaryContainer = Color(0xFFE6DEFF),
    secondary = Color(0xFFB3C7FF), onSecondary = Color(0xFF002A78),
    secondaryContainer = Color(0xFF1F3F8C), onSecondaryContainer = Color(0xFFDCE6FF),
    background = Color(0xFF121016), surface = Color(0xFF121016),
    surfaceVariant = Color(0xFF2A2633)
)

@Composable
fun MultiCloneTheme(theme: String, content: @Composable () -> Unit) {
    val dark = when (theme) {
        "dark" -> true
        "light" -> false
        else -> isSystemInDarkTheme()
    }
    MaterialTheme(
        colorScheme = if (dark) Dark else Light,
        shapes = Shapes(
            small = RoundedCornerShape(12.dp), medium = RoundedCornerShape(20.dp),
            large = RoundedCornerShape(28.dp)
        ),
        content = content
    )
}
