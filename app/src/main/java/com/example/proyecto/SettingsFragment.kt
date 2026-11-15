package com.example.proyecto

import android.os.Bundle
import android.view.View
import android.widget.Button
import androidx.fragment.app.Fragment
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText

class SettingsFragment : Fragment(R.layout.fragment_settings) {


    private lateinit var grupo: ChipGroup

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        grupo = view.findViewById(R.id.chipGroupTipos)
        val etNuevo = view.findViewById<TextInputEditText>(R.id.etNuevoTipo)
        val btnAgregar = view.findViewById<Button>(R.id.btnAgregarTipo)

        btnAgregar.setOnClickListener {
            val nombre = etNuevo.text.toString().trim()
            if (nombre.isEmpty()) {
                etNuevo.error = "Escribe un nombre"
                return@setOnClickListener
            }
            if (!EventoRepository.agregarTipo(nombre)) {
                etNuevo.error = "Ese tipo ya existe"
                return@setOnClickListener
            }
            etNuevo.text?.clear()
            cargarTipos()
        }
    }

    override fun onResume() {
        super.onResume()
        cargarTipos()
    }

    private fun cargarTipos() {
        grupo.removeAllViews()
        EventoRepository.tipos().forEach { agregarChip(it) }
    }

    private fun agregarChip(nombre: String) {
        val chip = Chip(requireContext()).apply {
            text = nombre
            isCloseIconVisible = true
            setOnCloseIconClickListener { confirmarEliminar(nombre) }
        }
        grupo.addView(chip)
    }
    private fun confirmarEliminar(nombre: String) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Eliminar tipo")
            .setMessage("¿Quitar \"$nombre\"? Los eventos que ya tienen este tipo lo conservan.")
            .setPositiveButton("Eliminar") { _, _ ->
                EventoRepository.eliminarTipo(nombre)
                cargarTipos()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

}
