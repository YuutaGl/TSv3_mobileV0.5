package com.tsv3.mobile.ui.main

import android.location.Location
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.lifecycle.lifecycleScope
import com.tsv3.mobile.App
import com.tsv3.mobile.R
import com.tsv3.mobile.data.repository.TicketFilters
import com.tsv3.mobile.databinding.FragmentTicketsMapBinding
import com.tsv3.mobile.data.network.UnauthorizedException
import com.tsv3.mobile.data.network.dto.MapConfig
import com.tsv3.mobile.data.network.dto.MapPoint
import com.tsv3.mobile.data.network.dto.TicketStatus
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.util.BoundingBox
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.overlay.Marker
import org.osmdroid.views.overlay.TilesOverlay
import org.osmdroid.views.overlay.mylocation.GpsMyLocationProvider
import org.osmdroid.views.overlay.mylocation.MyLocationNewOverlay

class TicketsMapFragment : Fragment() {
    private var _binding: FragmentTicketsMapBinding? = null
    private val binding get() = _binding!!
    private val markers = mutableListOf<Marker>()
    private var loadJob: Job? = null
    private var locationOverlay: MyLocationNewOverlay? = null
    private var tilesOverlay: TilesOverlay? = null
    private var lastBox: BoundingBox? = null
    private var config: MapConfig? = null
    private var layerIndex = 0
    private val layerKeys = listOf("dark", "light", "satellite", "osm")

    override fun onCreateView(inflater: LayoutInflater, c: ViewGroup?, s: Bundle?) =
        FragmentTicketsMapBinding.inflate(inflater, c, false).root.also { _binding = FragmentTicketsMapBinding.bind(it) }

    override fun onViewCreated(view: View, state: Bundle?) {
        val map = binding.map
        map.setMultiTouchControls(true)
        map.controller.setZoom(DEFAULT_ZOOM)
        map.controller.setCenter(GeoPoint(DEFAULT_LAT, DEFAULT_LON))

        viewLifecycleOwner.lifecycleScope.launch {
            runCatching { (requireActivity().application as App).tickets.mapConfig() }
                .onSuccess { cfg ->
                    config = cfg
                    map.controller.setZoom(cfg.zoom)
                    map.controller.setCenter(GeoPoint(cfg.centerLat, cfg.centerLon))
                    applyLayer(map)
                }
                .onFailure { (requireActivity() as MainActivity).handleError(it) }
            loadPoints(force = true)
        }

        map.addMapListener(object : org.osmdroid.events.MapListener {
            override fun onScroll(e: org.osmdroid.events.ScrollEvent?): Boolean { scheduleLoad(); return false }
            override fun onZoom(e: org.osmdroid.events.ZoomEvent?): Boolean { scheduleLoad(); return false }
        })
        binding.reloadMap.setOnClickListener { loadPoints(force = true) }
        binding.myLocation.setOnClickListener { goToMyLocation() }
        binding.switchLayer.setOnClickListener {
            layerIndex = (layerIndex + 1) % layerKeys.size
            applyLayer(map)
        }

        locationOverlay = MyLocationNewOverlay(GpsMyLocationProvider(requireContext()), map)
            .apply { enableMyLocation(); enableFollowLocation() }
        map.overlays.add(locationOverlay)

        val host = requireActivity() as MainActivity
        host.filters.observe(viewLifecycleOwner) { scheduleLoad() }
        host.refreshTick.observe(viewLifecycleOwner) { loadPoints(force = true) }
    }

    /** Настоящие тайлы Esri/OSM с дорогами и подписями — не пустая сетка. */
    private fun applyLayer(map: org.osmdroid.views.MapView) {
        val cfg = config
        val key = layerKeys[layerIndex]
        val url = cfg?.tiles?.get(key) ?: when (key) {
            "light" -> "https://server.arcgisonline.com/ArcGIS/rest/services/World_Street_Map/MapServer/tile/{z}/{y}/{x}"
            "satellite" -> "https://server.arcgisonline.com/ArcGIS/rest/services/World_Imagery/MapServer/tile/{z}/{y}/{x}"
            "osm" -> "https://tile.openstreetmap.org/{z}/{x}/{y}.png"
            else -> "https://server.arcgisonline.com/ArcGIS/rest/services/Canvas/World_Dark_Gray_Base/MapServer/tile/{z}/{y}/{x}"
        }
        tilesOverlay?.let { map.overlays.remove(it) }
        val source = XYTileSource("TSv3-$key", 0, 19, 256, url, arrayOf("© Esri, OSM"))
        val provider = org.osmdroid.tileprovider.MapTileProviderBasic(requireContext(), source)
        tilesOverlay = TilesOverlay(provider, requireContext()).apply {
            setLoadingBackgroundColor(android.graphics.Color.TRANSPARENT)
            setLoadingLineColor(android.graphics.Color.TRANSPARENT)
        }
        map.overlays.add(0, tilesOverlay)
        map.invalidate()
    }

