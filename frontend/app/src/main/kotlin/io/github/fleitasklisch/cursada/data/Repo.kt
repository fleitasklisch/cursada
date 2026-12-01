package io.github.fleitasklisch.cursada.data

import android.content.Context
import io.github.fleitasklisch.cursada.data.db.Asistencia
import io.github.fleitasklisch.cursada.data.db.Cursada
import io.github.fleitasklisch.cursada.data.db.EstadoAsistencia
import io.github.fleitasklisch.cursada.data.db.Estado
import io.github.fleitasklisch.cursada.data.db.Evento
import io.github.fleitasklisch.cursada.data.db.Horario
import io.github.fleitasklisch.cursada.data.db.Nota
import io.github.fleitasklisch.cursada.data.db.TipoNota
import io.github.fleitasklisch.cursada.data.db.Perfil
import io.github.fleitasklisch.cursada.data.db.Recordatorio
import io.github.fleitasklisch.cursada.data.db.TipoEvento
import io.github.fleitasklisch.cursada.data.db.UnajDb
import io.github.fleitasklisch.cursada.data.plan.Materia
import io.github.fleitasklisch.cursada.data.plan.PlanEstudios
import io.github.fleitasklisch.cursada.data.plan.PlanLoader
import io.github.fleitasklisch.cursada.notif.Sincronizador
import io.github.fleitasklisch.cursada.data.db.Backup
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.Json
import kotlinx.coroutines.flow.combine
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.temporal.ChronoUnit

data class MateriaVista(
  val materia: Materia,
  val cursada: Cursada?,
  val estado: Estado,
  val faltan: List<String>, // correlativas que todavía no están regularizadas/aprobadas
  val horarios: List<Horario>,
  val notas: List<Nota>,
  val asistencia: Asis,
  /** Hasta cuándo vale la regularidad (solo si está regular y sabemos desde cuándo). */
  val vence: LocalDate? = null,
) {
  val disponible: Boolean get() = faltan.isEmpty()
}

/** Fecha en que vence la regularidad: [ReglaRegularidad.cuatrimestres] × 6 meses desde que quedó regular. */
fun venceRegularidad(c: Cursada?, plan: PlanEstudios): LocalDate? =
  c?.takeIf { it.estado == Estado.REGULAR }?.fechaRegularidad?.let { LocalDate.ofEpochDay(it).plusMonths(plan.regularidad.cuatrimestres * 6L) }

/** «en 3 días», «mañana», «hoy», «hace 2 días». */
fun enDias(dia: LocalDate, hoy: LocalDate = LocalDate.now()): String = when (val d = ChronoUnit.DAYS.between(hoy, dia)) {
  0L -> "hoy"; 1L -> "mañana"; -1L -> "ayer"
  in 2L..59L -> "en $d días"
  in 60L..729L -> "en ${d / 30} meses"
  in Long.MIN_VALUE..-2L -> "hace ${-d} días"
  else -> "en ${d / 365} años"
}

/** Texto de cuántas faltas quedan antes de quedar libre. */
fun textoFaltas(restantes: Int): String = when {
  restantes < 0 -> "Te pasaste del límite de faltas"
  restantes == 0 -> "No podés faltar más"
  restantes == 1 -> "Podés faltar 1 vez más"
  else -> "Podés faltar $restantes veces más"
}

