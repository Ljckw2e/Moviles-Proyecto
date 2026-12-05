package com.example.proyecto

import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import java.text.SimpleDateFormat
import java.util.Locale

/** Programa y cancela las alarmas que disparan la notificación de cada evento. */
object Recordatorios {
    const val CANAL_ID = "recordatorios_eventos"
    const val EXTRA_ID = "evento_id"

    private val FORMATO_FECHA_HORA = SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault())

    fun crearCanal(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val canal = NotificationChannel(
                CANAL_ID, "Recordatorios de eventos", NotificationManager.IMPORTANCE_HIGH
            ).apply { description = "Avisos de los eventos del organizador" }
            context.getSystemService(NotificationManager::class.java).createNotificationChannel(canal)
        }
    }

    /** Momento (en milisegundos) en que debe sonar el recordatorio, o null si no lleva. */
    fun momentoAviso(e: Evento): Long? {
        val inicio = try {
            FORMATO_FECHA_HORA.parse("${e.fecha} ${e.hora}")?.time
        } catch (ex: Exception) {
            null
        } ?: return null
        return when (e.recordatorio) {
            "Al momento" -> inicio
            "10 min antes" -> inicio - 10 * 60 * 1000L
            "Un día antes" -> inicio - 24 * 60 * 60 * 1000L
            else -> null
        }
    }

    private fun pendingIntent(context: Context, id: Int, flagsExtra: Int): PendingIntent? {
        val intent = Intent(context, RecordatorioReceiver::class.java).putExtra(EXTRA_ID, id)
        return PendingIntent.getBroadcast(
            context, id, intent, PendingIntent.FLAG_IMMUTABLE or flagsExtra
        )
    }

    /** Programa (o reprograma) el aviso del evento. Si ya pasó o no lleva aviso, lo cancela. */
    fun programar(context: Context, e: Evento) {
        cancelar(context, e.id)
        val cuando = momentoAviso(e) ?: return
        if (cuando <= System.currentTimeMillis()) return
        if (e.status == "Realizado") return

        val am = context.getSystemService(AlarmManager::class.java)
        val pi = pendingIntent(context, e.id, PendingIntent.FLAG_UPDATE_CURRENT) ?: return
        val exacta = Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()
        if (exacta) {
            am.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cuando, pi)
        } else {
            // Sin permiso de alarma exacta: Android la entrega con unos minutos de margen.
            am.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, cuando, pi)
        }
    }

    fun cancelar(context: Context, id: Int) {
        val pi = pendingIntent(context, id, PendingIntent.FLAG_NO_CREATE) ?: return
        context.getSystemService(AlarmManager::class.java).cancel(pi)
        pi.cancel()
    }

    /** Vuelve a programar todos los avisos (al reiniciar el celular o al restaurar un respaldo). */
    fun reprogramarTodos(context: Context) {
        EventoRepository.init(context)
        EventoRepository.todos().forEach { programar(context, it) }
    }
}
