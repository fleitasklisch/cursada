package io.github.fleitasklisch.cursada.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.activity.compose.BackHandler
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.fleitasklisch.cursada.data.MateriaVista
import io.github.fleitasklisch.cursada.data.Repo
import io.github.fleitasklisch.cursada.data.aFecha
import io.github.fleitasklisch.cursada.data.aMillis
import io.github.fleitasklisch.cursada.data.db.Asistencia
import io.github.fleitasklisch.cursada.data.db.Cursada
import io.github.fleitasklisch.cursada.data.db.EstadoAsistencia
import io.github.fleitasklisch.cursada.data.db.Modalidad
import io.github.fleitasklisch.cursada.data.db.Estado
import io.github.fleitasklisch.cursada.data.db.Evento
import io.github.fleitasklisch.cursada.data.db.Horario
import io.github.fleitasklisch.cursada.data.db.Nota
import io.github.fleitasklisch.cursada.data.db.Perfil
import io.github.fleitasklisch.cursada.data.db.Recordatorio
import io.github.fleitasklisch.cursada.data.db.TipoEvento
import io.github.fleitasklisch.cursada.data.db.TipoNota
import io.github.fleitasklisch.cursada.data.enDias
import io.github.fleitasklisch.cursada.data.parciales
import io.github.fleitasklisch.cursada.data.textoFaltas
import io.github.fleitasklisch.cursada.data.plan.ReglaRegularidad
import androidx.compose.foundation.layout.size
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.fleitasklisch.cursada.ui.theme.Paleta as P
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

@Composable
private fun Campo(label: String, valor: String, numerico: Boolean = false, modifier: Modifier = Modifier.fillMaxWidth(), error: String? = null, onChange: (String) -> Unit) =
  OutlinedTextField(
    valor, onChange, modifier, label = { Text(label) }, singleLine = true,
    isError = error != null, supportingText = error?.let { { Text(it) } },
    keyboardOptions = if (numerico) KeyboardOptions(keyboardType = KeyboardType.Decimal) else KeyboardOptions.Default,
  )

/**
 * Fila de ancho completo y alto fijo: con valor se ve como texto (etiqueta a la izquierda, valor a la derecha);
 * al tocarla se convierte en campo editable sin cambiar de tamaño.
 */