/** Asistencia calculada: cada clase entre inicio y fin de cursada cuenta como presente salvo excepción marcada. */
data class Asis(
  val fechas: List<Pair<LocalDate, EstadoAsistencia?>>,
  /** Clases que todavía no empezaron (más cercana primero): solo pueden quedar pendientes o «sin clase». */
  val futuras: List<Pair<LocalDate, EstadoAsistencia?>> = emptyList(),
  /** Sin fecha de fin no sabemos cuántas clases tiene la cursada. */
  val conFin: Boolean = false,
) {
  val presentes = fechas.count { (it.second ?: EstadoAsistencia.PRESENTE) == EstadoAsistencia.PRESENTE }
  val ausentes = fechas.count { it.second == EstadoAsistencia.AUSENTE }
  val sinClase = fechas.count { it.second == EstadoAsistencia.SIN_CLASE }
  val pct: Int? = (presentes + ausentes).takeIf { it > 0 }?.let { presentes * 100 / it }
  /** Clases que cuentan para el porcentaje (todas menos las «sin clase»), pasadas y futuras. */
  val totalClases = (fechas + futuras).count { it.second != EstadoAsistencia.SIN_CLASE }

  /** Faltas que todavía podés tener sin quedar libre (negativo: ya te pasaste); null si no hay fecha de fin. */
  fun faltasRestantes(minimo: Int): Int? =
    if (!conFin || totalClases == 0) null else totalClases * (100 - minimo) / 100 - ausentes
}

fun calcularAsistencia(c: Cursada?, horarios: List<Horario>, registros: List<Asistencia>, ahora: LocalDateTime = LocalDateTime.now()): Asis {
  val regs = registros.associateBy { it.fecha }
  val hoy = ahora.toLocalDate()
  val fechas = mutableSetOf<LocalDate>()
  val futuras = mutableSetOf<LocalDate>()
  val inicio = c?.inicioCursada?.let(LocalDate::ofEpochDay)
  if (inicio != null) {
    // Sin fecha de fin mostramos las próximas 4 semanas.
    val fin = c.finCursada?.let(LocalDate::ofEpochDay) ?: maxOf(inicio, hoy).plusWeeks(4)
    var d: LocalDate = inicio
    while (!d.isAfter(fin)) {
      val dia = d
      horarios.filter { it.diaSemana == dia.dayOfWeek.value }.forEach {
        if (dia.atStartOfDay().plusMinutes(it.inicio.toLong()).isAfter(ahora)) futuras += dia else fechas += dia
      }
      d = d.plusDays(1)
    }
  }
  futuras -= fechas
  // Presente/ausente ya respondido desde la notificación (puede llegar 15 min antes) cuenta como clase pasada.
  futuras.removeAll { regs[it.toEpochDay()]?.estado.let { e -> e == EstadoAsistencia.PRESENTE || e == EstadoAsistencia.AUSENTE } }
  fechas += regs.keys.map(LocalDate::ofEpochDay).filter { !it.isAfter(hoy) && it !in futuras } // lo marcado desde notificaciones
  return Asis(
    fechas.sortedDescending().map { it to regs[it.toEpochDay()]?.estado },
    futuras.sorted().map { it to regs[it.toEpochDay()]?.estado },
    conFin = inicio != null && c.finCursada != null,
  )
}

data class Resumen(
  val perfil: Perfil,
  val aprobadas: Int,
  val total: Int,
  val cursando: Int,
  val finalesPendientes: Int,
  val promedio: Double?,
) {
  val porcentaje: Int get() = if (total == 0) 0 else aprobadas * 100 / total
}

/** Une el plan estático (JSON) con los datos personales (Room). */
class Repo(private val context: Context) {
  val plan: PlanEstudios = PlanLoader.cargar(context)
  val dao = UnajDb.get(context).dao()

  val perfil: Flow<Perfil?> = dao.perfil()
  val eventos = dao.eventos()
  val recordatorios = dao.recordatorios()
  val horarios = dao.horarios()

  val materias: Flow<List<MateriaVista>> =
    combine(dao.cursadas(), dao.horarios(), dao.notas(), dao.asistencias()) { c, h, n, a -> vistas(c, h, n, a) }

  val resumen: Flow<Resumen> = combine(dao.perfil(), dao.cursadas(), dao.promedio()) { p, c, prom ->
    resumir(p ?: Perfil(), c, prom)
  }

