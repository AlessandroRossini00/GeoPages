package it.unipi.a.rossini6.geopages.ui.map

data class MapUiState(
    val isLoading: Boolean = false,
    val markers: List<DiaryMarkerUiModel> = emptyList(),
    val errorMessage: String? = null
)
