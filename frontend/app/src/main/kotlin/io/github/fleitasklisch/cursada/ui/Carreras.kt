package io.github.fleitasklisch.cursada.ui

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.addPathNodes
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.fleitasklisch.cursada.data.Apariencia
import io.github.fleitasklisch.cursada.data.Colores
import io.github.fleitasklisch.cursada.data.Preferencias
import io.github.fleitasklisch.cursada.data.MateriaVista
import io.github.fleitasklisch.cursada.data.Recorrido
import io.github.fleitasklisch.cursada.data.Seleccion
import io.github.fleitasklisch.cursada.data.db.Estado
import io.github.fleitasklisch.cursada.data.enumerar
import io.github.fleitasklisch.cursada.data.plan.Bloque
import io.github.fleitasklisch.cursada.data.plan.Materia
import io.github.fleitasklisch.cursada.data.plan.PlanEstudios
import io.github.fleitasklisch.cursada.data.plan.PlanLoader
import io.github.fleitasklisch.cursada.data.plan.Universidad
import io.github.fleitasklisch.cursada.ui.theme.Escala
import io.github.fleitasklisch.cursada.ui.theme.Paleta as P
import java.text.Normalizer

/* ---------- Isologo con el color del tema (FigCraft › Logo propio › Isologo) ---------- */

private const val CUADRADO = "M4,32 L17,32 C19.209,32 21,33.791 21,36 L21,49 C21,51.209 19.209,53 17,53 L4,53 C1.791,53 0,51.209 0,49 L0,36 C0,33.791 1.791,32 4,32 Z"
private const val LETRA_C = "M75.97,25.03 C69.106,18.166 58.783,16.112 49.815,19.827 C40.846,23.541 34.999,32.293 34.999,42 C34.999,51.707 40.846,60.459 49.815,64.173 C58.783,67.888 69.106,65.834 75.97,58.97"
private const val PUNTO = "M89,8 C89,12.418 85.418,16 81,16 C76.582,16 73,12.418 73,8 C73,3.582 76.582,0 81,0 C85.418,0 89,3.582 89,8 Z"
val NEGRO_LOGO = Color(0xFF14181F)

@Composable
fun Isologo(modifier: Modifier, color: Color = P.logo, cuadrado: Color = NEGRO_LOGO) {
  val v = remember(color, cuadrado) {
    ImageVector.Builder(defaultWidth = 89.dp, defaultHeight = 73.dp, viewportWidth = 89f, viewportHeight = 73f)
      .addPath(addPathNodes(CUADRADO), fill = SolidColor(cuadrado))
      .addPath(addPathNodes(LETRA_C), stroke = SolidColor(color), strokeLineWidth = 13f, strokeLineCap = StrokeCap.Round)
      .addPath(addPathNodes(PUNTO), fill = SolidColor(color))
      .build()
  }
  Image(rememberVectorPainter(v), "Cursada", modifier)
}

/** Logo / Encabezado: isologo + «Cursada», igual en todas las carreras. */
@Composable
fun LogoEncabezado() = Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
  Isologo(Modifier.size(35.6.dp, 29.2.dp))
  Txt("Cursada", 18.sp, FontWeight.Medium, NEGRO_LOGO)
}

/* ---------- Pestañas del plan: por año (Economía) o por bloque (UNQ) ---------- */

private val ANIOS = listOf("1.er año", "2.º año", "3.er año", "4.º año", "5.º año", "6.º año")

data class Pestana(val nombre: String, val materias: List<Materia>, val bloque: Bloque? = null)

fun pestanas(plan: PlanEstudios): List<Pestana> =
  if (plan.bloques.isNotEmpty()) plan.bloques.map { b -> Pestana(b.nombre, plan.delBloque(b.id), b) }
  else (1..plan.duracionAnios).map { a -> Pestana(ANIOS.getOrElse(a - 1) { "$a.º año" }, plan.materias.filter { it.anio == a }) } +
    listOfNotNull(
      Pestana("Optativas", plan.optativas).takeIf { it.materias.isNotEmpty() },
      Pestana("Extracurriculares", plan.extracurriculares).takeIf { it.materias.isNotEmpty() },
    )

/** «Electiva 1…4»: los lugares del plan que se cumplen con cualquier materia de un bloque a elegir. */
fun lugaresDe(plan: PlanEstudios, b: Bloque): List<Materia> {
  val slots = plan.delBloque(b.id).mapNotNull { it.slot }.toSet()
  return plan.materias.filter { it.slotOptativa in slots }
}