@Composable
private fun CampoEditable(label: String, valor: String, onChange: (String) -> Unit) {
  var editando by remember { mutableStateOf(valor.isBlank()) }
  val foco = remember { FocusRequester() }
  var tuvoFoco by remember { mutableStateOf(false) }
  val terminar = { if (valor.isNotBlank()) { editando = false; tuvoFoco = false } }
  Box(Modifier.fillMaxWidth().heightIn(min = 64.dp), contentAlignment = Alignment.BottomStart) {
    if (editando) {
      OutlinedTextField(
        valor, onChange,
        Modifier.fillMaxWidth().focusRequester(foco).onFocusChanged { if (it.isFocused) tuvoFoco = true else if (tuvoFoco) terminar() },
        label = { Text(label) }, singleLine = true,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
        keyboardActions = KeyboardActions(onDone = { terminar() }),
      )
      LaunchedEffect(Unit) { if (valor.isNotBlank()) foco.requestFocus() }
    } else {
      Row(
        Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(12.dp)).background(P.gray50)
          .clickable { editando = true }.padding(horizontal = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Txt(label, 13.sp, c = P.gray600)
        Espacio(w = 16)
        Txt(valor, 14.sp, FontWeight.SemiBold, modifier = Modifier.weight(1f), maxLines = 1, alinearFin = true)
        Espacio(w = 10)
        Txt("✎", 14.sp, c = P.gray400)
      }
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun <T> Opciones(opciones: List<Pair<T, String>>, actual: T, onSelect: (T) -> Unit) =
  FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    opciones.forEach { (v, n) -> FilterChip(v == actual, { onSelect(v) }, { Text(n) }) }
  }

/* ---------------- Perfil ---------------- */

@Composable
fun PerfilDialog(actual: Perfil, onGuardar: (Perfil) -> Unit, onCerrar: () -> Unit) {
  var nombre by remember { mutableStateOf(actual.nombre) }
  var ingreso by remember { mutableStateOf(actual.anioIngreso?.toString() ?: "") }
  AlertDialog(
    onCerrar,
    title = { Text("Tu perfil") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        AvisoNoOficial()
        Txt("Se guarda solo en este teléfono.", 12.sp, c = P.gray600)
        Campo("Nombre", nombre) { nombre = it }
        Campo("Año de ingreso", ingreso, true) { ingreso = it.filter(Char::isDigit).take(4) }
      }
    },
    confirmButton = { TextButton({ onGuardar(Perfil(nombre = nombre.trim(), anioIngreso = ingreso.toIntOrNull())) }, enabled = nombre.isNotBlank()) { Text("Guardar") } },
  )
}

/* ---------------- Materia: estado, nota, horarios, asistencia, parciales ---------------- */

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MateriaSheet(repo: Repo, m: MateriaVista, onAprobada: (String) -> Unit = {}, onCerrar: () -> Unit) {
  val base = m.cursada ?: Cursada(m.materia.codigo)
  var estado by remember { mutableStateOf(base.estado) }
  var nota by remember { mutableStateOf(base.notaFinal?.nota() ?: "") }
  var comision by remember { mutableStateOf(base.comision) }
  var profesor by remember { mutableStateOf(base.profesor) }
  var regDesde by remember { mutableStateOf(base.fechaRegularidad) }
  var desaprobados by remember { mutableIntStateOf(base.finalesDesaprobados) }
  // Al pasar a «Regular» proponemos como fecha el fin de la cursada (si ya pasó) o hoy.
  LaunchedEffect(estado) {
    if (estado == Estado.REGULAR && regDesde == null) {
      val hoy = LocalDate.now().toEpochDay()
      regDesde = base.finCursada?.takeIf { it <= hoy } ?: hoy
    }
  }
  var seccion by rememberSaveable { mutableStateOf<String?>(null) }
  val abierta = seccion?.let(Seccion::valueOf)?.takeIf { estado == Estado.CURSANDO }
  val cod = m.materia.codigo
  // Al cerrar se guarda sobre lo que está en la base: las fechas de cursada, la asistencia, etc. que se
  // cargaron con la hoja abierta ya están ahí y no hay que pisarlas con una copia vieja.
  // Va en el scope del Repo porque al cerrar la hoja se cancela el de la composición.
  val guardar = {
    val e = estado; val n = notaValida(nota, repo.plan.notaAprobacion); val com = comision.trim(); val prof = profesor.trim()
    val reg = regDesde; val desap = desaprobados
    repo.fondo.launch {
      repo.editarCursada(cod) { c ->
        c.copy(
          estado = e, notaFinal = if (e == Estado.APROBADA) n ?: c.notaFinal else c.notaFinal, comision = com, profesor = prof,
          periodo = if (e == Estado.CURSANDO && c.periodo.isBlank()) cuatrimestreActual() else c.periodo,
          fechaAprobacion = if (e == Estado.APROBADA) c.fechaAprobacion ?: System.currentTimeMillis() else c.fechaAprobacion,
          fechaRegularidad = reg, finalesDesaprobados = desap,
        )
      }
    }
  }

  ModalBottomSheet({
    val recienAprobada = estado == Estado.APROBADA && m.cursada?.estado != Estado.APROBADA
    guardar()
    if (recienAprobada) onAprobada(m.materia.codigo)
    onCerrar()
  }, containerColor = P.white) {
    Column(
      Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp).navigationBarsPadding(),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      if (abierta != null) {
        // Una sección a la vez; «atrás» vuelve a los cuadros en vez de cerrar la ficha.
        BackHandler { seccion = null }
        Row(
          Modifier.clip(RoundedCornerShape(8.dp)).clickable { seccion = null }.padding(vertical = 4.dp),
          verticalAlignment = Alignment.CenterVertically,
        ) { Txt("‹  ${m.materia.nombre}", 13.sp, FontWeight.SemiBold, P.marca700, maxLines = 1) }
        when (abierta) {
          Seccion.PARCIALES -> EditorEvaluaciones(repo, m, estado)
          Seccion.HORARIOS -> EditorHorarios(repo, m)
          Seccion.NOTAS -> EditorNotas(repo, m)
          Seccion.ASISTENCIA -> EditorAsistencia(repo, m) { f -> repo.fondo.launch { repo.editarCursada(cod) { f(it).copy(estado = Estado.CURSANDO) } } }
        }
        return@Column
      }
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        repo.plan.numero(m.materia)?.let { NumeroMateria(it) }
        Txt(
          if (m.enPlan) ubicacion(repo.plan, m.materia) else "De ${repo.otroPlan?.corto ?: "la otra carrera"}" + (repo.otroPlan?.let { " · " + ubicacion(it, m.materia) } ?: ""),
          12.sp, c = P.gray600,
        )
      }
      m.bloqueo?.let { Txt(it, 12.sp, FontWeight.SemiBold, P.red700) }
      Txt(m.materia.nombre, 20.sp, FontWeight.Bold)
      val corr = repo.plan.correlativasDe(m.materia)
      if (corr.isNotEmpty()) {
        Txt(if (m.disponible) "Correlativas (cumplidas)" else "Correlativas · te faltan ${m.faltan.size}", 12.sp, FontWeight.SemiBold, if (m.disponible) P.gray600 else P.red700)
        corr.forEach { cod ->
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
            NumeroMateria(cod, if (cod in m.faltan) P.red100 else P.green100, if (cod in m.faltan) P.red700 else P.green700)
            Txt(repo.plan.materia(cod)?.nombre ?: cod, 12.sp, c = P.gray700, modifier = Modifier.weight(1f), maxLines = 1)
            Txt(if (cod in m.faltan) "Pendiente" else "✓", 11.sp, FontWeight.SemiBold, if (cod in m.faltan) P.red700 else P.green700)
          }
        }
      }

      Opciones(listOf(Estado.PENDIENTE to "Por cursar", Estado.CURSANDO to "Cursando", Estado.REGULAR to "Regular", Estado.APROBADA to "Aprobada"), estado) { estado = it }

      if (estado == Estado.APROBADA) {
        val min = repo.plan.notaAprobacion
        Campo("Nota final ($min a 10)", nota, true, error = errorNota(nota, min)) { nota = filtrarNota(it) }
      }

      if (estado == Estado.CURSANDO) {
        CampoEditable("Comisión", comision) { comision = it }
        CampoEditable("Profesor/a", profesor) { profesor = it }
        MenuSecciones(repo, m) { seccion = it.name }
      }

      if (estado == Estado.REGULAR) {
        HorizontalDivider(color = P.gray200)
        EditorRegularidad(repo.plan.regularidad, regDesde, desaprobados, { regDesde = it }) { desaprobados = it }
        HorizontalDivider(color = P.gray200)
        EditorEvaluaciones(repo, m, estado)
      }
    }
  }
}

