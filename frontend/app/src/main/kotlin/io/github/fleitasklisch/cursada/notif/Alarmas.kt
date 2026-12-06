package io.github.fleitasklisch.cursada.notif

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import android.widget.RemoteViews
import androidx.compose.ui.graphics.toArgb
import androidx.core.app.NotificationManagerCompat
import io.github.fleitasklisch.cursada.ui.ES
import io.github.fleitasklisch.cursada.ui.Filtro
import io.github.fleitasklisch.cursada.ui.filtro
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import io.github.fleitasklisch.cursada.MainActivity
import io.github.fleitasklisch.cursada.R
import io.github.fleitasklisch.cursada.data.Repo
import io.github.fleitasklisch.cursada.data.aFecha
import io.github.fleitasklisch.cursada.data.aMillis
import io.github.fleitasklisch.cursada.data.db.Asistencia
import io.github.fleitasklisch.cursada.data.db.EstadoAsistencia
import io.github.fleitasklisch.cursada.data.db.Modalidad
import io.github.fleitasklisch.cursada.data.db.TipoEvento
import io.github.fleitasklisch.cursada.data.ocurrenciaVigente
import io.github.fleitasklisch.cursada.data.textoFaltas
import io.github.fleitasklisch.cursada.widget.Widgets
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit

enum class Canal(val id: String, val nombre: String) {
  CLASES("clases", "Clases"),
  EXAMENES("examenes", "Parciales y finales"),
  RECORDATORIOS("recordatorios", "Recordatorios"),
  ASISTENCIA("asistencia", "Alertas de asistencia"),
  ACTUALIZACIONES("actualizaciones", "Versiones nuevas de la app"),
}

/** estilo = nombre de [Filtro] (colores de la caja); momento = hora real de la clase/evento/recordatorio. */
private data class Alarma(
  val clave: String, val cuando: Long, val canal: Canal?, val titulo: String, val texto: String,
  val estilo: Filtro = Filtro.RECORDATORIO, val momento: Long = cuando, val refId: Long = 0,
  val codigo: String? = null, val exacta: Boolean = true,
)

private val HORA = DateTimeFormatter.ofPattern("HH:mm")

/**
 * Reprograma TODAS las alarmas exactas a partir de la base y refresca los widgets.
 * Se llama ante cada cambio de datos, al disparar una alarma, al reiniciar el teléfono
 * (BootReceiver → WorkManager) y periódicamente desde [MantenimientoWorker].
 */
object Sincronizador {
  private const val PREFS = "alarmas"

