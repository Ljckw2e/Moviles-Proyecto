package com.example.proyecto

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper

class EventoDB(context: Context) :
    SQLiteOpenHelper(context,"Organizador.db", null,3){
    override fun onCreate(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE $TABLA (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                categoria TEXT NOT NULL,
                fecha TEXT NOT NULL,
                hora TEXT NOT NULL,
                descripcion TEXT NOT NULL,
                status TEXT NOT NULL,
                ubicacion TEXT NOT NULL,
                contacto TEXT NOT NULL,
                recordatorio TEXT NOT NULL,
                lat REAL,
                lon REAL
            )
            """.trimIndent()
        )
        crearTipos(db)
    }

    override fun onUpgrade(db: SQLiteDatabase, oldVersion: Int, newVersion: Int) {
        //  se agrega la tabla de tipos de evento.
        if (oldVersion < 2) crearTipos(db)
        // Versión 3: coordenadas de la ubicación elegida en el mapa.
        if (oldVersion < 3) {
            db.execSQL("ALTER TABLE $TABLA ADD COLUMN lat REAL")
            db.execSQL("ALTER TABLE $TABLA ADD COLUMN lon REAL")
        }
    }

    private fun crearTipos(db: SQLiteDatabase) {
        db.execSQL(
            """
            CREATE TABLE IF NOT EXISTS $TABLA_TIPOS (
                id INTEGER PRIMARY KEY AUTOINCREMENT,
                nombre TEXT NOT NULL UNIQUE
            )
            """.trimIndent()
        )
        TIPOS_INICIALES.forEach { nombre ->
            db.insert(TABLA_TIPOS, null, ContentValues().apply { put("nombre", nombre) })
        }
    }

    companion object {
        const val TABLA = "eventos"
        const val TABLA_TIPOS = "tipos_evento"
        val TIPOS_INICIALES = listOf("Reunión", "Entrega de proyecto", "Práctica", "Examen", "Otro")
    }
}