private enum class Seccion(val titulo: String) { PARCIALES("Parciales"), HORARIOS("Horarios"), NOTAS("Notas"), ASISTENCIA("Asistencia") }

/** Cuadros de la materia en curso: cada uno resume su sección y la abre al tocarlo. */
@Composable
private fun MenuSecciones(repo: Repo, m: MateriaVista, onAbrir: (Seccion) -> Unit) {
  val todos by repo.eventos.collectAsStateWithLifecycle(emptyList())
  val desde = System.currentTimeMillis() - 3_600_000
  val proximas = todos.filter { it.codigo == m.materia.codigo && it.tipo != TipoEvento.TRAMITE && it.fechaHora >= desde }
  val minimo = repo.plan.asistenciaMinima
  val a = m.asistencia
  val restantes = a.faltasRestantes(minimo)
  val h = m.horarios.sortedWith(compareBy({ it.diaSemana }, { it.inicio }))
  val ps = parciales(m.notas)
  val tps = m.notas.filter { it.tipo == TipoNota.TP }.map { it.valor }
  val cuadros = listOf(
    Triple(Seccion.PARCIALES, if (proximas.isEmpty()) "—" else "${proximas.size} ${if (proximas.size == 1) "fecha" else "fechas"}",
      proximas.firstOrNull()?.let { e -> "${e.titulo} · ${enDias(e.fechaHora.aFecha().toLocalDate())}" to e.tipo.filtro().texto }
        ?: ("Sin fechas cargadas" to P.gray600)),
    Triple(Seccion.HORARIOS, if (h.isEmpty()) "—" else diasDe(h),
      (if (h.isEmpty()) "Sin cargar" else "${hhmm(h.first().inicio)} a ${hhmm(h.first().fin)}") to P.gray600),
    Triple(Seccion.NOTAS,
      when {
        ps.isNotEmpty() -> ps.takeLast(3).joinToString(" · ") { it.vigente.nota() }
        tps.isNotEmpty() -> tps.takeLast(3).joinToString(" · ") { it.nota() }
        else -> "—"
      },
      when {
        ps.isNotEmpty() -> "Promedio ${ps.map { it.vigente }.average().nota()}" + if (ps.any { it.recuperatorio != null && it.original != null }) " · con recuperatorio" else ""
        tps.isNotEmpty() -> "Trabajos prácticos"
        else -> "Sin notas cargadas"
      } to P.gray600),
    Triple(Seccion.ASISTENCIA, a.pct?.let { "$it %" } ?: "—",
      when {
        restantes != null -> textoFaltas(restantes) to colorFaltas(restantes).second
        m.cursada?.inicioCursada == null -> "Cargá inicio y fin de cursada" to P.gray600
        m.horarios.isEmpty() -> "Cargá los horarios para contar las clases" to P.amber800
        m.cursada?.finCursada == null -> "Cargá la fecha de fin" to P.gray600
        else -> "No hay clases en ese período" to P.gray600
      }),
  )
  cuadros.chunked(2).forEach { fila ->
    Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
      fila.forEach { (s, valor, detalle) ->
        Column(
          Modifier.weight(1f).fillMaxHeight().heightIn(min = 108.dp).clip(RoundedCornerShape(16.dp)).background(P.gray50)
            .clickable { onAbrir(s) }.padding(14.dp),
          verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Row(verticalAlignment = Alignment.CenterVertically) {
            Txt(s.titulo, 12.sp, FontWeight.SemiBold, P.gray600, Modifier.weight(1f))
            Txt("›", 16.sp, FontWeight.Bold, P.gray400)
          }
          Txt(valor, 18.sp, FontWeight.Bold, maxLines = 1)
          Txt(detalle.first, 11.sp, FontWeight.Medium, detalle.second, maxLines = 2)
        }
      }
    }
  }
}

