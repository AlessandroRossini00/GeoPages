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
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import it.unipi.a.rossini6.geopages.GeoPagesApplication
import it.unipi.a.rossini6.geopages.R
import it.unipi.a.rossini6.geopages.core.location.LocationResult
import it.unipi.a.rossini6.geopages.core.location.LocationService
import it.unipi.a.rossini6.geopages.core.location.UserLocation
import it.unipi.a.rossini6.geopages.databinding.FragmentMapsBinding
import it.unipi.a.rossini6.geopages.di.AppModule
import it.unipi.a.rossini6.geopages.ui.camera.CameraCaptureFragment
import it.unipi.a.rossini6.geopages.ui.common.GlobalLoadingHost
import kotlin.math.min
import kotlinx.coroutines.launch

/**
 * Schermata principale con Google Maps, marker dei diari e creazione da posizione corrente.
 *
 * Il Fragment resta responsabile delle API Android/UI: permessi, Google Maps, camera,
 * Navigation e loading globale. Il ViewModel mantiene invece regole di dominio, stato e
 * sincronizzazione.
 *
 * @sideEffects richiede permessi, aggiorna Google Maps, naviga verso camera/dettaglio e
 * mostra feedback
 * @threadSafety usare sul main thread Android; il binding è valido solo tra `onCreateView`
 * e `onDestroyView`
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

    /**
     * Crea il binding XML della schermata mappa.
     *
     * @param inflater inflater fornito dal FragmentManager
     * @param container parent opzionale della view
     * @param savedInstanceState stato Android ripristinato, se presente
     * @return root view del layout mappa
     * @sideEffects inizializza il binding di view
     * @threadSafety chiamato dal framework sul main thread
     */
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentMapsBinding.inflate(inflater, container, false)
        return binding.root
    }

    /**
     * Configura mappa, permessi, osservatori e azioni della schermata.
     *
     * La mappa può arrivare pronta prima o dopo la posizione: per questo conserviamo ultimo
     * stato e ultima posizione e renderizziamo appena entrambe le parti diventano disponibili.
     *
     * @param view root view già creata
     * @param savedInstanceState stato Android ripristinato, se presente
     * @sideEffects inizializza Google Maps, richiede posizione, osserva stato/eventi e aggiorna UI
     * @threadSafety chiamato dal framework sul main thread
     */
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
            binding.mapEmptyText.visibility = if (
                isMapReady &&
                !state.isRefreshing &&
                state.markers.isEmpty()
            ) {
                View.VISIBLE
            } else {
                View.GONE
            }
            binding.mapSyncStatus.visibility =
                if (state.syncStatus.shouldShow) View.VISIBLE else View.GONE
            binding.mapSyncStatus.text = state.syncStatus.message().orEmpty()
            state.errorMessage?.let { showToast(it) }
        }
    }

    /**
     * Rilascia riferimenti alla view e alla mappa quando il Fragment distrugge il layout.
     *
     * @sideEffects nasconde il loading globale e rimuove riferimenti a binding/GoogleMap
     * @threadSafety chiamato dal framework sul main thread
     */
    override fun onDestroyView() {
        loadingHost?.hideGlobalLoading()
        googleMap = null
        _binding = null
        super.onDestroyView()
    }

    private class MapViewModelFactory(
        private val appModule: AppModule,
    ) : ViewModelProvider.Factory {
        /**
         * Crea il ViewModel usando la DI manuale dell'app.
         *
         * @param modelClass classe richiesta da `ViewModelProvider`
         * @return istanza di `MapViewModel`
         * @throws ClassCastException se la factory viene usata per un ViewModel diverso
         * @sideEffects alloca il ViewModel e collega repository/use case dal modulo applicativo
         * @threadSafety demandata a `ViewModelProvider`
         */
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

    /**
     * Osserva il risultato della camera usata per la cover del diario.
     *
     * Il risultato passa dal `SavedStateHandle` del back stack perché la camera è una
     * destination separata. Rimuoverlo subito evita di ricreare un diario con la stessa foto
     * dopo rotazioni o ritorni sulla schermata.
     *
     * @sideEffects consuma il risultato camera e può avviare la creazione diario nel ViewModel
     * @threadSafety chiamare sul main thread Android
     */
    private fun observeCameraResult() {
        val savedStateHandle = findNavController().currentBackStackEntry?.savedStateHandle ?: return
        savedStateHandle
            .getLiveData<String>(CameraCaptureFragment.RESULT_IMAGE_URI)
            .observe(viewLifecycleOwner) { imageUri ->
                savedStateHandle.remove<String>(CameraCaptureFragment.RESULT_IMAGE_URI)
                savedStateHandle.remove<String>(CameraCaptureFragment.RESULT_IMAGE_FILE_PATH)
                viewModel.createDiaryFromCover(imageUri)
            }
    }

    /**
     * Consuma eventi one-shot emessi dal ViewModel.
     *
     * Dialog, toast e apertura camera non appartengono allo stato persistente della schermata:
     * raccoglierli con `repeatOnLifecycle` evita emissioni quando la view non è visibile.
     *
     * @sideEffects mostra feedback, dialog o avvia la camera
     * @threadSafety chiamare sul main thread Android
     */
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

    /**
     * Recupera una posizione fresca prima di creare un diario.
     *
     * La mappa può usare una posizione last-known per orientare l'utente, ma la creazione di
     * un diario richiede una posizione corrente per rispettare la regola geografica dell'app.
     *
     * @sideEffects mostra loading, disabilita temporaneamente il pulsante e può avviare il
     * flusso creazione
     * @threadSafety chiamare sul main thread Android
     */
    private fun requestFreshLocationForDiaryCreation() {
        loadingHost?.showGlobalLoading(getString(R.string.global_loading))
        binding.mapCreateDiaryButton.isEnabled = false

        viewLifecycleOwner.lifecycleScope.launch {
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

    /**
     * Verifica il permesso camera prima di aprire la destination di scatto cover.
     *
     * La cover è obbligatoria e deve essere scattata sul momento, quindi non esiste fallback
     * verso gallery o file picker.
     *
     * @sideEffects può aprire la camera o richiedere il permesso
     * @threadSafety chiamare sul main thread Android
     */
    private fun startDiaryCoverCapture() {
        when {
            ContextCompat.checkSelfPermission(
                requireContext(),
                Manifest.permission.CAMERA,
            ) == PackageManager.PERMISSION_GRANTED -> launchCameraForDiaryCover()

            else -> cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    /**
     * Naviga alla schermata camera configurata per una cover diario.
     *
     * @sideEffects avvia una nuova destination del Navigation Component
     * @threadSafety chiamare sul main thread Android
     */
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

    /**
     * Mostra il blocco applicativo quando un diario esiste già troppo vicino.
     *
     * Usiamo un dialog invece di un toast perché la mancata creazione è una decisione di
     * dominio importante e deve essere letta con calma dall'utente.
     *
     * @param message spiegazione già pronta per l'utente
     * @sideEffects mostra un `MaterialAlertDialog`
     * @threadSafety chiamare sul main thread Android
     */
    private fun showDiaryTooCloseDialog(message: String) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle(R.string.map_diary_too_close_title)
            .setMessage(message)
            .setPositiveButton(android.R.string.ok, null)
            .show()
    }

    /**
     * Richiede la posizione iniziale necessaria a orientare la mappa.
     *
     * Se i permessi sono già concessi carichiamo sia last-known sia posizione corrente: la
     * prima rende la UI reattiva, la seconda corregge appena arriva un dato più preciso.
     *
     * @sideEffects può richiedere permessi o aggiornare posizione/mappa
     * @threadSafety chiamare sul main thread Android
     */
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

    /**
     * Usa l'ultima posizione nota per mostrare rapidamente un primo contesto geografico.
     *
     * Gli errori non sono bloccanti perché verrà comunque richiesta una posizione corrente.
     *
     * @sideEffects può aggiornare marker, posizione utente e camera
     * @threadSafety chiamare sul main thread Android
     */
    private fun loadLastKnownLocation() {
        when (val result = locationService.getLastKnownLocation()) {
            is LocationResult.Success -> showUserLocation(result.location, animateCamera = false)
            LocationResult.PermissionMissing,
            LocationResult.ProviderDisabled,
            LocationResult.Unavailable -> Unit
        }
    }

    /**
     * Recupera la posizione corrente e risolve il fallback della camera iniziale.
     *
     * Senza posizione valida la mappa resta utilizzabile mostrando i diari tramite coordinate,
     * così l'assenza di GPS non blocca l'esplorazione dei contenuti locali.
     *
     * @sideEffects può aggiornare posizione/camera o mostrare messaggi
     * @threadSafety chiamare sul main thread Android
     */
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

    /**
     * Aggiorna posizione utente, marker e camera in modo coerente.
     *
     * Centralizzare questa sequenza evita stati intermedi in cui il ViewModel filtra i marker
     * su una posizione diversa da quella mostrata dalla camera.
     *
     * @param location posizione utente da mostrare
     * @param animateCamera indica se usare animazione o posizionamento immediato
     * @sideEffects aggiorna ViewModel, abilita layer posizione e muove la camera
     * @threadSafety chiamare sul main thread Android
     */
    private fun showUserLocation(location: UserLocation, animateCamera: Boolean) {
        latestUserLocation = location
        viewModel.setUserLocation(location)
        enableMyLocation()
        renderMap(latestState)
        moveCameraToUser(location, animate = animateCamera)
    }

    /**
     * Configura le opzioni stabili di Google Maps e la navigazione dai marker.
     *
     * Il click sul marker usa `tag` con l'id diario per non dipendere dal testo mostrato
     * nella info window, che è solo presentazionale.
     *
     * @param map istanza Google Maps pronta
     * @sideEffects modifica impostazioni mappa, padding, layer posizione e listener marker
     * @threadSafety chiamare sul main thread Android
     */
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

    /**
     * Renderizza i marker dei diari sul layer Google Maps.
     *
     * La mappa viene ricostruita dallo stato corrente perché Google Maps non è dichiarativa:
     * mantenere una sorgente unica riduce il rischio di marker obsoleti dopo refresh o filtri.
     *
     * @param state stato UI contenente marker già filtrati e formattati
     * @sideEffects rimuove marker precedenti e aggiunge quelli correnti
     * @threadSafety chiamare sul main thread Android
     */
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

    /**
     * Restituisce l'icona marker coerente con la cover del diario.
     *
     * Le icone bitmap vengono memorizzate per URI perché rigenerarle a ogni render sarebbe
     * costoso durante refresh e movimenti di posizione.
     *
     * @param coverImageUri URI opzionale della cover diario
     * @return descrittore icona da assegnare al marker
     * @sideEffects può leggere storage locale e aggiornare la cache icone
     * @threadSafety chiamare sul main thread Android
     */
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

    /**
     * Decodifica una bitmap partendo da URI locale.
     *
     * Gli errori vengono assorbiti perché una cover non leggibile non deve impedire la
     * visualizzazione del diario: in quel caso useremo il marker di default.
     *
     * @param uriString URI della cover
     * @return bitmap decodificata o `null` se non leggibile
     * @sideEffects apre uno stream dal `ContentResolver`
     * @threadSafety chiamare sul main thread solo per immagini piccole già locali
     */
    private fun loadBitmapFromUri(uriString: String): Bitmap? =
        runCatching {
            requireContext().contentResolver.openInputStream(Uri.parse(uriString))?.use { input ->
                BitmapFactory.decodeStream(input)
            }
        }.getOrNull()

    /**
     * Converte la cover in un marker circolare con bordo e ombra.
     *
     * L'immagine viene ritagliata al centro per mantenere marker uniformi anche quando le
     * foto hanno proporzioni diverse.
     *
     * @return bitmap pronta per `BitmapDescriptorFactory`
     * @sideEffects alloca una nuova bitmap in memoria
     * @threadSafety stateless; chiamare dal main thread solo per bitmap di dimensioni contenute
     */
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

    /**
     * Abilita il layer posizione nativo di Google Maps solo quando il permesso è presente.
     *
     * Il controllo resta vicino alla chiamata API perché `isMyLocationEnabled` solleva
     * eccezioni se viene invocato senza permessi validi.
     *
     * @sideEffects può abilitare il layer posizione della mappa
     * @threadSafety chiamare sul main thread Android
     */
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

    /**
     * Sposta la camera sulla posizione utente.
     *
     * Durante il primo posizionamento usiamo `moveCamera` per risolvere subito il frame
     * iniziale; dopo il caricamento iniziale l'animazione rende gli aggiornamenti meno bruschi.
     *
     * @param location posizione su cui centrare la mappa
     * @param animate indica se usare animazione
     * @sideEffects muove la camera e può registrare l'attesa caricamento tile
     * @threadSafety chiamare sul main thread Android
     */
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

    /**
     * Sblocca il caricamento iniziale quando non è possibile usare la posizione utente.
     *
     * Questo fallback evita che il loader resti visibile indefinitamente se permessi, GPS o
     * provider posizione non sono disponibili.
     *
     * @sideEffects aggiorna flag camera/loading
     * @threadSafety chiamare sul main thread Android
     */
    private fun resolveInitialCameraWithoutLocation() {
        hasResolvedInitialCamera = true
        waitForMapTilesIfCameraReady()
        updateMapLoading()
    }

    /**
     * Aspetta il primo completamento del rendering tile dopo aver risolto la camera.
     *
     * Consideriamo la mappa pronta solo quando Google Maps ha caricato i tile: prima di quel
     * momento l'utente vedrebbe una superficie incompleta anche se la view esiste già.
     *
     * @sideEffects registra callback Google Maps, aggiorna loading e può avviare sync iniziale
     * @threadSafety chiamare sul main thread Android
     */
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

    /**
     * Sincronizza il loader globale con lo stato reale della mappa.
     *
     * Il primo caricamento richiede tre condizioni: istanza mappa pronta, camera risolta e
     * tile caricati. Dopo quel punto non mostriamo più il loader globale per normali refresh.
     *
     * @sideEffects mostra o nasconde il loading globale dell'Activity
     * @threadSafety chiamare sul main thread Android
     */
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

    /**
     * Avvia la sincronizzazione iniziale solo dopo che la mappa è visibile.
     *
     * Rimandare il lavoro al primo frame utile evita di competere con il caricamento iniziale
     * di Google Maps, che è la prima cosa percepita dall'utente.
     *
     * @sideEffects enqueue di un worker/sync one-shot tramite DI applicativa
     * @threadSafety chiamare sul main thread Android
     */
    private fun requestStartupSyncAfterMapReady() {
        if (didRequestStartupSync) return
        didRequestStartupSync = true
        appModule.enqueueOneTimeSync()
    }

    /**
     * Mostra un feedback breve solo quando il Fragment è ancora collegato all'Activity.
     *
     * @param message testo già pronto per l'utente
     * @sideEffects può mostrare un Toast
     * @threadSafety chiamare sul main thread Android
     */
    private fun showToast(message: String) {
        if (isAdded) {
            Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
        }
    }

    private companion object {
        /**
         * Zoom iniziale usato quando la camera viene centrata sulla posizione utente.
         */
        const val USER_LOCATION_ZOOM = 15f

        /**
         * Dimensione complessiva dell'icona marker generata da cover diario.
         */
        const val MARKER_TOTAL_SIZE_PX = 96

        /**
         * Diametro dell'immagine interna ritagliata in forma circolare.
         */
        const val MARKER_IMAGE_SIZE_PX = 78

        /**
         * Spessore del bordo bianco che separa la cover dalla mappa sottostante.
         */
        const val MARKER_BORDER_WIDTH_PX = 5

        /**
         * Spessore dell'ombra usata per rendere leggibile il marker su mappe chiare.
         */
        const val MARKER_SHADOW_WIDTH_PX = 3

        /**
         * Padding superiore applicato a Google Maps per non sovrapporre controlli UI.
         */
        const val MAP_TOP_PADDING_PX = 24

        /**
         * Padding inferiore per lasciare spazio a bottom navigation e FAB centrale.
         */
        const val MAP_BOTTOM_PADDING_PX = 220

        /**
         * Chiave cache usata quando il diario non ha una cover leggibile.
         */
        const val DEFAULT_MARKER_ICON_KEY = "default_diary_cover"
    }
}
