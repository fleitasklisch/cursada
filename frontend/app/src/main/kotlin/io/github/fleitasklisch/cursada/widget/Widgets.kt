package io.github.fleitasklisch.cursada.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.createBitmap
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.appwidget.SizeMode
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionParametersOf
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.LinearProgressIndicator
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.updateAll
import androidx.glance.background
import androidx.glance.color.ColorProvider
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.currentState
import androidx.datastore.preferences.core.intPreferencesKey
import io.github.fleitasklisch.cursada.data.db.Asistencia
import io.github.fleitasklisch.cursada.data.db.EstadoAsistencia
import io.github.fleitasklisch.cursada.notif.MantenimientoWorker
import io.github.fleitasklisch.cursada.ui.redondearArriba
import io.github.fleitasklisch.cursada.MainActivity
import io.github.fleitasklisch.cursada.R
import io.github.fleitasklisch.cursada.data.Instantanea
import io.github.fleitasklisch.cursada.data.Repo
import io.github.fleitasklisch.cursada.data.aFecha
import io.github.fleitasklisch.cursada.data.db.TipoEvento
import io.github.fleitasklisch.cursada.data.textoFaltas
import io.github.fleitasklisch.cursada.ui.theme.Paleta as P
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

/* Diseño: página «Widgets» de FigCraft · Material 3 · esquinas de 24 px · paleta del tema elegido */

private val ES = Locale.forLanguageTag("es-AR")
private fun hhmm(min: Int) = "%02d:%02d".format(min / 60, min % 60)
private fun String.cap() = replaceFirstChar { it.titlecase(ES) }

@Composable
private fun T(
  texto: String, color: Color, size: TextUnit, weight: FontWeight = FontWeight.Normal,
  modifier: GlanceModifier = GlanceModifier, maxLines: Int = 1,
) = Text(texto, modifier, TextStyle(ColorProvider(color, color), size, weight), maxLines)

private fun GlanceModifier.tarjeta(fondo: Color, pad: Int = 16) =
  fillMaxSize().background(fondo).cornerRadius(24.dp).padding(pad.dp)

@Composable
private fun abrirApp(destino: String? = null) =
  actionStartActivity(Intent(LocalContext.current, MainActivity::class.java).putExtra("destino", destino).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))

/** Base: carga la foto de datos y se recompone cuando cambia Room. */
abstract class WidgetUnaj : GlanceAppWidget() {
  override suspend fun provideGlance(context: Context, id: GlanceId) {
    val repo = Repo.get(context)
    val inicial = repo.instantanea()
    provideContent {
      val s by repo.instantaneaFlow.collectAsState(inicial)
      Contenido(s)
    }
  }

  @Composable abstract fun Contenido(s: Instantanea)
}

/* ---------------- Interacción: cada widget guarda su página en su propio estado ---------------- */

private val PAGINA = intPreferencesKey("pagina")

/** Página actual (0…total-1) de este widget; vuelve a 0 si la lista se achicó. */
@Composable
private fun pagina(total: Int): Int = if (total <= 0) 0 else Math.floorMod(currentState(PAGINA) ?: 0, total)

/** Acción que avanza (o retrocede) la página del widget [widget] dando la vuelta al llegar al final. */
private fun pasar(widget: String, paso: Int, total: Int) =
  actionRunCallback<Pasar>(actionParametersOf(Pasar.WIDGET to widget, Pasar.PASO to paso, Pasar.TOTAL to total))

class Pasar : ActionCallback {
  override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
    val total = (parameters[TOTAL] ?: 1).coerceAtLeast(1)
    updateAppWidgetState(context, glanceId) { it[PAGINA] = Math.floorMod((it[PAGINA] ?: 0) + (parameters[PASO] ?: 1), total) }
    // Se actualiza solo el widget que se tocó, con su propia clase (nunca con la de otro).
    Widgets.porNombre(parameters[WIDGET] ?: return)?.update(context, glanceId)
  }

  companion object {
    val WIDGET = ActionParameters.Key<String>("widget")
    val PASO = ActionParameters.Key<Int>("paso")
    val TOTAL = ActionParameters.Key<Int>("total")
  }
}

/** Puntitos de página: el actual resaltado. */
@Composable
private fun Puntos(actual: Int, total: Int, on: Color, off: Color, modifier: GlanceModifier = GlanceModifier) = Row(modifier, verticalAlignment = Alignment.CenterVertically) {
  repeat(total) { i ->
    if (i > 0) Spacer(GlanceModifier.width(4.dp))
    Box(GlanceModifier.size(if (i == actual) 6.dp else 5.dp).background(if (i == actual) on else off).cornerRadius(3.dp)) {}
  }
}