  suspend fun refrescar(context: Context) {
    val s = Repo.get(context).instantanea()
    val ahora = System.currentTimeMillis()
    val alarmas = buildList {
      s.eventos.forEach { e ->
        val canal = if (e.tipo == TipoEvento.TRAMITE) Canal.RECORDATORIOS else Canal.EXAMENES
        val texto = listOf(s.nombre(e.codigo), e.lugar).filter { it.isNotBlank() }.joinToString(" · ")
        if (e.tipo != TipoEvento.TRAMITE) {
          add(Alarma("ev${e.id}-3d", e.fechaHora - TimeUnit.DAYS.toMillis(3), canal, "En 3 días: ${e.titulo}", texto, e.tipo.filtro(), e.fechaHora))
        }
        add(Alarma("ev${e.id}-24h", e.fechaHora - TimeUnit.HOURS.toMillis(24), canal, "Mañana: ${e.titulo}", texto, e.tipo.filtro(), e.fechaHora))
        add(Alarma("ev${e.id}-1h", e.fechaHora - TimeUnit.HOURS.toMillis(1), canal, "En 1 hora: ${e.titulo}", texto, e.tipo.filtro(), e.fechaHora))
      }
      s.pendientes.forEach { r ->
        add(Alarma("rec${r.id}", r.fechaHora, Canal.RECORDATORIOS, r.titulo, listOf(s.nombre(r.codigo), r.detalle).filter { it.isNotBlank() }.joinToString(" · "), refId = r.id))
      }
      // Clases (alerta recurrente): avisa 15 min antes con Presente/Ausente y, si no respondés,
      // vuelve a preguntar cada 15 min mientras dure la clase. Al dispararse se reprograma el siguiente intento.
      val ahoraLdt = LocalDateTime.now()
      s.horarios.forEach { h ->
        val c = s.cursadas.find { it.codigo == h.codigo }
        var desde = ahoraLdt
        repeat(3) {
          val (ini, fin) = ocurrenciaVigente(h, desde)
          desde = fin.plusMinutes(1)
          val dia = ini.toLocalDate().toEpochDay()
          val enCursada = (c?.inicioCursada?.let { dia >= it } ?: true) && (c?.finCursada?.let { dia <= it } ?: true)
          if (!enCursada || s.marcada(h.codigo, ini.toLocalDate())) return@repeat
          val intento = generateSequence(ini.minusMinutes(15)) { it.plusMinutes(15) }.takeWhile { it.isBefore(fin) }.firstOrNull { it.isAfter(ahoraLdt) }
            ?: return@repeat
          val lugar = if (h.modalidad == Modalidad.VIRTUAL) "Virtual" else h.aula
          // Si quedan pocas faltas, lo decimos en la misma notificación.
          val faltas = s.faltasRestantes(h.codigo)?.takeIf { it <= 2 }?.let(::textoFaltas).orEmpty()
          val texto = if (intento.isBefore(ini)) listOf("Empieza a las ${ini.format(HORA)}", lugar, faltas) else listOf("¿Fuiste a clase? Marcá tu asistencia", faltas, lugar)
          add(Alarma("cl${h.id}", intento.aMillis(), Canal.CLASES, s.nombre(h.codigo), texto.filter { it.isNotBlank() }.joinToString(" · "), Filtro.CLASE, ini.aMillis(), h.id, h.codigo))
          return@forEach
        }
      }
      // Vencimiento de la regularidad: 90, 30 y 7 días antes, y el mismo día (a las 10).
      s.vencimientos.forEach { (cod, vence) ->
        listOf(90L, 30L, 7L, 0L).forEach { antes ->
          val titulo = if (antes == 0L) "Hoy vence tu regularidad de ${s.nombre(cod)}" else "Tu regularidad de ${s.nombre(cod)} vence en $antes días"
          val texto = if (antes == 0L) "Si no rendiste el final, vas a tener que recursarla" else "Anotate al próximo turno de final para no tener que recursarla"
          add(Alarma("reg$cod-$antes", vence.minusDays(antes).atTime(10, 0).aMillis(), Canal.EXAMENES, titulo, texto, Filtro.FINAL, vence.atTime(10, 0).aMillis(), exacta = false))
        }
      }
      // Despertador silencioso a medianoche para que los widgets cambien de día (no necesita ser exacto).
      add(Alarma("medianoche", LocalDate.now().plusDays(1).atStartOfDay().plusMinutes(1).aMillis(), null, "", "", exacta = false))
    }.filter { it.cuando > ahora }

    val am = context.getSystemService(AlarmManager::class.java)
    val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    prefs.getStringSet("claves", emptySet())!!.forEach { am.cancel(pendiente(context, it, null)) }
    alarmas.forEach { a ->
      val pi = pendiente(context, a.clave, a)
      val exactaPermitida = Build.VERSION.SDK_INT < 31 || am.canScheduleExactAlarms()
      when {
        // Tipo "despertador": el único que ColorOS/OEMs no agrupan en ventanas de hasta 1 h.
        a.exacta && exactaPermitida -> am.setAlarmClock(AlarmManager.AlarmClockInfo(a.cuando, abrirApp(context)), pi)
        exactaPermitida -> am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, a.cuando, pi)
        else -> am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, a.cuando, pi)
      }
    }
    prefs.edit { putStringSet("claves", alarmas.map { it.clave }.toSet()) }

    Widgets.actualizarTodos(context)
  }

  private fun pendiente(context: Context, clave: String, a: Alarma?): PendingIntent {
    val intent = Intent(context, AlarmaReceiver::class.java).setAction("cursada.ALARMA.$clave")
    if (a != null) intent.putExtra("canal", a.canal?.name).putExtra("titulo", a.titulo).putExtra("texto", a.texto)
      .putExtra("estilo", a.estilo.name).putExtra("momento", a.momento).putExtra("refId", a.refId).putExtra("clave", a.clave).putExtra("codigo", a.codigo)
    return PendingIntent.getBroadcast(context, clave.hashCode(), intent, PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE)
  }
}

object Notificaciones {
  fun crearCanales(context: Context) {
    val nm = context.getSystemService(NotificationManager::class.java)
    Canal.entries.forEach {
      nm.createNotificationChannel(NotificationChannel(it.id, it.nombre, NotificationManager.IMPORTANCE_HIGH))
    }
  }

