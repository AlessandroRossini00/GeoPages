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
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.repeatOnLifecycle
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
import it.unipi.a.rossini6.geopages.GeoPagesApplication
import it.unipi.a.rossini6.geopages.R
import it.unipi.a.rossini6.geopages.core.location.LocationResult
import it.unipi.a.rossini6.geopages.core.location.LocationService
import it.unipi.a.rossini6.geopages.core.location.UserLocation
import it.unipi.a.rossini6.geopages.databinding.FragmentMapsBinding
import it.unipi.a.rossini6.geopages.di.AppModule
import it.unipi.a.rossini6.geopages.ui.camera.CameraCaptureFragment
import it.unipi.a.rossini6.geopages.ui.common.GlobalLoadingHost
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlin.math.min
import kotlinx.coroutines.launch
/**
 * Fragment che gestisce mappa, marker e creazione diario dalla posizione corrente.
 * Osserva il ViewModel, aggiorna il binding e gestisce solo interazioni di schermata.
 */
class MapFragment : Fragment() {

    private var _binding: FragmentMapsBinding? = null
    private val binding get() = _binding!!
    private lateinit var locationService: LocationService
    private var googleMap: GoogleMap? = null
    private var isMapReady = false
    private var hasResolvedInitialCamera = false
    private var areMapTilesLoaded = false
    private var didRequestStartupSync = false
    private var latestState: MapUiState = MapUiState()
    private var latestUserLocation: UserLocation? = null
    private val markerIconCache = mutableMapOf<String, BitmapDescriptor>()

    private val viewModel: MapViewModel by viewModels {
        MapViewModelFactory(appModule)
    }

    private val appModule: AppModule
        get() {
            val application = requireActivity().application
            val geoPagesApplication = application as GeoPagesApplication
            return geoPagesApplication.appModule
        }

    private val loadingHost: GlobalLoadingHost?
        get() = activity as? GlobalLoadingHost

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { permissions ->
        val isGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (isGranted) {
            loadLastKnownLocation()
            loadCurrentLocation()
        } else {
            resolveInitialCameraWithoutLocation()
            showToast("Permesso posizione non concesso: mostro le coordinate dei diari.")
        }
    }

    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { isGranted ->
        if (isGranted) {
            launchCameraForDiaryCover()
        } else {
            showToast(getString(R.string.create_diary_camera_permission_denied))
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
        locationService = appModule.locationService
        updateMapLoading()
        binding.mapCreateDiaryButton.setOnClickListener {
            requestFreshLocationForDiaryCreation()
        }

        val mapFragment = childFragmentManager.findFragmentById(
            R.id.google_map_container,
        ) as SupportMapFragment
        mapFragment.getMapAsync { map ->
            googleMap = map
            isMapReady = true
            configureMap(map)
            renderMap(latestState)
            latestUserLocation?.let {
                moveCameraToUser(it, animate = false)
                renderMap(latestState)
            } ?: waitForMapTilesIfCameraReady()
            updateMapLoading()
        }

        requestCurrentLocation()
        observeCameraResult()
        observeEvents()

        viewModel.uiState.observe(viewLifecycleOwner) { state ->
            latestState = state
            renderMap(state)
            updateMapLoading()
            binding.mapEmptyText.visibility =
                if (isMapReady && !state.isRefreshing && state.markers.isEmpty()) View.VISIBLE else View.GONE
            binding.mapSyncStatus.visibility =
                if (state.syncStatus.shouldShow) View.VISIBLE else View.GONE
            binding.mapSyncStatus.text = state.syncStatus.message().orEmpty()
            state.errorMessage?.let { showToast(it) }
        }
    }

    override fun onDestroyView() {
        loadingHost?.hideGlobalLoading()
        googleMap = null
        _binding = null
        super.onDestroyView()
    }

    private class MapViewModelFactory(
        private val appModule: AppModule,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MapViewModel(
                diaryRepository = appModule.diaryRepository,
                refreshDiaries = appModule.refreshDiariesUseCase,
                getOrCreateLocalUser = appModule.getOrCreateLocalUserUseCase,
                canCreateDiaryHere = appModule.canCreateDiaryHereUseCase,
                createDiary = appModule.createDiaryUseCase,
                observeSyncStatus = appModule.observeSyncStatusUseCase,
            ) as T
        }
    }

