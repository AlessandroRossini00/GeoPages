package it.unipi.a.rossini6.geopages.ui.createpage

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.graphics.Rect
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.ImageView
import android.widget.Toast
import androidx.activity.OnBackPressedCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import it.unipi.a.rossini6.geopages.GeoPagesApplication
import it.unipi.a.rossini6.geopages.R
import it.unipi.a.rossini6.geopages.core.media.AudioRecorder
import it.unipi.a.rossini6.geopages.databinding.FragmentCreatePageBinding
import it.unipi.a.rossini6.geopages.di.AppModule
import it.unipi.a.rossini6.geopages.ui.camera.CameraCaptureFragment
import it.unipi.a.rossini6.geopages.ui.common.GlobalLoadingHost
import it.unipi.a.rossini6.geopages.ui.common.UiEvent
import java.io.File
import kotlinx.coroutines.launch

/**
 * Schermata di creazione di una pagina per un diario.
 *
 * Il Fragment gestisce input, permessi Android, foto CameraX, registrazione audio e
 * rendering dello stato. Le regole di dominio e il salvataggio restano nel ViewModel/use case.
 *
 * @sideEffects richiede permessi, crea file media temporanei, controlla audio/foto e naviga dopo salvataggio
 * @threadSafety usare sul main thread Android; il binding è valido solo tra `onCreateView` e `onDestroyView`
 */
class CreatePageFragment : Fragment() {

    private var _binding: FragmentCreatePageBinding? = null
    private val binding get() = _binding!!
    private var hasRequestedLocation = false
    private var pendingPageAudio: AudioRecorder.LocalAudio? = null
    private var currentPageImageFile: File? = null
    private var currentPageAudioFile: File? = null
    private var isRecordingAudio = false
    private var loaderShownAtMillis: Long? = null
    private var isHoldingLoaderMinimum = false
    private val audioRecorder by lazy { appModule.audioRecorder }
    private val audioPlayer by lazy { appModule.audioPlayer }

    private val viewModel: CreatePageViewModel by viewModels {
        CreatePageViewModelFactory(
            appModule = appModule,
            diaryId = arguments?.getString(ARG_DIARY_ID),
        )
    }

    private val appModule: AppModule
        get() {
            val application = requireActivity().application
            val geoPagesApplication = application as GeoPagesApplication
            return geoPagesApplication.appModule
        }

