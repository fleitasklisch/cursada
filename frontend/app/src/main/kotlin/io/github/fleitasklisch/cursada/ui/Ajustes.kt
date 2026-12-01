package io.github.fleitasklisch.cursada.ui

import android.annotation.SuppressLint
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.rememberCoroutineScope
import io.github.fleitasklisch.cursada.data.Repo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import android.content.Intent
import android.net.Uri
import android.os.PowerManager
import android.provider.Settings
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import io.github.fleitasklisch.cursada.notif.Actualizaciones
import androidx.compose.material3.Switch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import io.github.fleitasklisch.cursada.data.db.Perfil
import io.github.fleitasklisch.cursada.widget.PinWidgets
import io.github.fleitasklisch.cursada.ui.theme.Paleta as P

@SuppressLint("BatteryLife")
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AjustesSheet(perfil: Perfil, onGuardarPerfil: (Perfil) -> Unit, onAgregarWidgets: (List<Int>) -> Unit, onCerrar: () -> Unit) {
  val ctx = LocalContext.current
  val scope = rememberCoroutineScope()
  val repo = remember { Repo.get(ctx) }
  var restaurar by remember { mutableStateOf<Uri?>(null) }
  val crearArchivo = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")) { uri ->
    if (uri != null) scope.launch {
      val ok = runCatching {
        val texto = repo.exportar()
        withContext(Dispatchers.IO) { ctx.contentResolver.openOutputStream(uri, "wt")!!.use { it.write(texto.toByteArray()) } }
      }.isSuccess
      Toast.makeText(ctx, if (ok) "Backup guardado" else "No se pudo guardar el backup", Toast.LENGTH_SHORT).show()
    }
  }
  val abrirArchivo = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { restaurar = it }
  var tick by remember { mutableIntStateOf(0) } // re-evalúa permisos al volver de Ajustes del sistema
  LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { tick++ }
  var nombre by remember { mutableStateOf(perfil.nombre) }
  var ingreso by remember { mutableStateOf(perfil.anioIngreso?.toString() ?: "") }
  var meta by remember { mutableStateOf(perfil.promedioObjetivo?.nota() ?: "") }
  val notaMin = repo.plan.notaAprobacion
  // Por defecto quedan elegidos los que todavía no están en la pantalla de inicio
  var elegidos by remember { mutableStateOf(PinWidgets.lista.indices.filter { !PinWidgets.agregado(ctx, it) }.toSet()) }

  restaurar?.let { uri -> ConfirmarRestaurar(uri, repo, { ok -> restaurar = null; if (ok) onCerrar() }) { restaurar = null } }

  ModalBottomSheet({ onGuardarPerfil(perfil.copy(nombre = nombre.trim(), anioIngreso = ingreso.toIntOrNull(), promedioObjetivo = if (meta.isBlank()) null else notaValida(meta, notaMin) ?: perfil.promedioObjetivo)); onCerrar() }, containerColor = P.white) {
    Column(
      Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 20.dp).padding(bottom = 24.dp).navigationBarsPadding(),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Txt("Ajustes", 20.sp, FontWeight.Bold)

      TituloSeccion("Perfil")
      OutlinedTextField(nombre, { nombre = it }, Modifier.fillMaxWidth(), label = { Text("Nombre") }, singleLine = true)
      OutlinedTextField(ingreso, { ingreso = it.filter(Char::isDigit).take(4) }, Modifier.fillMaxWidth(), label = { Text("Año de ingreso") }, singleLine = true)
      OutlinedTextField(
        meta, { meta = filtrarNota(it) }, Modifier.fillMaxWidth(), label = { Text("Promedio con el que te querés recibir") }, singleLine = true,
        isError = errorNota(meta, notaMin) != null, supportingText = { Text(errorNota(meta, notaMin) ?: "Opcional: lo usamos para calcular cuánto necesitás en lo que queda") },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
      )

      TituloSeccion("Widgets")
      key(tick) {
        if (!PinWidgets.soportado(ctx)) {
          Txt("Tu pantalla de inicio no permite agregarlos desde la app: mantené apretado el fondo › Widgets › Cursada.", 12.sp, c = P.gray600)
        } else {
          Txt("Elegí cuáles querés en tu pantalla de inicio. Android pide confirmar cada uno con «Agregar».", 12.sp, c = P.gray600)
          Lista {
            PinWidgets.lista.forEachIndexed { i, (nombreW, desc, _) ->
              val marcado = i in elegidos
              Fila({ elegidos = if (marcado) elegidos - i else elegidos + i }) {
                Checkbox(marcado, { elegidos = if (marcado) elegidos - i else elegidos + i })
                Column(Modifier.weight(1f)) {
                  Txt(nombreW, 13.sp, SemiBold)
                  Txt(desc, 11.sp, c = P.gray600)
                }
                if (PinWidgets.agregado(ctx, i)) Txt("En inicio ✓", 11.sp, SemiBold, P.green700)
              }
            }
          }
          Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedButton({ onAgregarWidgets(PinWidgets.lista.indices.toList()) }, Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) { Text("Agregar todos") }
            Button(
              { onAgregarWidgets(elegidos.sorted()) }, Modifier.weight(1f), enabled = elegidos.isNotEmpty(), shape = RoundedCornerShape(12.dp),
              colors = ButtonDefaults.buttonColors(containerColor = P.unaj800),
            ) { Text("Agregar (${elegidos.size})") }
          }
        }
      }

      TituloSeccion("Backup")
      Txt("Tus materias, notas, horarios, asistencia, fechas y recordatorios en un archivo .json. Guardalo en Drive o donde quieras para pasarlo a otro teléfono.", 12.sp, c = P.gray600)
      Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(
          { crearArchivo.launch("unaj-backup-${LocalDate.now()}.json") }, Modifier.weight(1f), shape = RoundedCornerShape(12.dp),
          colors = ButtonDefaults.buttonColors(containerColor = P.unaj800),
        ) { Text("Guardar copia") }
        OutlinedButton({ abrirArchivo.launch(arrayOf("application/json", "application/octet-stream", "text/plain")) }, Modifier.weight(1f), shape = RoundedCornerShape(12.dp)) { Text("Restaurar") }
      }

      TituloSeccion("Notificaciones puntuales")
      key(tick) {
        val notifOk = NotificationManagerCompat.from(ctx).areNotificationsEnabled()
        val bateriaOk = ctx.getSystemService(PowerManager::class.java).isIgnoringBatteryOptimizations(ctx.packageName)
        Lista {
          Permiso("Notificaciones", if (notifOk) "Permitidas" else "Desactivadas: no te va a llegar ningún aviso", notifOk) {
            ctx.startActivity(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName))
          }
          Permiso("Batería sin restricciones", if (bateriaOk) "Listo" else "El sistema puede demorar o cortar los avisos", bateriaOk) {
            ctx.startActivity(Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Uri.parse("package:${ctx.packageName}")))
          }
          Permiso("Segundo plano (OPPO, Xiaomi, Samsung…)", "Batería › Permitir actividad en segundo plano / inicio automático", null) {
            ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:${ctx.packageName}")))
          }
        }
      }

      TituloSeccion("Actualizaciones")
      SeccionActualizaciones()

      TituloSeccion("Acerca de")
      AvisoNoOficial()
    }
  }
}