@Composable
private fun Flecha(t: String, color: Color, fondo: Color, accion: androidx.glance.action.Action) =
  Box(GlanceModifier.size(26.dp).background(fondo).cornerRadius(13.dp).clickable(accion), contentAlignment = Alignment.Center) {
    T(t, color, 14.sp, FontWeight.Bold)
  }

/* ---------------- Hoy · 4×2 — agenda de los próximos 7 días, con scroll ---------------- */

class HoyWidget : WidgetUnaj() {
  private data class Item(val titulo: String, val detalle: String, val hora: String, val urgente: Boolean, val orden: Int)

  @Composable
  override fun Contenido(s: Instantanea) {
    val hoy = LocalDate.now()
    val dias = (0..6).map { hoy.plusDays(it.toLong()) }.map { it to itemsDe(s, it) }.filter { (d, l) -> l.isNotEmpty() || d == hoy }
    Column(GlanceModifier.tarjeta(P.gray50).clickable(abrirApp("calendario"))) {
      Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        T(hoy.format(DateTimeFormatter.ofPattern("EEEE d", ES)).cap(), P.gray900, 16.sp, FontWeight.Bold)
        Spacer(GlanceModifier.width(6.dp))
        T(hoy.format(DateTimeFormatter.ofPattern("MMM", ES)).removeSuffix("."), P.gray600, 13.sp, FontWeight.Medium, GlanceModifier.defaultWeight())
        Image(ImageProvider(if (P.bordo) R.drawable.isologo_bordo else R.drawable.isologo_cursada), "Cursada", GlanceModifier.size(25.dp, 20.dp))
      }
      Spacer(GlanceModifier.height(6.dp))
      if (dias.size == 1 && dias[0].second.isEmpty()) {
        T("Sin clases ni entregas en los próximos 7 días", P.gray600, 13.sp, maxLines = 2)
        return@Column
      }
      LazyColumn(GlanceModifier.fillMaxWidth().defaultWeight()) {
        dias.forEach { (d, lista) ->
          item(d.toEpochDay() * 1000) {
            val nombre = when (d) { hoy -> "Hoy"; hoy.plusDays(1) -> "Mañana"; else -> d.format(DateTimeFormatter.ofPattern("EEEE d", ES)).cap() }
            T(nombre, P.gray600, 11.sp, FontWeight.Medium, GlanceModifier.padding(top = 2.dp, bottom = 4.dp))
          }
          if (lista.isEmpty()) item(d.toEpochDay() * 1000 + 1) { T("Sin clases ni entregas", P.gray500, 12.sp, modifier = GlanceModifier.padding(bottom = 6.dp)) }
          lista.forEachIndexed { i, it ->
            item(d.toEpochDay() * 1000 + 2 + i) {
              Row(GlanceModifier.fillMaxWidth().padding(bottom = 8.dp).clickable(abrirApp("calendario")), verticalAlignment = Alignment.CenterVertically) {
                Box(GlanceModifier.width(4.dp).height(30.dp).background(if (it.urgente) P.red600 else P.marca500).cornerRadius(2.dp)) {}
                Spacer(GlanceModifier.width(10.dp))
                Column(GlanceModifier.defaultWeight()) {
                  T(it.titulo, P.gray900, 13.sp, FontWeight.Medium)
                  T(it.detalle, P.gray600, 11.sp)
                }
                T(it.hora, if (it.urgente) P.red700 else P.gray700, 12.sp, FontWeight.Medium)
              }
            }
          }
        }
      }
    }
  }

  private fun itemsDe(s: Instantanea, dia: LocalDate): List<Item> {
    val clases = s.clasesDe(dia).map { Item(s.nombre(it.codigo), listOf("Clase", if (it.modalidad == io.github.fleitasklisch.cursada.data.db.Modalidad.VIRTUAL) "Virtual" else it.aula).filter(String::isNotBlank).joinToString(" · "), hhmm(it.inicio), false, it.inicio) }
    val eventos = s.eventos.map { it to it.fechaHora.aFecha() }.filter { it.second.toLocalDate() == dia }
      .map { (e, t) -> Item(e.titulo, s.nombre(e.codigo).ifBlank { e.lugar }, hhmm(t.hour * 60 + t.minute), true, t.hour * 60 + t.minute) }
    val recs = s.pendientes.map { it to it.fechaHora.aFecha() }.filter { it.second.toLocalDate() == dia }
      .map { (r, t) -> Item(r.titulo, r.detalle.ifBlank { s.nombre(r.codigo) }, hhmm(t.hour * 60 + t.minute), true, t.hour * 60 + t.minute) }
    return (clases + eventos + recs).sortedBy { it.orden }
  }
}