/** Asistencia por fechas: cada clase entre inicio y fin cuenta como presente; tocá una fecha para cambiarla. */
@Composable
private fun EditorAsistencia(repo: Repo, m: MateriaVista, onCursada: ((Cursada) -> Cursada) -> Unit) {
  val scope = rememberCoroutineScope()
  val c = m.cursada ?: Cursada(m.materia.codigo)
  val a = m.asistencia
  val minimo = repo.plan.asistenciaMinima
  Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.Bottom) {
    Txt("Asistencia", 13.sp, FontWeight.SemiBold)
    val pct = a.pct
    Txt(pct?.let { "$it%" } ?: "—", 16.sp, FontWeight.Bold, when {
      pct == null -> P.gray500; pct < minimo -> P.red700; pct < minimo + 10 -> P.amber800; else -> P.green700
    })
  }
  val hoy = LocalDate.now()
  val primerCuatri = hoy.monthValue <= 7
  Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
    Txt("Cursada", 12.sp, c = P.gray600)
    FechaBoton("Inicio", c.inicioCursada?.let(LocalDate::ofEpochDay), LocalDate.of(hoy.year, if (primerCuatri) 3 else 8, if (primerCuatri) 16 else 17)) {
      d -> onCursada { it.copy(inicioCursada = d.toEpochDay()) }
    }
    FechaBoton("Fin", c.finCursada?.let(LocalDate::ofEpochDay), LocalDate.of(hoy.year, if (primerCuatri) 7 else 12, if (primerCuatri) 4 else 5)) {
      d -> onCursada { it.copy(finCursada = d.toEpochDay()) }
    }
  }
  when {
    c.inicioCursada == null -> Txt("Elegí la fecha de inicio: recorremos tus horarios, contamos cada clase como presente y vos solo marcás las faltas.", 11.sp, c = P.gray600)
    m.horarios.isEmpty() -> Txt("Cargá los días y horas en «Horarios» para que podamos contar las clases.", 11.sp, c = P.amber800)
    a.fechas.isEmpty() && a.futuras.isEmpty() -> Txt("No hay clases en el período elegido.", 11.sp, c = P.gray600)
    else -> {
      val cod = m.materia.codigo
      val restantes = a.faltasRestantes(minimo)
      if (restantes == null) Txt("Cargá la fecha de fin y te decimos cuántas veces más podés faltar.", 11.sp, c = P.gray600)
      else Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(colorFaltas(restantes).first).padding(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Txt(textoFaltas(restantes) + if (restantes >= 0) " sin quedar libre" else "", 13.sp, FontWeight.SemiBold, colorFaltas(restantes).second)
          Txt("${a.ausentes} faltas de ${a.totalClases} clases · podés faltar hasta el ${100 - minimo} %", 11.sp, c = colorFaltas(restantes).second)
        }
      }
      if (a.fechas.isEmpty()) Txt("Todavía no hubo clases.", 11.sp, c = P.gray600)
      else {
        a.pct?.let { BarraProgreso(it / 100f, if (it < minimo) P.red600 else if (it < minimo + 10) P.amber500 else P.green500) }
        Txt("${a.presentes} presentes · ${a.ausentes} ausentes" + (if (a.sinClase > 0) " · ${a.sinClase} sin clase" else "") + " · mínimo $minimo %", 11.sp, c = P.gray600)
        Txt("Ya pasaron · tocá para cambiar: Presente → Ausente → Sin clase", 12.sp, FontWeight.SemiBold, P.gray700)
        Lista {
          a.fechas.forEach { (fecha, estado) ->
            val (txt, fondo, color) = when (estado) {
              EstadoAsistencia.AUSENTE -> Triple("Ausente", P.red100, P.red700)
              EstadoAsistencia.SIN_CLASE -> Triple("Sin clase", P.gray200, P.gray600)
              else -> Triple("Presente", P.green100, P.green700)
            }
            FilaClase(fecha, txt, fondo, color) {
              val sig = when (estado) { EstadoAsistencia.AUSENTE -> EstadoAsistencia.SIN_CLASE; EstadoAsistencia.SIN_CLASE -> EstadoAsistencia.PRESENTE; else -> EstadoAsistencia.AUSENTE }
              scope.launch { repo.marcarAsistencia(Asistencia(cod, fecha.toEpochDay(), sig)) }
            }
          }
        }
      }
      if (a.futuras.isNotEmpty()) {
        Txt("Próximas · marcá «Sin clase» los feriados o paros y ese día no te avisamos", 12.sp, FontWeight.SemiBold, P.gray700)
        Lista {
          a.futuras.forEach { (fecha, estado) ->
            val sinClase = estado == EstadoAsistencia.SIN_CLASE
            FilaClase(fecha, if (sinClase) "Sin clase" else "Pendiente", if (sinClase) P.gray200 else P.marca100, if (sinClase) P.gray600 else P.marca800) {
              scope.launch {
                if (sinClase) repo.quitarAsistencia(cod, fecha.toEpochDay())
                else repo.marcarAsistencia(Asistencia(cod, fecha.toEpochDay(), EstadoAsistencia.SIN_CLASE))
              }
            }
          }
        }
      }
    }
  }
}

/** Fondo y texto según cuántas faltas quedan. */
internal fun colorFaltas(restantes: Int): Pair<Color, Color> = when {
  restantes <= 0 -> P.red100 to P.red700
  restantes <= 2 -> P.amber100 to P.amber800
  else -> P.green100 to P.green700
}