    private val locationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions(),
    ) { permissions ->
        val isGranted = permissions[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            permissions[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (isGranted) {
            viewModel.loadBestAvailableLocation()
        } else {
            viewModel.onLocationPermissionDenied()
        }
    }

    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { isGranted ->
        if (isGranted) {
            launchCameraForPageImage()
        } else {
            showToast(getString(R.string.create_page_camera_permission_denied))
        }
    }

    private val audioPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { isGranted ->
        if (isGranted) {
            startAudioRecording()
        } else {
            showToast(getString(R.string.create_page_audio_permission_denied))
        }
    }

    /**
     * Crea il binding della schermata.
     *
     * @param inflater inflater fornito dal FragmentManager
     * @param container parent opzionale della view
     * @param savedInstanceState stato Android ripristinato, se presente
     * @return root view del layout creazione pagina
     * @sideEffects inizializza il binding di view
     * @threadSafety chiamato dal framework sul main thread
     */
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentCreatePageBinding.inflate(inflater, container, false)
        return binding.root
    }

    /**
     * Collega input, permessi, media e osservazione dello stato.
     *
     * La richiesta posizione parte solo dopo il caricamento del diario, perché senza
     * coordinate del diario non è possibile calcolare le regole di scrittura.
     *
     * @param view root view già creata
     * @param savedInstanceState stato Android ripristinato, se presente
     * @sideEffects registra listener, osserva LiveData/Flow, può richiedere permessi
     * @threadSafety chiamato dal framework sul main thread
     */
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        requireActivity().onBackPressedDispatcher.addCallback(
            viewLifecycleOwner,
            object : OnBackPressedCallback(true) {
                /**
                 * Intercetta il back per mantenere coerente il loading globale usato dalla schermata.
                 *
                 * @sideEffects nasconde tastiera e modifica il back stack tramite `GlobalLoadingHost`
                 * @threadSafety chiamato dal framework sul main thread
                 */
                override fun handleOnBackPressed() {
                    navigateBackWithGlobalLoading()
                }
            },
        )

        binding.createPageText.doAfterTextChanged { text ->
            viewModel.onTextChanged(text?.toString().orEmpty())
        }
        binding.createPageText.setOnFocusChangeListener { _, hasFocus ->
            if (!hasFocus) {
                setKeyboardDismissOverlaysVisible(false)
            }
        }
        binding.createPageEditorCard.setOnClickListener {
            focusTextEditor()
        }
        binding.createPageScroll.setOnTouchListener { _, event ->
            handleKeyboardDismissTouch(event)
        }
        binding.createPageActionBar.setOnTouchListener { _, event ->
            handleKeyboardDismissTouch(event)
        }
        binding.createPageKeyboardTopDismissOverlay.setOnClickListener {
            hideKeyboard()
        }
        binding.createPageKeyboardBottomDismissOverlay.setOnClickListener {
            hideKeyboard()
        }
        binding.createPageSaveButton.setOnClickListener {
            viewModel.savePage()
        }
        binding.createPagePhotoButton.setOnClickListener {
            startPageImageCapture()
        }
        binding.createPageAudioButton.setOnClickListener {
            toggleAudioRecording()
        }
        binding.createPagePlayAudioButton.setOnClickListener {
            playRecordedAudio()
        }
        observeCameraResult()

        viewModel.uiState.observe(viewLifecycleOwner) { state ->
            renderState(state)
            if (!hasRequestedLocation && !state.isLoading && state.diaryId != null) {
                hasRequestedLocation = true
                requestBestAvailableLocation()
            }
        }
        observeEvents()
    }

    /**
     * Osserva eventi one-shot emessi dal ViewModel.
     *
     * `repeatOnLifecycle` evita di consumare eventi mentre la view non è in stato STARTED.
     */
    private fun observeEvents() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.events.collect { event ->
                    when (event) {
                        UiEvent.SaveCompleted,
                        UiEvent.NavigateBack -> navigateBackWithGlobalLoading()
                        is UiEvent.ShowMessage -> showToast(event.message)
                        else -> Unit
                    }
                }
            }
        }
    }

    private fun observeCameraResult() {
        /*
         * La pagina riceve da CameraCaptureFragment sia l'URI da salvare nel
         * ViewModel sia il path del file. Il path ci serve solo localmente per
         * eliminare una foto precedente se l'utente decide di scattarne un'altra.
         */
        val savedStateHandle = findNavController().currentBackStackEntry?.savedStateHandle ?: return
        savedStateHandle
            .getLiveData<String>(CameraCaptureFragment.RESULT_IMAGE_URI)
            .observe(viewLifecycleOwner) { imageUri ->
                val filePath = savedStateHandle
                    .get<String>(CameraCaptureFragment.RESULT_IMAGE_FILE_PATH)

                savedStateHandle.remove<String>(CameraCaptureFragment.RESULT_IMAGE_URI)
                savedStateHandle.remove<String>(CameraCaptureFragment.RESULT_IMAGE_FILE_PATH)

                currentPageImageFile?.delete()
                currentPageImageFile = filePath?.let(::File)
                viewModel.onImageCaptured(imageUri)
            }
    }

    /**
     * Rilascia risorse legate alla view e alla registrazione audio.
     *
     * Se la view viene distrutta mentre l'audio è in registrazione, il file viene scartato:
     * un audio incompleto non deve essere allegato alla pagina.
     *
     * @sideEffects ferma audio/player, scarta registrazioni pendenti e invalida il binding
     * @threadSafety chiamato dal framework sul main thread
     */
    override fun onDestroyView() {
        binding.root.removeCallbacks(hideMinimumLoaderRunnable)
        audioPlayer.release()
        if (isRecordingAudio) {
            audioRecorder.stopAndDiscard()
            isRecordingAudio = false
            pendingPageAudio = null
        }
        _binding = null
        super.onDestroyView()
    }

    /**
     * Renderizza lo stato corrente e abilita/disabilita i comandi in base alle regole.
     *
     * Il loader minimo evita flicker quando diario e posizione arrivano molto velocemente.
     */
    private fun renderState(state: CreatePageUiState) {
        val isWaitingForRules = state.diaryId != null &&
            state.errorMessage == null &&
            (state.canWritePageHere == null || state.hasUserWrittenToday == null)
        val isBlockingLoad = state.isLoading || isWaitingForRules
        val isBusy = isBlockingLoad || state.isSaving
        val shouldShowLoader = shouldShowMinimumLoader(isBlockingLoad)

        val isInitialContentMissing = state.diaryId.isNullOrBlank()
        val shouldHideContent = shouldShowLoader ||
            isWaitingForRules ||
            (isBlockingLoad && isInitialContentMissing)
        binding.createPageProgress.visibility = if (shouldShowLoader) View.VISIBLE else View.GONE
        setCreatePageContentVisible(!shouldHideContent)
        if (shouldHideContent) {
            setKeyboardDismissOverlaysVisible(false)
        }

        binding.createPageText.isEnabled = !shouldHideContent && !state.isSaving
        binding.createPagePhotoButton.isEnabled = !isBusy && !isRecordingAudio
        binding.createPageAudioButton.isEnabled = !isBusy
        binding.createPagePlayAudioButton.isEnabled = !isBusy && !isRecordingAudio
        binding.createPageSaveButton.isEnabled =
            !isBlockingLoad &&
                !state.isSaving &&
                !isRecordingAudio &&
                canSaveForRules(state)
        binding.createPageSaveButton.text =
            if (state.isSaving) {
                getString(R.string.create_page_save_loading)
            } else {
                getString(R.string.create_page_save_button)
            }
        binding.createPageTextHelper.visibility =
            if (!shouldHideContent && canSaveForRules(state) && state.text.isBlank()) {
                View.VISIBLE
            } else {
                View.GONE
            }
        val hasImage = !state.imageUri.isNullOrBlank()
        binding.createPagePhotoPreviewCard.visibility =
            if (!isBlockingLoad && hasImage) View.VISIBLE else View.GONE
        binding.createPagePhotoButton.text = getString(R.string.create_page_photo_button)
        if (!state.imageUri.isNullOrBlank()) {
            binding.createPagePhotoPreview.apply {
                setPadding(0, 0, 0, 0)
                scaleType = ImageView.ScaleType.CENTER_CROP
                setImageURI(Uri.parse(state.imageUri))
            }
        }
        val hasAudio = !state.audioUri.isNullOrBlank()
        binding.createPageAudioReviewActions.visibility =
            if (!isBlockingLoad && hasAudio && !isRecordingAudio) View.VISIBLE else View.GONE
        binding.createPageAudioStatus.visibility =
            if (!isBlockingLoad && isRecordingAudio) View.VISIBLE else View.GONE
        binding.createPageAudioStatus.text = when {
            isRecordingAudio -> getString(R.string.create_page_audio_recording)
            hasAudio -> getString(R.string.create_page_audio_attached)
            else -> getString(R.string.create_page_audio_empty)
        }
        binding.createPageAudioButton.text =
            if (isRecordingAudio) {
                getString(R.string.create_page_audio_stop)
            } else {
                getString(R.string.create_page_audio_record)
            }

        binding.createPageAvailability.text = when {
            state.isLoading -> getString(R.string.create_page_checking)
            state.canWritePageHere == false -> getString(R.string.create_page_too_far)
            state.hasUserWrittenToday == true -> getString(R.string.create_page_already_written)
            state.canWritePageHere == true && state.hasUserWrittenToday == false ->
                getString(R.string.create_page_available)
            else -> getString(R.string.create_page_checking)
        }
        updateAvailabilityStyle(state)

        if (state.errorMessage != null) {
            showToast(state.errorMessage)
        }
    }

    private fun canSaveForRules(state: CreatePageUiState): Boolean =
        state.canWritePageHere == true && state.hasUserWrittenToday == false

    /**
     * Aggiorna il chip di disponibilità usando la stessa semantica delle regole di dominio.
     */
    private fun updateAvailabilityStyle(state: CreatePageUiState) {
        val isBlocked = state.canWritePageHere == false || state.hasUserWrittenToday == true
        binding.createPageAvailability.setBackgroundResource(
            if (isBlocked) R.drawable.bg_page_warning_chip else R.drawable.bg_page_image_chip,
        )
        binding.createPageAvailability.setTextColor(
            ContextCompat.getColor(
                requireContext(),
                if (isBlocked) R.color.chip_warning_text else R.color.chip_info_text,
            ),
        )
    }

    private fun setCreatePageContentVisible(isVisible: Boolean) {
        val visibility = if (isVisible) View.VISIBLE else View.GONE
        binding.createPageScroll.visibility = visibility
        binding.createPageActionBar.visibility = visibility
    }

    /**
     * Richiede la posizione solo quando il permesso è già disponibile, altrimenti avvia il launcher.
     */
    private fun requestBestAvailableLocation() {
        val hasFineLocation = ContextCompat.checkSelfPermission(
            requireContext(),
            Manifest.permission.ACCESS_FINE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED
        val hasCoarseLocation = ContextCompat.checkSelfPermission(
            requireContext(),
            Manifest.permission.ACCESS_COARSE_LOCATION,
        ) == PackageManager.PERMISSION_GRANTED

        if (hasFineLocation || hasCoarseLocation) {
            viewModel.loadBestAvailableLocation()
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
     * Avvia il flusso fotocamera per l'immagine opzionale della pagina.
     */
    private fun startPageImageCapture() {
        when {
            ContextCompat.checkSelfPermission(
                requireContext(),
                Manifest.permission.CAMERA,
            ) == PackageManager.PERMISSION_GRANTED -> launchCameraForPageImage()

            else -> cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun launchCameraForPageImage() {
        /*
         * Per le immagini delle pagine usiamo lo stesso Fragment CameraX, ma con
         * un tipo diverso. Così tutta la logica camera rimane in un solo file.
         */
        findNavController().navigate(
            R.id.navigation_camera_capture,
            Bundle().apply {
                putString(
                    CameraCaptureFragment.ARG_IMAGE_TYPE,
                    CameraCaptureFragment.IMAGE_TYPE_PAGE,
                )
            },
        )
    }

    /**
     * Alterna registrazione audio e richiesta permesso microfono.
     */
    private fun toggleAudioRecording() {
        if (isRecordingAudio) {
            stopAudioRecording()
            return
        }

        when {
            ContextCompat.checkSelfPermission(
                requireContext(),
                Manifest.permission.RECORD_AUDIO,
            ) == PackageManager.PERMISSION_GRANTED -> startAudioRecording()

            else -> audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    /**
     * Avvia una nuova registrazione audio per la pagina.
     *
     * Il player viene rilasciato prima di registrare per evitare conflitti tra riproduzione
     * e microfono sullo stesso flusso audio.
     */
    private fun startAudioRecording() {
        audioPlayer.release()

        val pageAudio = audioRecorder.createPageAudio()
        pendingPageAudio = pageAudio

        try {
            audioRecorder.start(pageAudio)
            isRecordingAudio = true
            renderState(viewModel.uiState.value ?: return)
        } catch (_: Exception) {
            pageAudio.file.delete()
            pendingPageAudio = null
            isRecordingAudio = false
            showToast(getString(R.string.create_page_audio_unavailable))
        }
    }

    /**
     * Ferma la registrazione e conserva solo audio non vuoti.
     */
    private fun stopAudioRecording() {
        val pageAudio = pendingPageAudio
        val wasRecorded = audioRecorder.stop()
        isRecordingAudio = false

        if (wasRecorded && pageAudio != null && pageAudio.file.length() > 0L) {
            currentPageAudioFile?.delete()
            currentPageAudioFile = pageAudio.file
            viewModel.onAudioRecorded(pageAudio.uri.toString())
        } else {
            pageAudio?.file?.delete()
            showToast(getString(R.string.create_page_audio_too_short))
        }

        pendingPageAudio = null
        renderState(viewModel.uiState.value ?: return)
    }

    /**
     * Riproduce l'audio registrato per consentire revisione prima del salvataggio.
     */
    private fun playRecordedAudio() {
        val audioUri = viewModel.uiState.value?.audioUri
        if (audioUri.isNullOrBlank()) return

        val didStart = audioPlayer.play(audioUri)
        if (!didStart) {
            showToast(getString(R.string.page_detail_audio_unavailable))
        }
    }

    /**
     * Nasconde la tastiera e rimuove focus dall'editor.
     */
    private fun hideKeyboard() {
        binding.createPageText.clearFocus()
        setKeyboardDismissOverlaysVisible(false)
        val inputMethodManager = requireContext()
            .getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        inputMethodManager.hideSoftInputFromWindow(binding.createPageText.windowToken, 0)
    }

    /**
     * Porta il focus sull'editor testo e mostra la tastiera.
     */
    private fun focusTextEditor() {
        if (!binding.createPageText.isEnabled) return

        binding.createPageText.requestFocus()
        val inputMethodManager = requireContext()
            .getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        inputMethodManager.showSoftInput(binding.createPageText, InputMethodManager.SHOW_IMPLICIT)
    }

    /**
     * Torna indietro mantenendo il feedback globale usato dalle transizioni principali.
     */
    private fun navigateBackWithGlobalLoading() {
        hideKeyboard()
        val loadingHost = activity as? GlobalLoadingHost
        if (loadingHost == null) {
            findNavController().popBackStack()
            return
        }

        loadingHost.popBackStackWithGlobalLoading(getString(R.string.global_loading))
    }

    /**
     * Mantiene il loader visibile per un intervallo minimo.
     *
     * Evita transizioni troppo rapide tra loading e contenuto quando posizione/regole
     * arrivano quasi immediatamente.
     */
    private fun shouldShowMinimumLoader(isBusy: Boolean): Boolean {
        if (isBusy) {
            binding.root.removeCallbacks(hideMinimumLoaderRunnable)
            isHoldingLoaderMinimum = false
            if (loaderShownAtMillis == null) {
                loaderShownAtMillis = SystemClock.elapsedRealtime()
            }
            return true
        }

        val shownAt = loaderShownAtMillis ?: return false
        val elapsedMillis = SystemClock.elapsedRealtime() - shownAt
        if (elapsedMillis >= MIN_LOADER_VISIBLE_MILLIS) {
            loaderShownAtMillis = null
            isHoldingLoaderMinimum = false
            return false
        }

        if (!isHoldingLoaderMinimum) {
            isHoldingLoaderMinimum = true
            binding.root.postDelayed(hideMinimumLoaderRunnable, MIN_LOADER_VISIBLE_MILLIS - elapsedMillis)
        }

        return true
    }

    private val hideMinimumLoaderRunnable = Runnable {
        if (_binding == null) return@Runnable

        loaderShownAtMillis = null
        isHoldingLoaderMinimum = false
        val state = viewModel.uiState.value ?: return@Runnable
        renderState(state)
    }

    /**
     * Mantiene compatibilità con il layout senza mostrare overlay aggiuntivi.
     */
    private fun setKeyboardDismissOverlaysVisible(isVisible: Boolean) {
        binding.createPageKeyboardTopDismissOverlay.visibility = View.GONE
        binding.createPageKeyboardBottomDismissOverlay.visibility = View.GONE
    }

    /**
     * Nasconde la tastiera quando l'utente tocca fuori dall'editor.
     */
    private fun handleKeyboardDismissTouch(event: MotionEvent): Boolean {
        if (event.action != MotionEvent.ACTION_DOWN) return false
        if (!binding.createPageText.hasFocus()) return false
        if (isTouchInsideView(binding.createPageText, event)) return false

        hideKeyboard()
        return true
    }

    /**
     * Verifica se il tocco è avvenuto dentro la view indicata.
     */
    private fun isTouchInsideView(view: View, event: MotionEvent): Boolean {
        val bounds = Rect()
        view.getGlobalVisibleRect(bounds)
        return bounds.contains(event.rawX.toInt(), event.rawY.toInt())
    }

    private fun showToast(message: String) {
        if (isAdded) {
            Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
        }
    }

    private class CreatePageViewModelFactory(
        private val appModule: AppModule,
        private val diaryId: String?,
    ) : ViewModelProvider.Factory {
        /**
         * Crea il ViewModel usando la DI manuale dell'app.
         *
         * @param modelClass classe richiesta da `ViewModelProvider`
         * @return istanza di `CreatePageViewModel`
         * @throws ClassCastException se la factory viene usata per un ViewModel diverso
         * @sideEffects nessuno oltre all'allocazione del ViewModel
         * @threadSafety demandata a `ViewModelProvider`
         */
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CreatePageViewModel(
                diaryId = diaryId,
                locationService = appModule.locationService,
                getOrCreateLocalUser = appModule.getOrCreateLocalUserUseCase,
                getDiaryById = appModule.getDiaryByIdUseCase,
                canWritePageHere = appModule.canWritePageHereUseCase,
                hasUserWrittenToday = appModule.hasUserWrittenTodayUseCase,
                addDiaryPage = appModule.addDiaryPageUseCase,
            ) as T
        }
    }

    companion object {
        /**
         * Argomento Navigation con il diario su cui creare la pagina.
         */
        const val ARG_DIARY_ID = "diaryId"

        /**
         * Durata minima del loader iniziale per evitare flicker visivo.
         */
        private const val MIN_LOADER_VISIBLE_MILLIS = 300L
    }
}
