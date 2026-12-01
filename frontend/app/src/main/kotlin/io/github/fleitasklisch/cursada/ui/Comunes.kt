package io.github.fleitasklisch.cursada.ui

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.fleitasklisch.cursada.R
import io.github.fleitasklisch.cursada.data.db.Estado
import io.github.fleitasklisch.cursada.data.db.Horario
import io.github.fleitasklisch.cursada.data.enumerar
import io.github.fleitasklisch.cursada.ui.theme.Base
import io.github.fleitasklisch.cursada.ui.theme.Paleta as P
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

val ES: Locale = Locale.forLanguageTag("es-AR")
fun String.cap() = replaceFirstChar { it.titlecase(ES) }
fun hhmm(min: Int) = "%02d:%02d".format(min / 60, min % 60)
fun LocalDateTime.fmt(p: String) = format(DateTimeFormatter.ofPattern(p, ES))
val DIAS = listOf("Lun", "Mar", "Mié", "Jue", "Vie", "Sáb", "Dom")

/** Correlativas que faltan, por número de materia: «Correlativas: 2 y 4». */
fun textoCorrelativas(codigos: List<String>) =
  "Correlativas: " + codigos.sortedWith(compareBy({ it.toIntOrNull() ?: Int.MAX_VALUE }, { it })).enumerar()

/** Días de cursada sin repetir y en orden de la semana: «Lun, Mié y Vie». */
fun diasDe(h: List<Horario>) = h.map { it.diaSemana }.distinct().sorted().map { DIAS[it - 1] }.enumerar()
fun Double.nota() = if (this % 1.0 == 0.0) "%.0f".format(this) else "%.1f".format(ES, this)

val SemiBold = FontWeight.SemiBold

@Composable
fun Txt(
  t: String, size: TextUnit = 13.sp, w: FontWeight = FontWeight.Normal, c: Color = P.gray900,
  modifier: Modifier = Modifier, maxLines: Int = Int.MAX_VALUE, tachado: Boolean = false, alinearFin: Boolean = false,
) = Text(
  t, modifier, style = Base.copy(
    fontSize = size, fontWeight = w, color = c, textDecoration = if (tachado) TextDecoration.LineThrough else null,
    textAlign = if (alinearFin) TextAlign.End else TextAlign.Unspecified,
  ),
  maxLines = maxLines, overflow = TextOverflow.Ellipsis,
)

/** Header: logo «Cursada · Economía» + avatar con iniciales. */
@Composable
fun Encabezado(nombre: String, onPerfil: () -> Unit) {
  Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
    Image(painterResource(R.drawable.logo_cursada), "Cursada · Economía", Modifier.size(108.dp, 31.dp))
    Box(Modifier.size(36.dp).clip(CircleShape).background(P.unaj100).clickable(onClick = onPerfil), Alignment.Center) {
      val ini = nombre.split(' ').filter { it.isNotBlank() }.take(2).joinToString("") { it.take(1).uppercase() }
      Txt(ini.ifBlank { "?" }, 13.sp, SemiBold, P.unaj800)
    }
  }
}

@Composable
fun Saludo(titulo: String, bajada: String) = Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
  Txt(titulo, 22.sp, FontWeight.Bold)
  Txt(bajada, 13.sp, c = P.gray600)
}

/** Pastillas de sección (componente «Tab» del diseño). */
@Composable
fun Pastillas(opciones: List<String>, actual: Int, onSelect: (Int) -> Unit) {
  val scroll = rememberScrollState()
  val posiciones = remember { mutableStateMapOf<Int, Int>() }
  val margen = with(LocalDensity.current) { 24.dp.roundToPx() }
  // Desplaza la fila para que la pastilla elegida quede a la vista.
  LaunchedEffect(actual, posiciones[actual]) { posiciones[actual]?.let { scroll.animateScrollTo((it - margen).coerceAtLeast(0)) } }
  Row(Modifier.horizontalScroll(scroll), Arrangement.spacedBy(8.dp)) {
    opciones.forEachIndexed { i, o ->
      val activo = i == actual
      Box(
        Modifier.onPlaced { posiciones[i] = it.positionInParent().x.toInt() }.clip(CircleShape).background(if (activo) P.unaj800 else P.unaj100).clickable { onSelect(i) }
          .padding(horizontal = 16.dp, vertical = 8.dp),
      ) { Txt(o, 12.sp, if (activo) SemiBold else FontWeight.Medium, if (activo) P.white else P.unaj800) }
    }
  }
}

/** Control segmentado (componente «Segmento»). */
@Composable
fun Segmentado(opciones: List<String>, actual: Int, onSelect: (Int) -> Unit) {
  Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(P.gray200).padding(4.dp)) {
    opciones.forEachIndexed { i, o ->
      val activo = i == actual
      Box(
        Modifier.weight(1f).clip(RoundedCornerShape(9.dp)).background(if (activo) P.white else Color.Transparent)
          .clickable { onSelect(i) }.padding(vertical = 8.dp),
        Alignment.Center,
      ) { Txt(o, 12.sp, if (activo) SemiBold else FontWeight.Medium, if (activo) P.gray900 else P.gray600) }
    }
  }
}

@Composable
fun TituloSeccion(titulo: String, extra: String? = null, onExtra: (() -> Unit)? = null) {
  Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.Bottom) {
    Txt(titulo, 16.sp, FontWeight.Bold)
    if (extra != null) Txt(extra, 12.sp, SemiBold, if (onExtra != null) P.unaj700 else P.gray600, Modifier.then(if (onExtra != null) Modifier.clickable(onClick = onExtra) else Modifier))
  }
}

