package it.unipi.a.rossini6.geopages.ui.diarydetail

data class DiaryDetailUiState(
    val isLoading: Boolean = false,
    val diaryId: String? = null,
    val coverImageUri: String? = null,
    val titleText: String = "",
    val positionText: String = "",
    val createdByText: String = "",
    val createdAtText: String = "",
    val pages: List<DiaryPageUiModel> = emptyList(),
    val errorMessage: String? = null,
)
