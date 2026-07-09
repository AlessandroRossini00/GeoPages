package it.unipi.a.rossini6.geopages.ui.diarydetail

import android.Manifest
import android.content.pm.PackageManager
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
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.fragment.findNavController
import androidx.recyclerview.widget.LinearLayoutManager
import it.unipi.a.rossini6.geopages.GeoPagesApplication
import it.unipi.a.rossini6.geopages.R
import it.unipi.a.rossini6.geopages.core.location.LocationResult
import it.unipi.a.rossini6.geopages.core.location.LocationService
import it.unipi.a.rossini6.geopages.databinding.FragmentDiaryDetailBinding
import it.unipi.a.rossini6.geopages.di.AppModule
import it.unipi.a.rossini6.geopages.ui.createpage.CreatePageFragment

/**
 * Schermata dettaglio diario con cover e timeline pagine.
 *
 * Il Fragment inizializza RecyclerView, richiede la posizione per mostrare la distanza dal
 * diario e delega al ViewModel caricamento, refresh e composizione dello stato.
 *
 * @sideEffects richiede permessi posizione, aggiorna RecyclerView e naviga verso pagina
 * o creazione pagina
 * @threadSafety usare sul main thread Android; il binding è valido solo tra `onCreateView`
 * e `onDestroyView`
 */
class DiaryDetailFragment : Fragment() {

    private var _binding: FragmentDiaryDetailBinding? = null
    private val binding get() = _binding!!
    private lateinit var locationService: LocationService

    private val viewModel: DiaryDetailViewModel by viewModels {
        DiaryDetailViewModelFactory(
            appModule = appModule,
            diaryId = arguments?.getString("diaryId"),
        )
    }

    private val appModule: AppModule
        get() {
            val application = requireActivity().application
            val geoPagesApplication = application as GeoPagesApplication
            return geoPagesApplication.appModule
        }

    private val diaryPagesAdapter = DiaryPagesAdapter { pageId ->
        findNavController().navigate(
            R.id.navigation_page_detail,
            Bundle().apply { putString("pageId", pageId) },
        )
    }

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { permissions ->
        val isGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (isGranted) {
            loadLastKnownLocation()
        }
    }

    /**
     * Crea il binding della schermata.
     *
     * @param inflater inflater fornito dal FragmentManager
     * @param container parent opzionale della view
     * @param savedInstanceState stato Android ripristinato, se presente
     * @return root view del layout dettaglio diario
     * @sideEffects inizializza il binding di view
     * @threadSafety chiamato dal framework sul main thread
     */
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentDiaryDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    /**
     * Configura RecyclerView, azioni e osservazione dello stato.
     *
     * La posizione è usata solo per arricchire la UI con la distanza: se non disponibile,
     * il dettaglio resta comunque leggibile offline.
     *
     * @param view root view già creata
     * @param savedInstanceState stato Android ripristinato, se presente
     * @sideEffects registra adapter/listener, può richiedere permessi posizione e osserva LiveData
     * @threadSafety chiamato dal framework sul main thread
     */
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        locationService = appModule.locationService

        binding.diaryPagesRecycler.layoutManager = LinearLayoutManager(requireContext())
        binding.diaryPagesRecycler.adapter = diaryPagesAdapter
        binding.diaryDetailCreatePageButton.setOnClickListener {
            navigateToCreatePage()
        }
        requestLastKnownLocation()

