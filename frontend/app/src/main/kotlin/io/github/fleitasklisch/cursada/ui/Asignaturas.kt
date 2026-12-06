package io.github.fleitasklisch.cursada.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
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
import io.github.fleitasklisch.cursada.data.aFecha
import io.github.fleitasklisch.cursada.data.db.Estado
import io.github.fleitasklisch.cursada.data.db.Evento
import io.github.fleitasklisch.cursada.data.db.Modalidad
import io.github.fleitasklisch.cursada.data.parciales
import io.github.fleitasklisch.cursada.data.plan.PlanEstudios
import io.github.fleitasklisch.cursada.data.db.TipoEvento
import io.github.fleitasklisch.cursada.data.enDias
import io.github.fleitasklisch.cursada.ui.theme.Paleta as P
import java.time.LocalDate
import java.time.temporal.ChronoUnit

@Composable
fun Asignaturas(plan: PlanEstudios, materias: List<MateriaVista>, eventos: List<Evento>, onMateria: (String) -> Unit) {
  var filtro by rememberSaveable { mutableIntStateOf(0) }
  Segmentado(listOf("En curso", "Aprobadas", "Pendientes"), filtro, { filtro = it })

  when (filtro) {
    0 -> {
      val cursando = materias.filter { it.cursada?.estado == Estado.CURSANDO }
      if (cursando.isEmpty()) Tarjeta { Txt("No tenés materias en curso. Elegí una en «Pendientes» y marcala como Cursando.", 12.sp, c = P.gray600) }
      cursando.forEach { TarjetaAsignatura(plan, it, eventos.firstOrNull { e -> e.codigo == it.materia.codigo && e.tipo != TipoEvento.TRAMITE }) { onMateria(it.materia.codigo) } }
    }
    1 -> Lista {
      val aprobadas = materias.filter { it.cursada?.estado == Estado.APROBADA || it.cursada?.estado == Estado.REGULAR }
      if (aprobadas.isEmpty()) Fila { Txt("Todavía no cargaste materias aprobadas.", 12.sp, c = P.gray600) }
      aprobadas.forEach { m ->
        Fila({ onMateria(m.materia.codigo) }) {
          Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Txt(m.materia.nombre, 13.sp, SemiBold)
            val vence = m.vence
            when {
              m.cursada?.estado == Estado.REGULAR && vence != null -> {
                val dias = ChronoUnit.DAYS.between(LocalDate.now(), vence)
                Txt(
                  if (dias < 0) "La regularidad se venció" else "Regularidad vence ${enDias(vence)} · ${vence.dayOfMonth}/${vence.monthValue}/${vence.year}",
                  11.sp, c = when { dias < 0 -> P.red700; dias <= 90 -> P.amber800; else -> P.gray600 },
                )
              }
              m.cursada?.estado == Estado.REGULAR -> Txt("Cargá cuándo regularizaste para avisarte antes de que venza", 11.sp, c = P.gray600)
              else -> Txt(m.cursada?.notaFinal?.let { "Nota final ${it.nota()}" } ?: "Sin nota cargada", 11.sp, c = P.gray600)
            }
          }
          ChipEstado(m.estado)
        }
      }
    }
    else -> Lista {
      materias.filter { it.enPlan && it.estado == Estado.PENDIENTE && it.materia.slotOptativa == null }
        .sortedByDescending { it.disponible }
        .forEach { m ->
          Fila({ onMateria(m.materia.codigo) }) {
            plan.numero(m.materia)?.let { NumeroMateria(it) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
              Txt(m.materia.nombre, 13.sp, SemiBold)
              Txt(
                if (!m.disponible) m.bloqueo ?: textoCorrelativas(m.faltan) else ubicacion(plan, m.materia),
                11.sp, c = if (m.disponible) P.gray600 else P.red700,
              )
            }
            ChipEstado(m.estado, m.disponible)
          }
        }
    }
  }

  val disponibles = materias.count { it.enPlan && it.estado == Estado.PENDIENTE && it.disponible && it.materia.slotOptativa == null }
  Tarjeta(fondo = P.marca100) {
    Txt("Inscripción a materias", 13.sp, SemiBold, P.marca900)
    Espacio(h = 4)
    Txt(
      "Según ${if (plan.bloques.any { it.requisitos.isNotEmpty() }) "los requisitos del plan" else "tus correlativas"} podés anotarte en $disponibles materias. Te avisamos de las fechas si las cargás en Calendario como «Trámite».",
      12.sp, c = P.marca700,
    )
  }
}

