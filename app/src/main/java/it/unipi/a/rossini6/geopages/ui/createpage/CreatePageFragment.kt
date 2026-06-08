package it.unipi.a.rossini6.geopages.ui.createpage

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.ImageView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.fragment.findNavController
import it.unipi.a.rossini6.geopages.GeoPagesApplication
import it.unipi.a.rossini6.geopages.R
import it.unipi.a.rossini6.geopages.core.media.AudioRecorder
import it.unipi.a.rossini6.geopages.databinding.FragmentCreatePageBinding
import it.unipi.a.rossini6.geopages.di.AppModule
import it.unipi.a.rossini6.geopages.ui.camera.CameraCaptureFragment
import java.io.File

class CreatePageFragment : Fragment() {

    private var _binding: FragmentCreatePageBinding? = null
    private val binding get() = _binding!!
    private var hasRequestedLocation = false
    private var pendingPageAudio: AudioRecorder.LocalAudio? = null
    private var currentPageImageFile: File? = null
    private var currentPageAudioFile: File? = null
    private var isRecordingAudio = false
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
            viewModel.loadCurrentLocation()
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

        binding.createPageText.doAfterTextChanged { text ->
            viewModel.onTextChanged(text?.toString().orEmpty())
        }
        binding.createPageText.setOnFocusChangeListener { _, hasFocus ->
            setKeyboardDismissOverlaysVisible(hasFocus)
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
                requestCurrentLocation()
            }
        }
        viewModel.pageSaved.observe(viewLifecycleOwner) { wasSaved ->
            if (wasSaved == true) {
                viewModel.onSaveNavigationHandled()
                findNavController().popBackStack()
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
        val isBusy = state.isLoading || state.isSaving
        binding.createPageProgress.visibility = if (isBusy) View.VISIBLE else View.GONE
        setCreatePageContentVisible(!isBusy)
        if (isBusy) {
            setKeyboardDismissOverlaysVisible(false)
        }

        binding.createPageDiaryTitle.text = state.diaryTitle
        binding.createPagePosition.text = listOf(state.positionText, state.distanceText)
            .filter { it.isNotBlank() }
            .joinToString(separator = "\n")
        binding.createPageText.isEnabled = !isBusy && canSaveForRules(state)
        binding.createPagePhotoButton.isEnabled = !isBusy && !isRecordingAudio
        binding.createPageAudioButton.isEnabled = !isBusy
        binding.createPagePlayAudioButton.isEnabled = !isBusy && !isRecordingAudio
        binding.createPageSaveButton.isEnabled =
            !isBusy &&
                !isRecordingAudio &&
                canSaveForRules(state) &&
                state.text.isNotBlank()
        val hasImage = !state.imageUri.isNullOrBlank()
        binding.createPagePhotoPreview.visibility =
            if (!isBusy && hasImage) View.VISIBLE else View.GONE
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
            if (!isBusy && hasAudio && !isRecordingAudio) View.VISIBLE else View.GONE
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

        if (state.errorMessage != null) {
            showToast(state.errorMessage)
        }
    }

    private fun canSaveForRules(state: CreatePageUiState): Boolean =
        state.canWritePageHere == true && state.hasUserWrittenToday == false

    private fun setCreatePageContentVisible(isVisible: Boolean) {
        val visibility = if (isVisible) View.VISIBLE else View.GONE
        binding.createPageTitle.visibility = visibility
        binding.createPageDiaryTitle.visibility = visibility
        binding.createPagePosition.visibility = visibility
        binding.createPageAvailability.visibility = visibility
        binding.createPageMediaActions.visibility = visibility
        binding.createPageAudioStatus.visibility = visibility
        binding.createPageText.visibility = visibility
        binding.createPageSaveButton.visibility = visibility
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
            viewModel.loadCurrentLocation()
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

    private fun setKeyboardDismissOverlaysVisible(isVisible: Boolean) {
        val visibility = if (isVisible) View.VISIBLE else View.GONE
        binding.createPageKeyboardTopDismissOverlay.visibility = visibility
        binding.createPageKeyboardBottomDismissOverlay.visibility = visibility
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
                getCurrentUser = appModule.getCurrentUserUseCase,
                createLocalUser = appModule.createLocalUserUseCase,
                getDiaryById = appModule.getDiaryByIdUseCase,
                canWritePageHere = appModule.canWritePageHereUseCase,
                hasUserWrittenToday = appModule.hasUserWrittenTodayUseCase,
                addDiaryPage = appModule.addDiaryPageUseCase,
            ) as T
        }
    }

    companion object {
        const val ARG_DIARY_ID = "diaryId"
    }
}