/** Grupos para la barra de avance de Estadísticas: cada año, o cada bloque (los de elegir cuentan sus lugares). */
fun gruposAvance(plan: PlanEstudios): List<Pair<String, List<Materia>>> =
  if (plan.bloques.isNotEmpty()) plan.bloques.map { b -> b.nombre to if (b.elegir != null) lugaresDe(plan, b) else plan.delBloque(b.id) }
  else (1..plan.duracionAnios).map { a -> "$a.º año" to plan.materias.filter { it.anio == a } } + listOf("Extra" to plan.extracurriculares)

/** Una pestaña queda completa cuando aprobaste todo (o, si es de elegir, las que pide). */
fun completa(p: Pestana, materias: List<MateriaVista>): Boolean {
  val aprobadas = p.materias.count { m -> materias.any { it.materia.codigo == m.codigo && it.estado == Estado.APROBADA } }
  return aprobadas >= (p.bloque?.elegir ?: p.materias.size)
}

/** Cuántas materias de [t] (una tecnicatura) cuentan también en [g]: las mismas, más las electivas que se pueden elegir de [g]. */
fun enComun(t: PlanEstudios, g: PlanEstudios): Int {
  val directas = t.materias.count { it.slotOptativa == null && g.tiene(it.codigo) }
  val porLugar = t.materias.filter { it.slotOptativa != null }.groupBy { it.slotOptativa }.entries.sumOf { (slot, lugares) ->
    minOf(lugares.size, t.optativas.count { it.slot == slot && g.tiene(it.codigo) })
  }
  return directas + porLugar
}

private fun PlanEstudios.conArticulo() = "$articulo $etiqueta"
private fun PlanEstudios.delArticulo() = if (articulo == "el") "del $etiqueta" else "de la $etiqueta"

/** Aviso verde debajo de las pestañas cuando hay acople: qué materias de esta pestaña cuentan también en la otra carrera. */
fun notaAcople(plan: PlanEstudios, otro: PlanEstudios?, p: Pestana): String? {
  if (otro == null) return null
  plan.acople(otro.id)?.takeIf { it.electivas.isNotEmpty() && p.materias.any { m -> m.codigo in it.electivas } }?.let { return it.aviso }
  val compartidas = p.materias.filter { otro.tiene(it.codigo) }
  if (compartidas.isEmpty()) return null
  val comoElectivas = compartidas.all { m -> otro.optativas.any { it.codigo == m.codigo } }
  val destino = if (comoElectivas) "como ${if (compartidas.size == 1) "electiva" else "electivas"} ${otro.delArticulo()}" else "para ${otro.conArticulo()}"
  val n = compartidas.size
  return when {
    n == p.materias.size && n > 1 -> "Estas $n también cuentan $destino."
    n == 1 -> "${compartidas[0].nombre} también cuenta $destino."
    else -> "${compartidas.map { it.nombre }.enumerar()} también cuentan $destino."
  }
}

@Composable
fun NotaAcople(texto: String) = Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
  Txt("⇄", 12.sp, FontWeight.Bold, P.green700)
  Txt(texto, 12.sp, SemiBold, P.green700)
}

/* ---------- Selector dentro de la tarjeta: «Técnico 9 de 16» / «Licenciatura 9 de 31» ---------- */

@Composable
fun SelectorRecorrido(recorridos: List<Recorrido>, actual: String, onElegir: (String) -> Unit) =
  Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
    recorridos.forEach { r ->
      val activo = r.plan.id == actual
      Column(
        Modifier.weight(1f).clip(RoundedCornerShape(12.dp)).background(if (activo) P.white else P.white.copy(alpha = .1f))
          .clickable { onElegir(r.plan.id) }.padding(horizontal = 12.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
      ) {
        Txt(r.plan.etiqueta, 11.sp, SemiBold, if (activo) P.marca800 else P.marca200)
        Txt("${r.aprobadas} de ${r.total}", 15.sp, FontWeight.Bold, if (activo) P.marca800 else P.white)
      }
    }
  }

/* ---------- Alta: universidad › carrera › acople (FigCraft › Carreras complementarias, fila 1) ---------- */

private fun sinTildes(s: String) = Normalizer.normalize(s, Normalizer.Form.NFD).replace(Regex("\\p{M}"), "").lowercase()

/**
 * Elegir universidad, carrera y, si se puede, la carrera que se acopla. [onCancelar] es null en el
 * primer ingreso (no hay a dónde volver). Mientras dura, la app ya se pinta con los colores de la universidad elegida.
 */
