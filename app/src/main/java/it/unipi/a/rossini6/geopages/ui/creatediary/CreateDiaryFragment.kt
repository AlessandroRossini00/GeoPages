package it.unipi.a.rossini6.geopages.ui.creatediary

import android.Manifest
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
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.fragment.findNavController
import androidx.navigation.navOptions
import it.unipi.a.rossini6.geopages.GeoPagesApplication
import it.unipi.a.rossini6.geopages.R
import it.unipi.a.rossini6.geopages.databinding.FragmentCreateDiaryBinding
import it.unipi.a.rossini6.geopages.di.AppModule
import it.unipi.a.rossini6.geopages.ui.camera.CameraCaptureFragment
import it.unipi.a.rossini6.geopages.ui.common.UiEvent
import kotlinx.coroutines.launch

class CreateDiaryFragment : Fragment() {

    private var _binding: FragmentCreateDiaryBinding? = null
    private val binding get() = _binding!!
    private var selectedCoverImageUri: String? = null

    private val viewModel: CreateDiaryViewModel by viewModels {
        CreateDiaryViewModelFactory(appModule)
    }

    private val appModule: AppModule
        get() {
            val application = requireActivity().application
            val geoPagesApplication = application as GeoPagesApplication
            return geoPagesApplication.appModule
        }

    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { isGranted ->
        if (isGranted) {
            launchCameraForCover()
        } else {
            showToast(getString(R.string.create_diary_camera_permission_denied))
        }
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

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentCreateDiaryBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.createDiaryPhotoButton.setOnClickListener {
            startCoverCapture()
        }
        binding.createDiaryButton.setOnClickListener {
            val coverImageUri = selectedCoverImageUri
            if (coverImageUri == null) {
                showToast(getString(R.string.create_diary_cover_required))
            } else {
                viewModel.createDiaryWithCover(coverImageUri)
            }
        }
        requestCurrentLocation()
        observeCameraResult()

        viewModel.uiState.observe(viewLifecycleOwner) { state ->
            renderState(state)
        }
        observeEvents()
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }

    private fun observeCameraResult() {
        /*
         * CameraCaptureFragment salva il risultato nel SavedStateHandle del Fragment
         * precedente. Questo evita di usare la fotocamera di sistema con TakePicture()
         * e mantiene lo scatto dentro l'app con CameraX.
         */
        val savedStateHandle = findNavController().currentBackStackEntry?.savedStateHandle ?: return
        savedStateHandle
            .getLiveData<String>(CameraCaptureFragment.RESULT_IMAGE_URI)
            .observe(viewLifecycleOwner) { imageUri ->
                savedStateHandle.remove<String>(CameraCaptureFragment.RESULT_IMAGE_URI)
                savedStateHandle.remove<String>(CameraCaptureFragment.RESULT_IMAGE_FILE_PATH)
                selectedCoverImageUri = imageUri
                showCoverImage(imageUri)
                viewModel.uiState.value?.let(::renderState)
            }
    }

    private fun renderState(state: CreateDiaryUiState) {
        binding.createDiaryLoadingOverlay.visibility = if (state.isLoading) View.VISIBLE else View.GONE
        binding.createDiaryScroll.visibility = if (state.isLoading) View.GONE else View.VISIBLE
        binding.createDiaryActionBar.visibility = if (state.isLoading) View.GONE else View.VISIBLE
        val hasCoverImage = !selectedCoverImageUri.isNullOrBlank()
        binding.createDiaryPhotoButton.isEnabled = !state.isLoading
        binding.createDiaryButton.isEnabled = !state.isLoading && state.canCreateDiaryHere == true
        binding.createDiaryPosition.text = state.positionText
        binding.createDiaryAvailability.text = when {
            state.canCreateDiaryHere == true && !hasCoverImage -> getString(R.string.create_diary_cover_required)
            state.canCreateDiaryHere == true -> getString(R.string.create_diary_available)
            state.canCreateDiaryHere == false -> getString(R.string.create_diary_too_close)
            else -> getString(R.string.create_diary_checking)
        }
        binding.createDiaryAvailability.setTextColor(
            when (state.canCreateDiaryHere) {
                false -> ContextCompat.getColor(requireContext(), android.R.color.holo_orange_dark)
                else -> ContextCompat.getColor(requireContext(), R.color.purple_700)
            },
        )
        binding.createDiaryButton.text = when {
            state.isLoading -> getString(R.string.create_diary_loading)
            else -> getString(R.string.create_diary_submit_button)
        }

        if (state.errorMessage != null) {
            showToast(state.errorMessage)
        }
    }

    private fun observeEvents() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewLifecycleOwner.repeatOnLifecycle(Lifecycle.State.STARTED) {
                viewModel.events.collect { event ->
                    when (event) {
                        UiEvent.SaveCompleted -> navigateToMapAfterCreation()
                        is UiEvent.ShowMessage -> showToast(event.message)
                        else -> Unit
                    }
                }
            }
        }
    }

    private fun navigateToMapAfterCreation() {
        findNavController().navigate(
            R.id.navigation_map,
            null,
            navOptions {
                popUpTo(R.id.navigation_create_diary) {
                    inclusive = true
                }
                launchSingleTop = true
            },
        )
    }

    private fun startCoverCapture() {
        when {
            ContextCompat.checkSelfPermission(
                requireContext(),
                Manifest.permission.CAMERA,
            ) == PackageManager.PERMISSION_GRANTED -> launchCameraForCover()

            else -> cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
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

    private fun launchCameraForCover() {
        /*
         * Passiamo solo il tipo di immagine. Il Fragment CameraX decidera dove
         * creare il file fisico tramite ImageManager e poi ci restituira l'URI.
         */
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

    private fun showCoverImage(imageUri: String) {
        _binding?.createDiaryCoverPreviewCard?.visibility = View.VISIBLE
        _binding?.createDiaryCoverImage?.apply {
            setPadding(0, 0, 0, 0)
            scaleType = ImageView.ScaleType.CENTER_CROP
            setImageURI(Uri.parse(imageUri))
        }
    }

    private fun showToast(message: String) {
        if (isAdded) {
            Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
        }
    }

    private class CreateDiaryViewModelFactory(
        private val appModule: AppModule,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CreateDiaryViewModel(
                locationService = appModule.locationService,
                getOrCreateLocalUser = appModule.getOrCreateLocalUserUseCase,
                canCreateDiaryHere = appModule.canCreateDiaryHereUseCase,
                createDiary = appModule.createDiaryUseCase,
            ) as T
        }
    }
}
