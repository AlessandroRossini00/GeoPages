package it.unipi.a.rossini6.geopages.ui.auth

import android.Manifest
import android.app.DatePickerDialog
import android.content.pm.PackageManager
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
import androidx.navigation.navOptions
import it.unipi.a.rossini6.geopages.GeoPagesApplication
import it.unipi.a.rossini6.geopages.R
import it.unipi.a.rossini6.geopages.databinding.FragmentCompleteProfileBinding
import it.unipi.a.rossini6.geopages.di.AppModule
import it.unipi.a.rossini6.geopages.ui.camera.CameraCaptureFragment
import java.util.Calendar
import java.util.Locale

class CompleteProfileFragment : Fragment() {
    private var _binding: FragmentCompleteProfileBinding? = null
    private val binding get() = _binding!!

    private val viewModel: CompleteProfileViewModel by viewModels {
        CompleteProfileViewModelFactory(appModule)
    }

    private val appModule: AppModule
        get() = (requireActivity().application as GeoPagesApplication).appModule

    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { isGranted ->
        if (isGranted) {
            launchCameraForAvatar()
        } else {
            showToast(getString(R.string.complete_profile_camera_permission_denied))
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentCompleteProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.completeProfileAvatar.setImageResource(R.drawable.ic_home_black_24dp)
        binding.completeProfileUsername.doAfterTextChanged { text ->
            viewModel.onUsernameChanged(text?.toString().orEmpty())
        }
        binding.completeProfileFullName.doAfterTextChanged { text ->
            viewModel.onFullNameChanged(text?.toString().orEmpty())
        }
        binding.completeProfileBirthDate.setOnClickListener {
            showBirthDatePicker()
        }
        binding.completeProfileCameraButton.setOnClickListener {
            startAvatarCapture()
        }
        binding.completeProfileSaveButton.setOnClickListener {
            viewModel.save()
        }
        observeCameraResult()

        viewModel.uiState.observe(viewLifecycleOwner) { state ->
            renderState(state)
            if (state.isCompleted) {
                viewModel.onNavigationHandled()
                findNavController().navigate(
                    R.id.navigation_map,
                    null,
                    navOptions {
                        popUpTo(R.id.mobile_navigation)
                        launchSingleTop = true
                    },
                )
            }
        }
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }

    private fun observeCameraResult() {
        /*
         * Il profilo non apre piu una app fotocamera esterna. La foto arriva
         * dalla schermata CameraX interna, che torna qui usando SavedStateHandle.
         */
        val savedStateHandle = findNavController().currentBackStackEntry?.savedStateHandle ?: return
        savedStateHandle
            .getLiveData<String>(CameraCaptureFragment.RESULT_IMAGE_URI)
            .observe(viewLifecycleOwner) { imageUri ->
                savedStateHandle.remove<String>(CameraCaptureFragment.RESULT_IMAGE_URI)
                savedStateHandle.remove<String>(CameraCaptureFragment.RESULT_IMAGE_FILE_PATH)
                showAvatar(imageUri)
                viewModel.onAvatarSelected(imageUri)
            }
    }

    private fun renderState(state: CompleteProfileUiState) {
        binding.completeProfileProgress.visibility = if (state.isLoading) View.VISIBLE else View.GONE
        binding.completeProfileSaveButton.isEnabled = !state.isLoading
        binding.completeProfileCameraButton.isEnabled = !state.isLoading

        if (binding.completeProfileUsername.text.toString() != state.username) {
            binding.completeProfileUsername.setText(state.username)
        }
        if (binding.completeProfileFullName.text.toString() != state.fullName) {
            binding.completeProfileFullName.setText(state.fullName)
        }
        binding.completeProfileBirthDate.text = state.birthDate.ifBlank {
            getString(R.string.complete_profile_birth_date_hint)
        }
        state.avatarUri?.let(::showAvatar)
        state.errorMessage?.let(::showToast)
    }

    private fun showBirthDatePicker() {
        val calendar = Calendar.getInstance()
        DatePickerDialog(
            requireContext(),
            { _, year, month, dayOfMonth ->
                val birthDate = String.format(
                    Locale.US,
                    "%04d-%02d-%02d",
                    year,
                    month + 1,
                    dayOfMonth,
                )
                viewModel.onBirthDateChanged(birthDate)
            },
            calendar.get(Calendar.YEAR),
            calendar.get(Calendar.MONTH),
            calendar.get(Calendar.DAY_OF_MONTH),
        ).show()
    }

    private fun startAvatarCapture() {
        when {
            ContextCompat.checkSelfPermission(
                requireContext(),
                Manifest.permission.CAMERA,
            ) == PackageManager.PERMISSION_GRANTED -> launchCameraForAvatar()

            else -> cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
        }
    }

    private fun launchCameraForAvatar() {
        /*
         * IMAGE_TYPE_AVATAR fa salvare la foto nella cartella avatar gestita da
         * ImageManager dentro CameraCaptureFragment. Nessuna galleria viene aperta.
         */
        findNavController().navigate(
            R.id.navigation_camera_capture,
            Bundle().apply {
                putString(
                    CameraCaptureFragment.ARG_IMAGE_TYPE,
                    CameraCaptureFragment.IMAGE_TYPE_AVATAR,
                )
            },
        )
    }

    private fun showAvatar(uri: String) {
        _binding?.completeProfileAvatar?.apply {
            setPadding(0, 0, 0, 0)
            scaleType = ImageView.ScaleType.CENTER_CROP
            setImageURI(android.net.Uri.parse(uri))
        }
    }

    private fun showToast(message: String) {
        if (isAdded) {
            Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
        }
    }

    private class CompleteProfileViewModelFactory(
        private val appModule: AppModule,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CompleteProfileViewModel(
                getCurrentUser = appModule.getCurrentUserUseCase,
                completeUserProfile = appModule.completeUserProfileUseCase,
            ) as T
        }
    }
}
