package io.github.fleitasklisch.cursada.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import io.github.fleitasklisch.cursada.R

/** Geist (fuente del diseño en FigCraft), variable: un solo archivo para todos los pesos. */
private fun geist(w: Int) = Font(R.font.geist, FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))

val Geist = FontFamily(geist(400), geist(500), geist(600), geist(700))

private val base = Typography()
val Typography = Typography(
  displayLarge = base.displayLarge.copy(fontFamily = Geist),
  headlineMedium = base.headlineMedium.copy(fontFamily = Geist),
  titleLarge = base.titleLarge.copy(fontFamily = Geist),
  titleMedium = base.titleMedium.copy(fontFamily = Geist),
  bodyLarge = base.bodyLarge.copy(fontFamily = Geist),
  bodyMedium = base.bodyMedium.copy(fontFamily = Geist),
  bodySmall = base.bodySmall.copy(fontFamily = Geist),
  labelLarge = base.labelLarge.copy(fontFamily = Geist),
  labelMedium = base.labelMedium.copy(fontFamily = Geist),
  labelSmall = base.labelSmall.copy(fontFamily = Geist),
)

val Base = TextStyle(fontFamily = Geist)
