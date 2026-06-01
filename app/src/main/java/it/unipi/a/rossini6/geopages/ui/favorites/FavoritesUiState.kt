package it.unipi.a.rossini6.geopages.ui.favorites

data class FavoritesUiState(
    val isLoading: Boolean = false,
    val pages: List<FavoritePageUiModel> = emptyList(),
    val errorMessage: String? = null,
)
