package it.unipi.a.rossini6.geopages.ui.auth

import android.Manifest
import android.app.DatePickerDialog
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Rect
import android.os.Bundle
import android.view.LayoutInflater
import android.view.MotionEvent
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
import androidx.navigation.navOptions
import it.unipi.a.rossini6.geopages.GeoPagesApplication
import it.unipi.a.rossini6.geopages.R
import it.unipi.a.rossini6.geopages.databinding.FragmentCompleteProfileBinding
import it.unipi.a.rossini6.geopages.di.AppModule
import it.unipi.a.rossini6.geopages.ui.camera.CameraCaptureFragment
import it.unipi.a.rossini6.geopages.ui.common.GlobalLoadingHost
import java.util.Calendar
import java.util.Locale

/**
 * Schermata di completamento del profilo utente.
 *
 * Il Fragment gestisce form, DatePicker, permesso camera e ritorno dalla schermata
 * CameraX. Validazione e salvataggio restano nel ViewModel/use case.
 *
 * @sideEffects richiede permessi, apre la camera interna, mostra toast/loading globale e naviga dopo salvataggio
 * @threadSafety usare sul main thread Android; il binding è valido solo tra `onCreateView` e `onDestroyView`
 */
class CompleteProfileFragment : Fragment() {
    private var _binding: FragmentCompleteProfileBinding? = null
    private val binding get() = _binding!!
    private var isNavigatingAfterCompletion = false

    private val viewModel: CompleteProfileViewModel by viewModels {
        CompleteProfileViewModelFactory(appModule)
    }

    private val appModule: AppModule
        get() = (requireActivity().application as GeoPagesApplication).appModule

    private val loadingHost: GlobalLoadingHost?
        get() = activity as? GlobalLoadingHost

    private val cameraPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) { isGranted ->
        if (isGranted) {
            launchCameraForAvatar()
        } else {
            showToast(getString(R.string.complete_profile_camera_permission_denied))
        }
    }

    /**
     * Crea il binding della schermata.
     *
     * @param inflater inflater fornito dal FragmentManager
     * @param container parent opzionale della view
     * @param savedInstanceState stato Android ripristinato, se presente
     * @return root view del layout completamento profilo
     * @sideEffects inizializza il binding di view
     * @threadSafety chiamato dal framework sul main thread
     */
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentCompleteProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    /**
     * Collega form, picker, camera e osservazione dello stato profilo.
     *
     * Quando il profilo è completato, l'evento viene consumato prima della navigazione per
     * evitare rientri multipli verso la mappa dopo ricreazioni della view.
     *
     * @param view root view già creata
     * @param savedInstanceState stato Android ripristinato, se presente
     * @sideEffects registra listener, osserva LiveData, può aprire camera e navigare
     * @threadSafety chiamato dal framework sul main thread
     */
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupKeyboardDismiss()
        binding.completeProfileAvatar.setImageResource(R.drawable.ic_photo_20)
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
                isNavigatingAfterCompletion = true
                loadingHost?.showGlobalLoadingImmediately(getString(R.string.global_loading))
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

    /**
     * Rilascia il binding della view e chiude il loading se non stiamo navigando.
     *
     * @sideEffects può nascondere il loading globale e invalida il binding
     * @threadSafety chiamato dal framework sul main thread
     */
    override fun onDestroyView() {
        if (!isNavigatingAfterCompletion) {
            loadingHost?.hideGlobalLoading()
        }
        _binding = null
        super.onDestroyView()
    }

    private fun observeCameraResult() {
        /*
         * Il profilo non apre una app fotocamera esterna. La foto arriva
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
        if (state.isLoading) {
            loadingHost?.showGlobalLoading(getString(R.string.global_loading))
        } else if (!state.isCompleted && !isNavigatingAfterCompletion) {
            loadingHost?.hideGlobalLoading()
        }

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

    private fun setupKeyboardDismiss() {
        installKeyboardDismissListener(binding.root)
    }

    private fun installKeyboardDismissListener(view: View) {
        if (
            view != binding.completeProfileUsername &&
            view != binding.completeProfileFullName
        ) {
            view.setOnTouchListener { _, event ->
                if (event.action == MotionEvent.ACTION_DOWN) {
                    clearInputFocusIfTouchIsOutsideFocusedInput(event)
                }
                false
            }
        }

        if (view is ViewGroup) {
            for (index in 0 until view.childCount) {
                installKeyboardDismissListener(view.getChildAt(index))
            }
        }
    }

    private fun clearInputFocusIfTouchIsOutsideFocusedInput(event: MotionEvent) {
        val focusedInput = requireActivity().currentFocus ?: return
        if (
            focusedInput != binding.completeProfileUsername &&
            focusedInput != binding.completeProfileFullName
        ) {
            return
        }

        val inputBounds = Rect()
        focusedInput.getGlobalVisibleRect(inputBounds)
        if (!inputBounds.contains(event.rawX.toInt(), event.rawY.toInt())) {
            clearInputFocusAndHideKeyboard()
        }
    }

    private fun clearInputFocusAndHideKeyboard() {
        binding.completeProfileUsername.clearFocus()
        binding.completeProfileFullName.clearFocus()
        requireActivity().currentFocus?.clearFocus()

        val inputMethodManager =
            requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        inputMethodManager.hideSoftInputFromWindow(binding.root.windowToken, 0)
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
            imageTintList = null
            clearColorFilter()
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
        /**
         * Crea il ViewModel profilo usando la DI manuale dell'app.
         *
         * @param modelClass classe richiesta da `ViewModelProvider`
         * @return istanza di `CompleteProfileViewModel`
         * @throws ClassCastException se la factory viene usata per un ViewModel diverso
         * @sideEffects nessuno oltre all'allocazione del ViewModel
         * @threadSafety demandata a `ViewModelProvider`
         */
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return CompleteProfileViewModel(
                getCurrentUser = appModule.getCurrentUserUseCase,
                completeUserProfile = appModule.completeUserProfileUseCase,
            ) as T
        }
    }
}
