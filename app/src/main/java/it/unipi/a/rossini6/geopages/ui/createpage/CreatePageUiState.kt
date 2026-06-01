package it.unipi.a.rossini6.geopages.ui.createpage

data class CreatePageUiState(
    val diaryId: String? = null,
    val diaryTitle: String = "",
    val positionText: String = "",
    val distanceText: String = "",
    val text: String = "",
    val imageUri: String? = null,
    val audioUri: String? = null,
    val isLoading: Boolean = false,
    val isSaving: Boolean = false,
    val canWritePageHere: Boolean? = null,
    val hasUserWrittenToday: Boolean? = null,
    val errorMessage: String? = null
)