  fun vistas(cursadas: List<Cursada>, horarios: List<Horario>, notas: List<Nota>, asistencias: List<Asistencia>): List<MateriaVista> {
    val porCodigo = cursadas.associateBy { it.codigo }
    val estado = { cod: String -> estadoEfectivo(cod, porCodigo) }
    return plan.todas.map { m ->
      MateriaVista(
        materia = m,
        cursada = porCodigo[m.codigo],
        estado = estado(m.codigo),
        faltan = plan.correlativasDe(m).filter { estado(it) < Estado.REGULAR },
        horarios = horarios.filter { it.codigo == m.codigo },
        notas = notas.filter { it.codigo == m.codigo },
        asistencia = calcularAsistencia(porCodigo[m.codigo], horarios.filter { it.codigo == m.codigo }, asistencias.filter { it.codigo == m.codigo }),
        vence = venceRegularidad(porCodigo[m.codigo], plan),
      )
    }
  }

  /** Las optativas I/II del plan se cumplen aprobando cualquier optativa de ese "slot". */
  private fun estadoEfectivo(codigo: String, c: Map<String, Cursada>): Estado {
    val propio = c[codigo]?.estado ?: Estado.PENDIENTE
    val slot = plan.materia(codigo)?.slotOptativa ?: return propio
    val deOptativas = plan.optativas.filter { it.slot == slot }.mapNotNull { c[it.codigo]?.estado }
    return (deOptativas + propio).max()
  }

  fun resumir(p: Perfil, cursadas: List<Cursada>, promedio: Double?): Resumen {
    val c = cursadas.associateBy { it.codigo }
    val estados = plan.materias.map { estadoEfectivo(it.codigo, c) }
    return Resumen(
      perfil = p,
      aprobadas = estados.count { it == Estado.APROBADA },
      total = plan.materias.size,
      cursando = cursadas.count { it.estado == Estado.CURSANDO },
      finalesPendientes = cursadas.count { it.estado == Estado.REGULAR },
      promedio = promedio,
    )
  }

  /* ---------- Escrituras: cada cambio reprograma alarmas y refresca widgets ---------- */

  private suspend fun <T> cambio(block: suspend () -> T): T = block().also { Sincronizador.refrescar(context) }

  suspend fun guardarPerfil(p: Perfil) = cambio { dao.guardarPerfil(p) }
  suspend fun guardarCursada(c: Cursada) = cambio { dao.guardarCursada(c) }

  /**
   * Aplica el cambio sobre lo que está guardado ahora, no sobre una copia que la pantalla leyó antes:
   * así cerrar la ficha no pisa las fechas de cursada que se cargaron mientras estaba abierta.
   */
  suspend fun editarCursada(codigo: String, f: (Cursada) -> Cursada) = cambio {
    cursadaLock.withLock { dao.guardarCursada(f(dao.cursadaAhora(codigo) ?: Cursada(codigo))) }
  }
  private val cursadaLock = Mutex()

  /** Para guardados que tienen que terminar aunque la pantalla que los pidió ya se haya cerrado. */
  val fondo = CoroutineScope(SupervisorJob() + Dispatchers.Default)
  suspend fun agregarHorario(h: Horario) = cambio { dao.insertarHorario(h) }
  suspend fun borrarHorario(h: Horario) = cambio { dao.borrarHorario(h) }
  suspend fun agregarNota(n: Nota) = cambio { dao.insertarNota(n) }
  suspend fun borrarNota(n: Nota) = cambio { dao.borrarNota(n) }
  suspend fun guardarEvento(e: Evento) = cambio { dao.guardarEvento(e) }
  suspend fun borrarEvento(e: Evento) = cambio { dao.borrarEvento(e) }
  suspend fun guardarRecordatorio(r: Recordatorio) = cambio { dao.guardarRecordatorio(r) }
  suspend fun marcarHecho(id: Long, hecho: Boolean) = cambio { dao.marcarHecho(id, hecho) }
  suspend fun borrarRecordatorio(r: Recordatorio) = cambio { dao.borrarRecordatorio(r) }
  suspend fun marcarAsistencia(a: Asistencia) = cambio { dao.guardarAsistencia(a) }
  suspend fun quitarAsistencia(codigo: String, fecha: Long) = cambio { dao.borrarAsistencia(codigo, fecha) }

  /* ---------- Backup (archivo .json elegido por el usuario) ---------- */
  private val json = Json { prettyPrint = true; ignoreUnknownKeys = true; encodeDefaults = true }