  fun mostrar(
    context: Context, canal: Canal, titulo: String, texto: String, id: Int = titulo.hashCode(),
    estilo: Filtro = Filtro.RECORDATORIO, momento: Long = System.currentTimeMillis(), refId: Long = 0, codigo: String? = null,
  ) {
    if (Build.VERSION.SDK_INT >= 33 &&
      ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
    ) return
    val destino = when (estilo) { Filtro.RECORDATORIO -> "recordatorios"; Filtro.CLASE -> "asignaturas"; else -> "calendario" }
    val abrir = PendingIntent.getActivity(
      context, id, Intent(context, MainActivity::class.java).putExtra("destino", destino).addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP),
      PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
    )
    val t = momento.aFecha()
    // Mismo lenguaje visual que las filas de la app: caja de fecha de color + título + detalle + hora
    val vista = RemoteViews(context.packageName, R.layout.notif_unaj).apply {
      setInt(R.id.caja, "setBackgroundResource", estilo.caja)
      setTextViewText(R.id.caja_num, "${t.dayOfMonth}")
      setTextViewText(R.id.caja_txt, t.format(DateTimeFormatter.ofPattern("EEE", ES)).take(3))
      setTextColor(R.id.caja_num, estilo.texto.toArgb())
      setTextColor(R.id.caja_txt, estilo.texto.toArgb())
      setTextViewText(R.id.titulo, titulo)
      setTextViewText(R.id.detalle, texto)
      setTextViewText(R.id.hora, t.format(HORA))
      setTextColor(R.id.hora, estilo.punto.toArgb())
    }
    val b = NotificationCompat.Builder(context, canal.id)
      .setSmallIcon(R.drawable.ic_notificacion)
      .setColor(0xFF0F5982.toInt())
      .setContentTitle(titulo)
      .setContentText(texto)
      .setStyle(NotificationCompat.DecoratedCustomViewStyle())
      .setCustomContentView(vista)
      .setCustomBigContentView(vista)
      .setCategory(if (estilo == Filtro.RECORDATORIO) NotificationCompat.CATEGORY_REMINDER else NotificationCompat.CATEGORY_EVENT)
      .setContentIntent(abrir)
      .setAutoCancel(true)
    if (estilo == Filtro.RECORDATORIO && refId != 0L) {
      b.addAction(0, "Hecho", AccionNotif.intent(context, AccionNotif.HECHO, refId, id))
      b.addAction(0, "Posponer 10 min", AccionNotif.intent(context, AccionNotif.POSPONER, refId, id))
    }
    if (estilo == Filtro.CLASE && codigo != null) {
      b.addAction(0, "Presente", AccionNotif.intent(context, AccionNotif.PRESENTE, refId, id, codigo, momento))
      b.addAction(0, "Ausente", AccionNotif.intent(context, AccionNotif.AUSENTE, refId, id, codigo, momento))
    }
    NotificationManagerCompat.from(context).notify(id, b.build())
  }
}

/** Botones de la notificación de recordatorio: tildar o posponer sin abrir la app. */
class AccionNotif : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    val id = intent.getLongExtra("refId", 0)
    NotificationManagerCompat.from(context).cancel(intent.getIntExtra("notifId", 0))
    val fin = goAsync()
    CoroutineScope(Dispatchers.IO).launch {
      try {
        val repo = Repo.get(context)
        when (intent.action) {
          HECHO -> repo.marcarHecho(id, true)
          PRESENTE, AUSENTE -> intent.getStringExtra("codigo")?.let { cod ->
            val fecha = intent.getLongExtra("momento", System.currentTimeMillis()).aFecha().toLocalDate().toEpochDay()
            repo.marcarAsistencia(Asistencia(cod, fecha, if (intent.action == PRESENTE) EstadoAsistencia.PRESENTE else EstadoAsistencia.AUSENTE))
            if (intent.action == AUSENTE) MantenimientoWorker.ahora(context) // por si con esta falta quedás al límite
          }
          POSPONER -> repo.dao.recordatorio(id)?.let {
            repo.guardarRecordatorio(it.copy(fechaHora = LocalDateTime.now().plusMinutes(10).truncatedTo(ChronoUnit.MINUTES).aMillis()))
          }
        }
      } finally { fin.finish() }
    }
  }

  companion object {
    const val HECHO = "cursada.HECHO"
    const val POSPONER = "cursada.POSPONER"
    const val PRESENTE = "cursada.PRESENTE"
    const val AUSENTE = "cursada.AUSENTE"
    fun intent(context: Context, accion: String, refId: Long, notifId: Int, codigo: String? = null, momento: Long = 0): PendingIntent = PendingIntent.getBroadcast(
      context, (accion + refId).hashCode(),
      Intent(context, AccionNotif::class.java).setAction(accion).putExtra("refId", refId).putExtra("notifId", notifId)
        .putExtra("codigo", codigo).putExtra("momento", momento),
      PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
    )
  }
}

private fun abrirApp(context: Context): PendingIntent =
  PendingIntent.getActivity(context, 1, Intent(context, MainActivity::class.java), PendingIntent.FLAG_IMMUTABLE)

