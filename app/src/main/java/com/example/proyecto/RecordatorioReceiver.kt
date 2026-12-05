package com.example.proyecto

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap

/** Recibe la alarma del evento y muestra la notificación con sus datos y una imagen. */
class RecordatorioReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra(Recordatorios.EXTRA_ID, -1)
        if (id == -1) return
        EventoRepository.init(context)
        val e = EventoRepository.porId(id) ?: return

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
            != PackageManager.PERMISSION_GRANTED
        ) return

        Recordatorios.crearCanal(context)

        val abrirApp = PendingIntent.getActivity(
            context, id,
            Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP),
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val detalle = """
            Fecha: ${e.fecha} - ${e.hora}
            Categoría: ${e.categoria}
            Estatus: ${e.status}
            Contacto: ${e.contacto}
            Ubicación: ${e.ubicacion}
            Descripción: ${e.descripcion}
        """.trimIndent()

        // Imagen del aviso: un vector dibujado como bitmap para el ícono grande.
        val imagen = ContextCompat.getDrawable(context, R.drawable.img_notificacion)
            ?.toBitmap(256, 256)

        val notificacion = NotificationCompat.Builder(context, Recordatorios.CANAL_ID)
            .setSmallIcon(R.drawable.ic_calendar)
            .setContentTitle("${e.categoria}: ${e.descripcion}")
            .setContentText("${e.fecha} ${e.hora} · ${e.contacto} · ${e.ubicacion}")
            .setLargeIcon(imagen)
            // BigTextStyle para que al expandirla se vean todos los datos del evento.
            .setStyle(NotificationCompat.BigTextStyle().bigText(detalle))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_REMINDER)
            .setContentIntent(abrirApp)
            .setAutoCancel(true)
            .build()

        NotificationManagerCompat.from(context).notify(id, notificacion)
    }
}

/** Al reiniciar el celular Android borra las alarmas, así que se vuelven a programar. */
class ArranqueReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_BOOT_COMPLETED) {
            Recordatorios.reprogramarTodos(context)
        }
    }
}