@Composable
fun Alta(inicial: Seleccion, onListo: (Seleccion) -> Unit, onCancelar: (() -> Unit)?) {
  val ctx = LocalContext.current
  val cat = remember { PlanLoader.catalogo(ctx) }
  val planDe = { id: String -> PlanLoader.cargar(ctx, id) }
  var paso by rememberSaveable { mutableStateOf(1) }
  var uni by rememberSaveable { mutableStateOf(PlanLoader.universidadDe(ctx, inicial.principal)?.id.takeIf { inicial.carrera != null }) }
  var carrera by rememberSaveable { mutableStateOf(inicial.carrera) }
  var acople by rememberSaveable { mutableStateOf(inicial.acople) }
  val universidad = cat.universidades.firstOrNull { it.id == uni }
  val elegida = carrera?.takeIf { universidad != null && it in universidad.carreras }?.let(planDe)
  // Con carrera elegida se sabe si hay acople; antes, depende de si alguna carrera de la universidad lo tiene.
  val totalPasos = when {
    elegida != null -> if (elegida.acoples.isEmpty()) 2 else 3
    universidad != null -> if (universidad.carreras.any { planDe(it).acoples.isNotEmpty() }) 3 else 2
    else -> 3
  }

  // Vista previa de los colores de la universidad elegida; al salir vuelven los guardados.
  val escalaGuardada = remember { P.escala }
  LaunchedEffect(paso, uni) {
    val previa = inicial.copy(carrera = universidad?.carreras?.firstOrNull() ?: inicial.carrera)
    P.escala = if (paso > 1 && inicial.colores == Colores.UNIVERSIDAD) Escala.de(Apariencia.tema(ctx, previa)) else escalaGuardada
  }
  DisposableEffect(Unit) { onDispose { Apariencia.aplicar(ctx, Preferencias.leer(ctx)) } }

  val atras: (() -> Unit)? = if (paso > 1) ({ paso-- }) else onCancelar
  BackHandler(atras != null) { atras?.invoke() }

  Column(Modifier.fillMaxSize().background(P.gray100).statusBarsPadding().navigationBarsPadding().padding(horizontal = 20.dp, vertical = 16.dp)) {
    Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
      Txt(
        (if (atras != null) "‹  " else "") + "Paso $paso de $totalPasos", 13.sp, SemiBold, P.gray600,
        Modifier.clip(RoundedCornerShape(8.dp)).then(if (atras != null) Modifier.clickable { atras() } else Modifier).padding(vertical = 4.dp),
      )
      Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        repeat(totalPasos) { i -> Box(Modifier.size(24.dp, 4.dp).clip(CircleShape).background(if (i < paso) P.marca800 else P.marca200)) }
      }
    }
    Spacer(Modifier.height(20.dp))
    Column(Modifier.weight(1f).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(16.dp)) {
      when (paso) {
        1 -> PasoUniversidad(cat.universidades, uni) { uni = it; if (carrera !in cat.universidades.first { u -> u.id == it }.carreras) { carrera = null; acople = null } }
        // Por defecto se ofrece sumar la carrera que se acopla (diseño: «Sumar Lic. en Administración»).
        2 -> PasoCarrera(universidad!!, carrera, planDe) { carrera = it; acople = planDe(it).acoples.firstOrNull()?.carrera }
        else -> PasoAcople(elegida!!, acople, planDe) { acople = it }
      }
    }
    Spacer(Modifier.height(16.dp))
    val (texto, habilitado) = when (paso) {
      1 -> "Continuar" to (universidad != null)
      2 -> "Continuar" to (elegida != null)
      else -> (acople?.let { "Sumar ${planDe(it).corto}" } ?: "Continuar") to true
    }
    Boton(texto, habilitado) {
      if (paso < totalPasos) paso++
      else onListo(inicial.copy(carrera = carrera, acople = acople.takeIf { totalPasos == 3 }, vista = carrera))
    }
  }
}

@Composable
private fun Boton(texto: String, habilitado: Boolean = true, onClick: () -> Unit) = Box(
  Modifier.fillMaxWidth().height(52.dp).clip(CircleShape).background(if (habilitado) P.marca800 else P.gray300)
    .then(if (habilitado) Modifier.clickable(onClick = onClick) else Modifier),
  Alignment.Center,
) { Txt(texto, 15.sp, SemiBold, P.white) }

