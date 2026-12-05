package com.example.proyecto

import android.content.Context
import com.dropbox.core.DbxRequestConfig
import com.dropbox.core.android.Auth
import com.dropbox.core.oauth.DbxCredential
import com.dropbox.core.v2.DbxClientV2
import com.dropbox.core.v2.files.DownloadErrorException
import com.dropbox.core.v2.files.WriteMode
import java.io.ByteArrayOutputStream

/**
 * Subir y bajar el respaldo con el SDK oficial de Dropbox.
 * El archivo queda en la carpeta de la app: Dropbox/Aplicaciones/<nombre de tu app>/.
 */
object NubeDropbox {
    private const val PREFS = "dropbox"
    private const val CLAVE_CREDENCIAL = "credencial"
    private const val RUTA = "/" + Respaldo.NOMBRE_ARCHIVO

    private val config = DbxRequestConfig.newBuilder("OrganizadorEventos/1.0").build()

    fun appKey(context: Context) = context.getString(R.string.dropbox_app_key)

    fun keyConfigurada(context: Context) = !appKey(context).startsWith("PEGA_AQUI")

    /** Abre la app de Dropbox o el navegador para iniciar sesión. Al volver, llamar a guardarSesion(). */
    fun iniciarSesion(context: Context) {
        Auth.startOAuth2PKCE(
            context, appKey(context), config,
            listOf("files.content.write", "files.content.read")
        )
    }

    /** Guarda la sesión que dejó el inicio de sesión (si lo hubo). Devuelve true si hay sesión. */
    fun guardarSesion(context: Context): Boolean {
        Auth.getDbxCredential()?.let { cred ->
            context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
                .putString(CLAVE_CREDENCIAL, DbxCredential.Writer.writeToString(cred))
                .apply()
        }
        return credencial(context) != null
    }

    fun haySesion(context: Context) = credencial(context) != null

    private fun credencial(context: Context): DbxCredential? {
        val texto = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
            .getString(CLAVE_CREDENCIAL, null) ?: return null
        return try {
            DbxCredential.Reader.readFully(texto)
        } catch (e: Exception) {
            null
        }
    }

    private fun cliente(context: Context): DbxClientV2 {
        val cred = credencial(context) ?: throw IllegalStateException("Primero inicia sesión en Dropbox")
        // El SDK renueva solo el token vencido con el refresh token guardado.
        return DbxClientV2(config, cred)
    }

    /** Llamar fuera del hilo principal. */
    fun subir(context: Context, contenido: String) {
        contenido.byteInputStream(Charsets.UTF_8).use { entrada ->
            cliente(context).files().uploadBuilder(RUTA)
                .withMode(WriteMode.OVERWRITE)
                .uploadAndFinish(entrada)
        }
    }

    /** Llamar fuera del hilo principal. Devuelve null si no hay respaldo en Dropbox. */
    fun bajar(context: Context): String? {
        val salida = ByteArrayOutputStream()
        return try {
            cliente(context).files().download(RUTA).download(salida)
            salida.toString("UTF-8")
        } catch (e: DownloadErrorException) {
            if (e.errorValue.isPath && e.errorValue.pathValue.isNotFound) null else throw e
        }
    }
}
