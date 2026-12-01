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

/* Diseño: página «Widgets» de FigCraft · Material 3 · esquinas de 24 px · paleta UNAJ */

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

/* ---------------- Hoy · 4×2 — clases y entregas del día ---------------- */

class HoyWidget : WidgetUnaj() {
  private data class Item(val titulo: String, val detalle: String, val hora: String, val urgente: Boolean, val orden: Int)

  @Composable
  override fun Contenido(s: Instantanea) {
    val hoy = LocalDate.now()
    val items = itemsDe(s, hoy)
    val semana = (1..6).sumOf { itemsDe(s, hoy.plusDays(it.toLong())).size }
    Column(GlanceModifier.tarjeta(P.gray50).clickable(abrirApp())) {
      Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        T(hoy.format(DateTimeFormatter.ofPattern("EEEE d", ES)).cap(), P.gray900, 16.sp, FontWeight.Bold)
        Spacer(GlanceModifier.width(6.dp))
        T(hoy.format(DateTimeFormatter.ofPattern("MMM", ES)).removeSuffix("."), P.gray600, 13.sp, FontWeight.Medium, GlanceModifier.defaultWeight())
        Image(ImageProvider(R.drawable.isologo_cursada), "Cursada", GlanceModifier.size(25.dp, 20.dp))
      }
      Spacer(GlanceModifier.height(8.dp))
      if (items.isEmpty()) T("Sin clases ni entregas hoy", P.gray600, 13.sp, modifier = GlanceModifier.defaultWeight())
      items.take(2).forEach { i ->
        Row(GlanceModifier.fillMaxWidth().padding(bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
          Box(GlanceModifier.width(4.dp).height(30.dp).background(if (i.urgente) P.red600 else P.unaj500).cornerRadius(2.dp)) {}
          Spacer(GlanceModifier.width(10.dp))
          Column(GlanceModifier.defaultWeight()) {
            T(i.titulo, P.gray900, 13.sp, FontWeight.Medium)
            T(i.detalle, P.gray600, 11.sp)
          }
          T(i.hora, if (i.urgente) P.red700 else P.gray700, 12.sp, FontWeight.Medium)
        }
      }
      val mas = items.size - 2 + semana
      if (mas > 0) T("+ $mas más esta semana", P.unaj700, 11.sp, FontWeight.Medium)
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

/* ---------------- Próxima evaluación (parcial, entrega o final) · 2×2 ---------------- */

class ProximoFinalWidget : WidgetUnaj() {
  private data class Estilo(val fondo: Color, val etiqueta: Color, val numero: Color, val rotulo: String)

  @Composable
  override fun Contenido(s: Instantanea) {
    val f = s.proximaEvaluacion
    // Mismos colores que en Calendario: parcial azul, entrega violeta, final ámbar.
    val (fondo, etiqueta, numero, rotulo) = when (f?.tipo) {
      TipoEvento.PARCIAL -> Estilo(P.unaj100, P.unaj800, P.unaj950, "Próximo parcial")
      TipoEvento.ENTREGA -> Estilo(P.violet100, P.violet800, P.violet800, "Próxima entrega")
      else -> Estilo(P.amber100, P.amber800, P.amber900, if (f == null) "Próxima evaluación" else "Próximo final")
    }
    Column(GlanceModifier.tarjeta(fondo).clickable(abrirApp("calendario"))) {
      T(rotulo, etiqueta, 11.sp, FontWeight.Medium)
      if (f == null) {
        Spacer(GlanceModifier.defaultWeight())
        T("Sin parciales ni finales", P.gray900, 13.sp, FontWeight.Medium)
        T("Agregalos en Calendario", P.gray600, 11.sp)
      } else {
        val t = f.fechaHora.aFecha()
        val dias = ChronoUnit.DAYS.between(LocalDate.now(), t.toLocalDate())
        Row(verticalAlignment = Alignment.Bottom) {
          T(if (dias == 0L) "Hoy" else "$dias", numero, 40.sp, FontWeight.Bold)
          Spacer(GlanceModifier.width(4.dp))
          if (dias > 0) T(if (dias == 1L) "día" else "días", etiqueta, 13.sp, FontWeight.Medium, GlanceModifier.padding(bottom = 8.dp))
        }
        Spacer(GlanceModifier.defaultWeight())
        T(s.nombre(f.codigo).ifBlank { f.titulo }, P.gray900, 13.sp, FontWeight.Medium, maxLines = 2)
        T(listOf(f.titulo.takeIf { f.codigo != null }, t.format(DateTimeFormatter.ofPattern("EEE d/M · HH:mm", ES)).cap()).filterNotNull().joinToString(" · "), P.gray600, 11.sp)
      }
    }
  }
}

/* ---------------- Avance · 2×2 ---------------- */

class AvanceWidget : WidgetUnaj() {
  // Exact: conocemos el tamaño real que le da el launcher y achicamos el anillo para que entre el promedio.
  override val sizeMode = SizeMode.Exact

  @Composable
  override fun Contenido(s: Instantanea) {
    val r = s.resumen
    val escala = LocalContext.current.resources.configuration.fontScale
    // alto disponible − padding (2×14) − textos de arriba y abajo (≈ 2 × 18 dp × escala de fuente) − aire
    val anillo = (LocalSize.current.height.value - 28f - 36f * escala - 8f).coerceIn(44f, 88f).dp
    Column(GlanceModifier.tarjeta(P.unaj800, 14).clickable(abrirApp()), horizontalAlignment = Alignment.CenterHorizontally) {
      T("Mi carrera", P.unaj200, 11.sp, FontWeight.Medium, GlanceModifier.fillMaxWidth())
      Spacer(GlanceModifier.defaultWeight())
      Box(GlanceModifier.size(anillo), contentAlignment = Alignment.Center) {
        Image(ImageProvider(anillo(r.porcentaje)), "Avance ${r.porcentaje}%", GlanceModifier.size(anillo))
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
          T("${r.porcentaje}%", P.white, if (anillo < 70.dp) 16.sp else 22.sp, FontWeight.Bold)
          if (anillo >= 70.dp) T("${r.aprobadas} de ${r.total}", P.unaj200, 11.sp, FontWeight.Medium)
        }
      }
      Spacer(GlanceModifier.defaultWeight())
      T(r.promedio?.let { "Promedio %.1f".format(ES, it) } ?: "Sin promedio aún", P.white, 11.sp, FontWeight.Medium)
    }
  }

  private fun anillo(pct: Int, px: Int = 264): Bitmap = createBitmap(px, px).also { b ->
    val trazo = px * 0.1f
    val rect = RectF(trazo / 2, trazo / 2, px - trazo / 2, px - trazo / 2)
    val p = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.STROKE; strokeWidth = trazo; strokeCap = Paint.Cap.ROUND }
    Canvas(b).apply {
      drawArc(rect, 0f, 360f, false, p.apply { color = 0x26FFFFFF })
      if (pct > 0) drawArc(rect, -90f, pct * 3.6f, false, p.apply { color = P.unaj300.toArgb() })
    }
  }
}

/* ---------------- Próxima clase · 2×1 ---------------- */

class ProximaClaseWidget : WidgetUnaj() {
  @Composable
  override fun Contenido(s: Instantanea) {
    val c = s.proximasClases().firstOrNull()
    Column(GlanceModifier.tarjeta(P.unaj100, 14).clickable(abrirApp("asignaturas")), verticalAlignment = Alignment.CenterVertically) {
      if (c == null) {
        T("Próxima clase", P.unaj700, 11.sp, FontWeight.Medium)
        T("Cargá tus horarios", P.unaj950, 14.sp, FontWeight.Bold)
      } else {
        val (t, h) = c
        val cuando = if (t.toLocalDate() == LocalDate.now()) "" else t.format(DateTimeFormatter.ofPattern("EEE ", ES)).cap()
        T("Próxima clase · $cuando${hhmm(h.inicio)}", P.unaj700, 11.sp, FontWeight.Medium)
        T(s.nombre(h.codigo), P.unaj950, 14.sp, FontWeight.Bold)
        val lugar = if (h.modalidad == io.github.fleitasklisch.cursada.data.db.Modalidad.VIRTUAL) "Virtual" else h.aula
        if (lugar.isNotBlank()) T(lugar, P.unaj700, 11.sp)
      }
    }
  }
}

/* ---------------- Alerta de asistencia · 2×1 ---------------- */

class AsistenciaWidget : WidgetUnaj() {
  @Composable
  override fun Contenido(s: Instantanea) {
    val c = s.peorAsistencia
    val min = s.plan.asistenciaMinima
    Column(GlanceModifier.tarjeta(P.gray50, 14).clickable(abrirApp("asignaturas")), verticalAlignment = Alignment.CenterVertically) {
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
        val restantes = s.faltasRestantes(codigo)
        T(restantes?.let(::textoFaltas) ?: "Asistencia · mínimo $min%", if (restantes != null && restantes <= 1) P.red700 else P.gray600, 11.sp)
      }
    }
  }
}

