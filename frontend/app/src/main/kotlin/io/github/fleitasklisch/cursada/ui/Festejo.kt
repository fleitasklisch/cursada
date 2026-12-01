package io.github.fleitasklisch.cursada.ui

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.fleitasklisch.cursada.R
import io.github.fleitasklisch.cursada.ui.theme.Base
import io.github.fleitasklisch.cursada.ui.theme.Paleta as P
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

/** Tres niveles de festejo: cada uno más estruendoso que el anterior. */
enum class Nivel { MATERIA, INTERMEDIO, CARRERA }

data class Festejo(val nivel: Nivel, val materia: String, val nota: String? = null, val id: Long = System.nanoTime())

/* ---------- Confeti con las formas del logo: cuadradito, punto, anillo «C» y tira ---------- */

private const val CUADRADO = 0
private const val PUNTO = 1
private const val ANILLO = 2
private const val TIRA = 3

private val NEGRO = Color(0xFF14181F)
private val COLORES = listOf(P.unaj400, P.unaj400, P.unaj300, P.unaj800, NEGRO, P.unaj200, P.green500, P.amber400)
private val COLORES_ORO = COLORES + listOf(P.amber400, P.amber500, P.amber300, P.white)

private class Particula(
  var x: Float, var y: Float, var vx: Float, var vy: Float,
  var rot: Float, val vrot: Float, var giro: Float, val vgiro: Float,
  val forma: Int, val color: Color, val tam: Float, val vida: Float, val chispa: Boolean = false,
) { var edad = 0f }

private class Motor(private val dp: Float, private val oro: Boolean) {
  val particulas = ArrayList<Particula>(700)
  private val r = Random(System.nanoTime())
  private fun rnd(a: Float, b: Float) = a + r.nextFloat() * (b - a)
  private fun color() = (if (oro) COLORES_ORO else COLORES).random(r)
  private fun forma() = when (r.nextInt(10)) { in 0..2 -> CUADRADO; in 3..5 -> PUNTO; in 6..7 -> ANILLO; else -> TIRA }

  /** Cañón: sale desde (x, y) hacia el ángulo dado (grados, 0 = derecha, -90 = arriba). */
  fun canon(x: Float, y: Float, angulo: Float, apertura: Float, n: Int, vMin: Float, vMax: Float) = repeat(n) {
    val a = (angulo + rnd(-apertura, apertura)) * PI.toFloat() / 180f
    val v = rnd(vMin, vMax) * dp
    particulas += Particula(
      x, y, cos(a) * v, sin(a) * v, rnd(0f, 360f), rnd(-540f, 540f), rnd(0f, 6.28f), rnd(4f, 12f),
      forma(), color(), rnd(7f, 12f) * dp, rnd(3.2f, 4.8f),
    )
  }

  /** Fuego artificial: anillo de chispas que se abre y cae. */
  fun explosion(x: Float, y: Float, n: Int) {
    val base = color()
    repeat(n) { i ->
      val a = 2 * PI.toFloat() * i / n + rnd(-0.08f, 0.08f)
      val v = rnd(300f, 480f) * dp
      particulas += Particula(
        x, y, cos(a) * v, sin(a) * v, 0f, 0f, 0f, 0f,
        if (i % 3 == 0) ANILLO else PUNTO, if (i % 4 == 0) P.white else base, rnd(5f, 9f) * dp, rnd(1.6f, 2.3f), chispa = true,
      )
    }
  }

  /** Lluvia desde arriba. */
  fun lluvia(ancho: Float, n: Int) = repeat(n) {
    particulas += Particula(
      rnd(0f, ancho), rnd(-40f, -10f) * dp, rnd(-30f, 30f) * dp, rnd(80f, 180f) * dp,
      rnd(0f, 360f), rnd(-360f, 360f), rnd(0f, 6.28f), rnd(4f, 10f), forma(), color(), rnd(7f, 11f) * dp, rnd(4f, 6f),
    )
  }

  fun paso(dt: Float, alto: Float) {
    val g = 520f * dp
    val it = particulas.iterator()
    while (it.hasNext()) {
      val p = it.next()
      p.edad += dt
      val arrastre = if (p.chispa) 2.2f else 1.6f
      p.vx -= p.vx * arrastre * dt
      p.vy -= p.vy * arrastre * dt
      p.vy += g * dt * (if (p.chispa) 0.35f else 1f)
      p.x += (p.vx + sin(p.giro) * 18f * dp) * dt
      p.y += p.vy * dt
      p.rot += p.vrot * dt
      p.giro += p.vgiro * dt
      if (p.edad > p.vida || p.y > alto + 40 * dp) it.remove()
    }
  }

