package io.github.fleitasklisch.cursada.data.plan

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Datos estáticos: se leen de backend/plan-economia.json (empaquetado como asset). */
@Serializable
data class PlanEstudios(
  val version: Int,
  val universidad: String,
  val carrera: String,
  val plan: String,
  val duracionAnios: Int,
  val tituloIntermedio: TituloIntermedio,
  val notaAprobacion: Int = 4,
  val asistenciaMinima: Int = 75,
  val regularidad: ReglaRegularidad = ReglaRegularidad(),
  val materias: List<Materia>,
  val optativas: List<Materia> = emptyList(),
  val extracurriculares: List<Materia> = emptyList(),
) {
  val todas: List<Materia> by lazy { materias + optativas + extracurriculares }
  private val porCodigo by lazy { todas.associateBy { it.codigo } }
  private val ordenObligatorias by lazy { materias.map { it.codigo } }

  fun materia(codigo: String): Materia? = porCodigo[codigo]

  /** Expande rangos como "1-17" a la lista de códigos del plan. */
  fun correlativasDe(m: Materia): List<String> = m.correlativas.flatMap { c ->
    val r = Regex("""^(\d+)-(\d+)$""").find(c)
    if (r == null) listOf(c)
    else {
      val (a, b) = r.destructured
      ordenObligatorias.filter { it.toIntOrNull() in a.toInt()..b.toInt() }
    }
  }
}

/** Cuánto dura la regularidad de una cursada y cuántos finales desaprobados se permiten antes de recursar. */
@Serializable data class ReglaRegularidad(val cuatrimestres: Int = 4, val intentosFinal: Int = 3, val fuente: String = "")

@Serializable data class TituloIntermedio(val nombre: String, val hasta: String)

@Serializable
data class Materia(
  val codigo: String,
  val nombre: String,
  val anio: Int = 0,
  val horas: Int? = null,
  val horasTotales: Int? = null,
  val correlativas: List<String> = emptyList(),
  val slotOptativa: String? = null,
  val slot: String? = null,
  val orientacion: String? = null,
) {
  /** Sigla de 3 letras para la tarjeta de asignatura (MAC, EST, FIN…). */
  val sigla: String get() = nombre.split(' ', ':').firstOrNull { it.length > 3 }?.take(3)?.uppercase() ?: codigo
}

object PlanLoader {
  private val json = Json { ignoreUnknownKeys = true }
  @Volatile private var cache: PlanEstudios? = null

  fun cargar(context: Context): PlanEstudios = cache ?: synchronized(this) {
    cache ?: context.assets.open("plan-economia.json").bufferedReader().use {
      json.decodeFromString(PlanEstudios.serializer(), it.readText())
    }.also { cache = it }
  }
}
