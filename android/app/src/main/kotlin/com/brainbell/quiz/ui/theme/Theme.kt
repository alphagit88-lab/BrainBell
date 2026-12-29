package com.brainbell.quiz.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable

// shortcut: light colors only, add a dark scheme when the design has one
private val Colors =
  lightColorScheme(
    primary = Primary,
    primaryContainer = PrimaryContainer,
    onPrimaryContainer = Navy,
    secondaryContainer = PrimarySoft,
    background = Surface,
    onBackground = Navy,
    surface = Surface,
    onSurface = Navy,
    onSurfaceVariant = NavySoft,
    surfaceContainer = SurfaceContainer,
    outlineVariant = OutlineVariant,
    error = ErrorText,
  )

@Composable
fun BrainBellTheme(content: @Composable () -> Unit) {
  MaterialTheme(colorScheme = Colors, typography = Typography, content = content)
}
