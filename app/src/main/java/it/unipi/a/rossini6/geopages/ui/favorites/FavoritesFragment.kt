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

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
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

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        viewModel.uiState.observe(viewLifecycleOwner) { state ->
            composeUiState.value = state
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshFavorites()
    }

    private class FavoritesViewModelFactory(
        private val appModule: AppModule,
    ) : ViewModelProvider.Factory {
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
