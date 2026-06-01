package it.unipi.a.rossini6.geopages.ui.creatediary

data class CreateDiaryUiState(
    val isLoading: Boolean = false,
    val latitude: Double? = null,
    val longitude: Double? = null,
    val accuracyMeters: Float? = null,
    val positionText: String = "Posizione in corso di rilevamento...",
    val canCreateDiaryHere: Boolean? = null,
    val errorMessage: String? = null,
    val createdDiaryId: String? = null,
)
