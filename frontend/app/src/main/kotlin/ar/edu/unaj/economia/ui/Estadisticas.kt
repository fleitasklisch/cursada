package ar.edu.unaj.economia.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ar.edu.unaj.economia.data.MateriaVista
import ar.edu.unaj.economia.data.Resumen
import ar.edu.unaj.economia.data.db.Estado
import ar.edu.unaj.economia.data.plan.PlanEstudios
import ar.edu.unaj.economia.ui.theme.Base
import ar.edu.unaj.economia.ui.theme.Paleta as P
import java.time.LocalDate
import kotlin.math.roundToInt

/* Colores por estado: los mismos que los chips de la app (identidad, no ranking). */
private val C_APROBADA = P.green600
private val C_REGULAR = P.amber500
private val C_CURSANDO = P.unaj500
private val C_PENDIENTE = P.gray200

/** Pantalla que se abre al tocar la tarjeta azul de «Mi carrera». */
@Composable
fun Estadisticas(plan: PlanEstudios, resumen: Resumen, materias: List<MateriaVista>, onMeta: () -> Unit) {
  val obligatorias = materias.filter { v -> plan.materias.any { it.codigo == v.materia.codigo } }
  val faltan = (resumen.total - resumen.aprobadas).coerceAtLeast(0)

  // Héroes: avance, promedio y egreso estimado
  val ingreso = resumen.perfil.anioIngreso
  val hoy = LocalDate.now()
  val anios = ingreso?.let { ((hoy.year - it) + (hoy.monthValue - 3) / 12.0).coerceAtLeast(0.5) }
  val ritmo = anios?.let { resumen.aprobadas / it }?.takeIf { it > 0 }
  val egreso = ritmo?.let { if (faltan == 0) hoy.year else hoy.plusDays((faltan / it * 365).toLong()).year }
  Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    Heroe("${resumen.porcentaje}%", "del plan aprobado", Modifier.weight(1f))
    Heroe(resumen.promedio?.nota() ?: "—", "promedio actual", Modifier.weight(1f))
    Heroe(egreso?.toString() ?: "—", "egreso estimado", Modifier.weight(1f))
  }
  Txt(
    when {
      ingreso == null -> "Cargá tu año de ingreso en Ajustes para estimar cuándo te recibís."
      ritmo == null -> "Cuando apruebes tu primera materia estimamos cuándo te recibís."
      else -> "A tu ritmo (${(ritmo * 10).roundToInt() / 10.0} materias por año desde $ingreso) te faltan $faltan materias. Es una estimación, no una promesa."
    },
    12.sp, c = P.gray600,
  )

  PlanPorAnio(plan, obligatorias, materias)
  TituloIntermedio(plan, obligatorias)
  TarjetaMeta(resumen, materias, plan, onMeta)
  EvolucionNotas(materias, resumen.perfil.promedioObjetivo)
  DistribucionNotas(materias, plan.notaAprobacion)
  AsistenciaEnCurso(materias, plan.asistenciaMinima)
}

@Composable
private fun Heroe(valor: String, etiqueta: String, modifier: Modifier) = Column(
  modifier.fillMaxHeight().clip(RoundedCornerShape(16.dp)).background(P.white).padding(12.dp),
  verticalArrangement = Arrangement.spacedBy(4.dp),
) {
  Txt(valor, 22.sp, FontWeight.Bold, P.unaj900)
  Txt(etiqueta, 11.sp, c = P.gray600)
}

@Composable
private fun Grafico(titulo: String, bajada: String? = null, content: @Composable () -> Unit) = Tarjeta {
  Txt(titulo, 15.sp, FontWeight.Bold)
  if (bajada != null) { Espacio(h = 2); Txt(bajada, 12.sp, c = P.gray600) }
  Espacio(h = 14)
  content()
}

@Composable
private fun Leyenda(color: Color, texto: String, linea: Boolean = false, punteada: Boolean = false) =
  Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
    if (linea) Canvas(Modifier.size(16.dp, 10.dp)) {
      drawLine(color, Offset(0f, size.height / 2), Offset(size.width, size.height / 2), 2.dp.toPx(), StrokeCap.Round,
        if (punteada) PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 3.dp.toPx())) else null)
    }
    else Box(Modifier.size(10.dp).clip(RoundedCornerShape(3.dp)).background(color))
    Txt(texto, 11.sp, c = P.gray700)
  }