/* ---------------- Próxima evaluación (parcial, entrega o final) · 2×2 — ‹ › recorre todas ---------------- */

class ProximoFinalWidget : WidgetUnaj() {
  private data class Estilo(val fondo: Color, val etiqueta: Color, val numero: Color, val rotulo: String)

  @Composable
  override fun Contenido(s: Instantanea) {
    val todas = s.evaluaciones
    val i = pagina(todas.size)
    val f = todas.getOrNull(i)
    // Mismos colores que en Calendario: parcial azul, entrega violeta, final ámbar.
    val (fondo, etiqueta, numero, rotulo) = when (f?.tipo) {
      TipoEvento.PARCIAL -> Estilo(P.marca100, P.marca800, P.marca950, "Parcial")
      TipoEvento.ENTREGA -> Estilo(P.violet100, P.violet800, P.violet800, "Entrega")
      else -> Estilo(P.amber100, P.amber800, P.amber900, if (f == null) "Próxima evaluación" else "Final")
    }
    Column(GlanceModifier.tarjeta(fondo, 14).clickable(abrirApp("calendario"))) {
      Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        T(rotulo, etiqueta, 11.sp, FontWeight.Medium, GlanceModifier.defaultWeight())
        if (todas.size > 1) {
          Flecha("‹", etiqueta, P.white, pasar(PROXIMA_EVALUACION, -1, todas.size))
          Spacer(GlanceModifier.width(4.dp))
          Flecha("›", etiqueta, P.white, pasar(PROXIMA_EVALUACION, 1, todas.size))
        }
      }
      if (f == null) {
        Spacer(GlanceModifier.defaultWeight())
        T("Sin parciales ni finales", P.gray900, 13.sp, FontWeight.Medium)
        T("Agregalos en Calendario", P.gray600, 11.sp)
      } else {
        val t = f.fechaHora.aFecha()
        val dias = ChronoUnit.DAYS.between(LocalDate.now(), t.toLocalDate())
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Bottom) {
          T(if (dias == 0L) "Hoy" else "$dias", numero, 34.sp, FontWeight.Bold)
          Spacer(GlanceModifier.width(4.dp))
          if (dias > 0) T(if (dias == 1L) "día" else "días", etiqueta, 13.sp, FontWeight.Medium, GlanceModifier.padding(bottom = 7.dp).defaultWeight())
          else Spacer(GlanceModifier.defaultWeight())
          if (todas.size > 1) Puntos(minOf(i, 5), todas.size.coerceAtMost(6), etiqueta, P.white, GlanceModifier.padding(bottom = 10.dp))
        }
        Spacer(GlanceModifier.defaultWeight())
        T(s.nombre(f.codigo).ifBlank { f.titulo }, P.gray900, 13.sp, FontWeight.Medium, maxLines = 1)
        T(listOf(f.titulo.takeIf { f.codigo != null }, t.format(DateTimeFormatter.ofPattern("EEE d/M · HH:mm", ES)).cap()).filterNotNull().joinToString(" · "), P.gray600, 11.sp)
      }
    }
  }
}

/* ---------------- Mi carrera · 2×2 — tocando cambia: avance → promedio → meta ---------------- */

class AvanceWidget : WidgetUnaj() {
  // Exact: conocemos el tamaño real que le da el launcher y achicamos el anillo para que entre el promedio.
  override val sizeMode = SizeMode.Exact