  fun DrawScope.dibujar() {
    particulas.forEach { p ->
      val alfa = ((p.vida - p.edad) / 0.6f).coerceIn(0f, 1f)
      val c = p.color.copy(alpha = alfa)
      translate(p.x, p.y) {
        rotate(p.rot, Offset.Zero) {
          scale(if (p.forma == PUNTO) 1f else cos(p.giro).coerceIn(-1f, 1f).let { if (it in -0.15f..0.15f) 0.15f else it }, 1f, Offset.Zero) {
            val t = p.tam
            when (p.forma) {
              CUADRADO -> drawRoundRect(c, Offset(-t / 2, -t / 2), Size(t, t), CornerRadius(t * 0.22f))
              PUNTO -> drawCircle(c, t / 2, Offset.Zero)
              ANILLO -> drawArc(
                c, 40f, 280f, false, Offset(-t / 2, -t / 2), Size(t, t),
                style = Stroke(t * 0.3f, cap = StrokeCap.Round),
              )
              else -> drawRoundRect(c, Offset(-t * 0.2f, -t * 0.75f), Size(t * 0.4f, t * 1.5f), CornerRadius(t * 0.2f))
            }
          }
        }
      }
    }
  }
}

/** Capa de festejo sobre toda la app. Llama a [onFin] cuando termina o cuando el usuario la cierra. */
@Composable
fun CapaFestejo(f: Festejo, nombre: String, promedio: String?, tituloIntermedio: String, onFin: () -> Unit) {
  val ctx = LocalContext.current
  val dp = LocalDensity.current.density
  val motor = remember(f.id) { Motor(dp, f.nivel == Nivel.CARRERA) }
  var tam by remember { mutableStateOf(IntSize.Zero) }
  var cuadro by remember { mutableLongStateOf(0L) }
  val aparicion = remember(f.id) { Animatable(0f) }

  LaunchedEffect(f.id, tam) {
    if (tam == IntSize.Zero) return@LaunchedEffect
    vibrar(ctx, f.nivel)
    val w = tam.width.toFloat(); val h = tam.height.toFloat()
    // Programa de disparos: (milisegundos, acción)
    val programa: List<Pair<Int, () -> Unit>> = when (f.nivel) {
      Nivel.MATERIA -> listOf(
        0 to { motor.canon(w / 2, h + 10, -90f, 28f, 110, 700f, 1150f) },
      )
      Nivel.INTERMEDIO -> listOf(
        0 to { motor.canon(-10f, h, -62f, 14f, 120, 900f, 1400f); motor.canon(w + 10, h, -118f, 14f, 120, 900f, 1400f) },
        450 to { motor.canon(-10f, h * 0.7f, -50f, 12f, 80, 800f, 1200f); motor.canon(w + 10, h * 0.7f, -130f, 12f, 80, 800f, 1200f) },
        900 to { motor.lluvia(w, 90) },
        1300 to { motor.canon(w / 2, h + 10, -90f, 22f, 120, 900f, 1350f) },
      )
      Nivel.CARRERA -> buildList {
        add(0 to { motor.canon(-10f, h, -62f, 16f, 140, 1000f, 1550f); motor.canon(w + 10, h, -118f, 16f, 140, 1000f, 1550f) })
        listOf(300, 800, 1250, 1700, 2150, 2600, 3100, 3600).forEachIndexed { i, ms ->
          add(ms to { motor.explosion(w * (0.2f + 0.6f * Random.nextFloat()), h * (0.12f + 0.3f * Random.nextFloat()), 48 + (i % 3) * 8) })
        }
        (0..10).forEach { i -> add(500 + i * 400 to { motor.lluvia(w, 22) }) }
        add(2000 to { motor.canon(w / 2, h + 10, -90f, 26f, 160, 1000f, 1500f) })
        add(4200 to { motor.canon(-10f, h, -60f, 16f, 120, 1000f, 1500f); motor.canon(w + 10, h, -120f, 16f, 120, 1000f, 1500f) })
      }
    }
    launch { aparicion.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessLow)) }
    val inicio = withFrameNanos { it }
    var ultimo = inicio
    var siguiente = 0
    var ultimaLluvia = 0L
    while (true) {
      val ahora = withFrameNanos { it }
      val dt = ((ahora - ultimo) / 1e9f).coerceAtMost(0.05f)
      ultimo = ahora
      val ms = (ahora - inicio) / 1_000_000
      while (siguiente < programa.size && programa[siguiente].first <= ms) programa[siguiente++].second()
      // Al recibirte, sigue cayendo confeti suave mientras el cartel esté abierto.
      if (f.nivel == Nivel.CARRERA && ms > 4600 && ms - ultimaLluvia > 500) { motor.lluvia(w, 5); ultimaLluvia = ms }
      motor.paso(dt, h)
      cuadro++
      if (siguiente >= programa.size && motor.particulas.isEmpty()) break
    }
    if (f.nivel == Nivel.MATERIA) {
      aparicion.animateTo(0f, tween(250))
      onFin()
    }
  }

  Box(Modifier.fillMaxSize().onSizeChanged { tam = it }) {
    when (f.nivel) {
      Nivel.MATERIA -> Row(
        Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 12.dp, start = 20.dp, end = 20.dp)
          .graphicsLayer { alpha = aparicion.value.coerceIn(0f, 1f); translationY = (1 - aparicion.value) * -40 * dp }
          .clip(RoundedCornerShape(16.dp)).background(P.unaj900).padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
      ) {
        Box(Modifier.size(36.dp).clip(RoundedCornerShape(10.dp)).background(P.white), Alignment.Center) {
          Image(painterResource(R.drawable.isologo_cursada), null, Modifier.size(24.dp, 20.dp))
        }
        Column {
          Txt("¡Aprobaste!", 15.sp, FontWeight.Bold, P.white)
          Txt(listOfNotNull(f.materia, f.nota?.let { "Nota $it" }).joinToString(" · "), 12.sp, c = P.unaj200, maxLines = 2)
        }
      }
      else -> {
        val carrera = f.nivel == Nivel.CARRERA
        Box(
          Modifier.fillMaxSize().graphicsLayer { alpha = aparicion.value.coerceIn(0f, 1f) }
            .background(P.unaj950.copy(alpha = if (carrera) 0.78f else 0.62f))
            .clickable(remember { MutableInteractionSource() }, null, onClick = onFin),
        )
        Column(
          Modifier.align(Alignment.Center).padding(28.dp).scale(0.6f + 0.4f * aparicion.value)
            .graphicsLayer { alpha = aparicion.value.coerceIn(0f, 1f) }
            .clip(RoundedCornerShape(28.dp)).background(P.white).padding(24.dp),
          horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
          Image(painterResource(R.drawable.isologo_cursada), null, Modifier.size(if (carrera) 74.dp else 60.dp, if (carrera) 61.dp else 49.dp))
          Espacio(h = 4)
          Txt(if (carrera) "TERMINASTE LA CARRERA" else "TÍTULO INTERMEDIO", 11.sp, FontWeight.Bold, P.unaj500)
          Text(
            if (carrera) "¡Te recibiste${nombre.substringBefore(' ').takeIf { it.isNotBlank() }?.let { ", $it" } ?: ""}!" else "¡Ya sos ${tituloIntermedio}!",
            style = Base.copy(fontSize = if (carrera) 30.sp else 24.sp, fontWeight = FontWeight.Bold, color = P.unaj900, textAlign = TextAlign.Center, lineHeight = if (carrera) 34.sp else 28.sp),
          )
          Text(
            if (carrera) "Aprobaste todas las materias de la Licenciatura en Economía" + (promedio?.let { " con un promedio de $it" } ?: "") + ". Ahora queda el trámite del título en la UNAJ."
            else "Con ${f.materia} completaste las materias del título intermedio. Podés tramitarlo en la UNAJ.",
            style = Base.copy(fontSize = 14.sp, color = P.gray600, textAlign = TextAlign.Center, lineHeight = 20.sp),
          )
          Espacio(h = 6)
          Button(
            onFin, Modifier.fillMaxWidth(), shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = P.unaj800),
          ) { Text(if (carrera) "¡A festejar!" else "¡Vamos!") }
        }
      }
    }
    // El confeti va arriba de todo y no bloquea los toques.
    Canvas(Modifier.fillMaxSize()) {
      cuadro // lee el contador para redibujar en cada cuadro
      with(motor) { dibujar() }
    }
  }
}

private fun vibrar(ctx: Context, nivel: Nivel) {
  val v: Vibrator = if (Build.VERSION.SDK_INT >= 31) ctx.getSystemService(VibratorManager::class.java).defaultVibrator
  else @Suppress("DEPRECATION") ctx.getSystemService(Vibrator::class.java)
  if (!v.hasVibrator()) return
  val (tiempos, fuerza) = when (nivel) {
    Nivel.MATERIA -> longArrayOf(0, 35, 70, 45) to intArrayOf(0, 160, 0, 255)
    Nivel.INTERMEDIO -> longArrayOf(0, 40, 60, 40, 60, 40, 120, 220) to intArrayOf(0, 170, 0, 200, 0, 230, 0, 255)
    Nivel.CARRERA -> longArrayOf(0, 50, 60, 50, 60, 50, 200, 120, 300, 60, 80, 60, 80, 60, 200, 450) to
      intArrayOf(0, 180, 0, 210, 0, 240, 0, 255, 0, 200, 0, 220, 0, 240, 0, 255)
  }
  v.vibrate(VibrationEffect.createWaveform(tiempos, fuerza, -1))
}