/* ---------- Plan por año: barras apiladas por estado ---------- */

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlanPorAnio(plan: PlanEstudios, obligatorias: List<MateriaVista>, todas: List<MateriaVista>) =
  Grafico("Plan por año", "Cuántas materias de cada año aprobaste, tenés con final pendiente o estás cursando") {
    val cuenta = { e: Estado -> obligatorias.count { it.estado == e } }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
      Leyenda(C_APROBADA, "Aprobadas ${cuenta(Estado.APROBADA)}")
      Leyenda(C_REGULAR, "Final pendiente ${cuenta(Estado.REGULAR)}")
      Leyenda(C_CURSANDO, "Cursando ${cuenta(Estado.CURSANDO)}")
      Leyenda(P.gray300, "Por cursar ${cuenta(Estado.PENDIENTE)}")
    }
    Espacio(h = 12)
    val grupos = (1..plan.duracionAnios).map { a -> "$a.º año" to obligatorias.filter { it.materia.anio == a } } +
      listOf("Extra" to todas.filter { v -> plan.extracurriculares.any { it.codigo == v.materia.codigo } })
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
      grupos.filter { it.second.isNotEmpty() }.forEach { (nombre, lista) ->
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
          Txt(nombre, 12.sp, FontWeight.Medium, P.gray700, Modifier.width(48.dp))
          Row(Modifier.weight(1f).height(14.dp).clip(RoundedCornerShape(4.dp)), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
            listOf(Estado.APROBADA to C_APROBADA, Estado.REGULAR to C_REGULAR, Estado.CURSANDO to C_CURSANDO, Estado.PENDIENTE to C_PENDIENTE)
              .map { (e, c) -> lista.count { it.estado == e } to c }.filter { it.first > 0 }
              .forEach { (n, c) -> Box(Modifier.weight(n.toFloat()).fillMaxHeight().background(c)) }
          }
          Txt("${lista.count { it.estado == Estado.APROBADA }}/${lista.size}", 12.sp, SemiBold, P.gray900, Modifier.width(36.dp), alinearFin = true)
        }
      }
    }
  }

/* ---------- Título intermedio ---------- */

@Composable
private fun TituloIntermedio(plan: PlanEstudios, obligatorias: List<MateriaVista>) {
  val hasta = plan.tituloIntermedio.hasta.toIntOrNull() ?: return
  val parte = obligatorias.filter { (it.materia.codigo.toIntOrNull() ?: Int.MAX_VALUE) <= hasta }
  val ok = parte.count { it.estado == Estado.APROBADA }
  Grafico("Título intermedio", "${plan.tituloIntermedio.nombre}: materias 1 a $hasta") {
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.Bottom) {
      Txt(if (ok == parte.size) "¡Lo tenés! Ya podés tramitarlo." else "Te faltan ${parte.size - ok}", 13.sp, SemiBold)
      Txt("$ok de ${parte.size}", 13.sp, FontWeight.Bold, P.unaj800)
    }
    Espacio(h = 8)
    BarraProgreso(if (parte.isEmpty()) 0f else ok / parte.size.toFloat(), C_APROBADA, alto = 8)
  }
}

/* ---------- Meta: calculadora inversa ---------- */

@Composable
private fun TarjetaMeta(resumen: Resumen, materias: List<MateriaVista>, plan: PlanEstudios, onMeta: () -> Unit) {
  val objetivo = resumen.perfil.promedioObjetivo
  Grafico("Tu meta de promedio", if (objetivo == null) "Elegí con qué promedio te querés recibir y te decimos cuánto necesitás en lo que queda." else null) {
    if (objetivo == null) {
      TextButton(onMeta) { Text("Fijar meta") }
      return@Grafico
    }
    val m = metaDe(objetivo, materias, resumen, plan)
    val nec = m.necesitas
    Txt(
      when {
        nec == null -> "Ya no te quedan materias: terminaste con ${m.actual?.nota() ?: "—"}."
        !m.alcanzable -> "Con lo que llevás, ni con 10 en todo llegás a ${objetivo.nota()}. Lo máximo posible es ${m.finalCon(10).nota()}."
        m.conAprobar -> "Llegás a ${objetivo.nota()} con solo aprobar (${plan.notaAprobacion}) las ${m.faltan} materias que te quedan."
        else -> "Necesitás promediar ${redondearArriba(nec).nota()} en las ${m.faltan} materias que te quedan para llegar a ${objetivo.nota()}."
      },
      14.sp, SemiBold,
    )
    if (m.reparto.isNotEmpty()) {
      Espacio(h = 4)
      Txt("Por ejemplo: " + m.reparto.joinToString(" y ") { (n, nota) -> "$n con $nota" } + ".", 12.sp, c = P.gray600)
    }
    if (nec != null) {
      Espacio(h = 16)
      RangoPromedio(m.finalCon(plan.notaAprobacion), m.finalCon(10), objetivo, m.actual, plan.notaAprobacion)
      Espacio(h = 8)
      Txt(
        "Tu promedio final puede quedar entre ${m.finalCon(plan.notaAprobacion).nota()} (todo con ${plan.notaAprobacion}) y ${m.finalCon(10).nota()} (todo con 10).",
        12.sp, c = P.gray600,
      )
      Espacio(h = 8)
      Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Leyenda(P.unaj200, "Promedios posibles")
        Leyenda(P.amber600, "Meta", linea = true)
        if (m.actual != null) Leyenda(P.unaj800, "Hoy")
      }
    }
    TextButton(onMeta) { Text("Cambiar meta") }
  }
}

