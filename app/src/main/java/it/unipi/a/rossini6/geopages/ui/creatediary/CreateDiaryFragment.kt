package it.unipi.a.rossini6.geopages.ui.creatediary

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.pm.PackageManager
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
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.fragment.findNavController
import it.unipi.a.rossini6.geopages.R
import it.unipi.a.rossini6.geopages.core.location.LocationService
import it.unipi.a.rossini6.geopages.core.media.ImageManager
import it.unipi.a.rossini6.geopages.data.local.database.GeoPagesDatabase
import it.unipi.a.rossini6.geopages.data.repository.LocalAuthRepository
import it.unipi.a.rossini6.geopages.data.repository.LocalDiaryRepository
import it.unipi.a.rossini6.geopages.databinding.FragmentCreateDiaryBinding
import it.unipi.a.rossini6.geopages.domain.usecase.auth.CreateLocalUserUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.auth.GetCurrentUserUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.diary.CanCreateDiaryHereUseCase
import it.unipi.a.rossini6.geopages.domain.usecase.diary.CreateDiaryUseCase

class CreateDiaryFragment : Fragment() {

    private var _binding: FragmentCreateDiaryBinding? = null
    private val binding get() = _binding!!
    private var pendingCoverImage: ImageManager.LocalImage? = null

    private val viewModel: CreateDiaryViewModel by viewModels {
        CreateDiaryViewModelFactory(
            context = requireContext().applicationContext,
        )
    }

    private val takePictureLauncher = registerForActivityResult(
        ActivityResultContracts.TakePicture(),
    ) { didTakePicture ->
        val coverImage = pendingCoverImage
        if (didTakePicture && coverImage != null) {
            _binding?.createDiaryCoverImage?.apply {
                setPadding(0, 0, 0, 0)
                scaleType = ImageView.ScaleType.CENTER_CROP
                setImageURI(coverImage.uri)
            }
            viewModel.createDiaryWithCover(coverImage.uri.toString())
        } else {
            ImageManager.deleteImageIfEmpty(coverImage?.file)
            showToast(getString(R.string.create_diary_camera_cancelled))
        }
        pendingCoverImage = null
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

        binding.createDiaryCoverImage.setImageResource(R.drawable.ic_map_24)
        binding.createDiaryButton.setOnClickListener {
            startCoverCapture()
        }
        requestCurrentLocation()

        viewModel.uiState.observe(viewLifecycleOwner) { state ->
            renderState(state)
            state.createdDiaryId?.let { diaryId ->
                viewModel.onNavigationHandled()
                findNavController().navigate(
                    R.id.navigation_diary_detail,
                    Bundle().apply { putString("diaryId", diaryId) },
                )
            }
        }
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }

    private fun renderState(state: CreateDiaryUiState) {
        binding.createDiaryProgress.visibility = if (state.isLoading) View.VISIBLE else View.GONE
        binding.createDiaryButton.isEnabled = !state.isLoading && state.canCreateDiaryHere == true
        binding.createDiaryPosition.text = state.positionText
        binding.createDiaryAvailability.text = when (state.canCreateDiaryHere) {
            true -> getString(R.string.create_diary_available)
            false -> getString(R.string.create_diary_too_close)
            null -> getString(R.string.create_diary_checking)
        }

        if (state.errorMessage != null) {
            showToast(state.errorMessage)
        }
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
        val coverImage = ImageManager.createDiaryCoverImage(requireContext())
        pendingCoverImage = coverImage

        try {
            takePictureLauncher.launch(coverImage.uri)
        } catch (_: ActivityNotFoundException) {
            ImageManager.deleteImageIfEmpty(coverImage.file)
            pendingCoverImage = null
            showToast(getString(R.string.create_diary_camera_unavailable))
        }
    }

    private fun showToast(message: String) {
        if (isAdded) {
            Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
        }
    }

    private class CreateDiaryViewModelFactory(
        private val context: android.content.Context,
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
            val canCreateDiaryHere = CanCreateDiaryHereUseCase(diaryRepository)
            return CreateDiaryViewModel(
                locationService = LocationService(context),
                getCurrentUser = GetCurrentUserUseCase(authRepository),
                createLocalUser = CreateLocalUserUseCase(authRepository),
                canCreateDiaryHere = canCreateDiaryHere,
                createDiary = CreateDiaryUseCase(
                    diaryRepository = diaryRepository,
                    canCreateDiaryHereUseCase = canCreateDiaryHere,
                ),
            ) as T
        }
    }
}
