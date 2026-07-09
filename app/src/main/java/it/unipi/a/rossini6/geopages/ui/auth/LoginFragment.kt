package it.unipi.a.rossini6.geopages.ui.auth

import android.content.Context
import android.graphics.Rect
import android.os.Bundle
import android.util.Log
import android.view.LayoutInflater
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.InputMethodManager
import android.widget.Toast
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import androidx.navigation.navOptions
import it.unipi.a.rossini6.geopages.GeoPagesApplication
import it.unipi.a.rossini6.geopages.R
import it.unipi.a.rossini6.geopages.databinding.FragmentLoginBinding
import it.unipi.a.rossini6.geopages.di.AppModule
import it.unipi.a.rossini6.geopages.ui.common.GlobalLoadingHost
import kotlinx.coroutines.launch

/**
 * Schermata di login email/password e Google.
 *
 * Il Fragment gestisce solo binding XML, input utente, launcher Android e navigazione.
 * La logica auth resta nel ViewModel per evitare che lifecycle e repository si mescolino
 * nella UI.
 *
 * @sideEffects mostra toast/loading globale, avvia Credential Manager e naviga dopo auth
 * @threadSafety usare sul main thread Android; il binding è valido solo tra `onCreateView` e `onDestroyView`
 */
class LoginFragment : Fragment() {
    private var _binding: FragmentLoginBinding? = null
    private val binding get() = _binding!!
    private var isGoogleCredentialRequestInProgress = false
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
     * @return root view del layout login
     * @sideEffects inizializza il binding di view
     * @threadSafety chiamato dal framework sul main thread
     */
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentLoginBinding.inflate(inflater, container, false)
        return binding.root
    }

    /**
     * Collega listener UI e osservazione dello stato auth.
     *
     * La navigazione viene consumata subito tramite `onNavigationHandled` per evitare che
     * un nuovo observer ripeta la stessa navigazione dopo una ricreazione della view.
     *
     * @param view root view già creata
     * @param savedInstanceState stato Android ripristinato, se presente
     * @sideEffects registra listener, osserva LiveData e può navigare
     * @threadSafety chiamato dal framework sul main thread
     */
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupKeyboardDismiss()
        binding.loginEmail.doAfterTextChanged { text ->
            viewModel.onEmailChanged(text?.toString().orEmpty())
        }
        binding.loginPassword.doAfterTextChanged { text ->
            viewModel.onPasswordChanged(text?.toString().orEmpty())
        }
        binding.loginButton.setOnClickListener {
            viewModel.signIn()
        }
        binding.loginGoogleButton.setOnClickListener {
            signInWithGoogle()
        }
        binding.loginRegisterButton.setOnClickListener {
            findNavController().navigate(R.id.navigation_register)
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
        binding.loginProgress.visibility = View.GONE
        if (state.isLoading || state.isAuthenticated || state.requiresProfileCompletion) {
            loadingHost?.showGlobalLoading(getString(R.string.global_loading))
        } else if (!isNavigatingAfterAuth) {
            loadingHost?.hideGlobalLoading()
        }
        binding.loginButton.isEnabled = !state.isLoading
        binding.loginGoogleButton.isEnabled = !state.isLoading
        binding.loginRegisterButton.isEnabled = !state.isLoading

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
        if (view != binding.loginEmail && view != binding.loginPassword) {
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
        if (focusedInput != binding.loginEmail && focusedInput != binding.loginPassword) return

        val inputBounds = Rect()
        focusedInput.getGlobalVisibleRect(inputBounds)
        if (!inputBounds.contains(event.rawX.toInt(), event.rawY.toInt())) {
            clearInputFocusAndHideKeyboard()
        }
    }

    private fun clearInputFocusAndHideKeyboard() {
        binding.loginEmail.clearFocus()
        binding.loginPassword.clearFocus()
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

    private fun signInWithGoogle() {
        if (isGoogleCredentialRequestInProgress) return

        viewLifecycleOwner.lifecycleScope.launch {
            isGoogleCredentialRequestInProgress = true
            binding.loginGoogleButton.isEnabled = false
            try {
                val credential = appModule.googleCredentialService.getGoogleIdToken(requireActivity())
                Log.d(TAG, "Google ID token received, signing in with Supabase")
                loadingHost?.showGlobalLoadingImmediately(getString(R.string.global_loading))
                viewModel.signInWithGoogleIdToken(
                    idToken = credential.idToken,
                )
            } catch (_: GetCredentialCancellationException) {
                Log.d(TAG, "Google account picker cancelled")
                // La chiusura volontaria del picker non è un errore utente: non mostriamo toast.
            } catch (error: Exception) {
                Log.e(TAG, "Native Google sign-in failed", error)
                showToast(error.message ?: "Errore durante l'accesso con Google.")
            } finally {
                isGoogleCredentialRequestInProgress = false
                binding.loginGoogleButton.isEnabled = viewModel.uiState.value?.isLoading != true
                if (viewModel.uiState.value?.isLoading != true) {
                    renderState(viewModel.uiState.value ?: return@launch)
                }
            }
        }
    }

    private fun navigateToMap() {
        findNavController().navigate(
            R.id.navigation_map,
            null,
            navOptions {
                popUpTo(R.id.navigation_auth) {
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
                popUpTo(R.id.navigation_auth) {
                    inclusive = true
                }
                launchSingleTop = true
            },
        )
    }

    private val loadingHost: GlobalLoadingHost?
        get() = activity as? GlobalLoadingHost

    private companion object {
        /** Tag stabile per filtrare i log del flusso login. */
        const val TAG = "LoginFragment"
    }
}