  suspend fun exportar(): String = json.encodeToString(
    Backup.serializer(),
    Backup(
      creado = LocalDateTime.now().toString(), versionBase = 2, perfil = dao.perfilAhora(),
      cursadas = dao.cursadasAhora(), horarios = dao.horariosAhora(), notas = dao.notasAhora(),
      eventos = dao.eventosAhora(), recordatorios = dao.recordatoriosAhora(), asistencias = dao.asistenciasAhora(),
    ),
  )

  /** Valida el archivo antes de tocar nada; si no es un backup de esta app, lanza una excepción. */
  suspend fun importar(texto: String): Backup {
    val b = json.decodeFromString(Backup.serializer(), texto)
    require(b.app == "UNAJ Economía") { "No es un backup de esta app" }
    cambio { dao.reemplazarTodo(b) }
    return b
  }

  /* ---------- Lecturas para widgets y notificaciones ---------- */

  private fun armar(c: List<Cursada>, h: List<Horario>, e: List<Evento>, r: List<Recordatorio>, a: List<Asistencia>, p: Perfil?): Instantanea {
    val ahora = System.currentTimeMillis()
    val prom = c.filter { it.estado == Estado.APROBADA }.mapNotNull { it.notaFinal }.filter { it in 1.0..10.0 }.average().takeIf { !it.isNaN() }
    val cursando = c.filter { it.estado == Estado.CURSANDO }.map { it.codigo }.toSet()
    return Instantanea(plan, c, h.filter { it.codigo in cursando }, e.filter { it.fechaHora >= ahora }, r.filter { !it.hecho }, a, resumir(p ?: Perfil(), c, prom))
  }

  suspend fun instantanea(): Instantanea =
    armar(dao.cursadasAhora(), dao.horariosAhora(), dao.eventosDesde(0), dao.pendientesAhora(), dao.asistenciasAhora(), dao.perfilAhora())

  // El perfil trae la meta de promedio que muestra el widget «Mi carrera».
  val instantaneaFlow: Flow<Instantanea> =
    combine(
      combine(dao.cursadas(), dao.horarios(), dao.eventos(), dao.recordatorios(), dao.asistencias(), ::Quinteto), dao.perfil(),
    ) { (c, h, e, r, a), p -> armar(c, h, e, r, a, p) }

  private data class Quinteto(val c: List<Cursada>, val h: List<Horario>, val e: List<Evento>, val r: List<Recordatorio>, val a: List<Asistencia>)

  companion object {
    @Volatile private var instancia: Repo? = null
    fun get(context: Context): Repo = instancia ?: synchronized(this) {
      instancia ?: Repo(context.applicationContext).also { instancia = it }
    }
  }
}