@Composable
private fun ConfirmarRestaurar(uri: Uri, repo: Repo, onListo: (Boolean) -> Unit, onCancelar: () -> Unit) {
  val ctx = LocalContext.current
  val scope = rememberCoroutineScope()
  AlertDialog(
    onCancelar,
    title = { Text("¿Restaurar backup?") },
    text = { Text("Se reemplazan todos tus datos actuales por los del archivo. Si no estás seguro, guardá antes una copia.") },
    confirmButton = {
      TextButton({
        scope.launch {
          val r = runCatching {
            val texto = withContext(Dispatchers.IO) { ctx.contentResolver.openInputStream(uri)!!.use { it.readBytes().decodeToString() } }
            repo.importar(texto)
          }
          Toast.makeText(
            ctx,
            r.fold({ "Backup restaurado: ${it.cursadas.size} materias, ${it.recordatorios.size} recordatorios, ${it.eventos.size} fechas" }, { "El archivo no es un backup válido" }),
            Toast.LENGTH_LONG,
          ).show()
          onListo(r.isSuccess)
        }
      }) { Text("Restaurar", color = P.red600) }
    },
    dismissButton = { TextButton(onCancelar) { Text("Cancelar") } },
  )
}

@Composable
private fun key(k: Any, content: @Composable () -> Unit) = androidx.compose.runtime.key(k) { content() }

