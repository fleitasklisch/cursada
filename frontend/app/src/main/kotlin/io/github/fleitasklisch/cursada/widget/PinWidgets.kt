package io.github.fleitasklisch.cursada.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context

/** Catálogo de widgets para agregarlos desde la app (Android pide confirmación de a uno). */
object PinWidgets {
  val lista = listOf(
    Triple("Hoy", "Agenda de los próximos 7 días · 4×2", HoyReceiver::class.java),
    Triple("Próxima evaluación", "Parciales, entregas y finales, con ‹ › · 2×2", ProximoFinalReceiver::class.java),
    Triple("Avance", "Progreso, promedio y meta · 2×2", AvanceReceiver::class.java),
    Triple("Próxima clase", "Materia, aula y «¿Fuiste?» · 2×1", ProximaClaseReceiver::class.java),
    Triple("Asistencia", "Todas tus materias en curso · 2×1", AsistenciaReceiver::class.java),
    Triple("Recordatorios", "Lista para tildar o crear sin abrir la app · 4×1", RecordatorioReceiver::class.java),
  )

  fun soportado(context: Context) = AppWidgetManager.getInstance(context).isRequestPinAppWidgetSupported

  fun agregado(context: Context, i: Int) =
    AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, lista[i].third)).isNotEmpty()

  fun pedir(context: Context, i: Int): Boolean =
    AppWidgetManager.getInstance(context).requestPinAppWidget(ComponentName(context, lista[i].third), null, null)
}