@Composable
private fun Encabezado(arriba: String?, titulo: String, bajada: String?) = Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
  if (arriba != null) Txt(arriba.uppercase(), 11.sp, SemiBold, P.marca700)
  Txt(titulo, 24.sp, FontWeight.Bold)
  if (bajada != null) Txt(bajada, 13.sp, c = P.gray600)
}

@Composable
private fun PasoUniversidad(lista: List<Universidad>, elegida: String?, onElegir: (String) -> Unit) {
  val ctx = LocalContext.current
  val buscar = rememberTextFieldState()
  Encabezado(null, "¿Dónde estudiás?", "Elegí tu universidad. Después te mostramos sus carreras.")
  Row(
    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(P.white).border(1.dp, P.gray200, RoundedCornerShape(12.dp))
      .padding(horizontal = 16.dp, vertical = 14.dp),
    horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
  ) {
    Box(Modifier.size(12.dp).border(1.5.dp, P.gray600, CircleShape))
    Box(Modifier.weight(1f)) {
      if (buscar.text.isEmpty()) Txt("Buscar por nombre o sigla", 13.sp, c = P.gray500)
      BasicTextField(
        buscar, Modifier.fillMaxWidth(), lineLimits = TextFieldLineLimits.SingleLine,
        textStyle = io.github.fleitasklisch.cursada.ui.theme.Base.copy(fontSize = 13.sp, color = P.gray900),
      )
    }
  }
  val filtro = sinTildes(buscar.text.toString().trim())
  val visibles = lista.filter { filtro.isEmpty() || filtro in sinTildes(it.nombre) || filtro in sinTildes(it.sigla) }
  if (visibles.isEmpty()) Txt("No la encontramos.", 13.sp, c = P.gray600)
  else Lista {
    visibles.forEach { u ->
      val activo = u.id == elegida
      Row(
        Modifier.fillMaxWidth().background(if (activo) P.marca50 else P.white).clickable { onElegir(u.id) }.padding(horizontal = 16.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(Modifier.size(40.dp).clip(RoundedCornerShape(10.dp)).background(if (activo) P.marca800 else P.marca100), Alignment.Center) {
          Txt(u.sigla, 11.sp, FontWeight.Bold, if (activo) P.white else P.marca800, maxLines = 1)
        }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
          Txt(u.corto, 14.sp, SemiBold)
          Txt(listOf(u.lugar, if (u.carreras.size == 1) "1 carrera" else "${u.carreras.size} carreras").filter { it.isNotBlank() }.joinToString(" · "), 12.sp, c = P.gray600)
        }
        if (activo) Tilde()
      }
    }
  }
  Txt(
    "¿No está la tuya? Pedinos que la sumemos", 12.sp, SemiBold, P.marca700,
    Modifier.clip(RoundedCornerShape(6.dp)).clickable {
      ctx.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse("https://github.com/fleitasklisch/cursada-economia/issues/new")))
    }.padding(vertical = 4.dp),
  )
}

@Composable
private fun Tilde() = Box(Modifier.size(22.dp).clip(CircleShape).background(P.marca800), Alignment.Center) { Txt("✓", 12.sp, FontWeight.Bold, P.white) }

private fun resumenCarrera(p: PlanEstudios) = listOf(p.modalidad, "${p.materias.size} materias").filter { it.isNotBlank() }.joinToString(" · ")

@Composable
private fun PasoCarrera(u: Universidad, elegida: String?, planDe: (String) -> PlanEstudios, onElegir: (String) -> Unit) {
  Encabezado(u.corto, "¿Qué carrera hacés?", null)
  val planes = u.carreras.map(planDe)
  listOf("Tecnicaturas" to planes.filter { it.esTecnicatura }, "Carreras de grado" to planes.filter { !it.esTecnicatura }).forEach { (titulo, lista) ->
    if (lista.isEmpty()) return@forEach
    Txt(titulo, 12.sp, SemiBold, P.gray600)
    Lista {
      lista.forEach { p ->
        val activo = p.id == elegida
        Row(
          Modifier.fillMaxWidth().background(if (activo) P.marca50 else P.white).clickable { onElegir(p.id) }.padding(horizontal = 16.dp, vertical = 14.dp),
          horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
          Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Txt(p.carrera, 14.sp, SemiBold)
            Txt(resumenCarrera(p), 12.sp, c = P.gray600)
            if (p.acoples.isNotEmpty()) Box(Modifier.clip(RoundedCornerShape(6.dp)).background(P.green100).padding(horizontal = 8.dp, vertical = 4.dp)) {
              Txt("⇄ Se acopla con " + p.acoples.map { planDe(it.carrera).corto }.enumerar(), 11.sp, SemiBold, P.green700)
            }
          }
          if (activo) Tilde()
        }
      }
    }
  }
}

