package io.github.fleitasklisch.cursada.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import io.github.fleitasklisch.cursada.data.Apariencia
import io.github.fleitasklisch.cursada.data.MateriaVista
import io.github.fleitasklisch.cursada.data.Repo
import io.github.fleitasklisch.cursada.data.plan.PlanEstudios
import io.github.fleitasklisch.cursada.data.Resumen
import io.github.fleitasklisch.cursada.data.db.Estado
import io.github.fleitasklisch.cursada.data.db.Evento
import io.github.fleitasklisch.cursada.data.db.Perfil
import io.github.fleitasklisch.cursada.data.db.Recordatorio
import io.github.fleitasklisch.cursada.ui.theme.Paleta as P
import kotlinx.coroutines.launch
import java.time.LocalDate

private val SECCIONES = listOf("Mi carrera", "Asignaturas", "Calendario")

/** destino: viene de un widget o notificación ("asignaturas", "nuevo-recordatorio", …). */
@Composable
fun App(destino: String?, onDestinoUsado: () -> Unit, onAgregarWidgets: (List<Int>) -> Unit) {
  val ctx = LocalContext.current
  val repo = Repo.get(ctx)
  val scope = rememberCoroutineScope()
  val sel by repo.seleccion.collectAsStateWithLifecycle()
  val plan = repo.planDe(sel.enVista)
  val otro = sel.otra?.let(repo::planDe)
  val recorridos by repo.recorridos.collectAsStateWithLifecycle(emptyList())
  val perfil by repo.perfil.collectAsStateWithLifecycle(Perfil(nombre = "·"))
  val resumen by repo.resumen.collectAsStateWithLifecycle(Resumen(Perfil(), 0, plan.materias.size, 0, 0, null))
  val materias by repo.materias.collectAsStateWithLifecycle(emptyList())
  val eventosTodos by repo.eventos.collectAsStateWithLifecycle(emptyList())
  val recordatorios by repo.recordatorios.collectAsStateWithLifecycle(emptyList())
  val eventos = eventosTodos.filter { it.fechaHora >= System.currentTimeMillis() - 3_600_000 }

  var seccion by rememberSaveable { mutableIntStateOf(0) }
  var materiaAbierta by rememberSaveable { mutableStateOf<String?>(null) }
  var ajustes by remember { mutableStateOf(false) }
  var cambiarCarrera by rememberSaveable { mutableStateOf(false) }
  var estadisticas by rememberSaveable { mutableStateOf(false) }
  var editarMeta by remember { mutableStateOf(false) }
  BackHandler(estadisticas) { estadisticas = false }
  var porFestejar by rememberSaveable { mutableStateOf<String?>(null) }
  var festejo by remember { mutableStateOf<Festejo?>(null) }
  // Espera a que la base refleje la materia aprobada y elige el nivel del festejo.
  LaunchedEffect(materias, porFestejar) {
    val cod = porFestejar ?: return@LaunchedEffect
    val m = materias.firstOrNull { it.materia.codigo == cod } ?: return@LaunchedEffect
    if (m.cursada?.estado != Estado.APROBADA) return@LaunchedEffect
    val (nivel, titulo) = nivelDeFestejo(repo, materias, cod)
    festejo = Festejo(nivel, m.materia.nombre, m.cursada?.notaFinal?.nota(), titulo)
    porFestejar = null
  }
  var dialogo by remember { mutableStateOf<Dialogo?>(null) }
  val horarios by repo.horarios.collectAsStateWithLifecycle(emptyList())
  val toggle = { r: Recordatorio -> scope.launch { repo.marcarHecho(r.id, !r.hecho) }; Unit }

  LaunchedEffect(destino) {
    when (destino) {
      "asignaturas" -> seccion = 1
      "recordatorios", "calendario" -> seccion = 2
      "nuevo-recordatorio" -> { seccion = 2; dialogo = Dialogo(tipo = TipoItem.RECORDATORIO) }
      // Solo en builds de depuración: adb shell am start … --es destino festejo-carrera
      "festejo-materia", "festejo-intermedio", "festejo-carrera" -> if (esDebug(ctx)) festejo = Festejo(
        Nivel.valueOf(destino.substringAfter('-').uppercase()), "Macroeconomía I", "9", plan.tituloIntermedio?.nombre ?: plan.titulo,
      )
    }
    if (destino != null) onDestinoUsado()
  }

  val p = perfil
  val nombre = p?.nombre.orEmpty()
  Box(Modifier.fillMaxSize()) {
  Column(
    Modifier.fillMaxSize().background(P.gray100).statusBarsPadding().verticalScroll(rememberScrollState())
      .padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 32.dp),
    verticalArrangement = Arrangement.spacedBy(20.dp),
  ) {
    Encabezado(nombre) { ajustes = true }
    if (estadisticas) {
      Txt("‹ Mi carrera", 13.sp, SemiBold, P.marca700, Modifier.clickable { estadisticas = false })
      Saludo("Tu carrera en números", listOf(plan.corto, plan.detalle).filter { it.isNotBlank() }.joinToString(" · "))
      Estadisticas(plan, recorridos, resumen, materias, { editarMeta = true }) { nuevo -> scope.launch { repo.guardarPerfil(nuevo) } }
    } else {
    when (seccion) {
      0 -> Saludo(if (nombre.isBlank() || nombre == "·") "Hola" else "Hola, ${nombre.substringBefore(' ')}", "Así va tu carrera este cuatrimestre")
      1 -> Saludo("Asignaturas", "${cuatrimestreActual().cap()} · ${materias.count { it.cursada?.estado == Estado.CURSANDO }} en curso")
      else -> Saludo("Calendario", "Parciales, entregas, finales, trámites y recordatorios")
    }
    Pastillas(SECCIONES, seccion) { seccion = it }
    when (seccion) {
      0 -> MiCarrera(
        plan, otro, recorridos, resumen, materias, eventos, { materiaAbierta = it }, { seccion = 1 }, { editarMeta = true }, { estadisticas = true },
        { seccion = 2 },
      ) { repo.elegir(sel.copy(vista = it)) }
      1 -> Asignaturas(plan, materias, eventos) { materiaAbierta = it }
      else -> Calendario(
        plan, eventos, recordatorios, horarios,
        materias.mapNotNull { m -> m.vence?.let { m.materia.codigo to it } }, { materiaAbierta = it },
        { dialogo = Dialogo(dia = it, tipo = TipoItem.PARCIAL) }, { dialogo = Dialogo(evento = it) }, { dialogo = Dialogo(rec = it) }, toggle,
      )
    }
    }
  }

  festejo?.let { f ->
    // El festejo de carrera habla de la de grado (en un acople, la licenciatura).
    val grado = listOfNotNull(plan, otro).firstOrNull { !it.esTecnicatura } ?: plan
    CapaFestejo(f, nombre, resumen.promedio?.nota(), grado.carrera, grado.sigla.ifBlank { "universidad" }) { festejo = null }
  }

  // Primer ingreso (todavía sin carrera) o «Cambiar carrera» desde Ajustes.
  if ((p == null && sel.carrera == null) || cambiarCarrera) {
    Alta(sel, { nueva -> repo.elegir(nueva); Apariencia.aplicarIcono(ctx, nueva); cambiarCarrera = false }, if (cambiarCarrera) ({ cambiarCarrera = false }) else null)
  }
  }

  /* ---------- Diálogos ---------- */
  if (p == null && sel.carrera != null) PerfilDialog(Perfil(), { scope.launch { repo.guardarPerfil(it) } }) {}
  if (editarMeta && p != null) MetaDialog(p.promedioObjetivo, repo.plan.notaAprobacion, {
    scope.launch { repo.guardarPerfil(p.copy(promedioObjetivo = it)) }; editarMeta = false
  }) { editarMeta = false }
  if (ajustes && p != null) AjustesSheet(p, { if (it != p) scope.launch { repo.guardarPerfil(it) } }, onAgregarWidgets, { ajustes = false; cambiarCarrera = true }) { ajustes = false }

  materiaAbierta?.let { cod -> materias.firstOrNull { it.materia.codigo == cod }?.let { MateriaSheet(repo, it, { cod -> porFestejar = cod }) { materiaAbierta = null } } }

  dialogo?.let { d ->
    ItemDialog(materias, d.evento, d.rec, d.dia, d.tipo, { c ->
      scope.launch { repo.aplicar(c) }
      dialogo = null
    }, onCerrar = { dialogo = null })
  }
}

