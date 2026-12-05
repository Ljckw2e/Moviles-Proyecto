package com.example.proyecto

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject

/**
 * Convierte todos los datos del organizador (eventos y tipos de evento) a JSON y de regreso.
 * El mismo archivo sirve para Dropbox y para Google Drive.
 */
object Respaldo {
    const val NOMBRE_ARCHIVO = "organizador_respaldo.json"

    fun exportar(): String {
        val eventos = JSONArray()
        EventoRepository.todos().forEach { e ->
            eventos.put(JSONObject().apply {
                put("categoria", e.categoria)
                put("fecha", e.fecha)
                put("hora", e.hora)
                put("descripcion", e.descripcion)
                put("status", e.status)
                put("ubicacion", e.ubicacion)
                put("contacto", e.contacto)
                put("recordatorio", e.recordatorio)
                e.lat?.let { put("lat", it) }
                e.lon?.let { put("lon", it) }
            })
        }
        return JSONObject().apply {
            put("version", 1)
            put("tipos", JSONArray(EventoRepository.tipos()))
            put("eventos", eventos)
        }.toString(2)
    }

    /**
     * Reemplaza los datos actuales por los del respaldo y vuelve a programar los recordatorios.
     * Devuelve cuántos eventos se restauraron. Lanza excepción si el archivo no es válido
     * (en ese caso no se toca nada).
     */
    fun importar(context: Context, json: String): Int {
        val raiz = JSONObject(json)
        val tiposJson = raiz.getJSONArray("tipos")
        val eventosJson = raiz.getJSONArray("eventos")

        val tipos = (0 until tiposJson.length()).map { tiposJson.getString(it) }
        val eventos = (0 until eventosJson.length()).map { i ->
            val o = eventosJson.getJSONObject(i)
            Evento(
                id = 0,
                categoria = o.getString("categoria"),
                fecha = o.getString("fecha"),
                hora = o.getString("hora"),
                descripcion = o.optString("descripcion"),
                status = o.optString("status", "Pendiente"),
                ubicacion = o.optString("ubicacion"),
                contacto = o.optString("contacto"),
                recordatorio = o.optString("recordatorio", "Sin recordatorio"),
                lat = if (o.has("lat")) o.getDouble("lat") else null,
                lon = if (o.has("lon")) o.getDouble("lon") else null
            )
        }

        // Los avisos de los eventos que se van a borrar ya no aplican.
        EventoRepository.todos().forEach { Recordatorios.cancelar(context, it.id) }
        EventoRepository.reemplazarTodo(tipos, eventos)
        Recordatorios.reprogramarTodos(context)
        return eventos.size
    }
}
