package com.example.proyecto

import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/**
 * Subir y bajar el respaldo con la API REST de Google Drive v3.
 * Recibe el token de acceso que da el inicio de sesión de Google (permiso drive.file:
 * la app solo ve los archivos que ella misma creó). Llamar fuera del hilo principal.
 */
object NubeDrive {
    private const val API = "https://www.googleapis.com/drive/v3/files"
    private const val API_SUBIDA = "https://www.googleapis.com/upload/drive/v3/files"

    /** Sube el respaldo; si ya existe, lo sobrescribe. */
    fun subir(token: String, contenido: String) {
        val id = buscarId(token)
        if (id == null) {
            // Archivo nuevo: metadatos (nombre) + contenido en una petición multipart.
            val limite = "limite_respaldo_organizador"
            val cuerpo = buildString {
                append("--$limite\r\n")
                append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
                append(JSONObject().put("name", Respaldo.NOMBRE_ARCHIVO).toString())
                append("\r\n--$limite\r\n")
                append("Content-Type: application/json\r\n\r\n")
                append(contenido)
                append("\r\n--$limite--")
            }
            peticion(
                "$API_SUBIDA?uploadType=multipart", "POST", token,
                "multipart/related; boundary=$limite", cuerpo
            )
        } else {
            // Archivo existente: se reemplaza su contenido. HttpURLConnection no soporta
            // PATCH, así que se usa POST con el encabezado que Google acepta para eso.
            peticion(
                "$API_SUBIDA/$id?uploadType=media", "POST", token,
                "application/json", contenido, metodoReal = "PATCH"
            )
        }
    }

    /** Descarga el respaldo; null si no hay ninguno en Drive. */
    fun bajar(token: String): String? {
        val id = buscarId(token) ?: return null
        return peticion("$API/$id?alt=media", "GET", token)
    }

    private fun buscarId(token: String): String? {
        val q = URLEncoder.encode("name = '${Respaldo.NOMBRE_ARCHIVO}' and trashed = false", "UTF-8")
        val r = peticion(
            "$API?q=$q&fields=files(id)&orderBy=modifiedTime%20desc&spaces=drive", "GET", token
        )
        val archivos = JSONObject(r).getJSONArray("files")
        return if (archivos.length() > 0) archivos.getJSONObject(0).getString("id") else null
    }

    private fun peticion(
        url: String, metodo: String, token: String,
        tipo: String? = null, cuerpo: String? = null, metodoReal: String? = null
    ): String {
        val con = URL(url).openConnection() as HttpURLConnection
        try {
            con.requestMethod = metodo
            con.connectTimeout = 15000
            con.readTimeout = 30000
            con.setRequestProperty("Authorization", "Bearer $token")
            metodoReal?.let { con.setRequestProperty("X-HTTP-Method-Override", it) }
            if (cuerpo != null) {
                con.doOutput = true
                con.setRequestProperty("Content-Type", tipo)
                con.outputStream.use { it.write(cuerpo.toByteArray(Charsets.UTF_8)) }
            }
            val codigo = con.responseCode
            if (codigo !in 200..299) {
                val error = con.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                throw IllegalStateException("Google Drive respondió $codigo: ${error.take(300)}")
            }
            return con.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } finally {
            con.disconnect()
        }
    }
}
