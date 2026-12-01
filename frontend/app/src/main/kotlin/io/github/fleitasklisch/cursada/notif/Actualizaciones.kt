package io.github.fleitasklisch.cursada.notif

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.edit
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import io.github.fleitasklisch.cursada.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.TimeUnit

/**
 * Busca versiones nuevas en los releases de GitHub (los publica la Action al actualizar «main»).
 * Lo único que sale del teléfono es un pedido a la API pública de GitHub: ningún dato personal.
 */
object Actualizaciones {
  const val REPO = "fleitasklisch/cursada-economia"
  private const val PREFS = "actualizaciones"
  private const val TRABAJO = "buscar-actualizaciones"

  data class Version(val nombre: String, val apk: String?, val pagina: String, val notas: String)

  fun instalada(context: Context): String =
    context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: "?"

  /** Las versiones de desarrollo («1.0-dev») no se comparan con los releases. */
  fun esDesarrollo(context: Context) = instalada(context).endsWith("-dev")

  /** Último release publicado, o null si no hay conexión o todavía no hay releases. */
  suspend fun ultima(): Version? = withContext(Dispatchers.IO) {
    runCatching {
      val con = URL("https://api.github.com/repos/$REPO/releases/latest").openConnection() as HttpURLConnection
      con.setRequestProperty("Accept", "application/vnd.github+json")
      con.setRequestProperty("User-Agent", "Cursada-Android")
      con.connectTimeout = 10_000
      con.readTimeout = 10_000
      try {
        if (con.responseCode != 200) return@runCatching null
        val json = Json.parseToJsonElement(con.inputStream.bufferedReader().use { it.readText() }).jsonObject
        val apk = json["assets"]?.jsonArray?.map { it.jsonObject }
          ?.firstOrNull { it["name"]?.jsonPrimitive?.content?.endsWith(".apk") == true }
          ?.get("browser_download_url")?.jsonPrimitive?.content
        Version(
          nombre = json["tag_name"]!!.jsonPrimitive.content.removePrefix("v"),
          apk = apk,
          pagina = json["html_url"]!!.jsonPrimitive.content,
          notas = json["body"]?.jsonPrimitive?.content.orEmpty(),
        )
      } finally {
        con.disconnect()
      }
    }.getOrNull()
  }

  /** «1.0.12» > «1.0.9»: compara número por número. */
  fun esMasNueva(nueva: String, actual: String): Boolean {
    val a = nueva.split('.', '-').mapNotNull { it.toIntOrNull() }
    val b = actual.split('.', '-').mapNotNull { it.toIntOrNull() }
    for (i in 0 until maxOf(a.size, b.size)) {
      val x = a.getOrElse(i) { 0 }; val y = b.getOrElse(i) { 0 }
      if (x != y) return x > y
    }
    return false
  }

  /* ---------- Aviso automático (una vez por día, solo con conexión) ---------- */

  fun avisosActivos(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getBoolean("avisar", true)

  fun activarAvisos(context: Context, activo: Boolean) {
    context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit { putBoolean("avisar", activo) }
    programar(context)
  }

  fun programar(context: Context) {
    val wm = WorkManager.getInstance(context)
    if (!avisosActivos(context) || esDesarrollo(context)) { wm.cancelUniqueWork(TRABAJO); return }
    val pedido = PeriodicWorkRequestBuilder<BuscarActualizacion>(1, TimeUnit.DAYS)
      .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
      .build()
    wm.enqueueUniquePeriodicWork(TRABAJO, ExistingPeriodicWorkPolicy.KEEP, pedido)
  }

  /** Intent que abre la descarga del APK (o la página del release) en el navegador. */
  fun abrir(v: Version) = Intent(Intent.ACTION_VIEW, Uri.parse(v.apk ?: v.pagina)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

  internal fun avisar(context: Context, v: Version) {
    val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
    if (prefs.getString("avisada", null) == v.nombre) return // ya avisamos de esta versión
    val pi = PendingIntent.getActivity(context, 7001, abrir(v), PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT)
    val n = NotificationCompat.Builder(context, Canal.ACTUALIZACIONES.id)
      .setSmallIcon(R.drawable.ic_notificacion)
      .setColor(0xFF0F5982.toInt())
      .setContentTitle("Hay una versión nueva de Cursada")
      .setContentText("Tocá para descargar la v${v.nombre}")
      .setContentIntent(pi)
      .setAutoCancel(true)
      .build()
    runCatching { NotificationManagerCompat.from(context).notify(7001, n) }
    prefs.edit { putString("avisada", v.nombre) }
  }
}

class BuscarActualizacion(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {
  override suspend fun doWork(): Result {
    val ctx = applicationContext
    if (!Actualizaciones.avisosActivos(ctx) || Actualizaciones.esDesarrollo(ctx)) return Result.success()
    val v = Actualizaciones.ultima() ?: return Result.success()
    if (Actualizaciones.esMasNueva(v.nombre, Actualizaciones.instalada(ctx))) Actualizaciones.avisar(ctx, v)
    return Result.success()
  }
}
