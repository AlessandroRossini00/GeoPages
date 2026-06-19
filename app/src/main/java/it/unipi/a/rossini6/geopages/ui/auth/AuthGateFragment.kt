package it.unipi.a.rossini6.geopages.ui.auth

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.fragment.findNavController
import androidx.navigation.navOptions
import it.unipi.a.rossini6.geopages.GeoPagesApplication
import it.unipi.a.rossini6.geopages.R
import it.unipi.a.rossini6.geopages.databinding.FragmentAuthGateBinding
import it.unipi.a.rossini6.geopages.di.AppModule
import it.unipi.a.rossini6.geopages.ui.common.GlobalLoadingHost
/**
 * Fragment che gestisce il flusso UI di autenticazione e completamento profilo.
 * Osserva il ViewModel, aggiorna il binding e gestisce solo interazioni di schermata.
 */
class AuthGateFragment : Fragment() {
    private var _binding: FragmentAuthGateBinding? = null
    private val binding get() = _binding!!

    private val viewModel: AuthGateViewModel by viewModels {
        AuthGateViewModelFactory(appModule)
    }

    private val appModule: AppModule
        get() = (requireActivity().application as GeoPagesApplication).appModule

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentAuthGateBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        loadingHost?.showGlobalLoadingImmediately(getString(R.string.global_loading))

        viewModel.destination.observe(viewLifecycleOwner) { destination ->
            if (destination == AuthGateDestination.Auth) {
                loadingHost?.hideGlobalLoading()
            }

            val destinationId = when (destination) {
                AuthGateDestination.Auth -> R.id.navigation_auth
                AuthGateDestination.CompleteProfile -> R.id.navigation_complete_profile
                AuthGateDestination.Main -> R.id.navigation_map
            }
            findNavController().navigate(
                destinationId,
                null,
                navOptions {
                    popUpTo(R.id.navigation_auth_gate) {
                        inclusive = true
                    }
                },
            )
        }
    }

    override fun onDestroyView() {
        _binding = null
        super.onDestroyView()
    }

    private val loadingHost: GlobalLoadingHost?
        get() = activity as? GlobalLoadingHost

    private class AuthGateViewModelFactory(
        private val appModule: AppModule,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AuthGateViewModel(
                getCurrentUser = appModule.getCurrentUserUseCase,
            ) as T
        }
    }
}
