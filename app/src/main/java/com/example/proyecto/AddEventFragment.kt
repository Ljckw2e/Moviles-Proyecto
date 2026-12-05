package com.example.proyecto

import android.app.Activity
import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.net.Uri
import android.os.Bundle
import android.provider.ContactsContract
import android.view.View
import android.widget.ArrayAdapter
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.fragment.app.Fragment
import androidx.navigation.NavOptions
import androidx.navigation.fragment.findNavController
import com.google.android.material.button.MaterialButton
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.android.material.textfield.MaterialAutoCompleteTextView
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import java.util.Calendar
import java.util.Locale

class AddEventFragment : Fragment(R.layout.fragment_add_event) {

    private var chipsCategoria: ChipGroup? = null
    private var etContacto: TextInputEditText? = null
    private var tilContacto: TextInputLayout? = null
    private var etUbicacionRef: TextInputEditText? = null

    // Punto elegido en el mapa y el texto que se puso con él.
    private var latElegida: Double? = null
    private var lonElegida: Double? = null
    private var textoDelMapa: String? = null

    private val seleccionarUbicacion =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
            val datos = r.data ?: return@registerForActivityResult
            if (r.resultCode != Activity.RESULT_OK) return@registerForActivityResult
            latElegida = datos.getDoubleExtra(MapaActivity.EXTRA_LAT, 0.0)
            lonElegida = datos.getDoubleExtra(MapaActivity.EXTRA_LON, 0.0)
            textoDelMapa = datos.getStringExtra(MapaActivity.EXTRA_DIRECCION)
            etUbicacionRef?.setText(textoDelMapa)
        }

    // Abre la lista de contactos del celular. El selector entrega acceso temporal
    // de lectura al contacto elegido, por eso no hace falta pedir READ_CONTACTS.
    private val seleccionarContacto =
        registerForActivityResult(ActivityResultContracts.PickContact()) { uri: Uri? ->
            val nombre = uri?.let { nombreDeContacto(it) } ?: return@registerForActivityResult
            etContacto?.setText(nombre)
            tilContacto?.error = null
        }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        chipsCategoria = view.findViewById(R.id.chipGroupCategoria)
        val chipsRecordatorio = view.findViewById<ChipGroup>(R.id.chipGroupRecordatorio)
        val tilDescripcion = view.findViewById<TextInputLayout>(R.id.tilDescripcion)
        val tilFecha = view.findViewById<TextInputLayout>(R.id.tilFecha)
        val tilHora = view.findViewById<TextInputLayout>(R.id.tilHora)
        val tilUbicacion = view.findViewById<TextInputLayout>(R.id.tilUbicacion)
        val etDescripcion = view.findViewById<TextInputEditText>(R.id.etDescripcion)
        val etFecha = view.findViewById<TextInputEditText>(R.id.etFecha)
        val etHora = view.findViewById<TextInputEditText>(R.id.etHora)
        val etUbicacion = view.findViewById<TextInputEditText>(R.id.etUbicacion)
        val actvStatus = view.findViewById<MaterialAutoCompleteTextView>(R.id.actvStatus)
        val btnGuardar = view.findViewById<MaterialButton>(R.id.btnGuardar)
        val etCont = view.findViewById<TextInputEditText>(R.id.etContacto)
        val tilCont = view.findViewById<TextInputLayout>(R.id.tilContacto)
        etContacto = etCont
        tilContacto = tilCont

        val estatus = listOf("Pendiente", "Realizado", "Aplazado")
        actvStatus.setAdapter(ArrayAdapter(requireContext(), android.R.layout.simple_list_item_1, estatus))
        actvStatus.setText(estatus[0], false)

        etFecha.setOnClickListener { mostrarDatePicker(etFecha) }
        etHora.setOnClickListener { mostrarTimePicker(etHora) }

        val abrirContactos = { seleccionarContacto.launch(null) }
        etCont.setOnClickListener { abrirContactos() }
        tilCont.setEndIconOnClickListener { abrirContactos() }

        etUbicacionRef = etUbicacion
        tilUbicacion.setEndIconOnClickListener {
            seleccionarUbicacion.launch(
                MapaActivity.elegir(requireContext()).putExtra(
                    MapaActivity.EXTRA_DIRECCION, etUbicacion.text.toString().trim()
                )
            )
        }

        btnGuardar.setOnClickListener {
            var valido = true

            if (etDescripcion.text.isNullOrBlank()) {
                tilDescripcion.error = "Escribe una descripción"; valido = false
            } else tilDescripcion.error = null

            if (etFecha.text.isNullOrBlank()) {
                tilFecha.error = "Elige la fecha"; valido = false
            } else tilFecha.error = null

            if (etHora.text.isNullOrBlank()) {
                tilHora.error = "Elige la hora"; valido = false
            } else tilHora.error = null

            if (etCont.text.isNullOrBlank()) {
                tilCont.error = "Elige un contacto"; valido = false
            } else tilCont.error = null

            val grupo = chipsCategoria
            val categoria = grupo?.findViewById<Chip>(grupo.checkedChipId)?.text?.toString()
            if (categoria == null) {
                Toast.makeText(requireContext(), "Agrega un tipo de evento en Configuración", Toast.LENGTH_LONG).show()
                valido = false
            }

            if (!valido) return@setOnClickListener

            val recordatorio = chipsRecordatorio.findViewById<Chip>(chipsRecordatorio.checkedChipId)
                ?.text?.toString() ?: "Sin recordatorio"

            val nuevo = Evento(
                0, categoria!!,
                etFecha.text.toString(), etHora.text.toString(),
                etDescripcion.text.toString().trim(),
                actvStatus.text.toString(),
                etUbicacion.text.toString().trim(),
                etCont.text.toString().trim(),
                recordatorio,
                // Si el usuario cambió a mano el texto del mapa, las coordenadas ya no aplican.
                lat = if (etUbicacion.text.toString() == textoDelMapa) latElegida else null,
                lon = if (etUbicacion.text.toString() == textoDelMapa) lonElegida else null
            )
            val id = EventoRepository.insertar(nuevo)
            if (id > 0) Recordatorios.programar(requireContext(), nuevo.copy(id = id))
            Toast.makeText(requireContext(), "Evento guardado", Toast.LENGTH_SHORT).show()

            val opciones = NavOptions.Builder().setPopUpTo(R.id.bottom_home, true).build()
            findNavController().navigate(R.id.bottom_home, null, opciones)
        }
    }

    override fun onResume() {
        super.onResume()
        cargarCategorias()
    }

    /** Las categorías vienen de Configuración; se conserva la elegida si sigue existiendo. */
    private fun cargarCategorias() {
        val grupo = chipsCategoria ?: return
        val previa = grupo.findViewById<Chip>(grupo.checkedChipId)?.text?.toString()
        val tipos = EventoRepository.tipos()
        val seleccion = previa ?: tipos.firstOrNull()
        grupo.removeAllViews()
        tipos.forEach { nombre ->
            grupo.addView(Chip(requireContext()).apply {
                text = nombre
                isCheckable = true
                isChecked = nombre == seleccion
            })
        }
    }

    override fun onDestroyView() {
        chipsCategoria = null
        etContacto = null
        tilContacto = null
        etUbicacionRef = null
        super.onDestroyView()
    }

    private fun nombreDeContacto(uri: Uri): String? =
        requireContext().contentResolver
            .query(uri, arrayOf(ContactsContract.Contacts.DISPLAY_NAME), null, null, null)
            ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }

    private fun mostrarDatePicker(editText: TextInputEditText) {
        val c = Calendar.getInstance()
        DatePickerDialog(requireContext(), { _, year, month, day ->
            editText.setText(String.format(Locale.getDefault(), "%02d/%02d/%04d", day, month + 1, year))
        }, c.get(Calendar.YEAR), c.get(Calendar.MONTH), c.get(Calendar.DAY_OF_MONTH)).show()
    }

    private fun mostrarTimePicker(editText: TextInputEditText) {
        val c = Calendar.getInstance()
        TimePickerDialog(requireContext(), { _, hour, minute ->
            editText.setText(String.format(Locale.getDefault(), "%02d:%02d", hour, minute))
        }, c.get(Calendar.HOUR_OF_DAY), c.get(Calendar.MINUTE), true).show()
    }
}
