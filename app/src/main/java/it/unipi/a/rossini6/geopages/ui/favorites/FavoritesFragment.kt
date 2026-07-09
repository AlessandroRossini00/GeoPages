package it.unipi.a.rossini6.geopages.ui.favorites

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.ComposeView
import androidx.compose.ui.platform.ViewCompositionStrategy
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.navigation.fragment.findNavController
import it.unipi.a.rossini6.geopages.GeoPagesApplication
import it.unipi.a.rossini6.geopages.R
import it.unipi.a.rossini6.geopages.di.AppModule
import it.unipi.a.rossini6.geopages.ui.common.GlobalLoadingHost

/**
 * Host Fragment della schermata Preferiti implementata in Compose.
 *
 * Mantiene l'integrazione con Navigation, DI manuale e loading globale dell'Activity,
 * lasciando a `FavoritesScreen` il rendering della lista.
 *
 * @sideEffects crea una `ComposeView`, osserva LiveData, aggiorna loading globale e naviga al dettaglio pagina
 * @threadSafety usare sul main thread Android; la composizione segue il lifecycle della view
 */
class FavoritesFragment : Fragment() {

    private val composeUiState = mutableStateOf(FavoritesUiState(isLoading = true))

    private val viewModel: FavoritesViewModel by viewModels {
        FavoritesViewModelFactory(appModule)
    }

    private val appModule: AppModule
        get() {
            val application = requireActivity().application
            val geoPagesApplication = application as GeoPagesApplication
            return geoPagesApplication.appModule
        }

    private val loadingHost: GlobalLoadingHost?
        get() = activity as? GlobalLoadingHost

    /**
     * Crea la `ComposeView` che renderizza i preferiti.
     *
     * Usiamo `DisposeOnViewTreeLifecycleDestroyed` per evitare che la composizione sopravviva
     * alla view del Fragment durante navigazioni o ricreazioni.
     *
     * @param inflater inflater fornito dal FragmentManager
     * @param container parent opzionale della view
     * @param savedInstanceState stato Android ripristinato, se presente
     * @return root view Compose della schermata
     * @sideEffects inizializza la composizione Compose e registra il callback di navigazione
     * @threadSafety chiamato dal framework sul main thread
     */
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?,
    ): View {
        return ComposeView(requireContext()).apply {
            setViewCompositionStrategy(ViewCompositionStrategy.DisposeOnViewTreeLifecycleDestroyed)
            setContent {
                FavoritesScreen(
                    state = composeUiState.value,
                    title = getString(R.string.title_favorites),
                    emptyMessage = getString(R.string.favorites_empty_pages),
                    onPageClick = { pageId ->
                        findNavController().navigate(
                            R.id.navigation_page_detail,
                            Bundle().apply { putString("pageId", pageId) },
                        )
                    },
                )
            }
        }
    }

    /**
     * Collega lo stato del ViewModel alla composizione e al loading globale.
     *
     * Il Fragment mantiene il loading globale perché è una responsabilità condivisa
     * dall'Activity, mentre Compose riceve solo lo stato necessario al rendering.
     *
     * @param view root view già creata
     * @param savedInstanceState stato Android ripristinato, se presente
     * @sideEffects osserva LiveData e mostra/nasconde il loading globale
     * @threadSafety chiamato dal framework sul main thread
     */
    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        loadingHost?.showGlobalLoading(getString(R.string.global_loading))
        viewModel.uiState.observe(viewLifecycleOwner) { state ->
            composeUiState.value = state
            if (state.isLoading) {
                loadingHost?.showGlobalLoading(getString(R.string.global_loading))
            } else {
                loadingHost?.hideGlobalLoading()
            }
        }
    }

    /**
     * Ripulisce il loading globale quando la view viene distrutta.
     *
     * @sideEffects nasconde il loading globale per non lasciarlo visibile dopo la navigazione
     * @threadSafety chiamato dal framework sul main thread
     */
    override fun onDestroyView() {
        loadingHost?.hideGlobalLoading()
        super.onDestroyView()
    }

    /**
     * Richiede un refresh quando la schermata torna visibile.
     *
     * Questo mantiene la lista aggiornata dopo modifiche fatte in altre schermate senza
     * obbligare l'utente a chiudere e riaprire l'app.
     *
     * @sideEffects può avviare un refresh best-effort nel ViewModel
     * @threadSafety chiamato dal framework sul main thread
     */
    override fun onResume() {
        super.onResume()
        viewModel.refreshFavorites()
    }

    private class FavoritesViewModelFactory(
        private val appModule: AppModule,
    ) : ViewModelProvider.Factory {
        /**
         * Crea il ViewModel usando la DI manuale dell'app.
         *
         * @param modelClass classe richiesta da `ViewModelProvider`
         * @return istanza di `FavoritesViewModel`
         * @throws ClassCastException se la factory viene usata per un ViewModel diverso
         * @sideEffects alloca il ViewModel e collega i use case dal modulo applicativo
         * @threadSafety demandata a `ViewModelProvider`
         */
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return FavoritesViewModel(
                getCurrentUser = appModule.getCurrentUserUseCase,
                getUserProfileById = appModule.getUserProfileByIdUseCase,
                getFavoritePages = appModule.getFavoritePagesUseCase,
                refreshFavoritePages = appModule.refreshFavoritePagesUseCase,
                observeSyncStatus = appModule.observeSyncStatusUseCase,
            ) as T
        }
    }
}