/** Foto del estado actual, usada por widgets, alarmas y workers. */
data class Instantanea(
  val plan: PlanEstudios,
  val cursadas: List<Cursada>,
  val horarios: List<Horario>,
  val eventos: List<Evento>,
  val pendientes: List<Recordatorio>,
  val asistencias: List<Asistencia>,
  val resumen: Resumen,
) {
  fun nombre(codigo: String?) = codigo?.let { plan.materia(it)?.nombre } ?: ""

  /** Próximas ocurrencias de clase (a partir de ahora). */
  fun proximasClases(desde: LocalDateTime = LocalDateTime.now()): List<Pair<LocalDateTime, Horario>> =
    horarios.map { proximaOcurrencia(it, desde) to it }.sortedBy { it.first }

  fun clasesDe(dia: LocalDate) = horarios.filter { it.diaSemana == dia.dayOfWeek.value }.sortedBy { it.inicio }

  fun asistencia(codigo: String) =
    calcularAsistencia(cursadas.find { it.codigo == codigo }, horarios.filter { it.codigo == codigo }, asistencias.filter { it.codigo == codigo })

  /** (código, porcentaje) de la cursada con peor asistencia. */
  val peorAsistencia: Pair<String, Int>?
    get() = cursadas.filter { it.estado == Estado.CURSANDO }
      .mapNotNull { c -> asistencia(c.codigo).pct?.let { c.codigo to it } }.minByOrNull { it.second }

  fun faltasRestantes(codigo: String) = asistencia(codigo).faltasRestantes(plan.asistenciaMinima)

  /** (código, fecha de vencimiento) de cada materia regular con fecha cargada. */
  val vencimientos: List<Pair<String, LocalDate>>
    get() = cursadas.mapNotNull { c -> venceRegularidad(c, plan)?.let { c.codigo to it } }.sortedBy { it.second }

  /** Próxima evaluación (parcial, entrega o final), la más cercana. */
  val proximaEvaluacion: Evento? get() = eventos.firstOrNull { it.tipo != TipoEvento.TRAMITE }

  /** Todos los parciales, entregas y finales que vienen, del más cercano al más lejano. */
  val evaluaciones: List<Evento> get() = eventos.filter { it.tipo != TipoEvento.TRAMITE }.sortedBy { it.fechaHora }

  /** (código, porcentaje) de cada cursada con asistencia, de la más comprometida a la más holgada. */
  val asistenciasEnCurso: List<Pair<String, Int>>
    get() = cursadas.filter { it.estado == Estado.CURSANDO }
      .mapNotNull { c -> asistencia(c.codigo).pct?.let { c.codigo to it } }.sortedBy { it.second }

  /** Las próximas [n] clases en orden, aunque sean de la misma materia (hasta dos semanas adelante). */
  fun proximasClasesSeguidas(n: Int, desde: LocalDateTime = LocalDateTime.now()): List<Pair<LocalDateTime, Horario>> =
    (0L..13L).asSequence().flatMap { d ->
      val dia = desde.toLocalDate().plusDays(d)
      clasesDe(dia).map { dia.atStartOfDay().plusMinutes(it.inicio.toLong()) to it }
    }.filter { it.first > desde }.take(n).toList()

  /**
   * Clase de hoy que ya empezó (o empieza en 15 min, cuando llega la notificación) y todavía no se marcó,
   * dentro de las fechas de cursada: el widget pregunta si fuiste.
   */
  fun claseSinMarcar(ahora: LocalDateTime = LocalDateTime.now()): Horario? {
    val hoy = ahora.toLocalDate()
    val min = ahora.hour * 60 + ahora.minute
    return clasesDe(hoy).lastOrNull { h ->
      val c = cursadas.find { it.codigo == h.codigo }
      val inicio = c?.inicioCursada
      h.inicio - 15 <= min && !marcada(h.codigo, hoy) && inicio != null && hoy.toEpochDay() >= inicio &&
        (c.finCursada?.let { hoy.toEpochDay() <= it } ?: true)
    }
  }

  /** Calculadora de meta con las notas finales cargadas. */
  fun meta(objetivo: Double) = Meta(
    objetivo, cursadas.mapNotNull { it.notaFinal?.takeIf { n -> n in 1.0..10.0 } },
    (resumen.total - resumen.aprobadas).coerceAtLeast(0), plan.notaAprobacion,
  )

  fun marcada(codigo: String, fecha: LocalDate) = asistencias.any { it.codigo == codigo && it.fecha == fecha.toEpochDay() }
}

fun proximaOcurrencia(h: Horario, desde: LocalDateTime): LocalDateTime {
  var d = desde.toLocalDate()
  repeat(8) {
    val t = d.atStartOfDay().plusMinutes(h.inicio.toLong())
    if (d.dayOfWeek.value == h.diaSemana && t.isAfter(desde)) return t
    d = d.plusDays(1)
  }
  return d.atStartOfDay().plusMinutes(h.inicio.toLong())
}