/** Escala de nota mínima a 10: franja de promedios alcanzables, raya de la meta y punto del promedio de hoy. */
@Composable
private fun RangoPromedio(min: Double, max: Double, meta: Double, hoy: Double?, notaMin: Int) {
  val medidor = rememberTextMeasurer()
  val estilo = Base.copy(fontSize = 10.sp, color = P.gray600)
  Canvas(Modifier.fillMaxWidth().height(44.dp)) {
    val x = { v: Double -> ((v - notaMin) / (10 - notaMin)).toFloat().coerceIn(0f, 1f) * size.width }
    val y = 12.dp.toPx(); val alto = 10.dp.toPx(); val r = 4.dp.toPx()
    drawRoundRect(P.gray200, Offset(0f, y), androidx.compose.ui.geometry.Size(size.width, alto), androidx.compose.ui.geometry.CornerRadius(r))
    drawRoundRect(P.unaj200, Offset(x(min), y), androidx.compose.ui.geometry.Size(x(max) - x(min), alto), androidx.compose.ui.geometry.CornerRadius(r))
    drawLine(P.amber600, Offset(x(meta), y - 6.dp.toPx()), Offset(x(meta), y + alto + 6.dp.toPx()), 2.dp.toPx(), StrokeCap.Round)
    if (hoy != null) {
      drawCircle(P.white, 6.dp.toPx(), Offset(x(hoy), y + alto / 2))
      drawCircle(P.unaj800, 4.dp.toPx(), Offset(x(hoy), y + alto / 2))
    }
    (notaMin..10).forEach { n ->
      val t = medidor.measure("$n", estilo)
      drawText(t, topLeft = Offset((x(n.toDouble()) - t.size.width / 2f).coerceIn(0f, size.width - t.size.width), y + alto + 8.dp.toPx()))
    }
  }
}

/* ---------- Evolución de notas finales ---------- */

@Composable
private fun EvolucionNotas(materias: List<MateriaVista>, meta: Double?) {
  val puntos = materias
    .filter { it.estado == Estado.APROBADA && (it.cursada?.notaFinal ?: 0.0) in 1.0..10.0 }
    .sortedWith(compareBy({ it.cursada?.fechaAprobacion ?: Long.MAX_VALUE }, { it.materia.codigo.toIntOrNull() ?: 999 }))
  Grafico("Tus notas finales", "En el orden en que aprobaste · tocá un punto para ver la materia") {
    if (puntos.size < 2) {
      Txt("Cargá al menos 2 materias aprobadas con nota para ver cómo evoluciona tu promedio.", 12.sp, c = P.gray600)
      return@Grafico
    }
    val notas = puntos.map { it.cursada!!.notaFinal!! }
    val acumulado = notas.runningReduce { a, b -> a + b }.mapIndexed { i, s -> s / (i + 1) }
    var sel by remember(puntos.size) { mutableIntStateOf(puntos.lastIndex) }
    val p = puntos[sel]
    Txt("${p.materia.codigo} · ${p.materia.nombre}", 12.sp, SemiBold, maxLines = 1)
    Txt("Nota ${notas[sel].nota()} · promedio acumulado ${acumulado[sel].nota()}", 12.sp, c = P.gray600)
    Espacio(h = 8)

    val piso = minOf(4.0, notas.min()).toInt().toDouble()
    val medidor = rememberTextMeasurer()
    val estilo = Base.copy(fontSize = 10.sp, color = P.gray500)
    Canvas(
      Modifier.fillMaxWidth().height(180.dp).pointerInput(puntos.size) {
        detectTapGestures { o ->
          val izq = 24.dp.toPx(); val paso = (size.width - izq - 8.dp.toPx()) / (puntos.size - 1)
          sel = ((o.x - izq) / paso).roundToInt().coerceIn(0, puntos.lastIndex)
        }
      },
    ) {
      val izq = 24.dp.toPx(); val der = 8.dp.toPx(); val arriba = 8.dp.toPx(); val abajo = 8.dp.toPx()
      val ancho = size.width - izq - der; val alto = size.height - arriba - abajo
      val x = { i: Int -> izq + ancho * i / (puntos.size - 1) }
      val y = { v: Double -> arriba + alto * (1 - ((v - piso) / (10 - piso))).toFloat() }
      // Grilla recesiva
      var g = piso
      while (g <= 10.0) {
        drawLine(P.gray200, Offset(izq, y(g)), Offset(size.width - der, y(g)), 1.dp.toPx())
        val t = medidor.measure(g.toInt().toString(), estilo)
        drawText(t, topLeft = Offset(izq - t.size.width - 6.dp.toPx(), y(g) - t.size.height / 2f))
        g += 2.0
      }
      // Guía de selección
      drawLine(P.gray300, Offset(x(sel), arriba), Offset(x(sel), size.height - abajo), 1.dp.toPx())
      // Meta
      if (meta != null) drawLine(
        P.amber600, Offset(izq, y(meta)), Offset(size.width - der, y(meta)), 1.5.dp.toPx(),
        pathEffect = PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx())),
      )
      // Promedio acumulado (línea)
      val camino = Path().apply { acumulado.forEachIndexed { i, v -> if (i == 0) moveTo(x(i), y(v)) else lineTo(x(i), y(v)) } }
      drawPath(camino, P.unaj800, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
      // Notas (puntos con anillo del color de fondo)
      notas.forEachIndexed { i, v ->
        val c = Offset(x(i), y(v))
        drawCircle(P.white, (if (i == sel) 7 else 6).dp.toPx(), c)
        drawCircle(if (i == sel) P.unaj600 else P.unaj300, (if (i == sel) 5 else 4).dp.toPx(), c)
      }
    }
    Espacio(h = 10)
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
      Leyenda(P.unaj300, "Nota final")
      Leyenda(P.unaj800, "Promedio acumulado", linea = true)
      if (meta != null) Leyenda(P.amber600, "Meta ${meta.nota()}", linea = true, punteada = true)
    }
  }
}