/** Desde cuándo es regular, cuándo vence y cuántos finales desaprobó. */
@Composable
private fun EditorRegularidad(regla: ReglaRegularidad, desde: Long?, desaprobados: Int, onDesde: (Long) -> Unit, onDesaprobados: (Int) -> Unit) {
  Txt("Regularidad", 13.sp, FontWeight.SemiBold)
  Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
    Txt("Quedaste regular el", 12.sp, c = P.gray600, modifier = Modifier.weight(1f))
    FechaBoton("Elegir fecha", desde?.let(LocalDate::ofEpochDay), LocalDate.now(), conAnio = true) { onDesde(it.toEpochDay()) }
  }
  val vence = desde?.let { LocalDate.ofEpochDay(it).plusMonths(regla.cuatrimestres * 6L) }
  if (vence != null) {
    val dias = ChronoUnit.DAYS.between(LocalDate.now(), vence)
    val (fondo, color) = when { dias < 0 -> P.red100 to P.red700; dias <= 90 -> P.amber100 to P.amber800; else -> P.green100 to P.green700 }
    Box(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(fondo).padding(12.dp)) {
      Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        val fecha = "${vence.dayOfMonth}/${vence.monthValue}/${vence.year}"
        Txt(if (dias < 0) "Se venció el $fecha" else "Vence el $fecha (${enDias(vence)})", 13.sp, FontWeight.SemiBold, color)
        Txt(
          if (dias < 0) "Según el reglamento hay que recursarla. Si te parece un error, consultalo en tu coordinación."
          else "Tenés ${regla.cuatrimestres} cuatrimestres desde que regularizás para aprobar el final. Te avisamos 90, 30 y 7 días antes.",
          11.sp, c = color,
        )
      }
    }
  }
  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
      Txt("Finales desaprobados", 13.sp)
      Txt(
        when {
          desaprobados >= regla.intentosFinal -> "Llegaste al límite: te toca recursarla"
          desaprobados == regla.intentosFinal - 1 -> "Te queda un intento"
          else -> "Con ${regla.intentosFinal} hay que recursar"
        },
        11.sp, c = if (desaprobados >= regla.intentosFinal - 1) P.red700 else P.gray600,
      )
    }
    BotonContador("−", desaprobados > 0) { onDesaprobados(desaprobados - 1) }
    Txt("$desaprobados", 16.sp, FontWeight.Bold)
    BotonContador("+", desaprobados < regla.intentosFinal) { onDesaprobados(desaprobados + 1) }
  }
}

@Composable
private fun BotonContador(t: String, habilitado: Boolean, onClick: () -> Unit) = Box(
  Modifier.size(32.dp).clip(CircleShape).background(if (habilitado) P.marca100 else P.gray100).clickable(enabled = habilitado, onClick = onClick),
  Alignment.Center,
) { Txt(t, 16.sp, FontWeight.Bold, if (habilitado) P.marca800 else P.gray400) }

/** Parciales, entregas y finales de esta materia, con cuenta regresiva. */
@Composable
private fun EditorEvaluaciones(repo: Repo, m: MateriaVista, estado: Estado) {
  val scope = rememberCoroutineScope()
  val todos by repo.eventos.collectAsStateWithLifecycle(emptyList())
  val desde = System.currentTimeMillis() - 3_600_000
  val proximas = todos.filter { it.codigo == m.materia.codigo && it.tipo != TipoEvento.TRAMITE && it.fechaHora >= desde }
  var abierto by remember { mutableStateOf(false) }
  var editando by remember { mutableStateOf<Evento?>(null) }
  Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.Bottom) {
    Txt(if (estado == Estado.REGULAR) "Fechas de final" else "Parciales, entregas y finales", 13.sp, FontWeight.SemiBold)
    Txt("+ Agregar", 12.sp, FontWeight.SemiBold, P.marca700, Modifier.clickable { editando = null; abierto = true })
  }
  if (proximas.isEmpty()) Txt("Cargá las fechas y te avisamos 3 días, 1 día y 1 hora antes.", 11.sp, c = P.gray600)
  else Lista {
    proximas.forEach { e ->
      val t = e.fechaHora.aFecha()
      val f = e.tipo.filtro()
      val dias = ChronoUnit.DAYS.between(LocalDate.now(), t.toLocalDate())
      Fila({ editando = e; abierto = true }) {
        CajaFecha("${t.dayOfMonth}", t.fmt("MMM").take(3), f.fondo, f.texto)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Txt(e.titulo, 13.sp, FontWeight.SemiBold, maxLines = 1)
          Txt(listOf(t.fmt("EEE HH:mm").cap(), e.lugar).filter { it.isNotBlank() }.joinToString(" · "), 11.sp, c = P.gray600, maxLines = 1)
        }
        Txt(enDias(t.toLocalDate()).cap(), 11.sp, FontWeight.SemiBold, if (dias <= 3) P.red700 else f.texto)
      }
    }
  }
  if (abierto) {
    val cerrar = { abierto = false; editando = null }
    ItemDialog(
      listOf(m), editando, null, LocalDate.now(), if (estado == Estado.REGULAR) TipoItem.FINAL else TipoItem.PARCIAL,
      { c -> scope.launch { repo.aplicar(c) }; cerrar() }, cerrar,
      codigoInicial = m.materia.codigo, tipos = listOf(TipoItem.PARCIAL, TipoItem.ENTREGA, TipoItem.FINAL),
    )
  }
}