/** La clase en curso o la próxima (inicio, fin) contando desde [desde]. */
fun ocurrenciaVigente(h: Horario, desde: LocalDateTime): Pair<LocalDateTime, LocalDateTime> {
  var d = desde.toLocalDate()
  repeat(8) {
    val ini = d.atStartOfDay().plusMinutes(h.inicio.toLong())
    val fin = d.atStartOfDay().plusMinutes(h.fin.toLong())
    if (d.dayOfWeek.value == h.diaSemana && fin.isAfter(desde)) return ini to fin
    d = d.plusDays(1)
  }
  return d.atStartOfDay().plusMinutes(h.inicio.toLong()) to d.atStartOfDay().plusMinutes(h.fin.toLong())
}

/** Un parcial con la nota que cuenta: si se recuperó, la del recuperatorio. [original] es null en un recuperatorio suelto. */
data class Parcial(val numero: Int, val original: Nota?, val recuperatorio: Nota?) {
  val vigente: Double get() = recuperatorio?.valor ?: original!!.valor
}

/**
 * Empareja parciales y recuperatorios. Cada recuperatorio reemplaza al parcial que indica [Nota.recupera];
 * los que no lo indican (de un backup anterior a la v6) toman el parcial más bajo sin recuperar entre los cargados
 * antes que ellos, para que un parcial nuevo no les cambie el destino.
 */
fun parciales(notas: List<Nota>): List<Parcial> {
  val orden = compareBy<Nota>({ it.fecha }, { it.id })
  val ps = notas.filter { it.tipo == TipoNota.PARCIAL }.sortedWith(orden)
  val asignado = mutableMapOf<Long, Nota>()
  val sueltos = mutableListOf<Nota>()
  // Primero los que dicen qué parcial recuperan, así los demás no les ganan ese parcial.
  val vinculado = { r: Nota -> ps.any { it.id == r.recupera } }
  notas.filter { it.tipo == TipoNota.RECUPERATORIO }.sortedWith(compareBy<Nota> { !vinculado(it) }.then(orden)).forEach { r ->
    val destino = ps.firstOrNull { it.id == r.recupera && it.id !in asignado }
      ?: ps.filter { it.id !in asignado && it.fecha <= r.fecha }.minByOrNull { it.valor }
    if (destino != null) asignado[destino.id] = r else sueltos += r
  }
  return ps.mapIndexed { i, p -> Parcial(i + 1, p, asignado[p.id]) } + sueltos.map { Parcial(0, null, it) }
}

/** «Mié», «Mié y Vie», «Lun, Mié y Vie». */
fun List<String>.enumerar(): String = if (size <= 1) joinToString("") else dropLast(1).joinToString(", ") + " y " + last()

fun Long.aFecha(): LocalDateTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(this), ZoneId.systemDefault())
fun LocalDateTime.aMillis(): Long = atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

/**
 * Calculadora inversa: qué promedio hace falta en las [faltan] materias que quedan
 * para que el promedio de carrera llegue a [objetivo].
 */
data class Meta(val objetivo: Double, val notas: List<Double>, val faltan: Int, val notaMinima: Int) {
  val actual: Double? = notas.takeIf { it.isNotEmpty() }?.average()
  /** null si ya no quedan materias. */
  val necesitas: Double? = if (faltan == 0) null else (objetivo * (notas.size + faltan) - notas.sum()) / faltan
  val alcanzable = necesitas == null || necesitas <= 10.0 + 1e-9
  val conAprobar = necesitas != null && necesitas <= notaMinima
  /** Promedio final si sacás [nota] en todo lo que falta. */
  fun finalCon(nota: Int) = (notas.sum() + nota * faltan) / (notas.size + faltan)

  /** Reparto en notas enteras: (cuántas con n, n) y (cuántas con n+1, n+1). Ej.: 13 con 7 y 12 con 8. */
  val reparto: List<Pair<Int, Int>>
    get() {
      val nec = necesitas ?: return emptyList()
      if (!alcanzable || conAprobar) return emptyList()
      val total = kotlin.math.ceil(nec * faltan - 1e-9).toInt()
      val base = (total / faltan).coerceIn(notaMinima, 10)
      val arriba = (total - base * faltan).coerceIn(0, faltan)
      return listOf(faltan - arriba to base, arriba to base + 1).filter { it.first > 0 && it.second <= 10 }
    }
}
