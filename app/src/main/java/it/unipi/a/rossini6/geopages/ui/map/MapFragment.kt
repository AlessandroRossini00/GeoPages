package it.unipi.a.rossini6.geopages.ui.map

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.fragment.findNavController
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.SupportMapFragment
import com.google.android.gms.maps.model.BitmapDescriptor
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MarkerOptions
import it.unipi.a.rossini6.geopages.R
import it.unipi.a.rossini6.geopages.core.location.LocationResult
import it.unipi.a.rossini6.geopages.core.location.LocationService
import it.unipi.a.rossini6.geopages.core.location.UserLocation
import it.unipi.a.rossini6.geopages.data.local.database.GeoPagesDatabase
import it.unipi.a.rossini6.geopages.data.repository.LocalDiaryRepository
import it.unipi.a.rossini6.geopages.databinding.FragmentMapsBinding
import kotlin.math.min
import kotlinx.coroutines.launch

class MapFragment : Fragment() {

    private var _binding: FragmentMapsBinding? = null
    private val binding get() = _binding!!
    private lateinit var locationService: LocationService
    private var googleMap: GoogleMap? = null
    private var latestState: MapUiState = MapUiState()
    private var latestUserLocation: UserLocation? = null
    private val markerIconCache = mutableMapOf<String, BitmapDescriptor>()

    private val viewModel: MapViewModel by viewModels {
        MapViewModelFactory(requireContext().applicationContext)
    }

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { permissions ->
        val isGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (isGranted) {
            loadCurrentLocation()
        } else {
            showToast("Permesso posizione non concesso: mostro le coordinate dei diari.")
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentMapsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        locationService = LocationService(requireContext().applicationContext)

        val mapFragment = childFragmentManager.findFragmentById(
            R.id.google_map_container,
        ) as SupportMapFragment
        mapFragment.getMapAsync { map ->
            googleMap = map
            configureMap(map)
            renderMap(latestState)
            latestUserLocation?.let {
                moveCameraToUser(it)
                renderMap(latestState)
            }
        }

        requestCurrentLocation()

        viewModel.uiState.observe(viewLifecycleOwner) { state ->
            latestState = state
            renderMap(state)
            binding.mapProgress.visibility = if (state.isLoading) View.VISIBLE else View.GONE
            binding.mapEmptyText.visibility =
                if (!state.isLoading && state.markers.isEmpty()) View.VISIBLE else View.GONE
            state.errorMessage?.let { showToast(it) }
        }
    }

    override fun onDestroyView() {
        googleMap = null
        _binding = null
        super.onDestroyView()
    }

    private class MapViewModelFactory(
        private val context: android.content.Context,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val database = GeoPagesDatabase.getInstance(context)
            val repository = LocalDiaryRepository(
                diaryDao = database.diaryDao(),
                diaryPageDao = database.diaryPageDao(),
                commentDao = database.commentDao(),
                favoriteDao = database.favoriteDao(),
            )
            return MapViewModel(repository) as T
        }
    }