    private fun scheduleLoad() {
        loadJob?.cancel()
        loadJob = viewLifecycleOwner.lifecycleScope.launch {
            delay(SETTLE_DELAY_MS)
            loadPoints(force = false)
        }
    }

    private fun loadPoints(force: Boolean) {
        loadJob?.cancel()
        loadJob = viewLifecycleOwner.lifecycleScope.launch {
            // Первая загрузка — по границам города из конфига: все заявки видны сразу,
            // а не только 6 точек в текущем зуме. Дальше — по области экрана.
            val cfgBounds = config
            val box = if (lastBox == null && cfgBounds != null) {
                BoundingBox(cfgBounds.north, cfgBounds.east, cfgBounds.south, cfgBounds.west)
            } else binding.map.boundingBox ?: return@launch
            if (!force && lastBox != null && boxesClose(lastBox!!, box)) return@launch
            lastBox = box
            binding.progress.visibility = View.VISIBLE
            binding.pointsCount.setText(R.string.map_loading)
            try {
                val f: TicketFilters = (requireActivity() as MainActivity).filters.value!!
                val r = (requireActivity().application as App).tickets.points(
                    west = box.lonWest, south = box.latSouth, east = box.lonEast, north = box.latNorth,
                    zoom = binding.map.zoomLevelDouble.toInt(), status = f.status, category = f.category,
                    query = f.query, dateFrom = f.dateFrom, dateTo = f.dateTo
                )
                renderMarkers(r.points)
                if (r.points.isNotEmpty()) {
                    val box = org.osmdroid.util.BoundingBox.fromGeoPoints(r.points.map { GeoPoint(it.lat, it.lon) })
                    binding.map.zoomToBoundingBox(box, true)
                }
                binding.pointsCount.text = if (r.truncated) {
                    getString(R.string.map_truncated, r.points.size, r.totalInView)
                } else getString(R.string.map_points, r.points.size)
            } catch (e: Exception) {
                binding.pointsCount.text = e.message ?: getString(R.string.error_generic)
                if (e is UnauthorizedException) (requireActivity() as MainActivity).handleError(e)
            } finally { binding.progress.visibility = View.GONE }
        }
    }

    private fun renderMarkers(points: List<MapPoint>) {
        val map = binding.map
        map.overlays.removeAll(markers); markers.clear()
        points.forEach { p ->
            val marker = Marker(map).apply {
                position = GeoPoint(p.lat, p.lon)
                title = p.number
                snippet = p.address
                setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
                icon = androidx.core.content.ContextCompat.getDrawable(requireContext(), when (TicketStatus.tone(p.status)) {
                    "new" -> R.drawable.pin_new
                    "work" -> R.drawable.pin_work
                    "done" -> R.drawable.pin_done
                    else -> R.drawable.pin_other
                })
                setOnMarkerClickListener { _, _ ->
                    TicketDetailsDialog.newInstance(p.number, p.status, p.address, p.category,
                        p.createdAt, p.description, "").show(childFragmentManager, "map_details")
                    true
                }
            }
            map.overlays.add(marker); markers.add(marker)
        }
        map.invalidate()
    }

    private fun goToMyLocation() {
        val loc: Location? = locationOverlay?.lastFix
        if (loc == null) { Toast.makeText(requireContext(), R.string.location_denied, Toast.LENGTH_SHORT).show(); return }
        binding.map.controller.animateTo(GeoPoint(loc.latitude, loc.longitude), ZOOM_MY_LOCATION, 600L)
    }

    private fun boxesClose(a: BoundingBox, b: BoundingBox): Boolean {
        val e = 0.0005
        return Math.abs(a.latNorth - b.latNorth) < e && Math.abs(a.latSouth - b.latSouth) < e &&
                Math.abs(a.lonWest - b.lonWest) < e && Math.abs(a.lonEast - b.lonEast) < e
    }

    override fun onDestroyView() {
        loadJob?.cancel()
        binding.map.overlays.removeAll(markers); markers.clear()
        locationOverlay?.disableMyLocation()
        _binding = null
        super.onDestroyView()
    }

    companion object {
        const val DEFAULT_LAT = 50.2839
        const val DEFAULT_LON = 57.1670
        const val DEFAULT_ZOOM = 12.0
        const val ZOOM_MY_LOCATION = 16.0
        const val SETTLE_DELAY_MS = 550L
    }
}