@Composable
private fun Permiso(titulo: String, detalle: String, ok: Boolean?, onClick: () -> Unit) = Fila(if (ok == true) null else onClick) {
  Column(Modifier.weight(1f)) {
    Txt(titulo, 13.sp, SemiBold)
    Txt(detalle, 11.sp, c = if (ok == false) P.red700 else P.gray600)
  }
  Txt(when (ok) { true -> "✓"; false -> "Activar"; null -> "Abrir" }, 12.sp, SemiBold, if (ok == true) P.green700 else P.unaj700)
}

/** Versión instalada, búsqueda manual en GitHub y aviso automático de versiones nuevas. */
@Composable
private fun SeccionActualizaciones() {
  val ctx = LocalContext.current
  val scope = rememberCoroutineScope()
  val instalada = remember { Actualizaciones.instalada(ctx) }
  var avisar by remember { mutableStateOf(Actualizaciones.avisosActivos(ctx)) }
  var buscando by remember { mutableStateOf(false) }
  var resultado by remember { mutableStateOf<Result<Actualizaciones.Version?>?>(null) }

  Lista {
    Fila {
      Txt("Versión instalada", 13.sp, SemiBold, modifier = Modifier.weight(1f))
      Txt(instalada, 13.sp, c = P.gray600)
    }
    Fila({ avisar = !avisar; Actualizaciones.activarAvisos(ctx, avisar) }) {
      Column(Modifier.weight(1f)) {
        Txt("Avisarme cuando haya una versión nueva", 13.sp, SemiBold)
        Txt("Consulta GitHub una vez por día. No envía ningún dato tuyo.", 11.sp, c = P.gray600)
      }
      Switch(avisar, { avisar = it; Actualizaciones.activarAvisos(ctx, it) })
    }
  }
  OutlinedButton(
    { buscando = true; scope.launch { resultado = Result.success(Actualizaciones.ultima()); buscando = false } },
    Modifier.fillMaxWidth(), enabled = !buscando, shape = RoundedCornerShape(12.dp),
  ) { Text(if (buscando) "Buscando…" else "Buscar actualizaciones") }

  val v = resultado?.getOrNull()
  when {
    resultado == null || buscando -> {}
    v == null -> Txt("No se pudo consultar GitHub. Revisá tu conexión o probá más tarde.", 12.sp, c = P.gray600)
    Actualizaciones.esDesarrollo(ctx) -> Txt("Estás usando la versión de desarrollo. La última publicada es la v${v.nombre}.", 12.sp, c = P.gray600)
    !Actualizaciones.esMasNueva(v.nombre, instalada) -> Txt("Tenés la última versión (v$instalada).", 12.sp, SemiBold, P.green700)
    else -> Tarjeta(fondo = P.unaj50, borde = P.unaj200, pad = 14) {
      Txt("Nueva versión: v${v.nombre}", 14.sp, FontWeight.Bold, P.unaj900)
      if (v.notas.isNotBlank()) { Espacio(h = 4); Txt(v.notas.take(400), 12.sp, c = P.gray700, maxLines = 8) }
      Espacio(h = 10)
      Button(
        { ctx.startActivity(Actualizaciones.abrir(v)) }, Modifier.fillMaxWidth(), shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(containerColor = P.unaj800),
      ) { Text("Descargar e instalar") }
      Txt("Se descarga con el navegador. Al abrir el archivo, Android te pide permiso para instalar: tus datos se conservan.", 11.sp, c = P.gray600)
    }
  }
}