        viewModel.uiState.observe(viewLifecycleOwner) { state ->
            renderState(state)
        }
    }

    /**
     * Rilascia binding e adapter della RecyclerView.
     *
     * @sideEffects scollega l'adapter per evitare riferimenti alla view distrutta
     * @threadSafety chiamato dal framework sul main thread
     */
    override fun onDestroyView() {
        binding.diaryPagesRecycler.adapter = null
        _binding = null
        super.onDestroyView()
    }

    /**
     * Renderizza lo stato completo della schermata.
     *
     * Manteniamo qui solo decisioni di visibilità e binding XML: il contenuto testuale e le
     * regole applicative arrivano già risolti dal ViewModel.
     *
     * @param state stato UI prodotto dal ViewModel
     * @sideEffects aggiorna visibilità, testi, immagine cover e lista RecyclerView
     * @threadSafety chiamare sul main thread Android
     */
    private fun renderState(state: DiaryDetailUiState) {
        diaryPagesAdapter.submitList(state.pages)

        val hasDiary = !state.diaryId.isNullOrBlank()
        val shouldShowContent = !state.isLoading && hasDiary
        val shouldShowBlockingError = !hasDiary && state.errorMessage != null
        val shouldShowEmptyPages = hasDiary && state.pages.isEmpty()
        val shouldShowScroll = shouldShowContent || (!state.isLoading && shouldShowBlockingError)

        binding.diaryDetailProgress.visibility = if (state.isLoading) View.VISIBLE else View.GONE
        binding.diaryDetailScroll.visibility =
            if (shouldShowScroll) View.VISIBLE else View.GONE
        binding.diaryDetailContent.visibility =
            if (shouldShowContent) View.VISIBLE else View.GONE
        binding.diaryPagesTitle.visibility =
            if (shouldShowContent) View.VISIBLE else View.GONE
        binding.diaryPagesTitle.text = if (state.pages.isEmpty()) {
            getString(R.string.diary_detail_pages_title)
        } else {
            "${getString(R.string.diary_detail_pages_title)} (${state.pages.size})"
        }
        binding.diaryDetailMessage.text = if (shouldShowBlockingError) {
            state.errorMessage
        } else {
            getString(R.string.diary_detail_empty_pages)
        }
        binding.diaryDetailMessage.visibility =
            if (!state.isLoading && (shouldShowBlockingError || shouldShowEmptyPages)) {
                View.VISIBLE
            } else {
                View.GONE
            }
        binding.diaryPagesRecycler.visibility =
            if (shouldShowContent && state.pages.isNotEmpty()) View.VISIBLE else View.GONE

        binding.diaryDetailPosition.text = state.positionText
        binding.diaryDetailPosition.visibility =
            if (state.positionText.isBlank()) View.GONE else View.VISIBLE
        binding.diaryDetailCreatePageButton.isEnabled = !state.diaryId.isNullOrBlank()
        binding.diaryCreatePageActionBar.visibility =
            if (shouldShowContent) View.VISIBLE else View.GONE
        binding.diaryDetailCreatePageButton.visibility =
            if (shouldShowContent) View.VISIBLE else View.GONE

        if (state.coverImageUri.isNullOrBlank()) {
            binding.diaryCoverImage.setImageResource(R.drawable.ic_map_24)
        } else {
            binding.diaryCoverImage.setImageURI(Uri.parse(state.coverImageUri))
        }
    }

    /**
     * Naviga alla creazione pagina usando il diario attualmente mostrato.
     *
     * La Navigation argument resta il fallback perché lo stato può non essere ancora emesso
     * quando l'utente interagisce molto rapidamente con la schermata.
     *
     * @sideEffects mostra un toast se il diario non è disponibile o avvia la navigazione
     * @threadSafety chiamare sul main thread Android
     */
    private fun navigateToCreatePage() {
        val diaryId = viewModel.uiState.value?.diaryId ?: arguments?.getString(ARG_DIARY_ID)
        if (diaryId.isNullOrBlank()) {
            showToast("Diario non disponibile.")
            return
        }

        findNavController().navigate(
            R.id.navigation_create_page,
            Bundle().apply { putString(CreatePageFragment.ARG_DIARY_ID, diaryId) },
        )
    }

    /**
     * Recupera la posizione solo se il permesso è già concesso, altrimenti avvia la richiesta.
     *
     * Il dettaglio non forza la posizione come requisito: serve a mostrare un'informazione
     * utile, mentre la lettura del diario deve restare disponibile.
     *
     * @sideEffects può avviare il permission launcher o aggiornare la posizione nel ViewModel
     * @threadSafety chiamare sul main thread Android
     */
    private fun requestLastKnownLocation() {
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
     * Passa al ViewModel l'ultima posizione nota quando disponibile.
     *
     * Gli esiti non validi non bloccano il dettaglio: la distanza è un arricchimento UI, non
     * un requisito per leggere il diario.
     *
     * @sideEffects può aggiornare lo stato posizione nel ViewModel
     * @threadSafety chiamare sul main thread Android
     */
    private fun loadLastKnownLocation() {
        when (val result = locationService.getLastKnownLocation()) {
            is LocationResult.Success -> viewModel.setUserLocation(result.location)
            LocationResult.PermissionMissing -> Unit
            LocationResult.ProviderDisabled -> Unit
            LocationResult.Unavailable -> Unit
        }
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

    private class DiaryDetailViewModelFactory(
        private val appModule: AppModule,
        private val diaryId: String?,
    ) : ViewModelProvider.Factory {
        /**
         * Crea il ViewModel usando la DI manuale dell'app.
         *
         * @param modelClass classe richiesta da `ViewModelProvider`
         * @return istanza di `DiaryDetailViewModel`
         * @throws ClassCastException se la factory viene usata per un ViewModel diverso
         * @sideEffects alloca il ViewModel e collega i use case dal modulo applicativo
         * @threadSafety demandata a `ViewModelProvider`
         */
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return DiaryDetailViewModel(
                diaryId = diaryId,
                getCurrentUser = appModule.getCurrentUserUseCase,
                getUserProfileById = appModule.getUserProfileByIdUseCase,
                getDiaryById = appModule.getDiaryByIdUseCase,
                getDiaryPages = appModule.getDiaryPagesUseCase,
                refreshDiaryPages = appModule.refreshDiaryPagesUseCase,
                getPageComments = appModule.getPageCommentsUseCase,
                refreshPageComments = appModule.refreshPageCommentsUseCase,
                getFavoritePages = appModule.getFavoritePagesUseCase,
                refreshFavoritePages = appModule.refreshFavoritePagesUseCase,
                observeSyncStatus = appModule.observeSyncStatusUseCase,
            ) as T
        }
    }

    companion object {
        /**
         * Chiave Navigation con l'identificativo del diario da mostrare.
         */
        const val ARG_DIARY_ID = "diaryId"
    }
}
