package com.example.proyecto

import android.content.ContentValues
import android.content.Context
import android.database.Cursor
import java.util.Calendar

/** Acceso a los eventos guardados en SQLite. Llamar a init() una vez al arrancar. */
object EventoRepository {
    private lateinit var helper: EventoDB

    fun init(context: Context) {
        if (!::helper.isInitialized) helper = EventoDB(context.applicationContext)
    }

    fun todos(): List<Evento> {
        val lista = mutableListOf<Evento>()
        helper.readableDatabase
            .query(EventoDB.TABLA, null, null, null, null, null, null)
            .use { c -> while (c.moveToNext()) lista.add(leer(c)) }
        return lista
    }

    /** Inserta el evento y devuelve su id nuevo (lo usa el recordatorio). */
    fun insertar(e: Evento): Int =
        helper.writableDatabase.insert(EventoDB.TABLA, null, valores(e)).toInt()

    fun porId(id: Int): Evento? =
        helper.readableDatabase
            .query(EventoDB.TABLA, null, "id = ?", arrayOf(id.toString()), null, null, null)
            .use { c -> if (c.moveToFirst()) leer(c) else null }

    fun actualizar(e: Evento) {
        helper.writableDatabase.update(
            EventoDB.TABLA, valores(e), "id = ?", arrayOf(e.id.toString())
        )
    }

    fun eliminar(e: Evento) {
        helper.writableDatabase.delete(EventoDB.TABLA, "id = ?", arrayOf(e.id.toString()))
    }

    /** Tipos de evento de Configuración, en el orden en que se agregaron. */
    fun tipos(): List<String> {
        val lista = mutableListOf<String>()
        helper.readableDatabase
            .query(EventoDB.TABLA_TIPOS, arrayOf("nombre"), null, null, null, null, "id ASC")
            .use { c -> while (c.moveToNext()) lista.add(c.getString(0)) }
        return lista
    }

    /** Devuelve false si el tipo ya existe (sin distinguir mayúsculas). */
    fun agregarTipo(nombre: String): Boolean {
        if (tipos().any { it.equals(nombre, ignoreCase = true) }) return false
        helper.writableDatabase.insert(
            EventoDB.TABLA_TIPOS, null, ContentValues().apply { put("nombre", nombre) }
        )
        return true
    }

    /** Quita el tipo de Configuración; los eventos existentes conservan su categoría. */
    fun eliminarTipo(nombre: String) {
        helper.writableDatabase.delete(EventoDB.TABLA_TIPOS, "nombre = ?", arrayOf(nombre))
    }

    /** Borra todo y guarda los tipos y eventos dados, en una sola transacción (para restaurar). */
    fun reemplazarTodo(tipos: List<String>, eventos: List<Evento>) {
        val db = helper.writableDatabase
        db.beginTransaction()
        try {
            db.delete(EventoDB.TABLA, null, null)
            db.delete(EventoDB.TABLA_TIPOS, null, null)
            tipos.distinct().forEach { nombre ->
                db.insert(EventoDB.TABLA_TIPOS, null, ContentValues().apply { put("nombre", nombre) })
            }
            eventos.forEach { db.insert(EventoDB.TABLA, null, valores(it)) }
            db.setTransactionSuccessful()
        } finally {
            db.endTransaction()
        }
    }

    fun ordenados(lista: List<Evento>): List<Evento> =
        lista.sortedWith(compareBy<Evento>({ it.fechaDate() }, { it.hora }))

    /** Eventos de hoy. */
    fun hoy(): List<Evento> = enRango(0, 0)

    /** Eventos de mañana hasta dentro de [dias] días (sin incluir hoy). */
    fun proximos(dias: Int): List<Evento> = enRango(1, dias)

    private fun enRango(desdeDia: Int, hastaDia: Int): List<Evento> {
        val inicio = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0); set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0); set(Calendar.MILLISECOND, 0)
            add(Calendar.DAY_OF_YEAR, desdeDia)
        }
        val fin = (inicio.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, hastaDia - desdeDia + 1)
        }
        return ordenados(todos().filter {
            val d = it.fechaDate()
            d != null && !d.before(inicio.time) && d.before(fin.time)
        })
    }

    private fun Cursor.texto(col: String): String = getString(getColumnIndexOrThrow(col))

    private fun leer(c: Cursor) = Evento(
        id = c.getInt(c.getColumnIndexOrThrow("id")),
        categoria = c.texto("categoria"),
        fecha = c.texto("fecha"),
        hora = c.texto("hora"),
        descripcion = c.texto("descripcion"),
        status = c.texto("status"),
        ubicacion = c.texto("ubicacion"),
        contacto = c.texto("contacto"),
        recordatorio = c.texto("recordatorio"),
        lat = c.decimal("lat"),
        lon = c.decimal("lon")
    )

    private fun Cursor.decimal(col: String): Double? {
        val i = getColumnIndexOrThrow(col)
        return if (isNull(i)) null else getDouble(i)
    }

    private fun valores(e: Evento) = ContentValues().apply {
        put("categoria", e.categoria)
        put("fecha", e.fecha)
        put("hora", e.hora)
        put("descripcion", e.descripcion)
        put("status", e.status)
        put("ubicacion", e.ubicacion)
        put("contacto", e.contacto)
        put("recordatorio", e.recordatorio)
        if (e.lat != null && e.lon != null) {
            put("lat", e.lat); put("lon", e.lon)
        } else {
            putNull("lat"); putNull("lon")
        }
    }
}