  @Composable
  override fun Contenido(s: Instantanea) {
    val r = s.resumen
    val modo = pagina(3)
    Column(
      GlanceModifier.tarjeta(P.marca800, 14).clickable(pasar(AVANCE, 1, 3)),
      horizontalAlignment = Alignment.CenterHorizontally,
    ) {
      Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        T(listOf("Mi carrera", "Promedio", "Meta")[modo], P.marca200, 11.sp, FontWeight.Medium, GlanceModifier.defaultWeight())
        Puntos(modo, 3, P.white, P.marca500)
      }
      Spacer(GlanceModifier.defaultWeight())
      when (modo) {
        0 -> {
          val escala = LocalContext.current.resources.configuration.fontScale
          // alto disponible − padding (2×14) − textos de arriba y abajo (≈ 2 × 18 dp × escala de fuente) − aire
          val anillo = (LocalSize.current.height.value - 28f - 36f * escala - 8f).coerceIn(44f, 88f).dp
          Box(GlanceModifier.size(anillo), contentAlignment = Alignment.Center) {
            Image(ImageProvider(anillo(r.porcentaje)), "Avance ${r.porcentaje}%", GlanceModifier.size(anillo))
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
              T("${r.porcentaje}%", P.white, if (anillo < 70.dp) 16.sp else 22.sp, FontWeight.Bold)
              if (anillo >= 70.dp) T("${r.aprobadas} de ${r.total}", P.marca200, 11.sp, FontWeight.Medium)
            }
          }
          Spacer(GlanceModifier.defaultWeight())
          T(r.promedio?.let { "Promedio %.1f".format(ES, it) } ?: "Sin promedio aún", P.white, 11.sp, FontWeight.Medium)
        }
        1 -> {
          T(r.promedio?.let { "%.2f".format(ES, it) } ?: "—", P.white, 34.sp, FontWeight.Bold)
          T(if (r.aprobadas == 1) "1 materia aprobada" else "${r.aprobadas} materias aprobadas", P.marca200, 11.sp, FontWeight.Medium)
          Spacer(GlanceModifier.defaultWeight())
          val objetivo = r.perfil.promedioObjetivo
          T(objetivo?.let { "Tu meta: %.1f".format(ES, it) } ?: "Tocá para ver tu meta", P.white, 11.sp, FontWeight.Medium)
        }
        else -> {
          val objetivo = r.perfil.promedioObjetivo
          val m = objetivo?.let { s.meta(it) }
          val nec = m?.necesitas
          when {
            m == null -> {
              T("Sin meta", P.white, 20.sp, FontWeight.Bold)
              T("Fijala en la app, en Mi carrera", P.marca200, 11.sp, maxLines = 2)
            }
            nec == null -> {
              T("%.2f".format(ES, m.actual ?: 0.0), P.white, 34.sp, FontWeight.Bold)
              T("Terminaste la carrera", P.marca200, 11.sp)
            }
            !m.alcanzable -> {
              T("%.1f".format(ES, m.finalCon(10)), P.white, 34.sp, FontWeight.Bold)
              T("Es lo máximo posible", P.marca200, 11.sp, maxLines = 2)
            }
            else -> {
              T(redondearArriba(nec).let { "%.1f".format(ES, it) }, P.white, 34.sp, FontWeight.Bold)
              T(if (m.conAprobar) "Con solo aprobar te alcanza" else "de promedio en las ${m.faltan} que faltan", P.marca200, 11.sp, maxLines = 2)
            }
          }
          Spacer(GlanceModifier.defaultWeight())
          if (objetivo != null) T("Para llegar a %.1f".format(ES, objetivo), P.white, 11.sp, FontWeight.Medium)
        }
      }
    }
  }

  private fun anillo(pct: Int, px: Int = 264): Bitmap = createBitmap(px, px).also { b ->
    val trazo = px * 0.1f
    val rect = RectF(trazo / 2, trazo / 2, px - trazo / 2, px - trazo / 2)
    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = trazo; strokeCap = Paint.Cap.ROUND }
    Canvas(b).apply {
      drawArc(rect, 0f, 360f, false, p.apply { color = 0x26FFFFFF })
      if (pct > 0) drawArc(rect, -90f, pct * 3.6f, false, p.apply { color = P.marca300.toArgb() })
    }
  }
}

/* ---------------- Próxima clase · 2×1 — pregunta si fuiste; tocando recorre las próximas ---------------- */

