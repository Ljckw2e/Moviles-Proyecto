package com.example.proyecto

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.location.Address
import android.location.Geocoder
import android.os.Bundle
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import com.google.android.material.appbar.MaterialToolbar
import com.google.android.material.button.MaterialButton
import com.google.android.material.textfield.TextInputEditText
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.util.MapTileIndex
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import java.util.Locale

/**
 * Mapa de OpenStreetMap (osmdroid, no necesita clave).
 * - Modo elegir: el usuario toca el mapa o busca una dirección y confirma.
 *   Devuelve la dirección completa y las coordenadas.
 * - Modo ver: muestra dónde será el evento.
 */
class MapaActivity : AppCompatActivity() {

    private lateinit var mapa: MapView
    private lateinit var tvDireccion: TextView
    private lateinit var btnConfirmar: MaterialButton
    private var marcador: Marker? = null

    private var puntoElegido: GeoPoint? = null
    private var direccionElegida: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Identificación de la app ante el servidor de mosaicos.
        Configuration.getInstance().userAgentValue = "OrganizadorEventos/1.0 (Android; proyecto escolar)"
        setContentView(R.layout.activity_mapa)

        val soloVer = intent.getBooleanExtra(EXTRA_SOLO_VER, false)
        val toolbar = findViewById<MaterialToolbar>(R.id.toolbarMapa)
        toolbar.title = if (soloVer) "Ubicación del evento" else "Elegir ubicación"
        toolbar.setNavigationOnClickListener { finish() }

        mapa = findViewById(R.id.mapView)
        tvDireccion = findViewById(R.id.tvDireccion)
        btnConfirmar = findViewById(R.id.btnConfirmar)
        // Mosaicos de Esri (World Street Map), gratis y sin clave. El servidor oficial de
        // OpenStreetMap bloquea las apps ("Access blocked") y CARTO ahora pide clave.
        mapa.setTileSource(MOSAICOS_ESRI)
        mapa.setMultiTouchControls(true)
        mapa.controller.setZoom(5.0)
        mapa.controller.setCenter(CENTRO_MEXICO)

        val lat = intent.getDoubleExtra(EXTRA_LAT, Double.NaN)
        val lon = intent.getDoubleExtra(EXTRA_LON, Double.NaN)
        val direccion = intent.getStringExtra(EXTRA_DIRECCION).orEmpty()

        if (!lat.isNaN() && !lon.isNaN()) {
            colocarMarcador(GeoPoint(lat, lon), direccion.ifBlank { null })
            mapa.controller.setZoom(17.0)
        } else if (direccion.isNotBlank()) {
            // Evento sin coordenadas guardadas: se busca su dirección.
            buscar(direccion)
        }

        if (soloVer) {
            findViewById<View>(R.id.filaBuscar).visibility = View.GONE
            btnConfirmar.visibility = View.GONE
            return
        }

        // Toque en el mapa = elegir ese punto.
        mapa.overlays.add(0, MapEventsOverlay(object : MapEventsReceiver {
            override fun singleTapConfirmedHelper(p: GeoPoint): Boolean {
                colocarMarcador(p, null)
                return true
            }

            override fun longPressHelper(p: GeoPoint): Boolean = false
        }))