    private fun observeCameraResult() {
        val savedStateHandle = findNavController().currentBackStackEntry?.savedStateHandle ?: return
        savedStateHandle
            .getLiveData<String>(CameraCaptureFragment.RESULT_IMAGE_URI)
            .observe(viewLifecycleOwner) { imageUri ->
                // Il risultato camera passa dal back stack entry: va rimosso
                // subito per non riusare la stessa foto dopo rotazioni o ritorni.
                savedStateHandle.remove<String>(CameraCaptureFragment.RESULT_IMAGE_URI)
                savedStateHandle.remove<String>(CameraCaptureFragment.RESULT_IMAGE_FILE_PATH)
                viewModel.createDiaryFromCover(imageUri)
            }
    }

    private fun observeEvents() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.events.collect { event ->
                    when (event) {
                        MapUiEvent.OpenDiaryCoverCamera -> {
                            loadingHost?.hideGlobalLoading()
                            startDiaryCoverCapture()
                        }
                        is MapUiEvent.ShowDiaryTooCloseDialog -> {
                            loadingHost?.hideGlobalLoading()
                            showDiaryTooCloseDialog(event.message)
                        }
                        is MapUiEvent.ShowMessage -> {
                            loadingHost?.hideGlobalLoading()
                            showToast(event.message)
                        }
                    }
                }
            }
        }
    }

    private fun requestFreshLocationForDiaryCreation() {
        loadingHost?.showGlobalLoading(getString(R.string.global_loading))
        binding.mapCreateDiaryButton.isEnabled = false

        viewLifecycleOwner.lifecycleScope.launch {
            // Per creare un diario usiamo solo una posizione fresca: la mappa
            // puo mostrare last-known, ma il salvataggio deve essere preciso.
            when (val result = locationService.getFreshCurrentLocation()) {
                is LocationResult.Success -> {
                    binding.mapCreateDiaryButton.isEnabled = true
                    showUserLocation(
                        location = result.location,
                        animateCamera = hasResolvedInitialCamera && areMapTilesLoaded,
                    )
                    viewModel.onCreateDiaryClicked(result.location)
                }
                LocationResult.PermissionMissing -> {
                    loadingHost?.hideGlobalLoading()
                    binding.mapCreateDiaryButton.isEnabled = true
                    showToast("Permesso posizione non disponibile.")
                }
                LocationResult.ProviderDisabled -> {
                    loadingHost?.hideGlobalLoading()
                    binding.mapCreateDiaryButton.isEnabled = true
                    showToast("Posizione disattivata: attivala per creare un diario qui.")
                }
                LocationResult.Unavailable -> {
                    loadingHost?.hideGlobalLoading()
                    binding.mapCreateDiaryButton.isEnabled = true
                    showToast("Posizione corrente non disponibile. Riprova tra qualche secondo.")
                }
            }
        }
    }

    private fun startDiaryCoverCapture() {
        when {
            ContextCompat.checkSelfPermission(
                requireContext(),
                Manifest.permission.CAMERA,
            ) == PackageManager.PERMISSION_GRANTED -> launchCameraForDiaryCover()

            else -> cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun launchCameraForDiaryCover() {
        findNavController().navigate(
            R.id.navigation_camera_capture,
            Bundle().apply {
                putString(
                    CameraCaptureFragment.ARG_IMAGE_TYPE,
                    CameraCaptureFragment.IMAGE_TYPE_DIARY_COVER,
                )
            },
        )
    }

    private fun showDiaryTooCloseDialog(message: String) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.map_diary_too_close_title)
            .setMessage(message)
            .setPositiveButton(android.R.string.ok, null)
            .show()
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
            loadLastKnownLocation()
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

    private fun loadLastKnownLocation() {
        when (val result = locationService.getLastKnownLocation()) {
            is LocationResult.Success -> showUserLocation(result.location, animateCamera = false)
            LocationResult.PermissionMissing,
            LocationResult.ProviderDisabled,
            LocationResult.Unavailable -> Unit
        }
    }

    private fun loadCurrentLocation() {
        viewLifecycleOwner.lifecycleScope.launch {
            when (val result = locationService.getCurrentLocation()) {
                is LocationResult.Success -> {
                    showUserLocation(
                        location = result.location,
                        animateCamera = hasResolvedInitialCamera && areMapTilesLoaded,
                    )
                }
                LocationResult.PermissionMissing -> {
                    resolveInitialCameraWithoutLocation()
                    showToast("Permesso posizione non disponibile.")
                }
                LocationResult.ProviderDisabled -> {
                    resolveInitialCameraWithoutLocation()
                    showToast("Posizione disattivata: mostro le coordinate dei diari.")
                }
                LocationResult.Unavailable -> {
                    resolveInitialCameraWithoutLocation()
                    showToast("Posizione non disponibile: mostro le coordinate dei diari.")
                }
            }
        }
    }

    private fun showUserLocation(location: UserLocation, animateCamera: Boolean) {
        latestUserLocation = location
        viewModel.setUserLocation(location)
        enableMyLocation()
        renderMap(latestState)
        moveCameraToUser(location, animate = animateCamera)
    }

    private fun configureMap(map: GoogleMap) {
        map.uiSettings.isZoomControlsEnabled = false
        map.uiSettings.isMyLocationButtonEnabled = true
        map.setPadding(0, MAP_TOP_PADDING_PX, 0, MAP_BOTTOM_PADDING_PX)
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
        markerIconCache[cacheKey]?.let { cachedIcon ->
            return cachedIcon
        }

        val sourceBitmap = coverImageUri
            ?.takeIf { it.isNotBlank() }
            ?.let { loadBitmapFromUri(it) }
        if (sourceBitmap == null) {
            return BitmapDescriptorFactory.defaultMarker(BitmapDescriptorFactory.HUE_GREEN)
        }

        return BitmapDescriptorFactory.fromBitmap(sourceBitmap.toCircularMarkerBitmap())
            .also { markerIconCache[cacheKey] = it }
    }

    private fun loadBitmapFromUri(uriString: String): Bitmap? =
        runCatching {
            requireContext().contentResolver.openInputStream(Uri.parse(uriString))?.use { input ->
                BitmapFactory.decodeStream(input)
            }
        }.getOrNull()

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

    private fun moveCameraToUser(location: UserLocation, animate: Boolean = hasResolvedInitialCamera) {
        val map = googleMap ?: return
        val cameraUpdate = CameraUpdateFactory.newLatLngZoom(
            LatLng(location.latitude, location.longitude),
            USER_LOCATION_ZOOM,
        )

        if (animate) {
            map.animateCamera(cameraUpdate)
        } else {
            areMapTilesLoaded = false
            map.moveCamera(cameraUpdate)
            hasResolvedInitialCamera = true
            waitForMapTilesIfCameraReady()
        }
    }

    private fun resolveInitialCameraWithoutLocation() {
        hasResolvedInitialCamera = true
        waitForMapTilesIfCameraReady()
        updateMapLoading()
    }

    private fun waitForMapTilesIfCameraReady() {
        val map = googleMap ?: return
        if (!hasResolvedInitialCamera) return

        updateMapLoading()
        map.setOnMapLoadedCallback {
            areMapTilesLoaded = true
            viewModel.markInitialMapLoaded()
            updateMapLoading()
            requestStartupSyncAfterMapReady()
        }
    }

    private fun updateMapLoading() {
        val host = loadingHost ?: return
        val shouldShowFirstMapLoad = !viewModel.hasCompletedInitialMapLoad &&
            (!isMapReady || !hasResolvedInitialCamera || !areMapTilesLoaded)

        if (shouldShowFirstMapLoad) {
            if (!host.isGlobalLoadingVisible()) {
                val message = context?.getString(R.string.map_loading) ?: return
                host.showGlobalLoading(message)
            }
        } else {
            host.hideGlobalLoading()
        }
    }

    private fun requestStartupSyncAfterMapReady() {
        if (didRequestStartupSync) return
        didRequestStartupSync = true
        appModule.enqueueOneTimeSync()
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
        const val MAP_TOP_PADDING_PX = 24
        const val MAP_BOTTOM_PADDING_PX = 220
        const val DEFAULT_MARKER_ICON_KEY = "default_diary_cover"
    }
}
