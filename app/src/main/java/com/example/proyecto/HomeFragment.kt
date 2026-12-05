package com.example.proyecto

import android.os.Bundle
import android.view.View
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.util.Date

class HomeFragment : Fragment(R.layout.fragment_home) {

    private lateinit var adapterhoy: EventoAdapter
    private lateinit var adapterproximos: EventoAdapter
    private lateinit var tvVaciohoy: TextView
    private lateinit var tvTitulohoy: TextView
    private lateinit var tvVacioProx: TextView

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        tvVaciohoy = view.findViewById(R.id.tvVacioHoy)
        tvTitulohoy = view.findViewById(R.id.tvTituloHoy)
        tvVacioProx = view.findViewById(R.id.tvVacioProximo)

        adapterhoy = EventoAdapter(emptyList())
        adapterproximos = EventoAdapter(emptyList())
        view.findViewById<RecyclerView>(R.id.rvHoy).apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = adapterhoy
        }
        view.findViewById<RecyclerView>(R.id.rvProximos).apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = adapterproximos
        }
    }

    override fun onResume() {
        super.onResume()
        val hoy = EventoRepository.hoy()
        adapterhoy.actualizar(hoy)
        tvTitulohoy.text = "Hoy · ${Evento.FORMATO.format(Date())}"
        tvVaciohoy.visibility = if (hoy.isEmpty()) View.VISIBLE else View.GONE

        val Proximos = EventoRepository.proximos(4)
        adapterproximos.actualizar(Proximos)
        tvVacioProx.visibility = if (Proximos.isEmpty()) View.VISIBLE else View.GONE

    }
}
