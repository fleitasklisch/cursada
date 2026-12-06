package io.github.fleitasklisch.cursada.ui.theme

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import io.github.fleitasklisch.cursada.data.plan.Tema

// Generado desde FigCraft (colección «Colores») con variable.export
object Paleta {
  val amber50 = Color(0xFFFFF8EE)
  val amber100 = Color(0xFFFFF1DC)
  val amber200 = Color(0xFFFFDFB0)
  val amber300 = Color(0xFFFFC777)
  val amber400 = Color(0xFFF8A73D)
  val amber500 = Color(0xFFE08A14)
  val amber600 = Color(0xFFC27306)
  val amber700 = Color(0xFFA35F00)
  val amber800 = Color(0xFF844C06)
  val amber900 = Color(0xFF6C3F0A)
  val amber950 = Color(0xFF3D2103)
  val gray50 = Color(0xFFF7F8FA)
  val gray100 = Color(0xFFF2F4F7)
  val gray200 = Color(0xFFE5E8EC)
  val gray300 = Color(0xFFD0D5DB)
  val gray400 = Color(0xFF9AA2AD)
  val gray500 = Color(0xFF757E8A)
  val gray600 = Color(0xFF5E6773)
  val gray700 = Color(0xFF474E58)
  val gray800 = Color(0xFF31363D)
  val gray900 = Color(0xFF222529)
  val gray950 = Color(0xFF14171A)
  val green50 = Color(0xFFEEF9F3)
  val green100 = Color(0xFFE2F3EA)
  val green200 = Color(0xFFBFE5D0)
  val green300 = Color(0xFF8CD0AE)
  val green400 = Color(0xFF4FB283)
  val green500 = Color(0xFF2A9763)
  val green600 = Color(0xFF1A7F50)
  val green700 = Color(0xFF156642)
  val green800 = Color(0xFF135237)
  val green900 = Color(0xFF10432E)
  val green950 = Color(0xFF08261A)
  val red50 = Color(0xFFFEF2F2)
  val red100 = Color(0xFFFDE3E3)
  val red200 = Color(0xFFFBCACA)
  val red300 = Color(0xFFF6A3A3)
  val red400 = Color(0xFFEE6E6E)
  val red500 = Color(0xFFE04646)
  val red600 = Color(0xFFC72E2E)
  val red700 = Color(0xFFA62424)
  val red800 = Color(0xFF892222)
  val red900 = Color(0xFF722222)
  val red950 = Color(0xFF3E0D0D)
  /*
   * Tonos de la marca: cambian con el tema (FigCraft, colección «Tema»: Cursada, UNAJ, UNQ).
   * Se leen de un estado de Compose, así que cambiar el tema recompone la app y los widgets.
   */
  var escala by mutableStateOf(Escala.CURSADA)
  val marca50 get() = escala.tonos[0]
  val marca100 get() = escala.tonos[1]
  val marca200 get() = escala.tonos[2]
  val marca300 get() = escala.tonos[3]
  val marca400 get() = escala.tonos[4]
  val marca500 get() = escala.tonos[5]
  val marca600 get() = escala.tonos[6]
  val marca700 get() = escala.tonos[7]
  val marca800 get() = escala.tonos[8]
  val marca900 get() = escala.tonos[9]
  val marca950 get() = escala.tonos[10]
  /** marca/logo: la «C» y el punto del isologo. */
  val logo get() = escala.logo
  /** marca/progreso: barras sobre la tarjeta de color. */
  val progreso get() = escala.progreso
  /** Drawables estáticos (XML) que acompañan al tema: hay versión azul y bordó. */
  val bordo get() = escala.icono == "bordo"
  // Entregas y TPs
  val violet100 = Color(0xFFEFEAFB)
  val violet500 = Color(0xFF7B5BD6)
  val violet800 = Color(0xFF4A2E99)
  val white = Color(0xFFFFFFFF)
}

/** Escala de 11 tonos (50 a 950) de un tema. [icono]: «azul» o «bordo», para elegir drawables (widgets, notificaciones). */
class Escala(val tonos: List<Color>, val logo: Color, val progreso: Color, val icono: String = "azul") {
  companion object {
    private val PASOS = listOf("50", "100", "200", "300", "400", "500", "600", "700", "800", "900", "950")

    /** Azul Cursada (el de la UNAJ): el de siempre, y el que se usa antes de leer el tema. */
    val CURSADA = Escala(
      listOf(
        Color(0xFFF0F8FD), Color(0xFFE4F2FB), Color(0xFFC3E2F5), Color(0xFF8FCAEE), Color(0xFF54B0E3), Color(0xFF2899D7),
        Color(0xFF1B7FBD), Color(0xFF156B9F), Color(0xFF0F5982), Color(0xFF0E4A6B), Color(0xFF092F45),
      ),
      logo = Color(0xFF54B0E3), progreso = Color(0xFF54B0E3),
    )

    fun de(t: Tema): Escala {
      val tono = { paso: String -> t.escala[paso]?.let(::hex) }
      val tonos = PASOS.mapIndexed { i, p -> tono(p) ?: CURSADA.tonos[i] }
      return Escala(tonos, tono(t.logo) ?: tonos[4], tono(t.progreso) ?: tonos[4], t.icono)
    }

    private fun hex(s: String) = Color(android.graphics.Color.parseColor(s))
  }
}
