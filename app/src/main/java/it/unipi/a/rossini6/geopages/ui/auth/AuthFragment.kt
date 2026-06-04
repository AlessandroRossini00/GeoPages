package it.unipi.a.rossini6.geopages.ui.auth

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.fragment.findNavController
import it.unipi.a.rossini6.geopages.GeoPagesApplication
import it.unipi.a.rossini6.geopages.R
import it.unipi.a.rossini6.geopages.databinding.FragmentAuthBinding
import it.unipi.a.rossini6.geopages.di.AppModule

class AuthFragment : Fragment() {
    private var _binding: FragmentAuthBinding? = null
    private val binding get() = _binding!!

    private val viewModel: AuthViewModel by viewModels {
        AuthViewModelFactory(appModule)
    }

    private val appModule: AppModule
        get() = (requireActivity().application as GeoPagesApplication).appModule

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentAuthBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.authEmail.doAfterTextChanged { text ->
            viewModel.onEmailChanged(text?.toString().orEmpty())
        }
        binding.authPassword.doAfterTextChanged { text ->
            viewModel.onPasswordChanged(text?.toString().orEmpty())
        }
        binding.authUsername.doAfterTextChanged { text ->
            viewModel.onUsernameChanged(text?.toString().orEmpty())
        }
        binding.authLoginButton.setOnClickListener {
            viewModel.signIn()
        }
        binding.authRegisterButton.setOnClickListener {
            viewModel.signUp()
        }
        binding.authGoogleButton.setOnClickListener {
            viewModel.signInWithGoogle()
        }
        binding.authOfflineButton.setOnClickListener {
            viewModel.continueOffline()
        }

        viewModel.uiState.observe(viewLifecycleOwner) { state ->
            renderState(state)
            if (state.isAuthenticated) {
                viewModel.onNavigationHandled()
                findNavController().navigate(R.id.navigation_map)
            }
        }
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }

    private fun renderState(state: AuthUiState) {
        binding.authProgress.visibility = if (state.isLoading) View.VISIBLE else View.GONE
        binding.authLoginButton.isEnabled = !state.isLoading
        binding.authRegisterButton.isEnabled = !state.isLoading
        binding.authGoogleButton.isEnabled = !state.isLoading
        binding.authOfflineButton.isEnabled = !state.isLoading
        binding.authStatus.text = if (state.isRemoteAuthAvailable) {
            getString(R.string.auth_supabase_configured)
        } else {
            getString(R.string.auth_supabase_missing)
        }

        state.errorMessage?.let(::showToast)
        state.successMessage?.let(::showToast)
    }

    private fun showToast(message: String) {
        if (isAdded) {
            Toast.makeText(requireContext(), message, Toast.LENGTH_SHORT).show()
        }
    }

    private class AuthViewModelFactory(
        private val appModule: AppModule,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AuthViewModel(
                getCurrentUser = appModule.getCurrentUserUseCase,
                createLocalUser = appModule.createLocalUserUseCase,
                isRemoteAuthAvailable = appModule.isRemoteAuthAvailableUseCase,
                hasRemoteSession = appModule.hasRemoteSessionUseCase,
                signIn = appModule.signInUseCase,
                signUp = appModule.signUpUseCase,
                signInWithGoogle = appModule.signInWithGoogleUseCase,
            ) as T
        }
    }
}