    private fun requestCurrentLocation() {
        val hasFineLocation = ContextCompat.checkSelfPermission(
            requireContext(),
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarseLocation = ContextCompat.checkSelfPermission(
            requireContext(),
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED

        if (hasFineLocation || hasCoarseLocation) {
            loadCurrentLocation()
        } else {
            locationPermissionLauncher.launch(
                arrayOf(
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION,
                ),
            )
        }
    }

    private fun loadCurrentLocation() {
        viewLifecycleOwner.lifecycleScope.launch {
            when (val result = locationService.getCurrentLocation()) {
                is LocationResult.Success -> {
                    latestUserLocation = result.location
                    viewModel.setUserLocation(result.location)
                    enableMyLocation()
                    renderMap(latestState)
                    moveCameraToUser(result.location)
                }
                LocationResult.PermissionMissing -> showToast("Permesso posizione non disponibile.")
                LocationResult.ProviderDisabled -> showToast("Posizione disattivata: mostro le coordinate dei diari.")
                LocationResult.Unavailable -> showToast("Posizione non disponibile: mostro le coordinate dei diari.")
            }
        }
    }

    private fun configureMap(map: GoogleMap) {
        map.uiSettings.isZoomControlsEnabled = true
        map.uiSettings.isMyLocationButtonEnabled = true
        enableMyLocation()
        map.setOnMarkerClickListener { marker ->
            val diaryId = marker.tag as? String ?: return@setOnMarkerClickListener false
            findNavController().navigate(
                R.id.navigation_diary_detail,
                Bundle().apply { putString("diaryId", diaryId) },
            )
            true
        }
    }

    private fun renderMap(state: MapUiState) {
        val map = googleMap ?: return
        map.clear()
        latestUserLocation?.let { location ->
            map.addMarker(
                MarkerOptions()
                    .position(LatLng(location.latitude, location.longitude))
                    .title(getString(R.string.map_user_location_marker))
                    .icon(BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_AZURE)),
            )
        }
        state.markers.forEach { marker ->
            val mapMarker = map.addMarker(
                MarkerOptions()
                    .position(LatLng(marker.latitude, marker.longitude))
                    .title(marker.title)
                    .snippet(marker.subtitle)
                    .icon(diaryMarkerIcon(marker.coverImageUri)),
            )
            mapMarker?.tag = marker.diaryId
        }
    }

    private fun diaryMarkerIcon(coverImageUri: String?): BitmapDescriptor {
        val cacheKey = coverImageUri?.takeIf { it.isNotBlank() } ?: DEFAULT_MARKER_ICON_KEY
        return markerIconCache.getOrPut(cacheKey) {
            val sourceBitmap = coverImageUri
                ?.takeIf { it.isNotBlank() }
                ?.let { loadBitmapFromUri(it) }
                ?: defaultDiaryCoverBitmap()
            BitmapDescriptorFactory.fromBitmap(sourceBitmap.toCircularMarkerBitmap())
        }
    }

    private fun loadBitmapFromUri(uriString: String): Bitmap? =
        runCatching {
            requireContext().contentResolver.openInputStream(Uri.parse(uriString))?.use { input ->
                BitmapFactory.decodeStream(input)
            }
        }.getOrNull()

    private fun defaultDiaryCoverBitmap(): Bitmap {
        val drawable = requireNotNull(
            ContextCompat.getDrawable(requireContext(), R.drawable.ic_diary_cover_default),
        )
        val bitmap = Bitmap.createBitmap(MARKER_IMAGE_SIZE_PX, MARKER_IMAGE_SIZE_PX, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }

    private fun Bitmap.toCircularMarkerBitmap(): Bitmap {
        val output = Bitmap.createBitmap(MARKER_TOTAL_SIZE_PX, MARKER_TOTAL_SIZE_PX, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(output)
        val center = MARKER_TOTAL_SIZE_PX / 2f
        val imageRadius = MARKER_IMAGE_SIZE_PX / 2f
        val imageOffset = (MARKER_TOTAL_SIZE_PX - MARKER_IMAGE_SIZE_PX) / 2f
        val sourceSize = min(width, height)
        val sourceRect = Rect(
            (width - sourceSize) / 2,
            (height - sourceSize) / 2,
            (width + sourceSize) / 2,
            (height + sourceSize) / 2,
        )
        val destinationRect = RectF(
            imageOffset,
            imageOffset,
            imageOffset + MARKER_IMAGE_SIZE_PX,
            imageOffset + MARKER_IMAGE_SIZE_PX,
        )
        val circlePath = Path().apply {
            addCircle(center, center, imageRadius, Path.Direction.CW)
        }

        canvas.drawCircle(center, center, imageRadius + MARKER_SHADOW_WIDTH_PX, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(48, 0, 0, 0)
        })
        canvas.drawCircle(center, center, imageRadius + MARKER_BORDER_WIDTH_PX, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
        })
        canvas.save()
        canvas.clipPath(circlePath)
        canvas.drawBitmap(this, sourceRect, destinationRect, Paint(Paint.ANTI_ALIAS_FLAG))
        canvas.restore()
        canvas.drawCircle(center, center, imageRadius, Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            style = Paint.Style.STROKE
            strokeWidth = MARKER_BORDER_WIDTH_PX.toFloat()
        })

        return output
    }

    private fun enableMyLocation() {
        val map = googleMap ?: return
        val hasFineLocation = ContextCompat.checkSelfPermission(
            requireContext(),
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarseLocation = ContextCompat.checkSelfPermission(
            requireContext(),
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED

        if (hasFineLocation || hasCoarseLocation) {
            map.isMyLocationEnabled = true
        }
    }

    private fun moveCameraToUser(location: UserLocation) {
        googleMap?.animateCamera(
            CameraUpdateFactory.newLatLngZoom(
                LatLng(location.latitude, location.longitude),
                USER_LOCATION_ZOOM,
            ),
        )
    }

    private fun showToast(message: String) {
        if (isAdded) {
            Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
        }
    }

    private companion object {
        const val USER_LOCATION_ZOOM = 15f
        const val MARKER_TOTAL_SIZE_PX = 96
        const val MARKER_IMAGE_SIZE_PX = 78
        const val MARKER_BORDER_WIDTH_PX = 5
        const val MARKER_SHADOW_WIDTH_PX = 3
        const val DEFAULT_MARKER_ICON_KEY = "default_diary_cover"
    }
}
