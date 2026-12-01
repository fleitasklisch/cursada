package io.github.fleitasklisch.cursada.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.fleitasklisch.cursada.data.MateriaVista
import io.github.fleitasklisch.cursada.data.Meta
import io.github.fleitasklisch.cursada.data.Resumen
import io.github.fleitasklisch.cursada.data.aFecha
import io.github.fleitasklisch.cursada.data.db.Estado
import io.github.fleitasklisch.cursada.data.db.Evento
import io.github.fleitasklisch.cursada.data.db.Modalidad
import io.github.fleitasklisch.cursada.data.db.TipoEvento
import io.github.fleitasklisch.cursada.data.plan.PlanEstudios
import io.github.fleitasklisch.cursada.ui.theme.Paleta as P
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import io.github.fleitasklisch.cursada.data.enDias

private val ANIOS = listOf("1.er año", "2.º año", "3.er año", "4.º año", "5.º año", "Optativas", "Extracurriculares")

@Composable
fun MiCarrera(
  plan: PlanEstudios, resumen: Resumen, materias: List<MateriaVista>, eventos: List<Evento>,
  onMateria: (String) -> Unit, onVerHorarios: () -> Unit, onMeta: () -> Unit, onEstadisticas: () -> Unit, onCalendario: () -> Unit,
) {
  // Tarjeta principal: tocarla abre las estadísticas
  Column(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(20.dp)).background(P.unaj800).clickable(onClick = onEstadisticas).padding(20.dp),
    verticalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
      Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
        Txt("CARRERA DE GRADO", 11.sp, SemiBold, P.unaj200)
        Txt("Estadísticas ›", 11.sp, SemiBold, P.unaj200)
      }
      Txt(plan.carrera, 18.sp, FontWeight.Bold, P.white)
      Txt(listOfNotNull("Plan 2020", resumen.perfil.anioIngreso?.let { "Ingreso $it" }).joinToString(" · "), 12.sp, c = P.unaj200)
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
      Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.Bottom) {
        Txt("${resumen.aprobadas} de ${resumen.total} materias aprobadas", 12.sp, FontWeight.Medium, P.white)
        Txt("${resumen.porcentaje}%", 18.sp, FontWeight.Bold, P.white)
      }
      BarraProgreso(resumen.porcentaje / 100f, P.unaj400, P.white.copy(alpha = .15f))
    }
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      val meta = resumen.perfil.promedioObjetivo?.let { metaDe(it, materias, resumen, plan) }
      val (vMeta, lMeta) = when {
        meta == null -> "Meta" to "Tocá para fijar tu promedio"
        meta.necesitas == null -> (meta.actual?.nota() ?: "—") to "Carrera completa"
        !meta.alcanzable -> "+10" to "Meta ${meta.objetivo.nota()} fuera de alcance"
        meta.conAprobar -> "${plan.notaAprobacion}" to "Te alcanza para tu ${meta.objetivo.nota()}"
        else -> redondearArriba(meta.necesitas).nota() to "Necesitás para tu ${meta.objetivo.nota()}"
      }
      listOf(
        Triple(resumen.promedio?.nota() ?: "—", "Promedio", null),
        Triple("${resumen.cursando}", "Cursando", null),
        Triple(vMeta, lMeta, onMeta),
      ).forEach { (v, l, click) ->
        Column(
          Modifier.weight(1f).fillMaxHeight().clip(RoundedCornerShape(12.dp))
            .background(P.white.copy(alpha = if (click != null) .18f else .1f))
            .then(if (click != null) Modifier.clickable(onClick = click) else Modifier).padding(12.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Txt(v, 18.sp, FontWeight.Bold, P.white)
          Txt(l, 11.sp, c = P.unaj200)
        }
      }
    }
  }

  // Próximas fechas: parciales, entregas y finales + regularidades que vencen en menos de 90 días
  val hoy = LocalDate.now()
  val fechas = eventos.filter { it.tipo != TipoEvento.TRAMITE }.map { e ->
    val t = e.fechaHora.aFecha()
    FechaClave(t.toLocalDate(), e.tipo.filtro(), plan.materia(e.codigo ?: "")?.nombre ?: e.titulo,
      listOf(e.titulo.takeIf { e.codigo != null }, t.fmt("EEE HH:mm").cap(), e.lugar.ifBlank { null }).filterNotNull().joinToString(" · "), e.codigo)
  } + materias.mapNotNull { m ->
    m.vence?.takeIf { ChronoUnit.DAYS.between(hoy, it) in -30L..90L }?.let {
      FechaClave(it, Filtro.FINAL, m.materia.nombre, if (it.isBefore(hoy)) "Se venció la regularidad" else "Vence la regularidad", m.materia.codigo)
    }
  }
  val proximas = fechas.sortedBy { it.dia }.take(3)
  if (proximas.isNotEmpty()) Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    TituloSeccion("Próximas fechas", "Calendario", onCalendario)
    Lista {
      proximas.forEach { f ->
        Fila(f.codigo?.let { { onMateria(it) } }) {
          CajaFecha("${f.dia.dayOfMonth}", f.dia.atStartOfDay().fmt("MMM").take(3), f.filtro.fondo, f.filtro.texto)
          Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Txt(f.titulo, 13.sp, SemiBold, maxLines = 1)
            Txt(f.detalle, 11.sp, c = P.gray600, maxLines = 1)
          }
          val dias = ChronoUnit.DAYS.between(hoy, f.dia)
          Txt(enDias(f.dia).cap(), 11.sp, SemiBold, if (dias <= 3) P.red700 else f.filtro.texto)
        }
      }
    }
  }

  // Cursando ahora
  val cursando = materias.filter { it.cursada?.estado == Estado.CURSANDO }
  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    TituloSeccion("Cursando ahora", "Ver horarios", onVerHorarios)
    if (cursando.isEmpty()) Tarjeta { Txt("Marcá materias como «Cursando» desde el plan de estudios.", 12.sp, c = P.gray600) }
    else Lista {
      cursando.forEach { m ->
        Fila({ onMateria(m.materia.codigo) }) {
          Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Txt(m.materia.nombre, 13.sp, SemiBold)
            Txt(resumenHorario(m).ifBlank { "Sin horario cargado" }, 11.sp, c = P.gray600)
          }
        }
      }
    }
  }

  // Plan de estudios por año
  var anio by rememberSaveable { mutableIntStateOf(0) }
  var anioElegido by rememberSaveable { mutableStateOf(false) }
  // Al abrir, mostrar el primer año que todavía tiene materias sin aprobar.
  LaunchedEffect(materias.isNotEmpty()) {
    if (anioElegido || materias.isEmpty()) return@LaunchedEffect
    anio = (1..plan.duracionAnios).firstOrNull { a ->
      materias.any { it.materia.anio == a && plan.materias.contains(it.materia) && it.estado != Estado.APROBADA }
    }?.minus(1) ?: 0
    anioElegido = true
  }
  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    TituloSeccion("Plan de estudios", "${plan.materias.size} materias")
    Pastillas(ANIOS, anio, { anio = it })
    val lista = when (anio) {
      5 -> materias.filter { it.materia.slot != null }
      6 -> materias.filter { m -> plan.extracurriculares.any { it.codigo == m.materia.codigo } }
      else -> materias.filter { it.materia.anio == anio + 1 && plan.materias.contains(it.materia) }
    }
    Lista {
      lista.forEach { m ->
        Fila({ onMateria(m.materia.codigo) }) {
          NumeroMateria(m.materia.codigo)
          Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Txt(m.materia.nombre, 13.sp, SemiBold)
            Txt(detallePlan(m), 11.sp, c = if (!m.disponible && m.estado == Estado.PENDIENTE) P.red700 else P.gray600)
          }
          ChipEstado(m.estado, m.disponible)
        }
      }
    }
  }
}