@Composable
private fun PasoAcople(elegida: PlanEstudios, acople: String?, planDe: (String) -> PlanEstudios, onElegir: (String?) -> Unit) {
  val opciones = elegida.acoples.map { planDe(it.carrera) }
  val tec = if (elegida.esTecnicatura) elegida else opciones.firstOrNull { it.esTecnicatura } ?: elegida
  Encabezado(
    null,
    if (elegida.esTecnicatura) "¿Sumás una licenciatura?" else "¿Sumás la tecnicatura?",
    if (elegida.esTecnicatura) "La ${elegida.corto} es el tramo inicial de ${if (opciones.size == 1) "esta carrera" else "estas carreras"}: cada materia que aprobás cuenta para las dos."
    else "La ${tec.corto} es el tramo inicial de tu carrera: sumándola, tenés un título intermedio en el camino.",
  )
  // Celdas: una por materia, en verde las que cuentan para las dos.
  val otra = acople?.let(planDe) ?: opciones.first()
  val (t, g) = if (elegida.esTecnicatura) elegida to otra else otra to elegida
  val comun = enComun(t, g)
  Tarjeta(pad = 16) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
      Celdas("${t.corto} · ${t.materias.size} materias", t.materias.size, comun, g.materias.size)
      Celdas("${g.corto} · ${g.materias.size} materias", g.materias.size, comun, g.materias.size)
      Row(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        Leyenda(P.green600, "$comun en común")
        Leyenda(P.marca200, "${g.materias.size - comun} más para ${g.conArticulo()}")
      }
    }
  }
  Lista {
    opciones.forEach { o ->
      val (ot, og) = if (elegida.esTecnicatura) elegida to o else o to elegida
      val c = enComun(ot, og)
      FilaRadio(o.corto, "$c en común · te ${if (elegida.esTecnicatura) "faltarían ${og.materias.size - c}" else "da el título de ${ot.etiqueta.lowercase()}"}", acople == o.id) { onElegir(o.id) }
    }
    FilaRadio(
      if (elegida.esTecnicatura) "Por ahora solo la tecnicatura" else "Por ahora solo la licenciatura",
      "La podés sumar después desde Ajustes", acople == null,
    ) { onElegir(null) }
  }
  elegida.acople(acople)?.aviso?.takeIf { it.isNotBlank() }?.let { aviso ->
    Tarjeta(fondo = P.amber50, borde = P.amber200, pad = 12) {
      Txt("Ojo con las electivas", 12.sp, SemiBold, P.amber900)
      Espacio(h = 4)
      Txt(aviso, 12.sp, c = P.amber800)
    }
  }
}

@Composable
private fun Celdas(titulo: String, n: Int, comun: Int, ancho: Int) = Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
  Txt(titulo, 12.sp, SemiBold)
  Row(Modifier.fillMaxWidth().height(14.dp), horizontalArrangement = Arrangement.spacedBy(2.dp)) {
    repeat(ancho) { i ->
      val color = when {
        i >= n -> Color.Transparent
        i < comun -> P.green600
        else -> P.marca200
      }
      Box(Modifier.weight(1f).height(14.dp).clip(RoundedCornerShape(2.dp)).background(color))
    }
  }
}

@Composable
private fun Leyenda(color: Color, texto: String) = Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
  Box(Modifier.size(8.dp).clip(RoundedCornerShape(2.dp)).background(color))
  Txt(texto, 11.sp, c = P.gray600)
}

/** Fila con radio (paso 3 del alta y «Apariencia»). */
@Composable
fun FilaRadio(titulo: String, detalle: String?, activo: Boolean, inicio: (@Composable RowScope.() -> Unit)? = null, onClick: () -> Unit) = Row(
  Modifier.fillMaxWidth().background(if (activo) P.marca50 else P.white).clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp),
  horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
) {
  inicio?.invoke(this)
  if (inicio == null) Radio(activo)
  Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
    Txt(titulo, 13.sp, SemiBold)
    if (detalle != null) Txt(detalle, 11.sp, c = P.gray600)
  }
  if (inicio != null) Radio(activo)
}

@Composable
fun Radio(activo: Boolean) = Box(
  Modifier.size(20.dp).clip(CircleShape).border(if (activo) 6.dp else 1.5.dp, if (activo) P.marca800 else P.gray400, CircleShape).background(P.white),
)
