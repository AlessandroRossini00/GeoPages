package it.unipi.a.rossini6.geopages.ui.auth

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.navigation.fragment.findNavController
import androidx.navigation.navOptions
import it.unipi.a.rossini6.geopages.GeoPagesApplication
import it.unipi.a.rossini6.geopages.R
import it.unipi.a.rossini6.geopages.databinding.FragmentLoginBinding
import it.unipi.a.rossini6.geopages.di.AppModule

class LoginFragment : Fragment() {
    private var _binding: FragmentLoginBinding? = null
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
        _binding = FragmentLoginBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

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
            viewModel.signInWithGoogle()
        }
        binding.loginOfflineButton.setOnClickListener {
            viewModel.continueOffline()
        }
        binding.loginRegisterButton.setOnClickListener {
            findNavController().navigate(R.id.navigation_register)
        }

        viewModel.uiState.observe(viewLifecycleOwner) { state ->
            renderState(state)
            if (state.isAuthenticated) {
                viewModel.onNavigationHandled()
                navigateAfterAuth(R.id.navigation_map)
            }
            if (state.requiresProfileCompletion) {
                viewModel.onNavigationHandled()
                navigateAfterAuth(R.id.navigation_complete_profile)
            }
        }
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }

    private fun renderState(state: AuthUiState) {
        binding.loginProgress.visibility = if (state.isLoading) View.VISIBLE else View.GONE
        binding.loginButton.isEnabled = !state.isLoading
        binding.loginGoogleButton.isEnabled = !state.isLoading
        binding.loginOfflineButton.isEnabled = !state.isLoading
        binding.loginRegisterButton.isEnabled = !state.isLoading
        binding.loginStatus.text = if (state.isRemoteAuthAvailable) {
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

    private fun navigateAfterAuth(destinationId: Int) {
        findNavController().navigate(
            destinationId,
            null,
            navOptions {
                popUpTo(R.id.mobile_navigation)
                launchSingleTop = true
            },
        )
    }
}
