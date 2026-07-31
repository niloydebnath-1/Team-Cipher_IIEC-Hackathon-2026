package com.example.nirapod.ui.map

import android.Manifest
import android.content.pm.PackageManager
import android.location.Location
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.os.bundleOf
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import com.example.nirapod.NirapodApplication
import com.example.nirapod.R
import com.example.nirapod.data.model.HazardReport
import com.example.nirapod.databinding.FragmentMapBinding
import com.example.nirapod.ui.common.NirapodViewModelFactory
import com.example.nirapod.ui.report.ReportViewModel
import com.google.android.material.snackbar.Snackbar
import kotlinx.coroutines.launch
import org.maplibre.android.camera.CameraPosition
import org.maplibre.android.geometry.LatLng
import org.maplibre.android.maps.MapLibreMap
import org.maplibre.android.maps.Style
import org.maplibre.android.annotations.MarkerOptions

class MapFragment : Fragment() {
    private var _binding: FragmentMapBinding? = null
    private val binding get() = _binding!!
    private val app by lazy { requireActivity().application as NirapodApplication }
    private val viewModel: ReportViewModel by viewModels { NirapodViewModelFactory(app) }
    private var map: MapLibreMap? = null
    private var latestReports: List<HazardReport> = emptyList()

    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { result ->
        if (result.values.any { it }) moveToCurrentLocation()
        else Snackbar.make(binding.root, "Location permission was not granted", Snackbar.LENGTH_LONG).show()
    }

    override fun onCreateView(inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?): View {
        _binding = FragmentMapBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        binding.mapView.onCreate(savedInstanceState)
        binding.mapView.getMapAsync { mapLibreMap ->
            map = mapLibreMap
            mapLibreMap.cameraPosition = CameraPosition.Builder()
                .target(LatLng(23.8103, 90.4125))
                .zoom(11.5)
                .build()
            mapLibreMap.setStyle(Style.Builder().fromJson(OSM_STYLE_JSON)) {
                renderMarkers()
            }
            mapLibreMap.setOnInfoWindowClickListener { marker ->
                val report = latestReports.firstOrNull {
                    kotlin.math.abs(it.latitude - marker.position.latitude) < 0.00001 &&
                        kotlin.math.abs(it.longitude - marker.position.longitude) < 0.00001
                }
                if (report != null) {
                    findNavController().navigate(R.id.action_map_to_detail, bundleOf("reportId" to report.id))
                    true
                } else false
            }
        }

        binding.fabReport.setOnClickListener { findNavController().navigate(R.id.action_map_to_report) }
        binding.fabLocation.setOnClickListener { ensurePermissionAndMove() }

        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.reports.collect { reports ->
                    latestReports = reports
                    binding.tvMapStatus.text = "${reports.size} community reports • tap a marker for details"
                    renderMarkers()
                }
            }
        }
    }

    private fun renderMarkers() {
        val mapLibreMap = map ?: return
        if (mapLibreMap.style == null) return
        mapLibreMap.clear()
        latestReports.forEach { report ->
            mapLibreMap.addMarker(
                MarkerOptions()
                    .position(LatLng(report.latitude, report.longitude))
                    .title("${report.category} • ${report.severity}")
                    .snippet("${report.status} • ${report.confirmations} confirmations")
            )
        }
    }

    private fun ensurePermissionAndMove() {
        val fine = ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_FINE_LOCATION)
        val coarse = ContextCompat.checkSelfPermission(requireContext(), Manifest.permission.ACCESS_COARSE_LOCATION)
        if (fine == PackageManager.PERMISSION_GRANTED || coarse == PackageManager.PERMISSION_GRANTED) {
            moveToCurrentLocation()
        } else {
            permissionLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
        }
    }

    private fun moveToCurrentLocation() {
        viewLifecycleOwner.lifecycleScope.launch {
            val location = runCatching { app.container.locationClient.getCurrentLocation() }.getOrNull()
            if (location == null) {
                Snackbar.make(binding.root, "Current location unavailable", Snackbar.LENGTH_LONG).show()
                return@launch
            }
            map?.animateCamera(
                org.maplibre.android.camera.CameraUpdateFactory.newLatLngZoom(
                    LatLng(location.latitude, location.longitude),
                    15.0
                )
            )
            val nearby = latestReports.mapNotNull { report ->
                val result = FloatArray(1)
                Location.distanceBetween(location.latitude, location.longitude, report.latitude, report.longitude, result)
                if (result[0] <= 300f && (report.severity == "HIGH" || report.severity == "CRITICAL")) {
                    report to result[0]
                } else null
            }.minByOrNull { it.second }
            if (nearby != null) {
                Snackbar.make(
                    binding.root,
                    "Caution: ${nearby.first.category} reported ${nearby.second.toInt()} m away",
                    Snackbar.LENGTH_LONG
                ).show()
            }
        }
    }

    override fun onStart() { super.onStart(); binding.mapView.onStart() }
    override fun onResume() { super.onResume(); binding.mapView.onResume() }
    override fun onPause() { binding.mapView.onPause(); super.onPause() }
    override fun onStop() { binding.mapView.onStop(); super.onStop() }
    override fun onLowMemory() { super.onLowMemory(); binding.mapView.onLowMemory() }
    override fun onSaveInstanceState(outState: Bundle) { super.onSaveInstanceState(outState); binding.mapView.onSaveInstanceState(outState) }
    override fun onDestroyView() { binding.mapView.onDestroy(); _binding = null; super.onDestroyView() }

    companion object {
        private val OSM_STYLE_JSON = """
            {
              "version": 8,
              "name": "OpenStreetMap Raster",
              "sources": {
                "osm": {
                  "type": "raster",
                  "tiles": ["https://tile.openstreetmap.org/{z}/{x}/{y}.png"],
                  "tileSize": 256,
                  "attribution": "© OpenStreetMap contributors"
                }
              },
              "layers": [
                {"id": "osm", "type": "raster", "source": "osm", "minzoom": 0, "maxzoom": 19}
              ]
            }
        """.trimIndent()
    }
}