class ProximaClaseWidget : WidgetUnaj() {
  @Composable
  override fun Contenido(s: Instantanea) {
    val pendiente = s.claseSinMarcar()
    if (pendiente != null) {
      val hoy = LocalDate.now().toEpochDay()
      Column(GlanceModifier.tarjeta(P.marca100, 12), verticalAlignment = Alignment.CenterVertically) {
        T("¿Fuiste a ${s.nombre(pendiente.codigo)}?", P.marca950, 13.sp, FontWeight.Bold)
        Spacer(GlanceModifier.height(6.dp))
        Row(GlanceModifier.fillMaxWidth()) {
          Boton("Fui", P.green700, P.white, GlanceModifier.defaultWeight(), marcar(pendiente.codigo, hoy, EstadoAsistencia.PRESENTE))
          Spacer(GlanceModifier.width(6.dp))
          Boton("Falté", P.red700, P.white, GlanceModifier.defaultWeight(), marcar(pendiente.codigo, hoy, EstadoAsistencia.AUSENTE))
        }
      }
      return
    }
    val proximas = s.proximasClasesSeguidas(5)
    val i = pagina(proximas.size)
    val c = proximas.getOrNull(i)
    val accion = if (proximas.size > 1) pasar(PROXIMA_CLASE, 1, proximas.size) else abrirApp("asignaturas")
    Column(GlanceModifier.tarjeta(P.marca100, 14).clickable(accion), verticalAlignment = Alignment.CenterVertically) {
      if (c == null) {
        T("Próxima clase", P.marca700, 11.sp, FontWeight.Medium)
        T("Cargá tus horarios", P.marca950, 14.sp, FontWeight.Bold)
      } else {
        val (t, h) = c
        val cuando = if (t.toLocalDate() == LocalDate.now()) "" else t.format(DateTimeFormatter.ofPattern("EEE ", ES)).cap()
        T("${if (i == 0) "Próxima clase" else "Después"} · $cuando${hhmm(h.inicio)}", P.marca700, 11.sp, FontWeight.Medium)
        T(s.nombre(h.codigo), P.marca950, 14.sp, FontWeight.Bold)
        val lugar = if (h.modalidad == io.github.fleitasklisch.cursada.data.db.Modalidad.VIRTUAL) "Virtual" else h.aula
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
          T(lugar, P.marca700, 11.sp, modifier = GlanceModifier.defaultWeight())
          if (proximas.size > 1) Puntos(i, proximas.size, P.marca700, P.marca300)
        }
      }
    }
  }
}

@Composable
private fun Boton(t: String, fondo: Color, texto: Color, modifier: GlanceModifier, accion: androidx.glance.action.Action) =
  Box(modifier.height(28.dp).background(fondo).cornerRadius(14.dp).clickable(accion), contentAlignment = Alignment.Center) {
    T(t, texto, 12.sp, FontWeight.Medium)
  }

private fun marcar(codigo: String, fecha: Long, estado: EstadoAsistencia) =
  actionRunCallback<MarcarClase>(actionParametersOf(MarcarClase.CODIGO to codigo, MarcarClase.FECHA to fecha, MarcarClase.ESTADO to estado.name))

class MarcarClase : ActionCallback {
  override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
    val cod = parameters[CODIGO] ?: return
    val estado = EstadoAsistencia.valueOf(parameters[ESTADO] ?: return)
    Repo.get(context).marcarAsistencia(Asistencia(cod, parameters[FECHA] ?: return, estado))
    if (estado == EstadoAsistencia.AUSENTE) MantenimientoWorker.ahora(context) // por si con esta falta quedás al límite
  }

  companion object {
    val CODIGO = ActionParameters.Key<String>("codigo")
    val FECHA = ActionParameters.Key<Long>("fecha")
    val ESTADO = ActionParameters.Key<String>("estado")
  }
}

/* ---------------- Asistencia · 2×1 — tocando recorre tus materias en curso ---------------- */

class AsistenciaWidget : WidgetUnaj() {
  @Composable
  override fun Contenido(s: Instantanea) {
    val todas = s.asistenciasEnCurso
    val i = pagina(todas.size)
    val c = todas.getOrNull(i)
    val min = s.plan.asistenciaMinima
    val accion = if (todas.size > 1) pasar(ASISTENCIA, 1, todas.size) else abrirApp("asignaturas")
    Column(GlanceModifier.tarjeta(P.gray50, 14).clickable(accion), verticalAlignment = Alignment.CenterVertically) {
      if (c == null) {
        T("Asistencia", P.gray900, 13.sp, FontWeight.Medium)
        T("Sin cursadas con asistencia", P.gray600, 11.sp)
      } else {
        val (codigo, pct) = c
        val color = when { pct < min -> P.red600; pct < min + 10 -> P.amber500; else -> P.green600 }
        Row(GlanceModifier.fillMaxWidth()) {
          T(s.nombre(codigo), P.gray900, 13.sp, FontWeight.Medium, GlanceModifier.defaultWeight())
          T("$pct%", if (pct < min + 10) P.amber800 else P.green700, 13.sp, FontWeight.Bold)
        }
        Spacer(GlanceModifier.height(6.dp))
        LinearProgressIndicator(pct / 100f, GlanceModifier.fillMaxWidth().height(6.dp), ColorProvider(color, color), ColorProvider(P.gray200, P.gray200))
        Spacer(GlanceModifier.height(6.dp))
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
          val restantes = s.faltasRestantes(codigo)
          T(restantes?.let(::textoFaltas) ?: "Asistencia · mínimo $min%", if (restantes != null && restantes <= 1) P.red700 else P.gray600, 11.sp, modifier = GlanceModifier.defaultWeight())
          if (todas.size > 1) Puntos(i, todas.size, P.gray700, P.gray300)
        }
      }
    }
  }
}

