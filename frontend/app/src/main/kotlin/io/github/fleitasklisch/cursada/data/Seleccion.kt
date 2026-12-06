package io.github.fleitasklisch.cursada.data

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import io.github.fleitasklisch.cursada.data.plan.PlanLoader
import io.github.fleitasklisch.cursada.data.plan.Tema
import io.github.fleitasklisch.cursada.data.plan.Universidad
import io.github.fleitasklisch.cursada.ui.theme.Escala
import io.github.fleitasklisch.cursada.ui.theme.Paleta
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** De dónde salen los colores de la app (pantalla «Apariencia»). */
enum class Colores { DEFECTO, UNIVERSIDAD, OTRA }

/** Estilos del ícono de la app (FigCraft › Logo propio › Ícono app). */
enum class EstiloIcono(val nombre: String) { CLARO("Claro"), LLENO("Lleno"), OSCURO("Oscuro") }

/**
 * Qué carrera sigue la persona y cómo quiere ver la app. Se guarda en las preferencias (no en Room)
 * porque hace falta antes de dibujar la primera pantalla y los widgets.
 */
@Serializable
data class Seleccion(
  /** null: instalación nueva que todavía no eligió carrera. */
  val carrera: String? = null,
  /** Carrera que se sumó (la licenciatura de una tecnicatura, o al revés). */
  val acople: String? = null,
  /** Cuál de las dos se muestra en «Mi carrera». */
  val vista: String? = null,
  val colores: Colores = Colores.UNIVERSIDAD,
  /** Con [Colores.OTRA]: de qué universidad son los colores. */
  val otraUniversidad: String? = null,
  val icono: EstiloIcono = EstiloIcono.CLARO,
  /** Si el ícono toma el color del tema; si no, queda siempre azul. */
  val iconoConTema: Boolean = true,
) {
  /** Los que ya usaban la app cuando había una sola carrera siguen en Economía. */
  val principal: String get() = carrera ?: PlanLoader.POR_DEFECTO
  val enVista: String get() = vista?.takeIf { it == principal || it == acople } ?: principal
  /** La otra carrera del acople (la que no se está mostrando). */
  val otra: String? get() = if (acople == null) null else if (enVista == principal) acople else principal
}

object Preferencias {
  private const val ARCHIVO = "cursada"
  private const val CLAVE = "seleccion"
  private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

  fun leer(ctx: Context): Seleccion =
    ctx.getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE).getString(CLAVE, null)
      ?.let { runCatching { json.decodeFromString(Seleccion.serializer(), it) }.getOrNull() } ?: Seleccion()

  fun guardar(ctx: Context, s: Seleccion) {
    ctx.getSharedPreferences(ARCHIVO, Context.MODE_PRIVATE).edit().putString(CLAVE, json.encodeToString(Seleccion.serializer(), s)).apply()
  }
}

/** Colores de la app y del ícono según la [Seleccion]. */
object Apariencia {
  fun universidad(ctx: Context, s: Seleccion): Universidad? = PlanLoader.universidadDe(ctx, s.principal)

  fun tema(ctx: Context, s: Seleccion): Tema {
    val cat = PlanLoader.catalogo(ctx)
    val elegido = when (s.colores) {
      Colores.DEFECTO -> null
      Colores.UNIVERSIDAD -> universidad(ctx, s)?.tema
      Colores.OTRA -> cat.universidades.firstOrNull { it.id == s.otraUniversidad }?.tema
    }
    return elegido ?: cat.temaPorDefecto
  }

  /** Pinta la app con el tema elegido (se llama al abrir y cada vez que cambia). */
  fun aplicar(ctx: Context, s: Seleccion) {
    Paleta.escala = Escala.de(tema(ctx, s))
  }

  /** Color del ícono: el del tema (si hay íconos de ese color) o siempre azul. */
  private fun colorIcono(ctx: Context, s: Seleccion): String =
    if (s.iconoConTema && tema(ctx, s).icono == "bordo") "Bordo" else "Azul"

  private fun alias(estilo: EstiloIcono, color: String) = "io.github.fleitasklisch.cursada.Icono${estilo.nombre}$color"
  private val TODOS = EstiloIcono.entries.flatMap { e -> listOf("Azul", "Bordo").map { alias(e, it) } }

  /**
   * Cambia el ícono de la pantalla de inicio habilitando uno de los activity-alias del manifiesto.
   * Android tarda unos segundos en mostrarlo y algunos launchers cierran la app al hacerlo.
   */
  fun aplicarIcono(ctx: Context, s: Seleccion) {
    val elegido = alias(s.icono, colorIcono(ctx, s))
    val pm = ctx.packageManager
    val actual = TODOS.firstOrNull { pm.getComponentEnabledSetting(ComponentName(ctx, it)) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED }
      ?: alias(EstiloIcono.CLARO, "Azul") // el habilitado por defecto en el manifiesto
    if (actual == elegido) return
    pm.setComponentEnabledSetting(ComponentName(ctx, elegido), PackageManager.COMPONENT_ENABLED_STATE_ENABLED, PackageManager.DONT_KILL_APP)
    TODOS.filter { it != elegido }.forEach {
      pm.setComponentEnabledSetting(ComponentName(ctx, it), PackageManager.COMPONENT_ENABLED_STATE_DISABLED, PackageManager.DONT_KILL_APP)
    }
  }
}
