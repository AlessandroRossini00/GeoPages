package it.unipi.a.rossini6.geopages.ui.createpage

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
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
import it.unipi.a.rossini6.geopages.R
import it.unipi.a.rossini6.geopages.core.location.LocationService
import it.unipi.a.rossini6.geopages.core.media.AudioPlayer
import it.unipi.a.rossini6.geopages.core.media.AudioRecorder
import it.unipi.a.rossini6.geopages.core.media.ImageManager
import it.unipi.a.rossini6.geopages.data.local.database.GeoPagesDatabase
import it.unipi.a.rossini6.geopages.data.repository.LocalAuthRepository
import it.unipi.a.rossini6.geopages.data.repository.LocalDiaryRepository
import it.unipi.a.rossini6.geopages.databinding.FragmentCreatePageBinding
import it.unipi.a.rossini6.geopages.domain.usecase.auth.CreateLocalUserUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.auth.GetCurrentUserUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.diary.GetDiaryByIdUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.page.AddDiaryPageUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.page.CanWritePageHereUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.page.HasUserWrittenTodayUseCase
import java.io.File

class CreatePageFragment : Fragment() {

    private var _binding: FragmentCreatePageBinding? = null
    private val binding get() = _binding!!
    private var hasRequestedLocation = false
    private var pendingPageImage: ImageManager.LocalImage? = null
    private var pendingPageAudio: AudioRecorder.LocalAudio? = null
    private var currentPageImageFile: File? = null
    private var currentPageAudioFile: File? = null
    private var isRecordingAudio = false
    private val audioRecorder by lazy { AudioRecorder(requireContext().applicationContext) }
    private val audioPlayer by lazy { AudioPlayer(requireContext().applicationContext) }

    private val viewModel: CreatePageViewModel by viewModels {
        CreatePageViewModelFactory(
            context = requireContext().applicationContext,
            diaryId = arguments?.getString(ARG_DIARY_ID),
        )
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

    private val takePictureLauncher = registerForActivityResult(
        ActivityResultContracts.TakePicture(),
    ) { didTakePicture ->
        val pageImage = pendingPageImage
        if (didTakePicture && pageImage != null) {
            currentPageImageFile?.delete()
            currentPageImageFile = pageImage.file
            viewModel.onImageCaptured(pageImage.uri.toString())
        } else {
            ImageManager.deleteImageIfEmpty(pageImage?.file)
            showToast(getString(R.string.create_page_camera_cancelled))
        }
        pendingPageImage = null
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
        binding.createPageProgress.visibility =
            if (state.isLoading || state.isSaving) View.VISIBLE else View.GONE
        binding.createPageDiaryTitle.text = state.diaryTitle
        binding.createPagePosition.text = listOf(state.positionText, state.distanceText)
            .filter { it.isNotBlank() }
            .joinToString(separator = "\n")
        binding.createPageText.isEnabled = !state.isLoading && !state.isSaving && canSaveForRules(state)
        binding.createPagePhotoButton.isEnabled = !state.isLoading && !state.isSaving && !isRecordingAudio
        binding.createPageAudioButton.isEnabled = !state.isLoading && !state.isSaving
        binding.createPagePlayAudioButton.isEnabled = !state.isLoading && !state.isSaving && !isRecordingAudio
        binding.createPageSaveButton.isEnabled =
            !state.isLoading &&
                !state.isSaving &&
                !isRecordingAudio &&
                canSaveForRules(state) &&
                state.text.isNotBlank()
        val hasImage = !state.imageUri.isNullOrBlank()
        binding.createPagePhotoPreview.visibility = if (hasImage) View.VISIBLE else View.GONE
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
            if (hasAudio && !isRecordingAudio) View.VISIBLE else View.GONE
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
        val pageImage = ImageManager.createPageImage(requireContext())
        pendingPageImage = pageImage

        try {
            takePictureLauncher.launch(pageImage.uri)
        } catch (_: ActivityNotFoundException) {
            ImageManager.deleteImageIfEmpty(pageImage.file)
            pendingPageImage = null
            showToast(getString(R.string.create_page_camera_unavailable))
        }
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

    private fun showToast(message: String) {
        if (isAdded) {
            Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
        }
    }

    private class CreatePageViewModelFactory(
        private val context: android.content.Context,
        private val diaryId: String?,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            val database = GeoPagesDatabase.getInstance(context)
            val authRepository = LocalAuthRepository(database.userProfileDao())
            val diaryRepository = LocalDiaryRepository(
                diaryDao = database.diaryDao(),
                diaryPageDao = database.diaryPageDao(),
                commentDao = database.commentDao(),
                favoriteDao = database.favoriteDao(),
            )
            val canWritePageHere = CanWritePageHereUseCase(diaryRepository)
            val hasUserWrittenToday = HasUserWrittenTodayUseCase(diaryRepository)
            return CreatePageViewModel(
                diaryId = diaryId,
                locationService = LocationService(context),
                getCurrentUser = GetCurrentUserUseCase(authRepository),
                createLocalUser = CreateLocalUserUseCase(authRepository),
                getDiaryById = GetDiaryByIdUseCase(diaryRepository),
                canWritePageHere = canWritePageHere,
                hasUserWrittenToday = hasUserWrittenToday,
                addDiaryPage = AddDiaryPageUseCase(
                    diaryRepository = diaryRepository,
                    canWritePageHereUseCase = canWritePageHere,
                    hasUserWrittenTodayUseCase = hasUserWrittenToday,
                ),
            ) as T
        }
    }

    companion object {
        const val ARG_DIARY_ID = "diaryId"
    }
}
