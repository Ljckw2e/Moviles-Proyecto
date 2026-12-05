package com.example.proyecto

import android.app.Activity
import android.app.DatePickerDialog
import android.net.Uri
import android.provider.ContactsContract
import androidx.activity.result.contract.ActivityResultContracts
import android.os.Bundle
import android.text.InputType
import android.view.View
import android.widget.ArrayAdapter
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.TextView
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.button.MaterialButton
import com.google.android.material.button.MaterialButtonToggleGroup
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.MaterialAutoCompleteTextView
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

class ConsultFragment : Fragment(R.layout.fragment_consult) {

    private enum class Modo { DIA, RANGO, MES, ANIO }

    private val todas = "Todas las categorías"
    private val meses:Array<CharSequence> = arrayOf("Enero", "Febrero", "Marzo", "Abril", "Mayo", "Junio",
        "Julio", "Agosto", "Septiembre", "Octubre", "Noviembre", "Diciembre")
    private var modo = Modo.DIA
    private var categoria = todas
    private var fechaIni: Calendar? = null
    private var fechaFin: Calendar? = null

    private lateinit var adapter: EventoAdapter
    private lateinit var btnFecha: MaterialButton
    private lateinit var tvVacio: TextView
    private lateinit var actvCategoria: MaterialAutoCompleteTextView

    // Evento que se está modificando mientras está abierto el selector de contacto o el mapa.
    private var eventoEditando: Evento? = null

    private val cambiarContacto =
        registerForActivityResult(ActivityResultContracts.PickContact()) { uri: Uri? ->
            val ev = eventoEditando ?: return@registerForActivityResult
            eventoEditando = null
            val nombre = uri?.let { nombreDeContacto(it) } ?: return@registerForActivityResult
            ev.contacto = nombre
            guardarCambio(ev, "Contacto actualizado")
        }