/* ---------- Distribución de notas ---------- */

@Composable
private fun DistribucionNotas(materias: List<MateriaVista>, notaMin: Int) {
  val notas = materias.mapNotNull { it.cursada?.notaFinal?.takeIf { n -> n in 1.0..10.0 } }
  if (notas.isEmpty()) return
  val cuenta = (notaMin..10).map { n -> n to notas.count { it.roundToInt() == n } }
  val max = cuenta.maxOf { it.second }.coerceAtLeast(1)
  Grafico("Cómo te fue", "Cantidad de materias por nota final") {
    Row(Modifier.fillMaxWidth().height(130.dp), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.Bottom) {
      cuenta.forEach { (nota, n) ->
        Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
          Txt(if (n > 0) "$n" else "", 11.sp, SemiBold, P.gray700)
          val h = (90f * n / max).coerceAtLeast(if (n > 0) 4f else 2f)
          Box(
            Modifier.fillMaxWidth().height(h.dp)
              .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)).background(if (n > 0) P.unaj600 else P.gray200),
          )
          Txt("$nota", 11.sp, c = P.gray600)
        }
      }
    }
  }
}

/* ---------- Asistencia de lo que estás cursando ---------- */

@Composable
private fun AsistenciaEnCurso(materias: List<MateriaVista>, minimo: Int) {
  val cursando = materias.filter { it.cursada?.estado == Estado.CURSANDO }
  if (cursando.isEmpty()) return
  Grafico("Asistencia este cuatrimestre", "La raya marca el mínimo de $minimo %") {
    val conDatos = cursando.filter { it.asistencia.pct != null }
    if (conDatos.isEmpty()) {
      Txt("Cargá la fecha de inicio y los horarios de tus materias para ver la asistencia.", 12.sp, c = P.gray600)
      return@Grafico
    }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
      conDatos.sortedBy { it.asistencia.pct }.forEach { m ->
        val pct = m.asistencia.pct!!
        val (color, estado) = when {
          pct < minimo -> P.red600 to "En riesgo"
          pct < minimo + 10 -> P.amber500 to "Justa"
          else -> P.green600 to "Bien"
        }
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          Row(Modifier.fillMaxWidth(), Arrangement.spacedBy(8.dp), Alignment.CenterVertically) {
            Txt(m.materia.nombre, 12.sp, FontWeight.Medium, maxLines = 1, modifier = Modifier.weight(1f))
            Txt("$pct % · $estado", 12.sp, SemiBold, P.gray900)
          }
          Box(Modifier.fillMaxWidth().height(14.dp), contentAlignment = Alignment.CenterStart) {
            Box(Modifier.fillMaxWidth().height(8.dp).clip(CircleShape).background(P.gray200))
            Box(Modifier.fillMaxWidth(pct / 100f).height(8.dp).clip(CircleShape).background(color))
            Box(Modifier.fillMaxWidth(minimo / 100f).fillMaxHeight()) {
              Box(Modifier.align(Alignment.CenterEnd).width(2.dp).fillMaxHeight().background(P.gray900))
            }
          }
        }
      }
    }
  }
}
