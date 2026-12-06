package io.github.fleitasklisch.cursada.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.fleitasklisch.cursada.data.aFecha
import io.github.fleitasklisch.cursada.data.db.Evento
import io.github.fleitasklisch.cursada.data.db.Horario
import io.github.fleitasklisch.cursada.data.db.Recordatorio
import io.github.fleitasklisch.cursada.data.db.TipoEvento
import io.github.fleitasklisch.cursada.data.plan.PlanEstudios
import io.github.fleitasklisch.cursada.ui.theme.Paleta as P
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.YearMonth

/**
 * Tipos que muestra la agenda; cada chip de filtro es también la referencia de color.
 * Los colores se leen cada vez porque los de «Parciales» cambian con el tema.
 */
enum class Filtro(val nombre: String, private val p: () -> Color, private val f: () -> Color, private val t: () -> Color) {
  PARCIAL("Parciales", { P.marca500 }, { P.marca100 }, { P.marca800 }),
  ENTREGA("Entregas", { P.violet500 }, { P.violet100 }, { P.violet800 }),
  FINAL("Finales", { P.amber500 }, { P.amber100 }, { P.amber800 }),
  TRAMITE("Trámites", { P.gray400 }, { P.gray200 }, { P.gray700 }),
  RECORDATORIO("Recordatorios", { P.red500 }, { P.red100 }, { P.red700 }),
  CLASE("Clases", { P.green500 }, { P.green100 }, { P.green700 });

  val punto: Color get() = p()
  val fondo: Color get() = f()
  val texto: Color get() = t()
}

fun TipoEvento.filtro() = Filtro.valueOf(name)

