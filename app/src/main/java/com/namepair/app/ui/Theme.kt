package com.namepair.app.ui

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import com.namepair.app.R

val Marker = FontFamily(Font(R.font.caveat_brush))
val Ink = Color(0xFF17204A)
val LoveRed = Color(0xFFD93A2F)
val TagColors = listOf(Color(0xFF1F4FD8), Color(0xFFC4342A), Color(0xFF6A2F9C), Color(0xFF0D6F7D))

private val Light = lightColorScheme(
    primary = Color(0xFF1F4FD8), onPrimary = Color.White,
    primaryContainer = Color(0xFF1F4FD8), onPrimaryContainer = Color.White,
    secondary = Ink, onSecondary = Color.White,
    secondaryContainer = Color(0xFFFFE09A), onSecondaryContainer = Ink,
    background = Color(0xFFFFC233), onBackground = Ink,
    surface = Color(0xFFFFC233), onSurface = Ink,
    surfaceVariant = Color.White, onSurfaceVariant = Color(0xFF3D4570),
    surfaceContainer = Color(0xFFFFF6DF), surfaceContainerHigh = Color(0xFFFFF6DF), surfaceContainerHighest = Color.White,
    surfaceContainerLow = Color.White, outline = Color(0xFF4A5380), outlineVariant = Color(0xFFD9A11F),
    error = Color(0xFFA81E14),
)
private val Dark = darkColorScheme(
    primary = Color(0xFFFFC233), onPrimary = Ink,
    primaryContainer = Color(0xFFFFC233), onPrimaryContainer = Ink,
    secondary = Color(0xFFF4F1E6), onSecondary = Ink,
    secondaryContainer = Color(0xFF33469C), onSecondaryContainer = Color(0xFFF4F1E6),
    background = Color(0xFF13205A), onBackground = Color(0xFFF4F1E6),
    surface = Color(0xFF13205A), onSurface = Color(0xFFF4F1E6),
    surfaceVariant = Color(0xFF1F2F78), onSurfaceVariant = Color(0xFFC9CFEE),
    surfaceContainer = Color(0xFF1A296B), surfaceContainerHigh = Color(0xFF1F2F78), surfaceContainerHighest = Color(0xFF1F2F78),
    surfaceContainerLow = Color(0xFF1F2F78), outline = Color(0xFF9AA5D8), outlineVariant = Color(0xFF33469C),
    error = Color(0xFFFFB4AB),
)

@Composable
fun NamePairTheme(content: @Composable () -> Unit) =
    MaterialTheme(colorScheme = if (isSystemInDarkTheme()) Dark else Light, content = content)
