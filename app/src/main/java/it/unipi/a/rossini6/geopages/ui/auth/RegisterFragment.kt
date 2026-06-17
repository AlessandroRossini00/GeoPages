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
import it.unipi.a.rossini6.geopages.databinding.FragmentRegisterBinding
import it.unipi.a.rossini6.geopages.di.AppModule
import it.unipi.a.rossini6.geopages.ui.common.GlobalLoadingHost

class RegisterFragment : Fragment() {
    private var _binding: FragmentRegisterBinding? = null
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
        _binding = FragmentRegisterBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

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
                viewModel.onNavigationHandled()
                navigateToAuthGate()
            }
            if (state.requiresProfileCompletion) {
                viewModel.onNavigationHandled()
                navigateToAuthGate()
            }
        }
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }

    private fun renderState(state: AuthUiState) {
        binding.registerProgress.visibility = if (state.isLoading) View.VISIBLE else View.GONE
        binding.registerButton.isEnabled = !state.isLoading
        binding.registerLoginButton.isEnabled = !state.isLoading
        binding.registerStatus.text = if (state.isRemoteAuthAvailable) {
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

    private fun navigateToAuthGate() {
        loadingHost?.showGlobalLoadingImmediately(getString(R.string.global_loading))
        findNavController().navigate(
            R.id.navigation_auth_gate,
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