private data class FechaClave(val dia: LocalDate, val filtro: Filtro, val titulo: String, val detalle: String, val codigo: String?)

fun resumenHorario(m: MateriaVista): String {
  val h = m.horarios
  if (h.isEmpty()) return ""
  val dias = h.joinToString(" y ") { DIAS[it.diaSemana - 1] }
  val lugar = h.map { if (it.modalidad == Modalidad.VIRTUAL) "Virtual" else it.aula }.filter { it.isNotBlank() }.distinct().joinToString(" / ")
  return listOf(dias, hhmm(h.first().inicio), lugar).filter { it.isNotBlank() }.joinToString(" · ")
}

private fun detallePlan(m: MateriaVista): String {
  val c = m.cursada
  return when (m.estado) {
    Estado.APROBADA -> listOfNotNull(
      c?.notaFinal?.let { "Nota ${it.nota()}" },
      c?.fechaAprobacion?.let { it.aFecha().format(DateTimeFormatter.ofPattern("MMM yyyy", ES)).cap() },
    ).joinToString(" · ").ifBlank { "Aprobada" }
    Estado.REGULAR -> m.vence?.let { "Regular · vence ${it.dayOfMonth}/${it.monthValue}/${it.year}" } ?: "Regular · rendir final"
    Estado.CURSANDO -> c?.periodo?.ifBlank { null } ?: "En curso"
    Estado.PENDIENTE -> if (m.disponible) listOfNotNull(
      m.materia.horas?.let { "$it h semanales" }, m.materia.horasTotales?.let { "$it h totales" }, m.materia.orientacion,
    ).joinToString(" · ")
    else "Te falta aprobar/regularizar: " + m.faltan.take(6).joinToString(", ") + if (m.faltan.size > 6) " y ${m.faltan.size - 6} más" else ""
  }
}

fun cuatrimestreActual(): String {
  val hoy = LocalDate.now()
  return "${if (hoy.monthValue <= 7) "1.er" else "2.º"} cuatrimestre ${hoy.year}"
}

fun metaDe(objetivo: Double, materias: List<MateriaVista>, resumen: Resumen, plan: PlanEstudios) = Meta(
  objetivo, materias.mapNotNull { it.cursada?.notaFinal?.takeIf { n -> n in 1.0..10.0 } },
  (resumen.total - resumen.aprobadas).coerceAtLeast(0), plan.notaAprobacion,
)

/** 7,43 → 7,5: lo que hace falta nunca se redondea para abajo. */
fun redondearArriba(x: Double) = kotlin.math.ceil(x * 10 - 1e-9) / 10
