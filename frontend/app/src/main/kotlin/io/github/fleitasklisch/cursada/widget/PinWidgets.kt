package io.github.fleitasklisch.cursada.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context

/** Catálogo de widgets para agregarlos desde la app (Android pide confirmación de a uno). */
object PinWidgets {
  val lista = listOf(
    Triple("Hoy", "Clases y entregas del día · 4×2", HoyReceiver::class.java),
    Triple("Próxima evaluación", "Parcial, entrega o final · 2×2", ProximoFinalReceiver::class.java),
    Triple("Avance", "Progreso de la carrera y promedio · 2×2", AvanceReceiver::class.java),
    Triple("Próxima clase", "Materia y aula · 2×1", ProximaClaseReceiver::class.java),
    Triple("Asistencia", "La cursada más comprometida · 2×1", AsistenciaReceiver::class.java),
    Triple("Recordatorio rápido", "Tildar o crear sin abrir la app · 4×1", RecordatorioReceiver::class.java),
  )

  fun soportado(context: Context) = AppWidgetManager.getInstance(context).isRequestPinAppWidgetSupported

  fun agregado(context: Context, i: Int) =
    AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, lista[i].third)).isNotEmpty()

  fun pedir(context: Context, i: Int): Boolean =
    AppWidgetManager.getInstance(context).requestPinAppWidget(ComponentName(context, lista[i].third), null, null)
}
