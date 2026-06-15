package it.unipi.a.rossini6.geopages.ui.map

data class MapUiState(
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val markers: List<DiaryMarkerUiModel> = emptyList(),
    val pendingSyncCount: Int = 0,
    val errorMessage: String? = null
)
