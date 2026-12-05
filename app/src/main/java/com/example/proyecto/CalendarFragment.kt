package com.example.proyecto

import android.graphics.Color
import android.graphics.Typeface
import android.os.Bundle
import android.view.Gravity
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.LinearLayout
import android.widget.TextView
import androidx.fragment.app.Fragment
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

/**
 * Calendario mensual hecho a mano (cuadrícula de 7 columnas) para poder marcar
 * con un punto los días que tienen eventos; el CalendarView de Android no lo permite.
 * Al tocar un día se muestran sus eventos debajo.
 */
class CalendarFragment : Fragment(R.layout.fragment_calendar) {

    private lateinit var adapterEventos: EventoAdapter
    private lateinit var adapterDias: DiasAdapter
    private lateinit var tvMes: TextView
    private lateinit var tvVacio: TextView
    private lateinit var tvDiaSeleccionado: TextView

    /** Primer día del mes que se está viendo. */
    private val mesVisible = Calendar.getInstance().apply {
        set(Calendar.DAY_OF_MONTH, 1)
    }
    private var fechaSeleccionada = Evento.FORMATO.format(Calendar.getInstance().time)

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        tvMes = view.findViewById(R.id.tvMes)
        tvVacio = view.findViewById(R.id.tvVacio)
        tvDiaSeleccionado = view.findViewById(R.id.tvDiaSeleccionado)

        // Nombres de los días de la semana
        val filaSemana = view.findViewById<LinearLayout>(R.id.filaSemana)
        listOf("D", "L", "M", "M", "J", "V", "S").forEach { letra ->
            filaSemana.addView(TextView(requireContext()).apply {
                text = letra
                gravity = Gravity.CENTER
                setTypeface(typeface, Typeface.BOLD)
                layoutParams = LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f)
            })
        }

        adapterDias = DiasAdapter { fecha ->
            fechaSeleccionada = fecha
            adapterDias.seleccionada = fecha
            adapterDias.notifyDataSetChanged()
            mostrarDia()
        }
        view.findViewById<RecyclerView>(R.id.rvDiasMes).apply {
            layoutManager = GridLayoutManager(requireContext(), 7)
            adapter = adapterDias
        }

        adapterEventos = EventoAdapter(
            emptyList(),
            onUbicacion = { startActivity(MapaActivity.ver(requireContext(), it)) }
        )
        view.findViewById<RecyclerView>(R.id.rvEventosDia).apply {
            layoutManager = LinearLayoutManager(requireContext())
            adapter = adapterEventos
        }

        view.findViewById<ImageButton>(R.id.btnMesAnterior).setOnClickListener {
            mesVisible.add(Calendar.MONTH, -1); mostrarMes()
        }
        view.findViewById<ImageButton>(R.id.btnMesSiguiente).setOnClickListener {
            mesVisible.add(Calendar.MONTH, 1); mostrarMes()
        }
    }

    override fun onResume() {
        super.onResume()
        // Los eventos pudieron cambiar en otra pantalla.
        mostrarMes()
        mostrarDia()
    }

    private fun mostrarMes() {
        val titulo = SimpleDateFormat("MMMM yyyy", Locale.forLanguageTag("es-MX")).format(mesVisible.time)
        tvMes.text = titulo.replaceFirstChar { it.uppercase() }

        // Días del mes que tienen al menos un evento.
        val conEventos = EventoRepository.todos().map { it.fecha }.toSet()

        val celdas = mutableListOf<String?>()
        val vacias = mesVisible.get(Calendar.DAY_OF_WEEK) - Calendar.SUNDAY
        repeat(vacias) { celdas.add(null) }
        val c = mesVisible.clone() as Calendar
        val diasMes = c.getActualMaximum(Calendar.DAY_OF_MONTH)
        for (d in 1..diasMes) {
            c.set(Calendar.DAY_OF_MONTH, d)
            celdas.add(Evento.FORMATO.format(c.time))
        }

        adapterDias.dias = celdas
        adapterDias.conEventos = conEventos
        adapterDias.seleccionada = fechaSeleccionada
        adapterDias.hoy = Evento.FORMATO.format(Calendar.getInstance().time)
        adapterDias.notifyDataSetChanged()
    }

    private fun mostrarDia() {
        val lista = EventoRepository.ordenados(
            EventoRepository.todos().filter { it.fecha == fechaSeleccionada }
        )
        adapterEventos.actualizar(lista)
        tvDiaSeleccionado.text = "Eventos del $fechaSeleccionada"
        tvVacio.visibility = if (lista.isEmpty()) View.VISIBLE else View.GONE
    }

    /** Celdas del mes: null = espacio vacío antes del día 1; si no, la fecha "dd/MM/yyyy". */
    private class DiasAdapter(
        private val alTocar: (String) -> Unit
    ) : RecyclerView.Adapter<DiasAdapter.VH>() {

        var dias: List<String?> = emptyList()
        var conEventos: Set<String> = emptySet()
        var seleccionada = ""
        var hoy = ""

        class VH(v: View) : RecyclerView.ViewHolder(v) {
            val numero: TextView = v.findViewById(R.id.tvNumeroDia)
            val punto: View = v.findViewById(R.id.puntoEvento)
        }

        override fun onCreateViewHolder(parent: ViewGroup, viewType: Int) = VH(
            LayoutInflater.from(parent.context).inflate(R.layout.item_dia, parent, false)
        )

        override fun getItemCount() = dias.size

        override fun onBindViewHolder(holder: VH, position: Int) {
            val fecha = dias[position]
            if (fecha == null) {
                holder.numero.text = ""
                holder.numero.background = null
                holder.punto.visibility = View.INVISIBLE
                holder.itemView.setOnClickListener(null)
                holder.itemView.isClickable = false
                return
            }
            holder.numero.text = fecha.substring(0, 2).trimStart('0')
            holder.punto.visibility = if (fecha in conEventos) View.VISIBLE else View.INVISIBLE

            when (fecha) {
                seleccionada -> {
                    holder.numero.setBackgroundResource(R.drawable.fondo_dia_seleccionado)
                    holder.numero.setTextColor(Color.WHITE)
                }
                hoy -> {
                    holder.numero.setBackgroundResource(R.drawable.fondo_dia_hoy)
                    holder.numero.setTextColor(colorTexto(holder))
                }
                else -> {
                    holder.numero.background = null
                    holder.numero.setTextColor(colorTexto(holder))
                }
            }
            holder.itemView.setOnClickListener { alTocar(fecha) }
        }

        /** Color de texto del tema (sirve en modo claro y oscuro). */
        private fun colorTexto(holder: VH): Int {
            val ta = holder.itemView.context.obtainStyledAttributes(intArrayOf(android.R.attr.textColorPrimary))
            val color = ta.getColor(0, Color.BLACK)
            ta.recycle()
            return color
        }
    }
}
