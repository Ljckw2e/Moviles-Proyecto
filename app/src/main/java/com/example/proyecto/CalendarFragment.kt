package com.example.proyecto

import android.os.Bundle
import android.view.View
import android.widget.CalendarView
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.util.Date
import java.util.Locale

class CalendarFragment : Fragment(R.layout.fragment_calendar) {

    private lateinit var adapter: EventoAdapter
    private lateinit var Calendar:CalendarView
    private lateinit var tvVacio: TextView
    private var fechaSeleccionada = ""

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        Calendar = view.findViewById<CalendarView>(R.id.calendarView)
        val rv = view.findViewById<RecyclerView>(R.id.rvEventosDia)
        tvVacio = view.findViewById(R.id.tvVacio)

        adapter = EventoAdapter(
            emptyList(),
            onUbicacion = { startActivity(MapaActivity.ver(requireContext(), it)) }
        )
        rv.layoutManager = LinearLayoutManager(requireContext())
        rv.adapter = adapter

        fechaSeleccionada = Evento.FORMATO.format(Date(Calendar.date))
        Calendar.setOnDateChangeListener { _, y, m, d ->
            fechaSeleccionada = String.format(Locale.getDefault(), "%02d/%02d/%04d", d, m + 1, y)
            mostrarDia()
        }
    }

    override fun onResume() {
        super.onResume()
        mostrarDia()
    }

    private fun mostrarDia() {
        val lista = EventoRepository.ordenados(
            EventoRepository.todos().filter { it.fecha == fechaSeleccionada }
        )
        adapter.actualizar(lista)
        tvVacio.visibility = if (lista.isEmpty()) View.VISIBLE else View.GONE
    }
}