/** Componente «Asignatura». */
@Composable
private fun TarjetaAsignatura(plan: PlanEstudios, m: MateriaVista, proximo: Evento?, onClick: () -> Unit) {
  val c = m.cursada
  Tarjeta(Modifier.clickable(onClick = onClick)) {
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
      Box(Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(P.marca100), Alignment.Center) {
        Txt(m.materia.sigla, 11.sp, FontWeight.Bold, P.marca800)
      }
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Txt(m.materia.nombre, 16.sp, FontWeight.Bold, maxLines = 2)
        val sub = listOf(c?.comision?.let { if (it.isBlank()) "" else "Com. $it" }.orEmpty(), c?.profesor?.let { if (it.isBlank()) "" else "Prof. $it" }.orEmpty())
          .filter { it.isNotBlank() }.joinToString(" · ")
        if (sub.isNotBlank()) Txt(sub, 12.sp, c = P.gray600)
      }
    }
    Espacio(h = 12)
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(P.gray100).padding(horizontal = 12.dp, vertical = 8.dp)) {
      val h = m.horarios
      Txt(
        if (h.isEmpty()) "Sin horario · tocá para cargarlo"
        else diasDe(h) + " · ${hhmm(h.first().inicio)} a ${hhmm(h.first().fin)}" +
          h.map { if (it.modalidad == Modalidad.VIRTUAL) "Virtual" else it.aula }.filter { it.isNotBlank() }.distinct().joinToString(" / ").let { if (it.isBlank()) "" else " · $it" },
        12.sp, c = P.gray700,
      )
    }
    Espacio(h = 12)
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
      val asis = m.asistencia.pct
      Metrica("Asistencia", asis?.let { "$it%" } ?: "—", Modifier.weight(1f)) {
        if (asis != null) BarraProgreso(asis / 100f, if (asis < plan.asistenciaMinima + 10) P.amber500 else P.green500, alto = 4)
        m.asistencia.faltasRestantes(plan.asistenciaMinima)?.let { r ->
          Txt(
            when { r < 0 -> "Superaste las faltas"; r == 0 -> "No podés faltar más"; r == 1 -> "Te queda 1 falta"; else -> "Te quedan $r faltas" },
            11.sp, SemiBold, colorFaltas(r).second,
          )
        }
      }
      val parciales = parciales(m.notas).map { it.vigente.nota() }
      Metrica("Parciales", (parciales + List((2 - parciales.size).coerceAtLeast(0)) { "—" }).joinToString(" · "), Modifier.weight(1f))
    }
    Espacio(h = 12)
    HorizontalDivider(color = P.gray200)
    Espacio(h = 12)
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
      Txt(
        proximo?.let { "${it.titulo} · ${it.fechaHora.aFecha().fmt("EEE d/M").cap()} · ${enDias(it.fechaHora.aFecha().toLocalDate())}" } ?: "Sin parciales ni entregas cargados",
        12.sp, SemiBold, if (proximo != null) proximo.tipo.filtro().texto else P.gray500, Modifier.weight(1f), maxLines = 1,
      )
      Espacio(w = 8)
      Txt("Ver detalle", 12.sp, SemiBold, P.marca700)
    }
  }
}

@Composable
private fun Metrica(titulo: String, valor: String, modifier: Modifier, extra: @Composable () -> Unit = {}) =
  Column(modifier.clip(RoundedCornerShape(12.dp)).background(P.gray50).padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
    Txt(titulo, 11.sp, c = P.gray600)
    Txt(valor, 16.sp, FontWeight.Bold)
    extra()
  }

/** Dónde está la materia en el plan: «3.º año», «Nivel I», «Optativa · Financiera». */
fun ubicacion(plan: PlanEstudios, m: io.github.fleitasklisch.cursada.data.plan.Materia): String =
  plan.bloque(m.bloque)?.nombre ?: m.anio.takeIf { it > 0 }?.let { "$it.º año" } ?: m.orientacion?.let { "Optativa · $it" } ?: "Extracurricular"
