package io.github.fleitasklisch.cursada.data.plan

import android.content.Context
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Datos estáticos de una carrera: se leen de backend/carreras/<id>.json (empaquetado como asset). */
@Serializable
data class PlanEstudios(
  val version: Int,
  val id: String = "",
  val universidad: String,
  /** Sigla de la universidad (UNQ, UNAJ…). */
  val sigla: String = "",
  val carrera: String,
  /** Nombre corto para la tarjeta y las listas («Lic. en Administración»). */
  val corto: String = carrera,
  /** Cómo se llama en el selector de la tarjeta: «Técnico», «Licenciatura». */
  val etiqueta: String = "Licenciatura",
  /** Artículo de [etiqueta]: «el Técnico», «la Licenciatura». */
  val articulo: String = "la",
  /** grado o tecnicatura. */
  val tipo: String = "grado",
  /** Título que se obtiene («Licenciado/a en Economía»). */
  val titulo: String = carrera,
  val plan: String,
  /** Línea chica debajo del nombre en la tarjeta («Plan 2020», «UNQ · Virtual»). */
  val detalle: String = "",
  val modalidad: String = "",
  val creditos: String = "",
  val duracionAnios: Int = 0,
  val tituloIntermedio: TituloIntermedio? = null,
  val notaAprobacion: Int = 4,
  val asistenciaMinima: Int = 75,
  val regularidad: ReglaRegularidad = ReglaRegularidad(),
  /** Si las materias se muestran con su número (sirve cuando las correlativas se piden por número). */
  val mostrarCodigos: Boolean = true,
  /** Pestañas del plan. Sin bloques, el plan se agrupa por año (más optativas y extracurriculares). */
  val bloques: List<Bloque> = emptyList(),
  val materias: List<Materia>,
  val optativas: List<Materia> = emptyList(),
  val extracurriculares: List<Materia> = emptyList(),
  /** Carreras con las que se puede sumar: comparten materias, así que lo aprobado cuenta para las dos. */
  val acoples: List<Acople> = emptyList(),
) {
  val todas: List<Materia> by lazy { materias + optativas + extracurriculares }
  private val porCodigo by lazy { todas.associateBy { it.codigo } }
  private val ordenObligatorias by lazy { materias.map { it.codigo } }

  val esTecnicatura: Boolean get() = tipo == "tecnicatura"

  fun materia(codigo: String): Materia? = porCodigo[codigo]
  fun tiene(codigo: String): Boolean = codigo in porCodigo
  fun bloque(id: String?): Bloque? = bloques.firstOrNull { it.id == id }
  fun acople(id: String?): Acople? = acoples.firstOrNull { it.carrera == id }

  /** Materias (no las electivas «comodín») que pertenecen a un bloque, para la pestaña y los requisitos. */
  fun delBloque(id: String): List<Materia> = todas.filter { it.bloque == id }

  /** Materias que se cuentan para el título intermedio de la misma carrera (por ejemplo, 1 a 21). */
  val delIntermedio: Set<String> by lazy {
    val hasta = tituloIntermedio?.hasta?.toIntOrNull() ?: return@lazy emptySet()
    materias.map { it.codigo }.filter { (it.toIntOrNull() ?: Int.MAX_VALUE) <= hasta }.toSet()
  }

  /** Número que se muestra al lado de la materia; null si el plan no usa números. */
  fun numero(m: Materia): String? = m.numero ?: m.codigo.takeIf { mostrarCodigos }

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

/** Grupo de materias del plan (Ciclo básico, Nivel I, Electivas…). */
@Serializable
data class Bloque(
  val id: String,
  val nombre: String,
  /** Cuántas hay que aprobar de este bloque (electivas: 4 de 12). */
  val elegir: Int? = null,
  /** Para cursar cualquier materia del bloque hay que tener aprobado un porcentaje de otros bloques. */
  val requisitos: List<RequisitoBloque> = emptyList(),
)

@Serializable data class RequisitoBloque(val bloque: String, val porcentaje: Int)

/** Otra carrera que se puede sumar. [electivas]: las que hay que elegir para que todo cuente en las dos. */
@Serializable
data class Acople(val carrera: String, val electivas: List<String> = emptyList(), val aviso: String = "", val fuente: String = "")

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
  val bloque: String? = null,
  /** Número en el plan, si no coincide con el código. */
  val numero: String? = null,
) {
  /** Sigla de 3 letras para la tarjeta de asignatura (MAC, EST, FIN…). */
  val sigla: String get() = nombre.split(' ', ':').firstOrNull { it.length > 3 }?.take(3)?.uppercase() ?: codigo
}

/* ---------- Universidades y temas ---------- */

@Serializable
data class Catalogo(val version: Int, val temaPorDefecto: Tema, val universidades: List<Universidad>)

@Serializable
data class Universidad(
  val id: String,
  val sigla: String,
  val nombre: String,
  /** Para listas y encabezados («Univ. Nacional de Quilmes»). */
  val corto: String = nombre,
  val lugar: String = "",
  val carreras: List<String>,
  /** Sin tema, la app usa el azul de Cursada. */
  val tema: Tema? = null,
)

/**
 * Escala de 11 tonos (50 a 950) y qué tono usan el logo y las barras de progreso sobre fondo oscuro.
 * [icono]: color de los íconos de la app que le corresponden (hay versiones «azul» y «bordo» en res/mipmap).
 */
@Serializable
data class Tema(val nombre: String, val escala: Map<String, String>, val logo: String = "400", val progreso: String = "400", val icono: String = "azul")

object PlanLoader {
  private val json = Json { ignoreUnknownKeys = true }
  private val planes = mutableMapOf<String, PlanEstudios>()
  @Volatile private var catalogo: Catalogo? = null

  /** Carrera que se usa si todavía no se eligió ninguna (los que ya tenían la app antes de que hubiera varias). */
  const val POR_DEFECTO = "unaj-economia"

  fun catalogo(context: Context): Catalogo = catalogo ?: synchronized(this) {
    catalogo ?: context.assets.open("universidades.json").bufferedReader().use {
      json.decodeFromString(Catalogo.serializer(), it.readText())
    }.also { catalogo = it }
  }

  fun cargar(context: Context, id: String = POR_DEFECTO): PlanEstudios = synchronized(this) {
    planes.getOrPut(id) {
      val archivo = runCatching { context.assets.open("carreras/$id.json") }.getOrElse { context.assets.open("carreras/$POR_DEFECTO.json") }
      archivo.bufferedReader().use { json.decodeFromString(PlanEstudios.serializer(), it.readText()) }
    }
  }

  fun universidadDe(context: Context, carrera: String): Universidad? = catalogo(context).universidades.firstOrNull { carrera in it.carreras }
}
