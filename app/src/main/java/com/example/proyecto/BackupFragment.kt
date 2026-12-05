package com.example.proyecto

import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.ProgressBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.android.material.dialog.MaterialAlertDialogBuilder

/**
 * Respaldo y restauración de todos los eventos (y tipos) en Dropbox o Google Drive.
 * La misma pantalla sirve para las dos opciones del menú; el argumento "restaurar" decide cuál.
 */
class BackupFragment : Fragment(R.layout.fragment_backup) {

    private var restaurar = false
    private var esperandoDropbox = false

    private lateinit var btnDropbox: Button
    private lateinit var btnDrive: Button
    private lateinit var progreso: ProgressBar
    private lateinit var tvEstado: TextView

    // Si Google necesita que el usuario elija cuenta o acepte el permiso, abre esta pantalla.
    private val permisoGoogle =
        registerForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { r ->
            try {
                val resultado = Identity.getAuthorizationClient(requireActivity())
                    .getAuthorizationResultFromIntent(r.data)
                val token = resultado.accessToken
                if (token == null) terminar("No se obtuvo permiso de Google Drive") else conDrive(token)
            } catch (e: Exception) {
                terminar("Se canceló el inicio de sesión de Google")
            }
        }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        restaurar = arguments?.getBoolean("restaurar") ?: false
        val accion = if (restaurar) "Restaurar" else "Respaldar"

        btnDropbox = view.findViewById(R.id.btnDropbox)
        btnDrive = view.findViewById(R.id.btnDrive)
        progreso = view.findViewById(R.id.progresoBackup)
        tvEstado = view.findViewById(R.id.tvEstadoBackup)

        view.findViewById<TextView>(R.id.tvTituloBackup).text =
            if (restaurar) "Restaurar datos desde la nube" else "Respaldar eventos en la nube"
        btnDropbox.text = "$accion con Dropbox"
        btnDrive.text = "$accion con Google Drive"

        btnDropbox.setOnClickListener { confirmar { iniciarDropbox() } }
        btnDrive.setOnClickListener { confirmar { iniciarDrive() } }
    }

    /** Restaurar borra los datos actuales, así que se pide confirmación. */
    private fun confirmar(accion: () -> Unit) {
        if (!restaurar) { accion(); return }
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Restaurar respaldo")
            .setMessage("Los eventos y tipos actuales se reemplazarán por los del respaldo. ¿Continuar?")
            .setPositiveButton("Restaurar") { _, _ -> accion() }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    // ---------- Dropbox ----------

    private fun iniciarDropbox() {
        val ctx = requireContext()
        if (!NubeDropbox.keyConfigurada(ctx)) {
            terminar("Falta poner la App key de Dropbox en app/build.gradle.kts")
            return
        }
        if (NubeDropbox.haySesion(ctx)) {
            conDropbox()
        } else {
            // Se abre Dropbox o el navegador; al regresar, onResume continúa.
            esperandoDropbox = true
            NubeDropbox.iniciarSesion(ctx)
        }
    }

    override fun onResume() {
        super.onResume()
        if (esperandoDropbox) {
            esperandoDropbox = false
            if (NubeDropbox.guardarSesion(requireContext())) conDropbox()
            else terminar("No se inició sesión en Dropbox")
        }
    }

    private fun conDropbox() {
        val ctx = requireContext().applicationContext
        ejecutar("Dropbox",
            subir = { NubeDropbox.subir(ctx, it) },
            bajar = { NubeDropbox.bajar(ctx) })
    }

    // ---------- Google Drive ----------

    private fun iniciarDrive() {
        cargando(true, "Conectando con Google…")
        val solicitud = AuthorizationRequest.builder()
            .setRequestedScopes(listOf(Scope(ALCANCE_DRIVE)))
            .build()
        Identity.getAuthorizationClient(requireActivity())
            .authorize(solicitud)
            .addOnSuccessListener { r ->
                val pendiente = r.pendingIntent
                if (r.hasResolution() && pendiente != null) {
                    permisoGoogle.launch(IntentSenderRequest.Builder(pendiente.intentSender).build())
                } else {
                    val token = r.accessToken
                    if (token == null) terminar("No se obtuvo permiso de Google Drive") else conDrive(token)
                }
            }
            .addOnFailureListener { e ->
                terminar("No se pudo conectar con Google: ${e.message}")
            }
    }

    private fun conDrive(token: String) {
        ejecutar("Google Drive",
            subir = { NubeDrive.subir(token, it) },
            bajar = { NubeDrive.bajar(token) })
    }

    // ---------- Común ----------

    /** Hace el respaldo o la restauración en segundo plano y avisa el resultado. */
    private fun ejecutar(servicio: String, subir: (String) -> Unit, bajar: () -> String?) {
        val ctx = requireContext().applicationContext
        cargando(true, if (restaurar) "Descargando de $servicio…" else "Subiendo a $servicio…")
        Thread {
            val mensaje = try {
                if (restaurar) {
                    val json = bajar()
                    if (json == null) "No hay ningún respaldo en $servicio"
                    else "Se restauraron ${Respaldo.importar(ctx, json)} eventos desde $servicio"
                } else {
                    val total = EventoRepository.todos().size
                    subir(Respaldo.exportar())
                    "Respaldo de $total eventos guardado en $servicio"
                }
            } catch (e: Exception) {
                "Error con $servicio: ${e.message}"
            }
            activity?.runOnUiThread { if (isAdded) terminar(mensaje) }
        }.start()
    }

    private fun cargando(activo: Boolean, texto: String) {
        progreso.visibility = if (activo) View.VISIBLE else View.GONE
        btnDropbox.isEnabled = !activo
        btnDrive.isEnabled = !activo
        tvEstado.text = texto
    }

    private fun terminar(mensaje: String) {
        if (!isAdded) return
        cargando(false, mensaje)
        Toast.makeText(requireContext(), mensaje, Toast.LENGTH_LONG).show()
    }

    companion object {
        private const val ALCANCE_DRIVE = "https://www.googleapis.com/auth/drive.file"
    }
}