    private val cambiarUbicacion =
        registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
            val ev = eventoEditando ?: return@registerForActivityResult
            eventoEditando = null
            val datos = r.data
            if (r.resultCode != Activity.RESULT_OK || datos == null) return@registerForActivityResult
            ev.lat = datos.getDoubleExtra(MapaActivity.EXTRA_LAT, 0.0)
            ev.lon = datos.getDoubleExtra(MapaActivity.EXTRA_LON, 0.0)
            ev.ubicacion = datos.getStringExtra(MapaActivity.EXTRA_DIRECCION) ?: ev.ubicacion
            guardarCambio(ev, "Ubicación actualizada")
        }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val rv = view.findViewById<RecyclerView>(R.id.rvConsulta)
        actvCategoria = view.findViewById<MaterialAutoCompleteTextView>(R.id.actvCategoria)
        val toggle = view.findViewById<MaterialButtonToggleGroup>(R.id.toggleModo)
        val btnLimpiar = view.findViewById<MaterialButton>(R.id.btnLimpiar)
        btnFecha = view.findViewById(R.id.btnFecha)
        tvVacio = view.findViewById(R.id.tvVacio)

        adapter = EventoAdapter(
            emptyList(),
            onClick = { mostrarOpciones(it) },
            onUbicacion = { startActivity(MapaActivity.ver(requireContext(), it)) }
        )
        rv.layoutManager = LinearLayoutManager(requireContext())
        rv.adapter = adapter

        // Filtro por categoría: se llena en cargarCategorias() con los tipos de Configuración
        // Filtro por Día / Rango / Mes / Año
        toggle.addOnButtonCheckedListener { _, checkedId, isChecked ->
            if (isChecked) {
                modo = when (checkedId) {
                    R.id.btnRango -> Modo.RANGO
                    R.id.btnMes -> Modo.MES
                    R.id.btnAnio -> Modo.ANIO
                    else -> Modo.DIA
                }
                fechaIni = null
                fechaFin = null
                aplicarFiltros()
            }
        }
        toggle.check(R.id.btnDia)

        btnFecha.setOnClickListener { alPulsarFecha() }

        btnLimpiar.setOnClickListener {
            categoria = todas
            actvCategoria.setText(todas, false)
            fechaIni = null
            fechaFin = null
            aplicarFiltros()
        }
    }

    override fun onResume() {
        super.onResume()
        // Refresca tipos y lista: pudieron cambiar en Configuración o al dar de alta un evento.
        cargarCategorias()
        aplicarFiltros()
    }
    private fun alPulsarFecha() {
        when (modo) {
            Modo.DIA -> elegirFecha { f ->
                fechaIni = f
                fechaFin = null
                aplicarFiltros()
            }
            Modo.RANGO -> elegirFecha { ini ->
                elegirFecha { fin ->
                    if (fin.before(ini)) { fechaIni = fin; fechaFin = ini } else { fechaIni = ini; fechaFin = fin }
                    aplicarFiltros()
                }
            }
            Modo.MES -> elegirMes()
            Modo.ANIO -> pedirAnio("Año") { anio ->
                fechaIni = Calendar.getInstance().apply { clear(); set(Calendar.YEAR, anio) }
                fechaFin = null
                aplicarFiltros()
            }
        }
    }

    private fun elegirFecha(alElegir: (Calendar) -> Unit) {
        val hoy = Calendar.getInstance()
        DatePickerDialog(requireContext(), { _, y, m, d ->
            alElegir(Calendar.getInstance().apply { clear(); set(y, m, d) })
        }, hoy.get(Calendar.YEAR), hoy.get(Calendar.MONTH), hoy.get(Calendar.DAY_OF_MONTH)).show()
    }


    /** Primero el mes (lista) y después el año (caja numérica). */
    private fun elegirMes() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Elige el mes")
            .setItems(meses) { _, mes ->
                pedirAnio("Año de ${meses[mes]}") { anio ->
                    fechaIni = Calendar.getInstance().apply { clear(); set(anio, mes, 1) }
                    fechaFin = null
                    aplicarFiltros()
                }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun pedirAnio(titulo: String, alElegir: (Int) -> Unit) {
        val input = EditText(requireContext()).apply {
            inputType = InputType.TYPE_CLASS_NUMBER
            hint = "Ej. 2026"
            setText(Calendar.getInstance().get(Calendar.YEAR).toString())
        }
        val contenedor = FrameLayout(requireContext()).apply {
            val margen = (20 * resources.displayMetrics.density).toInt()
            setPadding(margen, 0, margen, 0)
            addView(input)
        }
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(titulo)
            .setView(contenedor)
            .setPositiveButton("Aceptar") { _, _ ->
                val anio = input.text.toString().toIntOrNull()
                if (anio == null || anio !in 1900..2100) {
                    Toast.makeText(requireContext(), "Escribe un año válido (1900-2100)", Toast.LENGTH_SHORT).show()
                    return@setPositiveButton
                }
                alElegir(anio)
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun cargarCategorias() {
        val opciones = listOf(todas) + EventoRepository.tipos()
        actvCategoria.setAdapter(ArrayAdapter(requireContext(), android.R.layout.simple_list_item_1, opciones))
        if (categoria !in opciones) categoria = todas
        actvCategoria.setText(categoria, false)
        actvCategoria.setOnItemClickListener { _, _, pos, _ ->
            categoria = opciones[pos]
            aplicarFiltros()
        }
    }

    private fun aplicarFiltros() {
        var lista: List<Evento> = EventoRepository.todos()
        if (categoria != todas) lista = lista.filter { it.categoria == categoria }

        val ini = fechaIni
        if (ini != null) {
            lista = lista.filter { ev ->
                val d = ev.fechaDate() ?: return@filter false
                val c = Calendar.getInstance().apply { time = d }
                when (modo) {
                    Modo.DIA -> c.get(Calendar.YEAR) == ini.get(Calendar.YEAR) &&
                            c.get(Calendar.DAY_OF_YEAR) == ini.get(Calendar.DAY_OF_YEAR)
                    Modo.RANGO -> {
                        val fin = fechaFin ?: ini
                        !d.before(ini.time) && !d.after(fin.time)
                    }
                    Modo.MES -> c.get(Calendar.YEAR) == ini.get(Calendar.YEAR) &&
                            c.get(Calendar.MONTH) == ini.get(Calendar.MONTH)
                    Modo.ANIO -> c.get(Calendar.YEAR) == ini.get(Calendar.YEAR)
                }
            }
        }

        val resultado = EventoRepository.ordenados(lista)
        adapter.actualizar(resultado)
        tvVacio.visibility = if (resultado.isEmpty()) View.VISIBLE else View.GONE
        btnFecha.text = textoFecha()
    }

    private fun textoFecha(): String {
        val ini = fechaIni ?: return "Seleccionar fecha"
        return when (modo) {
            Modo.DIA -> Evento.FORMATO.format(ini.time)
            Modo.RANGO -> Evento.FORMATO.format(ini.time) + " – " + Evento.FORMATO.format((fechaFin ?: ini).time)
            Modo.MES -> SimpleDateFormat("MMMM yyyy", Locale.forLanguageTag("es-MX")).format(ini.time)
            Modo.ANIO -> ini.get(Calendar.YEAR).toString()
        }
    }

    /** Al tocar un evento: modificar estatus, contacto o ubicación, o eliminarlo. */
    private fun mostrarOpciones(ev: Evento) {
        val opciones = arrayOf("Cambiar estatus", "Cambiar contacto", "Cambiar ubicación", "Eliminar evento")
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("${ev.categoria} · ${ev.fecha} ${ev.hora}")
            .setItems(opciones) { _, which ->
                when (which) {
                    0 -> mostrarDialogoEstatus(ev)
                    1 -> { eventoEditando = ev; cambiarContacto.launch(null) }
                    2 -> { eventoEditando = ev; cambiarUbicacion.launch(MapaActivity.elegir(requireContext(), ev)) }
                    3 -> confirmarEliminar(ev)
                }
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun mostrarDialogoEstatus(ev: Evento) {
        val opciones = arrayOf("Pendiente", "Aplazado", "Realizado")
        var elegido = opciones.indexOf(ev.status).coerceAtLeast(0)
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Elige el estatus")
            .setSingleChoiceItems(opciones, elegido) { _, which -> elegido = which }
            .setPositiveButton("Actualizar") { _, _ ->
                ev.status = opciones[elegido]
                guardarCambio(ev, "Estatus actualizado")
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    private fun confirmarEliminar(ev: Evento) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Eliminar evento")
            .setMessage("¿Eliminar \"${ev.descripcion}\" del ${ev.fecha}?")
            .setPositiveButton("Eliminar") { _, _ ->
                EventoRepository.eliminar(ev)
                Recordatorios.cancelar(requireContext(), ev.id)
                aplicarFiltros()
                Toast.makeText(requireContext(), "Evento eliminado", Toast.LENGTH_SHORT).show()
            }
            .setNegativeButton("Cancelar", null)
            .show()
    }

    /** Guarda el evento modificado y reprograma su recordatorio con los datos nuevos. */
    private fun guardarCambio(ev: Evento, mensaje: String) {
        EventoRepository.actualizar(ev)
        Recordatorios.programar(requireContext(), ev)
        // onResume vuelve a filtrar al regresar del selector; aquí cubre el caso del diálogo.
        if (isResumed) aplicarFiltros()
        Toast.makeText(requireContext(), mensaje, Toast.LENGTH_SHORT).show()
    }

    private fun nombreDeContacto(uri: Uri): String? =
        requireContext().contentResolver
            .query(uri, arrayOf(ContactsContract.Contacts.DISPLAY_NAME), null, null, null)
            ?.use { c -> if (c.moveToFirst()) c.getString(0) else null }
}
