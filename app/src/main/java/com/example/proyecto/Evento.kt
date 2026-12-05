package com.example.proyecto

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

data class Evento(
    val id: Int,
    var categoria: String,
    var fecha: String,
    var hora: String,
    var descripcion: String,
    var status: String,
    var ubicacion: String,
    var contacto: String,
    var recordatorio: String,
    // Coordenadas elegidas en el mapa (null si el evento no tiene punto en el mapa).
    var lat: Double? = null,
    var lon: Double? = null
) {
    fun fechaDate(): Date? = try {
        FORMATO.parse(fecha)
    } catch (e: Exception) {
        null
    }

    companion object {
        val FORMATO = SimpleDateFormat("dd/MM/yyyy", Locale.getDefault())
    }
}