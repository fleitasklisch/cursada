package io.github.fleitasklisch.cursada

import android.Manifest
import android.app.Application
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import io.github.fleitasklisch.cursada.data.Apariencia
import io.github.fleitasklisch.cursada.data.Preferencias
import io.github.fleitasklisch.cursada.notif.Actualizaciones
import io.github.fleitasklisch.cursada.notif.MantenimientoWorker
import io.github.fleitasklisch.cursada.notif.Notificaciones
import io.github.fleitasklisch.cursada.ui.App
import io.github.fleitasklisch.cursada.ui.theme.UnajTheme
import io.github.fleitasklisch.cursada.widget.PinWidgets

class UnajApp : Application() {
  override fun onCreate() {
    super.onCreate()
    // Antes de dibujar nada (app, widgets o notificaciones): los colores del tema elegido.
    Apariencia.aplicar(this, Preferencias.leer(this))
    Notificaciones.crearCanales(this)
    MantenimientoWorker.programarPeriodico(this)
    MantenimientoWorker.ahora(this)
    Actualizaciones.programar(this)
  }
}

class MainActivity : ComponentActivity() {
  private var destino by mutableStateOf<String?>(null)

  override fun onCreate(savedInstanceState: Bundle?) {
    installSplashScreen()
    super.onCreate(savedInstanceState)
    // La app es siempre clara: íconos oscuros en las barras aunque el teléfono esté en modo oscuro.
    enableEdgeToEdge(
      SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
      SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT),
    )
    destino = intent.getStringExtra("destino")
    if (Build.VERSION.SDK_INT >= 33) {
      registerForActivityResult(ActivityResultContracts.RequestPermission()) {}.launch(Manifest.permission.POST_NOTIFICATIONS)
    }
    setContent { UnajTheme { App(destino, { destino = null }, ::agregarWidgets) } }
  }

  /* Agregar varios widgets: Android muestra un diálogo por widget; encadenamos el siguiente al volver. */
  private val colaPins = ArrayDeque<Int>()
  private var esperandoPin = false
  private var pausadoPorPin = false

  private fun agregarWidgets(indices: List<Int>) {
    colaPins.clear(); colaPins.addAll(indices); siguientePin()
  }

  private fun siguientePin() {
    val i = colaPins.removeFirstOrNull() ?: return
    esperandoPin = PinWidgets.pedir(this, i)
    pausadoPorPin = false
  }

  override fun onPause() {
    super.onPause()
    if (esperandoPin) pausadoPorPin = true
  }

  override fun onResume() {
    super.onResume()
    if (esperandoPin && pausadoPorPin) {
      esperandoPin = false
      window.decorView.postDelayed(::siguientePin, 400)
    }
  }

  override fun onNewIntent(intent: Intent) {
    super.onNewIntent(intent)
    destino = intent.getStringExtra("destino")
  }
}
