package io.github.fleitasklisch.cursada.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import io.github.fleitasklisch.cursada.ui.theme.Paleta as P

/** Se arma en cada composición: los tonos de marca dependen del tema elegido. */
private fun esquema() = lightColorScheme(
  primary = P.marca800, onPrimary = P.white,
  primaryContainer = P.marca100, onPrimaryContainer = P.marca900,
  secondary = P.marca500, tertiary = P.amber600,
  // Chips elegidos (estado de la materia, día, tipo de nota): el tono suave del tema, no el lila de Material.
  secondaryContainer = P.marca100, onSecondaryContainer = P.marca900,
  background = P.gray100, onBackground = P.gray900,
  surface = P.white, onSurface = P.gray900, onSurfaceVariant = P.gray600,
  surfaceContainerHigh = P.white, surfaceContainerHighest = P.white,
  outline = P.gray300, outlineVariant = P.gray200, error = P.red600,
)

@Composable
fun UnajTheme(content: @Composable () -> Unit) =
  MaterialTheme(colorScheme = esquema(), typography = Typography, content = content)