/* ---------------- Recordatorio rápido · 4×1 — tildar o crear sin abrir la app ---------------- */

class RecordatorioWidget : WidgetUnaj() {
  @Composable
  override fun Contenido(s: Instantanea) {
    val r = s.pendientes.firstOrNull()
    Row(GlanceModifier.tarjeta(P.gray50, 14), verticalAlignment = Alignment.CenterVertically) {
      if (r != null) {
        Image(
          ImageProvider(R.drawable.check_vacio), "Marcar como hecho",
          GlanceModifier.size(22.dp).clickable(actionRunCallback<MarcarHecho>(actionParametersOf(MarcarHecho.ID to r.id))),
        )
        Spacer(GlanceModifier.width(14.dp))
        val t = r.fechaHora.aFecha()
        val vencido = t.isBefore(LocalDateTime.now().plusDays(1))
        Column(GlanceModifier.defaultWeight().clickable(abrirApp("recordatorios"))) {
          T(r.titulo, P.gray900, 14.sp, FontWeight.Medium)
          val cuando = if (t.toLocalDate() == LocalDate.now()) "Hoy ${hhmm(t.hour * 60 + t.minute)}" else t.format(DateTimeFormatter.ofPattern("EEE d/M HH:mm", ES)).cap()
          T(listOf(cuando, s.nombre(r.codigo)).filter(String::isNotBlank).joinToString(" · "), if (vencido) P.red700 else P.gray600, 11.sp)
        }
      } else {
        T("Sin recordatorios pendientes", P.gray600, 13.sp, modifier = GlanceModifier.defaultWeight().clickable(abrirApp("recordatorios")))
      }
      Box(GlanceModifier.size(48.dp).background(P.unaj800).cornerRadius(16.dp).clickable(abrirApp("nuevo-recordatorio")), contentAlignment = Alignment.Center) {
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

/* ---------------- Receivers (uno por widget, declarados en el manifest) ---------------- */

class HoyReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget = HoyWidget() }
class ProximoFinalReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget = ProximoFinalWidget() }
class AvanceReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget = AvanceWidget() }
class ProximaClaseReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget = ProximaClaseWidget() }
class AsistenciaReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget = AsistenciaWidget() }
class RecordatorioReceiver : GlanceAppWidgetReceiver() { override val glanceAppWidget = RecordatorioWidget() }

object Widgets {
  suspend fun actualizarTodos(context: Context) {
    listOf(HoyWidget(), ProximoFinalWidget(), AvanceWidget(), ProximaClaseWidget(), AsistenciaWidget(), RecordatorioWidget())
      .forEach { it.updateAll(context) }
  }
}