        val etBuscar = findViewById<TextInputEditText>(R.id.etBuscar)
        val accionBuscar = {
            val texto = etBuscar.text.toString().trim()
            if (texto.isNotEmpty()) {
                ocultarTeclado(etBuscar)
                buscar(texto)
            }
        }
        findViewById<MaterialButton>(R.id.btnBuscar).setOnClickListener { accionBuscar() }
        etBuscar.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) { accionBuscar(); true } else false
        }

        btnConfirmar.setOnClickListener {
            val p = puntoElegido ?: return@setOnClickListener
            setResult(Activity.RESULT_OK, Intent()
                .putExtra(EXTRA_LAT, p.latitude)
                .putExtra(EXTRA_LON, p.longitude)
                .putExtra(EXTRA_DIRECCION, direccionElegida ?: coordenadasTexto(p)))
            finish()
        }
    }

    /** Pone el marcador; si no se conoce la dirección, la obtiene del punto (geocodificación inversa). */
    private fun colocarMarcador(p: GeoPoint, direccion: String?) {
        puntoElegido = p
        val m = marcador ?: Marker(mapa).also {
            it.setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            mapa.overlays.add(it)
            marcador = it
        }
        m.position = p
        mapa.controller.animateTo(p)
        mapa.invalidate()

        if (direccion != null) {
            mostrarDireccion(direccion)
            return
        }
        tvDireccion.text = "Buscando dirección…"
        btnConfirmar.isEnabled = false
        enSegundoPlano({ direccionDe(p) }) { texto ->
            // Si el usuario ya tocó otro punto, se ignora este resultado.
            if (puntoElegido == p) mostrarDireccion(texto ?: coordenadasTexto(p))
        }
    }

    private fun mostrarDireccion(texto: String) {
        direccionElegida = texto
        marcador?.title = texto
        tvDireccion.text = texto
        btnConfirmar.isEnabled = true
    }

    /** Busca un lugar por texto y lo marca en el mapa. */
    private fun buscar(texto: String) {
        tvDireccion.text = "Buscando \"$texto\"…"
        enSegundoPlano({
            try {
                @Suppress("DEPRECATION")
                Geocoder(this, Locale.getDefault()).getFromLocationName(texto, 1)?.firstOrNull()
            } catch (e: Exception) {
                null
            }
        }) { a ->
            if (a == null) {
                tvDireccion.text = "No se encontró \"$texto\". Toca el mapa para elegir el lugar."
                Toast.makeText(this, "No se encontró la dirección", Toast.LENGTH_SHORT).show()
            } else {
                mapa.controller.setZoom(17.0)
                colocarMarcador(GeoPoint(a.latitude, a.longitude), textoDe(a))
            }
        }
    }

    private fun direccionDe(p: GeoPoint): String? = try {
        @Suppress("DEPRECATION")
        Geocoder(this, Locale.getDefault())
            .getFromLocation(p.latitude, p.longitude, 1)?.firstOrNull()?.let { textoDe(it) }
    } catch (e: Exception) {
        null // Sin internet o sin servicio de geocodificación en el celular.
    }

    private fun textoDe(a: Address): String =
        (0..a.maxAddressLineIndex).mapNotNull { a.getAddressLine(it) }.joinToString(", ")
            .ifBlank { listOfNotNull(a.featureName, a.locality, a.adminArea, a.countryName).joinToString(", ") }

    private fun coordenadasTexto(p: GeoPoint) =
        String.format(Locale.US, "%.5f, %.5f", p.latitude, p.longitude)

    /** Geocoder hace red: se ejecuta fuera del hilo principal y el resultado vuelve a la UI. */
    private fun <T> enSegundoPlano(trabajo: () -> T, alTerminar: (T) -> Unit) {
        Thread {
            val r = trabajo()
            runOnUiThread { if (!isFinishing && !isDestroyed) alTerminar(r) }
        }.start()
    }

    private fun ocultarTeclado(v: View) {
        getSystemService(InputMethodManager::class.java).hideSoftInputFromWindow(v.windowToken, 0)
    }

    override fun onResume() {
        super.onResume()
        mapa.onResume()
    }

    override fun onPause() {
        mapa.onPause()
        super.onPause()
    }

    companion object {
        const val EXTRA_LAT = "lat"
        const val EXTRA_LON = "lon"
        const val EXTRA_DIRECCION = "direccion"
        const val EXTRA_SOLO_VER = "solo_ver"
        private val CENTRO_MEXICO = GeoPoint(23.6345, -102.5528)

        /** Esri pide las coordenadas en orden z/y/x, por eso se arma la URL a mano. */
        private val MOSAICOS_ESRI = object : OnlineTileSourceBase(
            "EsriWorldStreetMap", 0, 19, 256, ".jpg",
            arrayOf("https://server.arcgisonline.com/ArcGIS/rest/services/World_Street_Map/MapServer/tile/"),
            "Tiles © Esri"
        ) {
            override fun getTileURLString(pMapTileIndex: Long): String =
                baseUrl + MapTileIndex.getZoom(pMapTileIndex) + "/" +
                    MapTileIndex.getY(pMapTileIndex) + "/" + MapTileIndex.getX(pMapTileIndex)
        }

        /** Intent para elegir una ubicación (opcionalmente partiendo de una ya guardada). */
        fun elegir(context: Context, e: Evento? = null): Intent =
            Intent(context, MapaActivity::class.java).apply {
                if (e?.lat != null && e.lon != null) {
                    putExtra(EXTRA_LAT, e.lat!!); putExtra(EXTRA_LON, e.lon!!)
                }
                e?.ubicacion?.let { putExtra(EXTRA_DIRECCION, it) }
            }

        /** Intent para solo ver dónde será el evento. */
        fun ver(context: Context, e: Evento): Intent =
            elegir(context, e).putExtra(EXTRA_SOLO_VER, true)
    }
}
