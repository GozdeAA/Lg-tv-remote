package com.bbsh.mylgremote.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

private val RemoteColors = darkColorScheme(
    primary = Accent,
    onPrimary = Color.White,
    secondary = Color(0xFF8E9AAF),
    background = Background,
    surface = Surface,
    surfaceVariant = SurfaceHigh,
    surfaceContainer = Surface,
    surfaceContainerHigh = SurfaceHigh,
    surfaceContainerHighest = Color(0xFF2C3039),
    onSurfaceVariant = OnSurfaceDim,
)

@Composable
fun MyLgRemoteTheme(content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = RemoteColors, typography = Typography, content = content)
}