private val Filtro.caja get() = when (this) {
  Filtro.PARCIAL -> if (io.github.fleitasklisch.cursada.ui.theme.Paleta.bordo) R.drawable.caja_bordo else R.drawable.caja_unaj
  Filtro.ENTREGA -> R.drawable.caja_violet
  Filtro.FINAL -> R.drawable.caja_amber
  Filtro.TRAMITE -> R.drawable.caja_gray
  Filtro.RECORDATORIO -> R.drawable.caja_red
  Filtro.CLASE -> R.drawable.caja_green
}

class AlarmaReceiver : BroadcastReceiver() {
  override fun onReceive(context: Context, intent: Intent) {
    intent.getStringExtra("canal")?.let {
      Notificaciones.mostrar(
        context, Canal.valueOf(it), intent.getStringExtra("titulo").orEmpty(), intent.getStringExtra("texto").orEmpty(),
        intent.getStringExtra("clave").hashCode(), Filtro.valueOf(intent.getStringExtra("estilo") ?: Filtro.RECORDATORIO.name),
        intent.getLongExtra("momento", System.currentTimeMillis()), intent.getLongExtra("refId", 0), intent.getStringExtra("codigo"),
      )
    }
    MantenimientoWorker.ahora(context) // reprograma la próxima ocurrencia y refresca widgets
  }
}

/** Las alarmas se borran al reiniciar: las volvemos a programar vía WorkManager. */
class BootReceiver : BroadcastReceiver() {
  private val acciones = setOf(
    Intent.ACTION_BOOT_COMPLETED, Intent.ACTION_MY_PACKAGE_REPLACED, Intent.ACTION_TIME_CHANGED, Intent.ACTION_TIMEZONE_CHANGED,
  )

  override fun onReceive(context: Context, intent: Intent) {
    if (intent.action !in acciones) return
    MantenimientoWorker.ahora(context)
    MantenimientoWorker.programarPeriodico(context)
  }
}

class MantenimientoWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
  override suspend fun doWork(): Result {
    Sincronizador.refrescar(applicationContext)
    revisarAsistencia()
    return Result.success()
  }

  /**
   * Con fecha de fin: avisa cuando te queda 1 falta, ninguna o te pasaste (una vez por cada cambio).
   * Sin fecha de fin: avisa una vez por día si el porcentaje está por debajo del mínimo.
   */
  private suspend fun revisarAsistencia() {
    val s = Repo.get(applicationContext).instantanea()
    val min = s.plan.asistenciaMinima
    val prefs = applicationContext.getSharedPreferences("asistencia", Context.MODE_PRIVATE)
    s.cursadas.filter { it.estado == io.github.fleitasklisch.cursada.data.db.Estado.CURSANDO }.forEach { c ->
      val a = s.asistencia(c.codigo)
      val restantes = a.faltasRestantes(min)
      val nombre = s.nombre(c.codigo)
      if (restantes != null) {
        val clave = "faltas-${c.codigo}"
        val antes = prefs.getInt(clave, Int.MAX_VALUE)
        prefs.edit { putInt(clave, restantes) }
        if (restantes > 1 || restantes >= antes) return@forEach // solo cuando empeora y ya está al límite
        val titulo = when {
          restantes < 0 -> "Te pasaste de faltas en $nombre"
          restantes == 0 -> "No podés faltar más a $nombre"
          else -> "Te queda 1 falta en $nombre"
        }
        val texto = "Faltaste ${a.ausentes} de ${a.totalClases} clases · mínimo $min %" + if (restantes < 0) " · hablalo con tu profe" else ""
        Notificaciones.mostrar(applicationContext, Canal.ASISTENCIA, titulo, texto, "faltas-${c.codigo}".hashCode())
      } else {
        val pct = a.pct ?: return@forEach
        val hoy = LocalDate.now().toString()
        if (pct >= min || prefs.getString("ultimo-${c.codigo}", null) == hoy) return@forEach
        prefs.edit { putString("ultimo-${c.codigo}", hoy) }
        Notificaciones.mostrar(applicationContext, Canal.ASISTENCIA, "Asistencia baja en $nombre", "Vas $pct % · el mínimo es $min %")
      }
    }
  }

  companion object {
    fun ahora(context: Context) = WorkManager.getInstance(context).enqueueUniqueWork(
      "refrescar", ExistingWorkPolicy.REPLACE, OneTimeWorkRequestBuilder<MantenimientoWorker>().build(),
    )

    fun programarPeriodico(context: Context) = WorkManager.getInstance(context).enqueueUniquePeriodicWork(
      "mantenimiento", ExistingPeriodicWorkPolicy.KEEP,
      PeriodicWorkRequestBuilder<MantenimientoWorker>(3, TimeUnit.HOURS).build(),
    )
  }
}