/** Lista con separadores de 1 px y esquinas de 16 (frame «lista» del diseño). */
@Composable
fun Lista(content: @Composable ColumnScope.() -> Unit) =
  Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(P.gray200), verticalArrangement = Arrangement.spacedBy(1.dp), content = content)

@Composable
fun Fila(onClick: (() -> Unit)? = null, content: @Composable RowScope.() -> Unit) = Row(
  Modifier.fillMaxWidth().background(P.white).then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
    .padding(horizontal = 16.dp, vertical = 12.dp),
  Arrangement.spacedBy(12.dp), Alignment.CenterVertically, content,
)

@Composable
fun Tarjeta(modifier: Modifier = Modifier, fondo: Color = P.white, borde: Color? = null, pad: Int = 16, content: @Composable ColumnScope.() -> Unit) =
  Column(
    modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(fondo)
      .then(if (borde != null) Modifier.border(1.dp, borde, RoundedCornerShape(16.dp)) else Modifier).padding(pad.dp),
    content = content,
  )

/** Componente «Estado materia». */
@Composable
fun ChipEstado(estado: Estado, disponible: Boolean = true) {
  val (texto, fondo, color) = when (estado) {
    Estado.APROBADA -> Triple("Aprobada", P.green100, P.green700)
    Estado.REGULAR -> Triple("Final pendiente", P.amber100, P.amber800)
    Estado.CURSANDO -> Triple("Cursando", P.unaj100, P.unaj800)
    Estado.PENDIENTE -> Triple(if (disponible) "Por cursar" else "Bloqueada", P.gray200, P.gray600)
  }
  Box(Modifier.clip(CircleShape).background(fondo).padding(horizontal = 8.dp, vertical = 4.dp)) { Txt(texto, 11.sp, SemiBold, color) }
}

/** Caja de fecha (día grande + mes/día de semana) usada en eventos. */
@Composable
fun CajaFecha(numero: String, abajo: String, fondo: Color, color: Color) = Column(
  Modifier.size(44.dp).clip(RoundedCornerShape(10.dp)).background(fondo), Arrangement.Center, Alignment.CenterHorizontally,
) {
  Txt(numero, 18.sp, FontWeight.Bold, color)
  Txt(abajo.uppercase(), 10.sp, SemiBold, color)
}

@Composable
fun BarraProgreso(pct: Float, color: Color, fondo: Color = P.gray200, alto: Int = 6) =
  Box(Modifier.fillMaxWidth().height(alto.dp).clip(CircleShape).background(fondo)) {
    Box(Modifier.fillMaxWidth(pct.coerceIn(0f, 1f)).height(alto.dp).clip(CircleShape).background(color))
  }

/** Check circular del componente «Recordatorio». */
@Composable
fun Check(hecho: Boolean, onClick: () -> Unit) = Box(
  Modifier.size(22.dp).clip(CircleShape).then(
    if (hecho) Modifier.background(P.green600) else Modifier.border(2.dp, P.gray400, CircleShape),
  ).clickable(onClick = onClick),
  Alignment.Center,
) { if (hecho) Txt("✓", 13.sp, FontWeight.Bold, P.white) }

/** Botón para elegir fecha y hora con los diálogos nativos. */
@Composable
fun CampoFechaHora(valor: LocalDateTime, onChange: (LocalDateTime) -> Unit) {
  val ctx = LocalContext.current
  Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    OutlinedButton({
      DatePickerDialog(ctx, { _, y, m, d -> onChange(valor.withYear(y).withMonth(m + 1).withDayOfMonth(d)) }, valor.year, valor.monthValue - 1, valor.dayOfMonth).show()
    }) { Txt(valor.fmt("EEE d/M/yyyy").cap(), c = P.unaj800) }
    OutlinedButton({
      TimePickerDialog(ctx, { _, h, m -> onChange(valor.withHour(h).withMinute(m)) }, valor.hour, valor.minute, true).show()
    }) { Txt(valor.fmt("HH:mm"), c = P.unaj800) }
  }
}

@Composable
fun Espacio(w: Int = 0, h: Int = 0) = Box(Modifier.width(w.dp).height(h.dp))

/** Número/código de la materia en el plan (para ubicar correlativas). */
@Composable
fun NumeroMateria(codigo: String, fondo: Color = P.gray100, color: Color = P.gray700) = Box(
  Modifier.defaultMinSize(minWidth = 28.dp).height(28.dp).clip(RoundedCornerShape(8.dp)).background(fondo).padding(horizontal = 6.dp),
  Alignment.Center,
) { Txt(codigo, 12.sp, FontWeight.Bold, color, maxLines = 1) }

/** Aviso de que la app no es oficial (primer ingreso y Ajustes). */
@Composable
fun AvisoNoOficial() = Tarjeta(fondo = P.amber50, borde = P.amber200, pad = 12) {
  Txt("App no oficial", 12.sp, SemiBold, P.amber900)
  Espacio(h = 4)
  Txt(
    "La armó un alumno para organizarse mejor con la cursada. No la hizo ni la respalda nadie de la UNAJ, así que para fechas, inscripciones y trámites chequeá siempre la info oficial de la universidad.",
    12.sp, c = P.amber800,
  )
}