@Composable
private fun FilaClase(fecha: LocalDate, txt: String, fondo: Color, color: Color, onClick: () -> Unit) = Fila(onClick) {
  Txt(fecha.atStartOfDay().fmt("EEEE d/M").cap(), 13.sp, modifier = Modifier.weight(1f))
  Box(Modifier.clip(CircleShape).background(fondo).padding(horizontal = 10.dp, vertical = 4.dp)) { Txt(txt, 11.sp, FontWeight.SemiBold, color) }
}

@Composable
private fun FechaBoton(label: String, valor: LocalDate?, sugerida: LocalDate, conAnio: Boolean = false, onChange: (LocalDate) -> Unit) {
  val ctx = androidx.compose.ui.platform.LocalContext.current
  val v = valor ?: sugerida
  OutlinedButton({ android.app.DatePickerDialog(ctx, { _, y, mo, d -> onChange(LocalDate.of(y, mo + 1, d)) }, v.year, v.monthValue - 1, v.dayOfMonth).show() }) {
    Text(valor?.let { if (conAnio) "${it.dayOfMonth}/${it.monthValue}/${it.year}" else "$label ${it.dayOfMonth}/${it.monthValue}" } ?: label)
  }
}

@Composable
private fun EditorHorarios(repo: Repo, m: MateriaVista) {
  val scope = rememberCoroutineScope()
  Txt("Horarios (te avisamos 15 min antes y te preguntamos si fuiste)", 13.sp, FontWeight.SemiBold)
  m.horarios.forEach { h ->
    Row(verticalAlignment = Alignment.CenterVertically) {
      val lugar = if (h.modalidad == Modalidad.VIRTUAL) "Virtual" else h.aula
      Txt("${DIAS[h.diaSemana - 1]} ${hhmm(h.inicio)}–${hhmm(h.fin)} · $lugar".trimEnd(' ', '·'), 13.sp, modifier = Modifier.weight(1f))
      TextButton({ scope.launch { repo.borrarHorario(h) } }) { Text("Quitar") }
    }
  }
  var dia by remember { mutableIntStateOf(1) }
  var inicio by remember { mutableStateOf(LocalDateTime.now().withHour(18).withMinute(0)) }
  var fin by remember { mutableStateOf(LocalDateTime.now().withHour(21).withMinute(0)) }
  var aula by remember { mutableStateOf("") }
  var modalidad by remember { mutableStateOf(Modalidad.PRESENCIAL) }
  Opciones(DIAS.mapIndexed { i, d -> (i + 1) to d }, dia) { dia = it }
  Opciones(listOf(Modalidad.PRESENCIAL to "Presencial", Modalidad.VIRTUAL to "Virtual"), modalidad) { modalidad = it }
  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    Txt("De", 12.sp, c = P.gray600); HoraBoton(inicio) { inicio = it }
    Txt("a", 12.sp, c = P.gray600); HoraBoton(fin) { fin = it }
  }
  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    if (modalidad == Modalidad.PRESENCIAL) Campo("Aula", aula, modifier = Modifier.weight(1f)) { aula = it }
    else Txt("Clase virtual", 13.sp, c = P.gray600, modifier = Modifier.weight(1f))
    OutlinedButton({
      scope.launch { repo.agregarHorario(Horario(codigo = m.materia.codigo, diaSemana = dia, inicio = inicio.hour * 60 + inicio.minute, fin = fin.hour * 60 + fin.minute, aula = if (modalidad == Modalidad.VIRTUAL) "" else aula.trim(), modalidad = modalidad)) }
      aula = ""
    }) { Text("Agregar") }
  }
}

@Composable
private fun HoraBoton(v: LocalDateTime, onChange: (LocalDateTime) -> Unit) {
  val ctx = androidx.compose.ui.platform.LocalContext.current
  OutlinedButton({ android.app.TimePickerDialog(ctx, { _, h, mi -> onChange(v.withHour(h).withMinute(mi)) }, v.hour, v.minute, true).show() }) { Text(v.fmt("HH:mm")) }
}