/* ---------------- Recordatorios · 4×1 — lista con scroll; tildar o crear sin abrir la app ---------------- */

class RecordatorioWidget : WidgetUnaj() {
  @Composable
  override fun Contenido(s: Instantanea) {
    Row(GlanceModifier.tarjeta(P.gray50, 12), verticalAlignment = Alignment.CenterVertically) {
      if (s.pendientes.isEmpty()) {
        T("Sin recordatorios pendientes", P.gray600, 13.sp, modifier = GlanceModifier.defaultWeight().clickable(abrirApp("recordatorios")))
      } else {
        LazyColumn(GlanceModifier.defaultWeight()) {
          items(s.pendientes, itemId = { it.id }) { r ->
            Row(GlanceModifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
              Image(
                ImageProvider(R.drawable.check_vacio), "Marcar como hecho",
                GlanceModifier.size(22.dp).clickable(actionRunCallback<MarcarHecho>(actionParametersOf(MarcarHecho.ID to r.id))),
              )
              Spacer(GlanceModifier.width(12.dp))
              val t = r.fechaHora.aFecha()
              val vencido = t.isBefore(LocalDateTime.now().plusDays(1))
              Column(GlanceModifier.defaultWeight().clickable(abrirApp("recordatorios"))) {
                T(r.titulo, P.gray900, 14.sp, FontWeight.Medium)
                val cuando = if (t.toLocalDate() == LocalDate.now()) "Hoy ${hhmm(t.hour * 60 + t.minute)}" else t.format(DateTimeFormatter.ofPattern("EEE d/M HH:mm", ES)).cap()
                T(listOf(cuando, s.nombre(r.codigo)).filter(String::isNotBlank).joinToString(" · "), if (vencido) P.red700 else P.gray600, 11.sp)
              }
            }
          }
        }
      }
      Spacer(GlanceModifier.width(8.dp))
      Box(GlanceModifier.size(48.dp).background(P.marca800).cornerRadius(16.dp).clickable(abrirApp("nuevo-recordatorio")), contentAlignment = Alignment.Center) {
        T("+", P.white, 24.sp, FontWeight.Medium)
      }
    }
  }
}

class MarcarHecho : ActionCallback {
  override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
    parameters[ID]?.let { Repo.get(context).marcarHecho(it, true) }
  }

  companion object { val ID = ActionParameters.Key<Long>("id") }
}

private const val PROXIMA_EVALUACION = "proxima-evaluacion"
private const val AVANCE = "avance"
private const val PROXIMA_CLASE = "proxima-clase"
private const val ASISTENCIA = "asistencia"

/* ---------------- Receivers (uno por widget, declarados en el manifest) ---------------- */

class HoyReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget = HoyWidget() }
class ProximoFinalReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget = ProximoFinalWidget() }
class AvanceReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget = AvanceWidget() }
class ProximaClaseReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget = ProximaClaseWidget() }
class AsistenciaReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget = AsistenciaWidget() }
class RecordatorioReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget = RecordatorioWidget() }

object Widgets {
  fun porNombre(nombre: String): GlanceAppWidget? = when (nombre) {
    PROXIMA_EVALUACION -> ProximoFinalWidget()
    AVANCE -> AvanceWidget()
    PROXIMA_CLASE -> ProximaClaseWidget()
    ASISTENCIA -> AsistenciaWidget()
    else -> null
  }

  suspend fun actualizarTodos(context: Context) {
    listOf(HoyWidget(), ProximoFinalWidget(), AvanceWidget(), ProximaClaseWidget(), AsistenciaWidget(), RecordatorioWidget())
      .forEach { it.updateAll(context) }
  }
}
