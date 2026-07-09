package it.unipi.a.rossini6.geopages.ui.auth

import android.content.Context
import android.graphics.Rect
import android.os.Bundle
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import androidx.navigation.navOptions
import it.unipi.a.rossini6.geopages.GeoPagesApplication
import it.unipi.a.rossini6.geopages.R
import it.unipi.a.rossini6.geopages.databinding.FragmentRegisterBinding
import it.unipi.a.rossini6.geopages.di.AppModule
import it.unipi.a.rossini6.geopages.ui.common.GlobalLoadingHost

/**
 * Schermata di registrazione email/password.
 *
 * Il Fragment raccoglie input e renderizza stato; il ViewModel gestisce validazioni di
 * form, chiamate ai use case e destinazione successiva.
 *
 * @sideEffects mostra toast/loading globale e naviga dopo registrazione riuscita
 * @threadSafety usare sul main thread Android; il binding è valido solo tra `onCreateView` e `onDestroyView`
 */
class RegisterFragment : Fragment() {
    private var _binding: FragmentRegisterBinding? = null
    private val binding get() = _binding!!
    private var isNavigatingAfterAuth = false

    private val viewModel: AuthViewModel by viewModels {
        AuthViewModelFactory(appModule)
    }

    private val appModule: AppModule
        get() = (requireActivity().application as GeoPagesApplication).appModule

    /**
     * Crea il binding della schermata.
     *
     * @param inflater inflater fornito dal FragmentManager
     * @param container parent opzionale della view
     * @param savedInstanceState stato Android ripristinato, se presente
     * @return root view del layout registrazione
     * @sideEffects inizializza il binding di view
     * @threadSafety chiamato dal framework sul main thread
     */
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentRegisterBinding.inflate(inflater, container, false)
        return binding.root
    }

    /**
     * Collega input, azioni e osservazione dello stato registrazione.
     *
     * I flag di navigazione vengono consumati dopo l'uso per non ripetere la navigazione
     * quando il Fragment viene ricreato.
     *
     * @param view root view già creata
     * @param savedInstanceState stato Android ripristinato, se presente
     * @sideEffects registra listener, osserva LiveData e può navigare
     * @threadSafety chiamato dal framework sul main thread
     */
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupKeyboardDismiss()
        binding.registerEmail.doAfterTextChanged { text ->
            viewModel.onEmailChanged(text?.toString().orEmpty())
        }
        binding.registerPassword.doAfterTextChanged { text ->
            viewModel.onPasswordChanged(text?.toString().orEmpty())
        }
        binding.registerConfirmPassword.doAfterTextChanged { text ->
            viewModel.onConfirmPasswordChanged(text?.toString().orEmpty())
        }
        binding.registerButton.setOnClickListener {
            viewModel.signUp()
        }
        binding.registerLoginButton.setOnClickListener {
            findNavController().navigateUp()
        }

        viewModel.uiState.observe(viewLifecycleOwner) { state ->
            renderState(state)
            if (state.isAuthenticated) {
                isNavigatingAfterAuth = true
                loadingHost?.showGlobalLoadingImmediately(getString(R.string.global_loading))
                viewModel.onNavigationHandled()
                navigateToMap()
            }
            if (state.requiresProfileCompletion) {
                isNavigatingAfterAuth = true
                loadingHost?.showGlobalLoadingImmediately(getString(R.string.global_loading))
                viewModel.onNavigationHandled()
                navigateToCompleteProfile()
            }
        }
    }

    /**
     * Rilascia il binding della view.
     *
     * @sideEffects invalida il riferimento al binding per evitare leak della view
     * @threadSafety chiamato dal framework sul main thread
     */
    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }

    private fun renderState(state: AuthUiState) {
        binding.registerProgress.visibility = View.GONE
        if (state.isLoading || state.isAuthenticated || state.requiresProfileCompletion) {
            loadingHost?.showGlobalLoading(getString(R.string.global_loading))
        } else if (!isNavigatingAfterAuth) {
            loadingHost?.hideGlobalLoading()
        }
        binding.registerButton.isEnabled = !state.isLoading
        binding.registerLoginButton.isEnabled = !state.isLoading

        state.errorMessage?.let { message ->
            loadingHost?.hideGlobalLoading()
            showToast(message)
        }
        state.successMessage?.let(::showToast)
    }

    private fun setupKeyboardDismiss() {
        installKeyboardDismissListener(binding.root)
    }

    private fun installKeyboardDismissListener(view: View) {
        if (
            view != binding.registerEmail &&
            view != binding.registerPassword &&
            view != binding.registerConfirmPassword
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
            focusedInput != binding.registerEmail &&
            focusedInput != binding.registerPassword &&
            focusedInput != binding.registerConfirmPassword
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
        binding.registerEmail.clearFocus()
        binding.registerPassword.clearFocus()
        binding.registerConfirmPassword.clearFocus()
        requireActivity().currentFocus?.clearFocus()

        val inputMethodManager =
            requireContext().getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
        inputMethodManager.hideSoftInputFromWindow(binding.root.windowToken, 0)
    }

    private fun showToast(message: String) {
        if (isAdded) {
            Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
        }
    }

    private fun navigateToMap() {
        findNavController().navigate(
            R.id.navigation_map,
            null,
            navOptions {
                popUpTo(R.id.navigation_register) {
                    inclusive = true
                }
                launchSingleTop = true
            },
        )
    }

    private fun navigateToCompleteProfile() {
        findNavController().navigate(
            R.id.navigation_complete_profile,
            null,
            navOptions {
                popUpTo(R.id.navigation_register) {
                    inclusive = true
                }
                launchSingleTop = true
            },
        )
    }

    private val loadingHost: GlobalLoadingHost?
        get() = activity as? GlobalLoadingHost
}