@Composable
private fun EditorNotas(repo: Repo, m: MateriaVista) {
  val scope = rememberCoroutineScope()
  val ps = parciales(m.notas)
  val tps = m.notas.filter { it.tipo == TipoNota.TP }
  val quitar = { n: Nota -> scope.launch { repo.borrarNota(n) }; Unit }
  Txt("Notas de parciales y TPs", 13.sp, FontWeight.SemiBold)
  if (ps.isNotEmpty() || tps.isNotEmpty()) Lista {
    ps.forEach { p ->
      val o = p.original
      val r = p.recuperatorio
      if (o != null) Fila {
        Txt("Parcial ${p.numero}", 13.sp, modifier = Modifier.weight(1f))
        if (r != null) {
          Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Txt(o.valor.nota(), 13.sp, c = P.gray500, tachado = true)
            Txt("→ ${r.valor.nota()}", 13.sp, FontWeight.SemiBold)
          }
        } else Txt(o.valor.nota(), 13.sp, FontWeight.SemiBold)
        // Sin su parcial, el recuperatorio pasaría a recuperar otro: se van juntos.
        BotonQuitar { quitar(o); r?.let(quitar) }
      }
      if (r != null) Fila {
        Txt(if (o != null) "↳ Recuperatorio del parcial ${p.numero}" else "Recuperatorio", 12.sp, c = P.gray600, modifier = Modifier.weight(1f))
        Txt(r.valor.nota(), 13.sp, FontWeight.SemiBold)
        BotonQuitar { quitar(r) }
      }
    }
    tps.forEach { t ->
      Fila {
        Txt("TP", 13.sp, modifier = Modifier.weight(1f))
        Txt(t.valor.nota(), 13.sp, FontWeight.SemiBold)
        BotonQuitar { quitar(t) }
      }
    }
  }
  var tipo by remember { mutableStateOf(TipoNota.PARCIAL) }
  var valor by remember { mutableStateOf("") }
  var recupera by remember { mutableStateOf<Long?>(null) }
  // Parciales que todavía se pueden recuperar; proponemos el de nota más baja.
  val libres = ps.filter { it.original != null && it.recuperatorio == null }
  val elegido = recupera?.takeIf { id -> libres.any { it.original?.id == id } } ?: libres.minByOrNull { it.vigente }?.original?.id
  Opciones(listOf(TipoNota.PARCIAL to "Parcial", TipoNota.RECUPERATORIO to "Recuperatorio", TipoNota.TP to "TP"), tipo) { tipo = it }
  val esRecu = tipo == TipoNota.RECUPERATORIO
  if (esRecu) {
    when {
      ps.none { it.original != null } -> Txt("Primero cargá la nota del parcial que vas a recuperar.", 11.sp, c = P.amber800)
      libres.isEmpty() -> Txt("Todos los parciales ya tienen su recuperatorio.", 11.sp, c = P.amber800)
      else -> {
        Txt("¿Qué parcial recupera? La nota del recuperatorio reemplaza a la del parcial.", 12.sp, c = P.gray600)
        Opciones(libres.map { it.original!!.id to "Parcial ${it.numero} · ${it.original.valor.nota()}" }, elegido) { recupera = it }
      }
    }
  }
  val listo = notaValida(valor, 1) != null && (!esRecu || elegido != null)
  Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    Campo("Nota (1 a 10)", valor, true, Modifier.weight(1f), errorNota(valor, 1)) { valor = filtrarNota(it) }
    OutlinedButton({
      notaValida(valor, 1)?.let { v ->
        scope.launch { repo.agregarNota(Nota(codigo = m.materia.codigo, tipo = tipo, valor = v, recupera = if (esRecu) elegido else null)) }
      }
      valor = ""; recupera = null
    }, enabled = listo) { Text("Agregar") }
  }
}

@Composable
private fun BotonQuitar(onClick: () -> Unit) =
  Txt("Quitar", 12.sp, FontWeight.SemiBold, P.marca700, Modifier.clip(RoundedCornerShape(8.dp)).clickable(onClick = onClick).padding(start = 12.dp, top = 6.dp, bottom = 6.dp))

/* ---------------- Notas: escala de 1 a 10 ---------------- */

/** Solo dígitos y un separador decimal, máximo 4 caracteres (ej. "7,5"). */
internal fun filtrarNota(t: String) = t.filter { it.isDigit() || it == ',' || it == '.' }.take(4)

internal fun notaValida(t: String, min: Int): Double? = t.replace(',', '.').toDoubleOrNull()?.takeIf { it in min.toDouble()..10.0 }

internal fun errorNota(t: String, min: Int): String? =
  if (t.isBlank() || notaValida(t, min) != null) null else "Tiene que ser una nota de $min a 10"

/* ---------------- Formulario único: parcial, final, trámite o recordatorio ---------------- */

enum class TipoItem(val nombre: String) { PARCIAL("Parcial"), ENTREGA("Entrega / TP"), FINAL("Final"), TRAMITE("Trámite"), RECORDATORIO("Recordatorio") }

fun TipoEvento.item() = TipoItem.valueOf(name)

/** Lo que hay que guardar/borrar al confirmar (puede cambiar de evento a recordatorio y viceversa). */
data class CambioItem(val guardarEvento: Evento? = null, val guardarRecordatorio: Recordatorio? = null, val borrarEvento: Evento? = null, val borrarRecordatorio: Recordatorio? = null)

suspend fun Repo.aplicar(c: CambioItem) {
  c.borrarEvento?.let { borrarEvento(it) }
  c.borrarRecordatorio?.let { borrarRecordatorio(it) }
  c.guardarEvento?.let { guardarEvento(it) }
  c.guardarRecordatorio?.let { guardarRecordatorio(it) }
}

fun LocalDateTime.aMinuto(): LocalDateTime = truncatedTo(ChronoUnit.MINUTES)

