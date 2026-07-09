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
 * Fragment di instradamento iniziale del flusso auth.
 *
 * Non mostra contenuto applicativo: attende la decisione del ViewModel e sostituisce il
 * gate con login, completamento profilo o mappa. Questo evita di duplicare il controllo
 * utente corrente in più entry point.
 *
 * @sideEffects mostra loading globale e naviga verso la destinazione calcolata
 * @threadSafety usare sul main thread Android; il binding è valido solo tra `onCreateView` e `onDestroyView`
 */
class AuthGateFragment : Fragment() {
    private var _binding: FragmentAuthGateBinding? = null
    private val binding get() = _binding!!

    private val viewModel: AuthGateViewModel by viewModels {
        AuthGateViewModelFactory(appModule)
    }

    private val appModule: AppModule
        get() = (requireActivity().application as GeoPagesApplication).appModule

    /**
     * Crea il binding del gate.
     *
     * @param inflater inflater fornito dal FragmentManager
     * @param container parent opzionale della view
     * @param savedInstanceState stato Android ripristinato, se presente
     * @return root view del layout gate
     * @sideEffects inizializza il binding di view
     * @threadSafety chiamato dal framework sul main thread
     */
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        _binding = FragmentAuthGateBinding.inflate(inflater, container, false)
        return binding.root
    }

    /**
     * Osserva la destinazione iniziale e naviga sostituendo il gate.
     *
     * `popUpTo` inclusivo evita che l'utente torni al gate con il tasto back dopo che la
     * destinazione iniziale è stata decisa.
     *
     * @param view root view già creata
     * @param savedInstanceState stato Android ripristinato, se presente
     * @sideEffects mostra loading globale e naviga
     * @threadSafety chiamato dal framework sul main thread
     */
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

    private val loadingHost: GlobalLoadingHost?
        get() = activity as? GlobalLoadingHost

    private class AuthGateViewModelFactory(
        private val appModule: AppModule,
    ) : ViewModelProvider.Factory {
        /**
         * Crea il ViewModel del gate usando la DI manuale dell'app.
         *
         * @param modelClass classe richiesta da `ViewModelProvider`
         * @return istanza di `AuthGateViewModel`
         * @throws ClassCastException se la factory viene usata per un ViewModel diverso
         * @sideEffects nessuno oltre all'allocazione del ViewModel
         * @threadSafety demandata a `ViewModelProvider`
         */
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return AuthGateViewModel(
                getCurrentUser = appModule.getCurrentUserUseCase,
            ) as T
        }
    }
}