private data class ItemAgenda(
  val cuando: LocalDateTime, val filtro: Filtro, val titulo: String, val detalle: String,
  val evento: Evento? = null, val rec: Recordatorio? = null, val materia: String? = null,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Calendario(
  plan: PlanEstudios, eventos: List<Evento>, recordatorios: List<Recordatorio>, horarios: List<Horario>,
  vencimientos: List<Pair<String, LocalDate>>, onMateria: (String) -> Unit,
  onNuevo: (LocalDate) -> Unit, onEditarEvento: (Evento) -> Unit, onEditarRecordatorio: (Recordatorio) -> Unit, onToggle: (Recordatorio) -> Unit,
) {
  var mesTxt by rememberSaveable { mutableStateOf(YearMonth.now().toString()) }
  var selTxt by rememberSaveable { mutableStateOf(LocalDate.now().toString()) }
  var activos by rememberSaveable { mutableStateOf(Filtro.entries.filter { it != Filtro.CLASE }.map { it.name }) }
  val mes = YearMonth.parse(mesTxt)
  val sel = LocalDate.parse(selTxt)
  val on = { f: Filtro -> f.name in activos }
  val nombre = { cod: String? -> plan.materia(cod ?: "")?.nombre }

  // Todo lo fechado en un solo modelo
  val fijos = eventos.filter { on(it.tipo.filtro()) }.map { e ->
    ItemAgenda(e.fechaHora.aFecha(), e.tipo.filtro(), listOfNotNull(e.titulo, nombre(e.codigo)).joinToString(" · "), e.lugar, evento = e)
  } + recordatorios.filter { on(Filtro.RECORDATORIO) }.map { r ->
    ItemAgenda(r.fechaHora.aFecha(), Filtro.RECORDATORIO, r.titulo, listOfNotNull(nombre(r.codigo), r.detalle.ifBlank { null }).joinToString(" · "), rec = r)
  } + vencimientos.filter { on(Filtro.FINAL) }.map { (cod, d) ->
    ItemAgenda(d.atStartOfDay(), Filtro.FINAL, "Vence la regularidad · ${nombre(cod) ?: cod}", "Después hay que recursarla", materia = cod)
  }
  val clasesDe = { d: LocalDate ->
    if (!on(Filtro.CLASE)) emptyList()
    else horarios.filter { it.diaSemana == d.dayOfWeek.value }.map { h ->
      ItemAgenda(d.atStartOfDay().plusMinutes(h.inicio.toLong()), Filtro.CLASE, nombre(h.codigo) ?: "Clase", listOf("${hhmm(h.inicio)} a ${hhmm(h.fin)}", h.aula).filter { it.isNotBlank() }.joinToString(" · "))
    }
  }
  val porDia = fijos.groupBy { it.cuando.toLocalDate() }

  Tarjeta {
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
      Txt(mes.atDay(1).atStartOfDay().fmt("MMMM yyyy").cap(), 17.sp, FontWeight.Bold)
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        BotonRedondo("‹") { mesTxt = mes.minusMonths(1).toString() }
        BotonRedondo("›") { mesTxt = mes.plusMonths(1).toString() }
      }
    }
    Espacio(h = 12)
    Row { listOf("L", "M", "M", "J", "V", "S", "D").forEach { Box(Modifier.weight(1f), Alignment.Center) { Txt(it, 11.sp, FontWeight.Medium, P.gray600) } } }
    Espacio(h = 4)
    val offset = mes.atDay(1).dayOfWeek.value - 1
    val celdas = List(offset) { null } + (1..mes.lengthOfMonth()).map { mes.atDay(it) }
    celdas.chunked(7).forEach { semana ->
      Row {
        semana.forEach { d ->
          Box(Modifier.weight(1f)) {
            if (d != null) Dia(d, d == LocalDate.now(), d == sel, (porDia[d].orEmpty().filter { it.rec?.hecho != true } + clasesDe(d)).map { it.filtro }) { selTxt = d.toString() }
          }
        }
        repeat(7 - semana.size) { Box(Modifier.weight(1f)) }
      }
    }
    Espacio(h = 8)
    HorizontalDivider(color = P.gray200)
    Espacio(h = 12)
    // Filtros = referencias
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Filtro.entries.forEach { f ->
        val activo = on(f)
        Row(
          Modifier.clip(CircleShape).background(if (activo) f.fondo else P.gray100)
            .clickable { activos = if (activo) activos - f.name else activos + f.name }
            .padding(horizontal = 10.dp, vertical = 6.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Box(Modifier.size(7.dp).clip(CircleShape).background(if (activo) f.punto else P.gray300))
          Espacio(w = 6)
          Txt(f.nombre, 11.sp, FontWeight.SemiBold, if (activo) f.texto else P.gray500)
        }
      }
    }
  }

  // Agenda desde el día elegido: eventos y recordatorios pendientes, los hechos solo del día elegido, clases de 7 días
  val lista = ((0L..6L).flatMap { clasesDe(sel.plusDays(it)) } + fijos.filter {
    val d = it.cuando.toLocalDate()
    !d.isBefore(sel) && (it.rec?.hecho != true || d == sel)
  }).sortedBy { it.cuando }.take(40)

  Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
    TituloSeccion(if (sel == LocalDate.now()) "Agenda" else "Desde el ${sel.fmtDia()}", "+ Agregar") { onNuevo(sel) }
    if (lista.isEmpty()) Tarjeta { Txt("Nada por acá. Tocá «+ Agregar» para cargar un parcial, entrega, final, trámite o recordatorio.", 12.sp, c = P.gray600) }
    else Lista {
      lista.forEach { i ->
        val click: (() -> Unit)? = i.evento?.let { { onEditarEvento(it) } } ?: i.rec?.let { { onEditarRecordatorio(it) } } ?: i.materia?.let { { onMateria(it) } }
        Fila(click) {
          CajaFecha("${i.cuando.dayOfMonth}", i.cuando.fmt("EEE").take(3), i.filtro.fondo, i.filtro.texto)
          Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Txt(i.titulo, 13.sp, SemiBold, if (i.rec?.hecho == true) P.gray500 else P.gray900, maxLines = 2, tachado = i.rec?.hecho == true)
            Txt(listOf(if (i.filtro == Filtro.CLASE || i.materia != null) "" else i.cuando.fmt("HH:mm"), i.detalle).filter { it.isNotBlank() }.joinToString(" · "), 11.sp, c = P.gray600, maxLines = 1)
          }
          i.rec?.let { r -> Check(r.hecho) { onToggle(r) } }
        }
      }
    }
  }
}

private fun LocalDate.fmtDia() = "$dayOfMonth/$monthValue"

/** Componente «Día» (Tipo=Normal/Hoy/Parcial/Final/Tramite). */
@Composable
private fun Dia(d: LocalDate, hoy: Boolean, seleccionado: Boolean, tipos: List<Filtro>, onClick: () -> Unit) {
  Column(
    Modifier.fillMaxWidth().aspectRatio(.9f).padding(2.dp).clip(RoundedCornerShape(10.dp))
      .background(when { hoy -> P.marca800; seleccionado -> P.marca100; else -> Color.Transparent })
      .clickable(onClick = onClick),
    Arrangement.Center, Alignment.CenterHorizontally,
  ) {
    Txt("${d.dayOfMonth}", 13.sp, if (hoy) FontWeight.Bold else FontWeight.Medium, if (hoy) P.white else P.gray900)
    Row(horizontalArrangement = Arrangement.spacedBy(2.dp), modifier = Modifier.padding(top = 3.dp).size(width = 20.dp, height = 5.dp)) {
      tipos.distinct().sortedBy { it.ordinal }.take(3).forEach {
        Box(Modifier.size(5.dp).clip(CircleShape).background(if (hoy) P.white else it.punto))
      }
    }
  }
}

@Composable
private fun BotonRedondo(t: String, onClick: () -> Unit) =
  Box(Modifier.size(28.dp).clip(CircleShape).background(P.gray100).clickable(onClick = onClick), Alignment.Center) { Txt(t, 15.sp, FontWeight.Bold, P.gray700) }