private data class Dialogo(val evento: Evento? = null, val rec: Recordatorio? = null, val dia: LocalDate = LocalDate.now(), val tipo: TipoItem = TipoItem.PARCIAL)

private fun esDebug(ctx: android.content.Context) = ctx.applicationInfo.flags and android.content.pm.ApplicationInfo.FLAG_DEBUGGABLE != 0

/**
 * Materia común, título intermedio recién completado o carrera terminada, con el nombre del título.
 * En un acople, terminar la tecnicatura es el título intermedio y terminar la licenciatura, la carrera.
 */
private fun nivelDeFestejo(repo: Repo, materias: List<MateriaVista>, cod: String): Pair<Nivel, String> {
  val sel = repo.seleccion.value
  val planes = listOfNotNull(sel.principal, sel.acople).map(repo::planDe)
  val cursadas = materias.mapNotNull { it.cursada }
  val completo = { p: PlanEstudios -> repo.resumir(p, Perfil(), cursadas).let { it.aprobadas >= it.total } }
  val cuenta = { p: PlanEstudios -> p.materias.any { it.codigo == cod } || p.optativas.any { it.codigo == cod } }
  val grado = planes.firstOrNull { !it.esTecnicatura } ?: planes.first()
  if (cuenta(grado) && completo(grado)) return Nivel.CARRERA to grado.titulo
  val tec = planes.firstOrNull { it.esTecnicatura && it != grado }
  if (tec != null && cuenta(tec) && completo(tec)) return Nivel.INTERMEDIO to tec.titulo
  val ti = grado.tituloIntermedio ?: return Nivel.MATERIA to ""
  val delIntermedio = materias.filter { it.materia.codigo in grado.delIntermedio }
  return if (cod in grado.delIntermedio && delIntermedio.all { it.estado == Estado.APROBADA }) Nivel.INTERMEDIO to ti.nombre else Nivel.MATERIA to ""
}
