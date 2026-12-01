package io.github.fleitasklisch.cursada.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import io.github.fleitasklisch.cursada.ui.theme.Paleta as P

private val Esquema = lightColorScheme(
  primary = P.unaj800, onPrimary = P.white,
  primaryContainer = P.unaj100, onPrimaryContainer = P.unaj900,
  secondary = P.unaj500, tertiary = P.amber600,
  background = P.gray100, onBackground = P.gray900,
  surface = P.white, onSurface = P.gray900, onSurfaceVariant = P.gray600,
  surfaceContainerHigh = P.white, surfaceContainerHighest = P.white,
  outline = P.gray300, outlineVariant = P.gray200, error = P.red600,
)

@Composable
fun UnajTheme(content: @Composable () -> Unit) =
  MaterialTheme(colorScheme = Esquema, typography = Typography, content = content)