@Composable
fun ItemDialog(
  materias: List<MateriaVista>, evento: Evento?, recordatorio: Recordatorio?, dia: LocalDate, tipoInicial: TipoItem,
  onConfirmar: (CambioItem) -> Unit, onCerrar: () -> Unit,
  codigoInicial: String? = null, tipos: List<TipoItem> = TipoItem.entries,
) {
  val nuevo = evento == null && recordatorio == null
  var tipo by remember { mutableStateOf(evento?.tipo?.item() ?: if (recordatorio != null) TipoItem.RECORDATORIO else tipoInicial) }
  var titulo by remember { mutableStateOf(evento?.titulo ?: recordatorio?.titulo ?: "") }
  var extra by remember { mutableStateOf(evento?.lugar ?: recordatorio?.detalle ?: "") }
  var codigo by remember { mutableStateOf(evento?.codigo ?: recordatorio?.codigo ?: codigoInicial) }
  var cuando by remember {
    mutableStateOf(
      (evento?.fechaHora ?: recordatorio?.fechaHora)?.aFecha()?.aMinuto()
        ?: if (dia == LocalDate.now()) LocalDateTime.now().plusHours(1).withMinute(0).aMinuto() else dia.atTime(18, 0),
    )
  }
  val esRec = tipo == TipoItem.RECORDATORIO
  AlertDialog(
    onCerrar,
    title = { Text(if (nuevo) "Agregar" else "Editar") },
    text = {
      Column(Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Opciones(tipos.map { it to it.nombre }, tipo) { tipo = it }
        val ejemplo = when (tipo) { TipoItem.ENTREGA -> "TP 2"; TipoItem.FINAL -> "Final"; TipoItem.TRAMITE -> "Inscripción a materias"; else -> "2.º parcial" }
        Campo(if (esRec) "Qué tenés que hacer" else "Título (ej. $ejemplo)", titulo) { titulo = it }
        CampoFechaHora(cuando) { cuando = it.aMinuto() }
        Campo(if (esRec) "Detalle (opcional)" else "Lugar / aula", extra) { extra = it }
        if (tipo != TipoItem.TRAMITE) SelectorMateria(materias, codigo) { codigo = it }
        Txt(when (tipo) { TipoItem.RECORDATORIO -> "Te avisamos a la hora exacta."; TipoItem.TRAMITE -> "Te avisamos 24 h y 1 h antes."; else -> "Te avisamos 3 días, 24 h y 1 h antes." }, 11.sp, c = P.gray600)
      }
    },
    confirmButton = {
      TextButton({
        val t = titulo.trim().ifBlank { tipo.nombre }
        val millis = cuando.aMinuto().aMillis()
        val cod = codigo.takeIf { tipo != TipoItem.TRAMITE }
        onConfirmar(
          if (esRec) CambioItem(
            guardarRecordatorio = (recordatorio ?: Recordatorio(titulo = t, fechaHora = millis)).copy(titulo = t, detalle = extra.trim(), fechaHora = millis, codigo = cod, hecho = recordatorio?.hecho == true && millis == recordatorio.fechaHora),
            borrarEvento = evento,
          ) else CambioItem(
            guardarEvento = (evento ?: Evento(titulo = t, tipo = TipoEvento.PARCIAL, fechaHora = millis)).copy(titulo = t, tipo = TipoEvento.valueOf(tipo.name), fechaHora = millis, lugar = extra.trim(), codigo = cod),
            borrarRecordatorio = recordatorio,
          ),
        )
      }, enabled = !esRec || titulo.isNotBlank()) { Text("Guardar") }
    },
    dismissButton = {
      if (!nuevo) TextButton({ onConfirmar(CambioItem(borrarEvento = evento, borrarRecordatorio = recordatorio)) }) { Text("Borrar", color = P.red600) }
    },
  )
}

/** Elige entre las materias que estás cursando o con final pendiente. */
@Composable
private fun SelectorMateria(materias: List<MateriaVista>, actual: String?, onSelect: (String?) -> Unit) {
  val opciones = materias.filter { it.estado == Estado.CURSANDO || it.estado == Estado.REGULAR }
  if (opciones.isEmpty()) return
  Txt("Materia", 12.sp, c = P.gray600)
  Opciones(listOf<Pair<String?, String>>(null to "Ninguna") + opciones.map { it.materia.codigo to it.materia.nombre }, actual, onSelect)
}

/* ---------------- Meta de promedio ---------------- */

@Composable
fun MetaDialog(actual: Double?, notaMin: Int, onGuardar: (Double?) -> Unit, onCerrar: () -> Unit) {
  var texto by remember { mutableStateOf(actual?.nota() ?: "") }
  val valor = notaValida(texto, notaMin)
  AlertDialog(
    onCerrar,
    title = { Text("Tu meta de promedio") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Txt("¿Con qué promedio te querés recibir? Te calculamos cuánto necesitás sacar en las materias que te quedan.", 12.sp, c = P.gray600)
        Campo("Promedio final ($notaMin a 10)", texto, true, error = errorNota(texto, notaMin)) { texto = filtrarNota(it) }
      }
    },
    confirmButton = { TextButton({ onGuardar(valor) }, enabled = valor != null) { Text("Guardar") } },
    dismissButton = { if (actual != null) TextButton({ onGuardar(null) }) { Text("Quitar meta") } else TextButton(onCerrar) { Text("Cancelar") } },
  )
}
