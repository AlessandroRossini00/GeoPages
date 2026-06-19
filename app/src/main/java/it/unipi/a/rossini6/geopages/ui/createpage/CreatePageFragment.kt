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
 * Fragment che gestisce la schermata di creazione pagina e le sue regole di salvataggio.
 * Osserva il ViewModel, aggiorna il binding e gestisce solo interazioni di schermata.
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

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentCreatePageBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        requireActivity().onBackPressedDispatcher.addCallback(
            viewLifecycleOwner,
            object : OnBackPressedCallback(true) {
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
         * un tipo diverso. Cosi tutta la logica camera rimane in un solo file.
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

    private fun playRecordedAudio() {
        val audioUri = viewModel.uiState.value?.audioUri
        if (audioUri.isNullOrBlank()) return

        val didStart = audioPlayer.play(audioUri)
        if (!didStart) {
            showToast(getString(R.string.page_detail_audio_unavailable))
        }
    }

    private fun hideKeyboard() {
        binding.createPageText.clearFocus()
        setKeyboardDismissOverlaysVisible(false)
        val inputMethodManager = requireContext()
            .getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        inputMethodManager.hideSoftInputFromWindow(binding.createPageText.windowToken, 0)
    }

    private fun focusTextEditor() {
        if (!binding.createPageText.isEnabled) return

        binding.createPageText.requestFocus()
        val inputMethodManager = requireContext()
            .getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        inputMethodManager.showSoftInput(binding.createPageText, InputMethodManager.SHOW_IMPLICIT)
    }

    private fun navigateBackWithGlobalLoading() {
        hideKeyboard()
        val loadingHost = activity as? GlobalLoadingHost
        if (loadingHost == null) {
            findNavController().popBackStack()
            return
        }

        loadingHost.popBackStackWithGlobalLoading(getString(R.string.global_loading))
    }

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

    private fun setKeyboardDismissOverlaysVisible(isVisible: Boolean) {
        binding.createPageKeyboardTopDismissOverlay.visibility = View.GONE
        binding.createPageKeyboardBottomDismissOverlay.visibility = View.GONE
    }

    private fun handleKeyboardDismissTouch(event: MotionEvent): Boolean {
        if (event.action != MotionEvent.ACTION_DOWN) return false
        if (!binding.createPageText.hasFocus()) return false
        if (isTouchInsideView(binding.createPageText, event)) return false

        hideKeyboard()
        return true
    }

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
        const val ARG_DIARY_ID = "diaryId"
        private const val MIN_LOADER_VISIBLE_MILLIS = 300L
    }
}
